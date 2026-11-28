package com.voxivoid.recipelab;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads and caches genuine Magic Lantern & Barlow bitmap/font assets from APK assets
 * and custom user .BMP cropmarks from RECIPLAB/CROPMKS on the SD card.
 */
final class MlAssets {
    private MlAssets() {}

    private static Typeface osdTf;
    private static boolean osdTried;
    private static Typeface filmTf;
    private static boolean filmTried;
    private static Bitmap logoBmp;
    private static boolean logoTried;
    private static final Map<Integer, Bitmap> ICONS = new HashMap<Integer, Bitmap>();

    private static String activeCropKey;
    private static Bitmap activeCropBmp;

    static synchronized Typeface osdFont(Context c) {
        if (!osdTried && c != null) {
            osdTried = true;
            try { osdTf = Typeface.createFromAsset(c.getAssets(), "fonts/MagicLanternOSD.ttf"); }
            catch (Throwable t) { osdTf = null; }
        }
        return osdTf != null ? osdTf : Typeface.MONOSPACE;
    }

    static synchronized Typeface filmFont(Context c) {
        if (!filmTried && c != null) {
            filmTried = true;
            try { filmTf = Typeface.createFromAsset(c.getAssets(), "fonts/MlBarlowCondensed-Bold.ttf"); }
            catch (Throwable t) { filmTf = null; }
        }
        return filmTf != null ? filmTf : Typeface.DEFAULT_BOLD;
    }

    static synchronized Bitmap logo(Context c) {
        if (!logoTried && c != null) {
            logoTried = true;
            logoBmp = loadPng(c, "ml/logo.png");
        }
        return logoBmp;
    }

    /** Official Magic Lantern icon PNG for menu tabs and rows, or null if handled by vector fallback. */
    static synchronized Bitmap icon(Context c, int iconId) {
        if (c == null) return null;
        if (ICONS.containsKey(iconId)) return ICONS.get(iconId);
        String asset = iconAsset(iconId);
        Bitmap b = asset != null ? loadPng(c, asset) : null;
        ICONS.put(iconId, b);
        return b;
    }

    /** Active decoded Magic Lantern .BMP cropmark, cached until selection or mask mode changes. */
    static synchronized Bitmap cropmark(Context c, MlConfig cfg, File cardRoot) {
        if (c == null || cfg == null) return null;
        String sdFile = cfg.sdCropFile();
        String asset = sdFile == null ? MlConfig.cropAsset(cfg.crop) : null;
        if (sdFile == null && asset == null) {
            clearCropCache();
            return null;
        }
        String key = (sdFile != null ? "sd:" + sdFile : "asset:" + asset) + "|" + cfg.cropMask;
        if (key.equals(activeCropKey)) return activeCropBmp;

        clearCropCache();
        byte[] raw = readCropBytes(c, cardRoot, sdFile, asset);
        if (raw == null) return null;

        boolean dimMatte = cfg.cropMask == MlConfig.MASK_DIM;
        Bitmap decoded = decodeBitmap(raw, dimMatte, 720);
        if (decoded == null) decoded = decodeBitmap(raw, dimMatte, 360);
        activeCropKey = key;
        activeCropBmp = decoded;
        return activeCropBmp;
    }

    private static Bitmap decodeBitmap(byte[] raw, boolean dimMatte, int maxWidth) {
        try {
            MlBmp.Decoded d = MlBmp.decode(raw, dimMatte, maxWidth);
            if (d == null || d.width <= 0 || d.height <= 0) return null;
            return Bitmap.createBitmap(d.argb, d.width, d.height, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError oom) {
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static byte[] readCropBytes(Context c, File cardRoot, String sdFile, String asset) {
        try {
            if (sdFile != null) {
                File dir = MlBmp.cropDir(cardRoot);
                return dir != null ? MlBmp.readFile(new File(dir, sdFile)) : null;
            }
            InputStream in = c.getAssets().open(asset);
            try {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) >= 0) bos.write(buf, 0, n);
                return bos.toByteArray();
            } finally {
                in.close();
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private static void clearCropCache() {
        activeCropKey = null;
        if (activeCropBmp != null) {
            activeCropBmp.recycle();
            activeCropBmp = null;
        }
    }

    private static Bitmap loadPng(Context c, String path) {
        try {
            InputStream in = c.getAssets().open(path);
            try {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
                return BitmapFactory.decodeStream(in, null, opts);
            } finally {
                in.close();
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private static String iconAsset(int iconId) {
        switch (iconId) {
            case DevTools.IC_REEL: return "ml/icons/movie.png";
            case DevTools.IC_FINDER: return "ml/icons/overlay.png";
            case DevTools.IC_INTV: return "ml/icons/shoot.png";
            case DevTools.IC_QUALITY: return "ml/icons/expo.png";
            case DevTools.IC_TAB_LINK: return "ml/icons/modules.png";
            case DevTools.IC_TAB_SYS: return "ml/icons/prefs.png";
            case DevTools.IC_BROWSE: return "ml/icons/mymenu.png";
            case DevTools.IC_NEW: return "ml/icons/modified.png";
            case DevTools.IC_PANEL: return "ml/icons/display.png";
            case DevTools.IC_CROP: return "ml/icons/overlay.png";
            case DevTools.IC_GRID: return "ml/icons/focus.png";
            case DevTools.IC_BRACKET: return "ml/icons/expo.png";
            case DevTools.IC_RESET: return "ml/icons/Q-back.png";
            case DevTools.IC_TRANSFER: return "ml/icons/Q-forward.png";
            case DevTools.IC_SYNC: return "ml/icons/forward.png";
            case DevTools.IC_REPORT: return "ml/icons/script.png";
            case DevTools.IC_ABOUT: return "ml/icons/info.png";
            case DevTools.IC_DEV: return "ml/icons/debug.png";
            case DevTools.IC_SNAPSHOT: return "ml/icons/shoot.png";
            case DevTools.IC_SAMPLES: return "ml/icons/movie.png";
            case DevTools.IC_KEYS: return "ml/icons/prefs.png";
            default: return null;
        }
    }
}
