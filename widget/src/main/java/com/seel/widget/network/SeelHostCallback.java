package com.seel.widget.network;

import androidx.annotation.Nullable;

/** Answer channel for {@link SeelHostProvider#send}. Call exactly one method, from any thread. */
public interface SeelHostCallback {
    /** Seel answered: pass its HTTP status code and raw body through unchanged. */
    void onResponse(int statusCode, @Nullable String body);

    /** The host could not reach its backend or Seel. */
    void onFailure(@Nullable Throwable error);
}
