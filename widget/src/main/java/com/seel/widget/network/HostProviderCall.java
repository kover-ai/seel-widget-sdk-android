package com.seel.widget.network;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonIOException;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.seel.widget.core.Constants;
import com.seel.widget.core.SeelLogger;

import java.io.StringReader;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Every state change runs on the main looper so retries, timeouts and the deadline never race;
 * only the per-attempt latch is touched from the host's answering thread.
 */
final class HostProviderCall<T> {

    private static final String TAG = Constants.TAG_API_CLIENT;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Gson GSON = new Gson();

    private final SeelHostProvider provider;
    private final SeelHostRequest request;
    private final Class<T> responseType;
    // Cleared on settle: a host may keep its SeelHostCallback, and that must not pin the
    // integrator's callback (often a View or Activity) past the call.
    @Nullable
    private SeelApiClient.SeelApiCallback<T> callback;
    private final int maxAttempts;
    private final String label;
    private final AtomicBoolean terminal = new AtomicBoolean(false);

    private HostProviderCall(SeelHostProvider provider, SeelHostRequest request, Class<T> responseType,
                             int maxAttempts, SeelApiClient.SeelApiCallback<T> callback) {
        this.provider = provider;
        this.request = request;
        this.responseType = responseType;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.callback = callback;
        this.label = request.getOperation().name().toLowerCase(Locale.US);
    }

    static String toJson(@NonNull Object body) {
        return GSON.toJson(body);
    }

    static <T> void start(@NonNull SeelHostProvider provider, @NonNull SeelHostRequest request,
                          @NonNull Class<T> responseType, int maxAttempts,
                          @NonNull SeelApiClient.SeelApiCallback<T> callback) {
        HostProviderCall<T> call = new HostProviderCall<>(provider, request, responseType, maxAttempts, callback);
        if (Looper.myLooper() == Looper.getMainLooper()) {
            call.begin();
        } else {
            MAIN.post(call::begin);
        }
    }

    private void begin() {
        schedule(() -> {
            SeelLogger.debug(TAG, "provider deadline hit");
            finish(null, NetworkError.NETWORK_ERROR, "Network request failed");
        }, Constants.CALL_TIMEOUT);
        sendAttempt(1);
    }

    private void sendAttempt(int number) {
        if (terminal.get()) return;
        Attempt attempt = new Attempt(number);
        SeelLogger.debug(TAG, "provider %s attempt %d", label, number);
        schedule(() -> {
            if (attempt.settled.compareAndSet(false, true)) {
                SeelLogger.debug(TAG, "provider %s attempt %d timed out", label, number);
                onAttemptFailed(attempt);
            }
        }, Constants.READ_TIMEOUT);
        try {
            provider.send(request, attempt);
        } catch (Throwable t) {
            // Kotlin hosts can throw checked exceptions Java cannot declare; only fatal errors escape.
            throwIfFatal(t);
            attempt.onFailure(t);
        }
    }

    private void onAttemptResponse(Attempt attempt, int statusCode, @Nullable String body) {
        if (terminal.get()) return;
        SeelLogger.debug(TAG, "provider %s status %d", label, statusCode);
        if (statusCode >= 500 && attempt.number < maxAttempts) {
            retryAfter(attempt);
            return;
        }
        boolean successful = statusCode >= 200 && statusCode < 300;
        if (!successful) {
            if (body != null) SeelLogger.debug(TAG, "provider %s error body: %s", label, body);
            finish(null, NetworkError.SERVER_ERROR, "Server error: " + statusCode);
            return;
        }
        // Key-mode user configs read a raw ResponseBody, so any 2xx counts and the body is never parsed.
        if (responseType == Void.class) {
            finish(null, null, null);
            return;
        }
        // Retrofit hands 204 and 205 back with a null body without running the converter.
        if (statusCode == 204 || statusCode == 205) {
            finish(null, NetworkError.SERVER_ERROR, "Server error: " + statusCode);
            return;
        }
        T parsed;
        try {
            parsed = parse(body);
        } catch (Exception e) {
            SeelLogger.debug(TAG, "provider %s body unreadable: %s", label, e.getClass().getSimpleName());
            finish(null, NetworkError.NETWORK_ERROR, "Network request failed");
            return;
        }
        if (parsed == null) {
            finish(null, NetworkError.SERVER_ERROR, "Server error: " + statusCode);
        } else {
            finish(parsed, null, null);
        }
    }

    private void onAttemptFailed(Attempt attempt) {
        if (terminal.get()) return;
        if (attempt.number < maxAttempts) {
            retryAfter(attempt);
        } else {
            finish(null, NetworkError.NETWORK_ERROR, "Network request failed");
        }
    }

    private void retryAfter(Attempt attempt) {
        long base = Constants.RETRY_BASE_DELAY_MS;
        long jitter = base > 0 ? ThreadLocalRandom.current().nextLong(base) : 0;
        int next = attempt.number + 1;
        schedule(() -> sendAttempt(next), (base << (attempt.number - 1)) + jitter);
    }

    /**
     * Mirrors Retrofit's GsonResponseBodyConverter so a body yields the same object, null or
     * exception in both modes: an empty body hits EOF, a literal null reads as null.
     */
    @Nullable
    private T parse(@Nullable String body) throws Exception {
        if (body == null) throw new java.io.EOFException("no body");
        TypeAdapter<T> adapter = GSON.getAdapter(responseType);
        JsonReader reader = GSON.newJsonReader(new StringReader(body));
        T result = adapter.read(reader);
        if (reader.peek() != JsonToken.END_DOCUMENT) {
            throw new JsonIOException("JSON document was not fully consumed.");
        }
        return result;
    }

    private void finish(@Nullable T response, @Nullable NetworkError error, @Nullable String message) {
        if (!terminal.compareAndSet(false, true)) return;
        MAIN.removeCallbacksAndMessages(this);
        SeelApiClient.SeelApiCallback<T> target = callback;
        callback = null;
        if (target == null) return;
        if (error == null) {
            target.onSuccess(response);
        } else {
            target.onError(error, message);
        }
    }

    // Same set Retrofit's Utils.throwIfFatal lets through.
    @SuppressWarnings("deprecation")
    private static void throwIfFatal(Throwable t) {
        if (t instanceof VirtualMachineError) throw (VirtualMachineError) t;
        if (t instanceof ThreadDeath) throw (ThreadDeath) t;
        if (t instanceof LinkageError) throw (LinkageError) t;
    }

    private void schedule(Runnable task, long delayMs) {
        MAIN.postAtTime(task, this, SystemClock.uptimeMillis() + delayMs);
    }

    private final class Attempt implements SeelHostCallback {
        final int number;
        final AtomicBoolean settled = new AtomicBoolean(false);

        Attempt(int number) {
            this.number = number;
        }

        @Override
        public void onResponse(int statusCode, @Nullable String body) {
            if (settled.compareAndSet(false, true)) {
                MAIN.post(() -> onAttemptResponse(this, statusCode, body));
            }
        }

        @Override
        public void onFailure(@Nullable Throwable error) {
            if (settled.compareAndSet(false, true)) {
                SeelLogger.debug(TAG, "provider %s attempt %d failed: %s", label, number,
                        error != null ? error.getClass().getSimpleName() : "unknown");
                MAIN.post(() -> onAttemptFailed(this));
            }
        }
    }
}
