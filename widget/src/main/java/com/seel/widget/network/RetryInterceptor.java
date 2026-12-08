package com.seel.widget.network;

import androidx.annotation.NonNull;

import com.seel.widget.core.SeelLogger;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.concurrent.ThreadLocalRandom;

import okhttp3.Interceptor;
import okhttp3.Response;

/**
 * Retries network failures and 5xx responses with exponential backoff. 4xx answers are final:
 * repeating a bad key or bad payload only adds cart latency.
 */
final class RetryInterceptor implements Interceptor {

    private static final String TAG = "SeelRetry";

    private final int maxAttempts;
    private final long baseDelayMs;

    RetryInterceptor(int maxAttempts, long baseDelayMs) {
        this.maxAttempts = Math.max(1, maxAttempts);
        this.baseDelayMs = Math.max(0, baseDelayMs);
    }

    @NonNull
    @Override
    public Response intercept(@NonNull Chain chain) throws IOException {
        for (int attempt = 1; ; attempt++) {
            boolean last = attempt >= maxAttempts;
            Response response;
            try {
                response = chain.proceed(chain.request());
            } catch (IOException e) {
                if (last || chain.call().isCanceled()) throw e;
                SeelLogger.debug(TAG, "network failure, retry %d: %s", attempt, e.getClass().getSimpleName());
                sleepBeforeRetry(attempt);
                continue;
            }

            if (response.code() < 500 || last) {
                return response;
            }
            SeelLogger.debug(TAG, "server error %d, retry %d", response.code(), attempt);
            // An unclosed body pins the pooled connection for the next attempt.
            response.close();
            sleepBeforeRetry(attempt);
        }
    }

    private void sleepBeforeRetry(int attempt) throws InterruptedIOException {
        long backoff = baseDelayMs << (attempt - 1);
        // Jitter spreads a fleet of carts that all saw the same outage.
        long delay = backoff + (baseDelayMs > 0 ? ThreadLocalRandom.current().nextLong(baseDelayMs) : 0);
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("retry interrupted");
        }
    }
}
