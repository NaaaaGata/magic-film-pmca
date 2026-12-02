package com.voxivoid.recipelab;

import android.os.Handler;

import java.lang.reflect.Method;

/**
 * Safe main-thread EVF detector for Sony cameras using reflection on
 * {@code com.sony.scalar.hardware.avio.DisplayManager#getActiveDevice()} paired with
 * {@link KeyProbe#isDown(int)} on {@link Keys#K_FINDER}.
 *
 * Uses safe main-thread Handler polling rather than native-thread callback proxies or
 * direct framebuffer calls, avoiding JNI crashes or black screens on Android 2.3.7 ScalarA firmware.
 */
final class EvfSensor {
    interface Listener {
        void onEvfChanged(boolean inEvf);
    }

    private static final int POLL_ACTIVE_MS = 450, POLL_IDLE_MS = 1000;

    private Handler handler;
    private Listener listener;
    private Object displayManager;
    private Method getActiveMethod;
    private Method finishMethod;
    private String finderId = "DEVICE_ID_FINDER";
    private boolean started = false;
    private boolean lastEvf = false;
    private volatile boolean idle = false;

    void setIdle(boolean isIdle) {
        idle = isIdle;
    }

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            if (!started || handler == null || listener == null) return;
            boolean evf = queryEvf();
            if (evf != lastEvf) {
                lastEvf = evf;
                listener.onEvfChanged(evf);
            }
            if (started) handler.postDelayed(this, idle ? POLL_IDLE_MS : POLL_ACTIVE_MS);
        }
    };

    void start(Handler uiHandler, Listener l) {
        stop();
        if (uiHandler == null || l == null) return;
        handler = uiHandler;
        listener = l;
        started = true;
        lastEvf = false;
        try {
            Class<?> dmClass = Class.forName("com.sony.scalar.hardware.avio.DisplayManager");
            try {
                Object val = dmClass.getField("DEVICE_ID_FINDER").get(null);
                if (val != null) finderId = String.valueOf(val);
            } catch (Throwable ignored) {}
            displayManager = dmClass.getConstructor().newInstance();
            getActiveMethod = dmClass.getMethod("getActiveDevice");
            finishMethod = dmClass.getMethod("finish");
        } catch (Throwable ignored) {
            displayManager = null;
            getActiveMethod = null;
            finishMethod = null;
        }
        boolean initial = queryEvf();
        if (initial != lastEvf) {
            lastEvf = initial;
            listener.onEvfChanged(initial);
        }
        if (started) handler.postDelayed(poll, idle ? POLL_IDLE_MS : POLL_ACTIVE_MS);
    }

    private boolean queryEvf() {
        try {
            if (displayManager != null && getActiveMethod != null) {
                Object dev = getActiveMethod.invoke(displayManager);
                if (dev != null) return finderId.equals(String.valueOf(dev));
            }
        } catch (Throwable ignored) {}
        return Boolean.TRUE.equals(KeyProbe.isDown(Keys.K_FINDER));
    }

    void stop() {
        started = false;
        lastEvf = false;
        if (handler != null) handler.removeCallbacks(poll);
        handler = null;
        listener = null;
        Object dm = displayManager;
        Method fin = finishMethod;
        displayManager = null;
        getActiveMethod = null;
        finishMethod = null;
        if (dm != null) {
            try {
                if (fin != null) fin.invoke(dm);
                else dm.getClass().getMethod("finish").invoke(dm);
            } catch (Throwable ignored) {}
        }
    }
}
