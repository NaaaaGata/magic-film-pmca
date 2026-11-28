package com.voxivoid.recipelab;

import android.os.Handler;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Reflective interface to Sony's {@code com.sony.scalar.hardware.avio.DisplayManager} and
 * {@code Gpelibrary} so the app requires no Sony stub jar.
 *
 * - {@link #ensureCameraFramebuffer()} forces {@code GS_FRAMEBUFFER_TYPE.RGBA4444}, which
 *   Sony ScalarA cameras require for hardware {@code CameraEx} LiveView compositing.
 * - {@link #start(Handler, Listener)} tracks EVF eye-sensor switches ({@code DEVICE_ID_FINDER}).
 */
final class EvfSensor {
    interface Listener {
        void onEvfChanged(boolean inEvf);
    }

    private Object displayManager;
    private String finderId = "DEVICE_ID_FINDER";
    private boolean started = false;

    static void ensureCameraFramebuffer() {
        try {
            Class<?> gpe = Class.forName("com.sony.scalar.sysutil.didep.Gpelibrary");
            Class<?> fbEnum = Class.forName("com.sony.scalar.sysutil.didep.Gpelibrary$GS_FRAMEBUFFER_TYPE");
            Object[] constants = fbEnum.getEnumConstants();
            if (constants == null) return;
            for (Object c : constants) {
                if ("RGBA4444".equals(String.valueOf(c))) {
                    gpe.getMethod("changeFrameBufferPixel", fbEnum).invoke(null, c);
                    return;
                }
            }
        } catch (Throwable ignored) {}
    }

    void start(final Handler uiHandler, final Listener listener) {
        stop();
        if (uiHandler == null || listener == null) return;
        try {
            final Class<?> dmClass = Class.forName("com.sony.scalar.hardware.avio.DisplayManager");
            try {
                Object val = dmClass.getField("DEVICE_ID_FINDER").get(null);
                if (val != null) finderId = String.valueOf(val);
            } catch (Throwable ignored) {}

            final Object dm = dmClass.getConstructor().newInstance();
            Class<?> listenerClass = Class.forName("com.sony.scalar.hardware.avio.DisplayManager$DisplayEventListener");
            final Method getActive = dmClass.getMethod("getActiveDevice");

            Object proxy = Proxy.newProxyInstance(
                    listenerClass.getClassLoader(),
                    new Class<?>[] { listenerClass },
                    new InvocationHandler() {
                        @Override
                        public Object invoke(Object proxyObj, Method method, Object[] args) throws Throwable {
                            String name = method.getName();
                            if (method.getDeclaringClass() == Object.class) {
                                if ("equals".equals(name)) return proxyObj == (args != null && args.length > 0 ? args[0] : null);
                                if ("hashCode".equals(name)) return System.identityHashCode(proxyObj);
                                if ("toString".equals(name)) return "EvfSensor$DisplayEventListener";
                                return null;
                            }
                            if ("onDeviceStatusChanged".equals(name)) {
                                uiHandler.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        if (!started || displayManager != dm) return;
                                        notifyActive(dm, getActive, listener);
                                    }
                                });
                            }
                            return null;
                        }
                    });

            dmClass.getMethod("setDisplayStatusListener", listenerClass).invoke(dm, proxy);
            displayManager = dm;
            started = true;
            notifyActive(dm, getActive, listener);
        } catch (Throwable ignored) {
            stop();
        }
    }

    private void notifyActive(Object dm, Method getActive, Listener listener) {
        try {
            Object dev = getActive.invoke(dm);
            boolean evf = finderId.equals(String.valueOf(dev));
            listener.onEvfChanged(evf);
        } catch (Throwable ignored) {}
    }

    void stop() {
        started = false;
        Object dm = displayManager;
        displayManager = null;
        if (dm == null) return;
        try { dm.getClass().getMethod("releaseDisplayStatusListener").invoke(dm); } catch (Throwable ignored) {}
        try { dm.getClass().getMethod("finish").invoke(dm); } catch (Throwable ignored) {}
    }
}
