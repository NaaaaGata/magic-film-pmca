package com.voxivoid.recipelab;

import android.hardware.Camera;
import android.util.Pair;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Reflection wrapper around Sony {@code CameraEx} and {@code CameraEx$ParametersModifier} for reading live
 * shutter speed, aperture, ISO, and PASM scene mode, and stepping shutter/aperture/program-shift without
 * dynamic proxy listeners. Caches reflected Method handles to eliminate per-poll lookup overhead. Never throws.
 */
final class SonyExposure {
    private SonyExposure() {}

    private static Class<?> cachedCxClass;
    private static Method mCreateModifier, mCreateEmpty, mIncShutter, mDecShutter, mIncAperture, mDecAperture, mAdjProgram;
    private static Class<?> cachedModClass;
    private static Method mGetShutter, mGetAperture, mGetIso;

    private static void initCameraEx(Class<?> cxClass) {
        if (cxClass == cachedCxClass) return;
        cachedCxClass = cxClass;
        mCreateModifier = methodOrNull(cxClass, "createParametersModifier", Camera.Parameters.class);
        mCreateEmpty = methodOrNull(cxClass, "createEmptyParameters");
        mIncShutter = methodOrNull(cxClass, "incrementShutterSpeed");
        mDecShutter = methodOrNull(cxClass, "decrementShutterSpeed");
        mIncAperture = methodOrNull(cxClass, "incrementAperture");
        mDecAperture = methodOrNull(cxClass, "decrementAperture");
        mAdjProgram = methodOrNull(cxClass, "adjustProgramLine", int.class);
    }

    private static void initModifier(Class<?> modClass) {
        if (modClass == cachedModClass) return;
        cachedModClass = modClass;
        mGetShutter = methodOrNull(modClass, "getShutterSpeed");
        mGetAperture = methodOrNull(modClass, "getAperture");
        mGetIso = methodOrNull(modClass, "getISOSensitivity");
    }

    private static Method methodOrNull(Class<?> cls, String name, Class<?>... params) {
        try { return cls.getMethod(name, params); } catch (Throwable t) { return null; }
    }

    static ExposureState read(Object cameraEx, Camera camera) {
        if (cameraEx == null || camera == null) return ExposureState.UNKNOWN;
        try {
            Camera.Parameters p = camera.getParameters();
            if (p == null) return ExposureState.UNKNOWN;
            String mode = p.getSceneMode();
            if (mode == null) mode = p.get("scene-mode");
            initCameraEx(cameraEx.getClass());
            if (mCreateModifier == null) return new ExposureState(mode, 0, 0, 0, -1);
            Object mod = mCreateModifier.invoke(cameraEx, p);
            if (mod == null) return new ExposureState(mode, 0, 0, 0, -1);
            initModifier(mod.getClass());

            int sn = 0, sd = 0;
            if (mGetShutter != null) {
                try {
                    Object sp = mGetShutter.invoke(mod);
                    if (sp instanceof Pair) {
                        Pair<?, ?> pair = (Pair<?, ?>) sp;
                        if (pair.first instanceof Number) sn = ((Number) pair.first).intValue();
                        if (pair.second instanceof Number) sd = ((Number) pair.second).intValue();
                    }
                } catch (Throwable ignored) {}
            }

            int ap = 0;
            if (mGetAperture != null) {
                try {
                    Object v = mGetAperture.invoke(mod);
                    if (v instanceof Number) ap = ((Number) v).intValue();
                } catch (Throwable ignored) {}
            }

            int iso = -1;
            if (mGetIso != null) {
                try {
                    Object v = mGetIso.invoke(mod);
                    if (v instanceof Number) iso = ((Number) v).intValue();
                } catch (Throwable ignored) {}
            }

            return new ExposureState(mode, sn, sd, ap, iso);
        } catch (Throwable t) {
            return ExposureState.UNKNOWN;
        }
    }

    static List<String> supportedSceneModes(Camera camera) {
        if (camera == null) return new ArrayList<String>();
        try {
            Camera.Parameters p = camera.getParameters();
            if (p != null) {
                List<String> modes = p.getSupportedSceneModes();
                if (modes != null) return modes;
            }
        } catch (Throwable ignored) {}
        return new ArrayList<String>();
    }

    static boolean applySceneMode(Object cameraEx, Camera camera, String targetMode) {
        if (cameraEx == null || camera == null || targetMode == null) return false;
        try {
            initCameraEx(cameraEx.getClass());
            if (mCreateEmpty == null) return false;
            Camera.Parameters empty = (Camera.Parameters) mCreateEmpty.invoke(cameraEx);
            if (empty == null) return false;
            empty.setSceneMode(targetMode);
            camera.setParameters(empty);
            Camera.Parameters back = camera.getParameters();
            if (back == null) return false;
            String actual = back.getSceneMode();
            if (actual == null) actual = back.get("scene-mode");
            return targetMode.equals(actual);
        } catch (Throwable t) {
            return false;
        }
    }

    static Camera.Parameters createEmptyParameters(Object cameraEx) {
        if (cameraEx == null) return null;
        try {
            initCameraEx(cameraEx.getClass());
            if (mCreateEmpty == null) return null;
            return (Camera.Parameters) mCreateEmpty.invoke(cameraEx);
        } catch (Throwable t) {
            return null;
        }
    }

    static boolean stepShutter(Object cameraEx, int steps) {
        if (cameraEx == null || steps == 0) return false;
        try {
            initCameraEx(cameraEx.getClass());
            Method m = steps > 0 ? mIncShutter : mDecShutter;
            if (m == null) return false;
            int n = Math.min(12, Math.abs(steps));
            for (int i = 0; i < n; i++) m.invoke(cameraEx);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean stepAperture(Object cameraEx, int steps) {
        if (cameraEx == null || steps == 0) return false;
        try {
            initCameraEx(cameraEx.getClass());
            Method m = steps > 0 ? mIncAperture : mDecAperture;
            if (m == null) return false;
            int n = Math.min(12, Math.abs(steps));
            for (int i = 0; i < n; i++) m.invoke(cameraEx);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean stepProgramShift(Object cameraEx, int steps) {
        if (cameraEx == null || steps == 0) return false;
        try {
            initCameraEx(cameraEx.getClass());
            if (mAdjProgram == null) return false;
            mAdjProgram.invoke(cameraEx, steps);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
