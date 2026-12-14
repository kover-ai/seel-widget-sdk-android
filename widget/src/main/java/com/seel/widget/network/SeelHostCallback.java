package com.seel.widget.network;

import androidx.annotation.Nullable;

/** Call exactly one method, from any thread. */
public interface SeelHostCallback {
    /** Seel answered: pass its HTTP status code and raw body through unchanged. */
    void onResponse(int statusCode, @Nullable String body);

    void onFailure(@Nullable Throwable error);
}
