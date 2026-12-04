package com.seel.widget;

import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public final class TestSupport {

    private TestSupport() {}

    /**
     * Robolectric runs the main looper in PAUSED mode, so a callback posted to main only runs
     * when the test drains it; network callbacks arrive from OkHttp threads in between.
     */
    public static boolean awaitWhileIdlingMain(CountDownLatch latch, long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle();
            if (latch.await(10, TimeUnit.MILLISECONDS)) {
                shadowOf(Looper.getMainLooper()).idle();
                return true;
            }
        }
        return false;
    }
}
