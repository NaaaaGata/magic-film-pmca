package com.voxivoid.recipelab;

import android.hardware.Camera;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Reflection wrapper around Sony {@code CameraEx$ParametersModifier} for querying supported ISO values,
 * reading the current ISO sensitivity, and syncing the hardware ISO to the loaded film stock's DX speed.
 * Caches reflection handles to minimize Binder/HAL overhead. Never throws; returns {@code -1} on unsupported bodies.
 */
final class SonyIso {
    private SonyIso() {}

    private static Class<?> cachedCxClass;
    private static Method mCreateMod, mCreateEmpty;
    private static Class<?> cachedModClass;
    private static Method mGetIso, mSetIso, mGetSupIso, mGetSupExpIso;

    private static void initCameraEx(Class<?> cxClass) {
        if (cxClass == cachedCxClass) return;
        cachedCxClass = cxClass;
        mCreateMod = methodOrNull(cxClass, "createParametersModifier", Camera.Parameters.class);
        mCreateEmpty = methodOrNull(cxClass, "createEmptyParameters");
    }

    private static void initModifier(Class<?> modClass) {
        if (modClass == cachedModClass) return;
        cachedModClass = modClass;
        mGetIso = methodOrNull(modClass, "getISOSensitivity");
        mSetIso = methodOrNull(modClass, "setISOSensitivity", int.class);
        mGetSupIso = methodOrNull(modClass, "getSupportedISOSensitivities");
        mGetSupExpIso = methodOrNull(modClass, "getSupportedExpandedISOSensitivities");
    }

    private static Method methodOrNull(Class<?> cls, String name, Class<?>... params) {
        try { return cls.getMethod(name, params); } catch (Throwable t) { return null; }
    }

    @SuppressWarnings("unchecked")
    static List<Integer> supportedIsos(Object cameraEx, Camera camera) {
        Set<Integer> out = new LinkedHashSet<Integer>();
        if (cameraEx == null || camera == null) return new ArrayList<Integer>();
        try {
            Object mod = modifier(cameraEx, camera.getParameters());
            if (mod == null) return new ArrayList<Integer>();
            initModifier(mod.getClass());
            collect(out, invokeList(mod, mGetSupIso));
            collect(out, invokeList(mod, mGetSupExpIso));
        } catch (Throwable ignored) {}
        List<Integer> list = new ArrayList<Integer>(out);
        Collections.sort(list);
        return list;
    }

    static int readIso(Object cameraEx, Camera camera) {
        if (cameraEx == null || camera == null) return -1;
        try {
            Object mod = modifier(cameraEx, camera.getParameters());
            if (mod == null) return -1;
            initModifier(mod.getClass());
            if (mGetIso == null) return -1;
            Object v = mGetIso.invoke(mod);
            return v instanceof Integer ? ((Integer) v).intValue() : -1;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** Writes {@code targetIso} onto an existing {@code Camera.Parameters} without extra IPC; returns ISO written or -1. */
    static int setIsoOnParameters(Object cameraEx, Camera.Parameters params, int targetIso, List<Integer> supported) {
        if (cameraEx == null || params == null) return -1;
        int send = targetIso <= 0 ? 0 : FilmRoll.resolveCameraIso(targetIso, supported);
        try {
            Object mod = modifier(cameraEx, params);
            if (mod == null) return -1;
            initModifier(mod.getClass());
            if (mSetIso == null) return -1;
            mSetIso.invoke(mod, send);
            return send;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** Applies {@code targetIso} (or {@code 0} for ISO AUTO), returning the ISO sent or {@code -1} on failure. */
    static int applyIso(Object cameraEx, Camera camera, int targetIso, List<Integer> supported) {
        if (cameraEx == null || camera == null) return -1;
        int send = targetIso <= 0 ? 0 : FilmRoll.resolveCameraIso(targetIso, supported);
        try {
            initCameraEx(cameraEx.getClass());
            if (mCreateEmpty == null) return -1;
            Camera.Parameters empty = (Camera.Parameters) mCreateEmpty.invoke(cameraEx);
            int written = setIsoOnParameters(cameraEx, empty, send, supported);
            if (written < 0) return -1;
            camera.setParameters(empty);
            return written;
        } catch (Throwable t) {
            return -1;
        }
    }

    private static Object modifier(Object cameraEx, Camera.Parameters params) throws Exception {
        if (params == null) return null;
        initCameraEx(cameraEx.getClass());
        if (mCreateMod == null) return null;
        return mCreateMod.invoke(cameraEx, params);
    }

    private static List<?> invokeList(Object mod, Method m) {
        if (m == null) return null;
        try {
            Object v = m.invoke(mod);
            return v instanceof List ? (List<?>) v : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void collect(Set<Integer> into, List<?> values) {
        if (values == null) return;
        for (int i = 0; i < values.size(); i++) {
            Object v = values.get(i);
            if (v instanceof Integer) into.add((Integer) v);
        }
    }
}
