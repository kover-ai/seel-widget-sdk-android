package com.seel.widget.network;

import androidx.annotation.NonNull;

/**
 * Sends the SDK's Seel calls through the host app's own backend, which adds the
 * {@code X-Seel-Api-Key} header server-side so the key never ships in the app.
 * <p>
 * Called on the main thread. Return at once and answer asynchronously: a blocking network call
 * here throws NetworkOnMainThreadException. The callback may be invoked on any thread.
 */
public interface SeelHostProvider {
    void send(@NonNull SeelHostRequest request, @NonNull SeelHostCallback callback);
}
