package com.voxivoid.recipelab;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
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
    private static volatile boolean preloaded;
    private static final Map<Integer, Bitmap> ICONS = new HashMap<Integer, Bitmap>();
    private static final Map<String, Bitmap> FILM_ARTS = new HashMap<String, Bitmap>();
    private static final Map<String, Bitmap> FILM_THUMBS = new HashMap<String, Bitmap>();
    private static final Map<String, File> SD_FILMS = new HashMap<String, File>();

    private static String activeSdFilmKey;
    private static Bitmap activeSdFilmBmp;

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

    /** Scans RECIPLAB/FILMS on the SD card once per resume so render/onDraw never stat()s the FUSE filesystem. */
    static synchronized void refreshSdFilms(File cardRoot) {
        SD_FILMS.clear();
        if (cardRoot == null) return;
        try {
            File dir = new File(new File(cardRoot, CardLog.DIR), FilmRoll.FILM_SD_SUBDIR);
            File[] files = dir.isDirectory() ? dir.listFiles() : null;
            if (files == null) return;
            for (int i = 0; i < files.length; i++) {
                File f = files[i];
                if (f.isFile() && f.length() > 0 && f.length() <= 512 * 1024) {
                    SD_FILMS.put(f.getName().toUpperCase(Locale.US), f);
                }
            }
        } catch (Throwable ignored) {}
    }

    /** 35mm film-box + canister artwork: checks indexed RECIPLAB/FILMS on SD card first, then bundled assets/ml/films/. */
    static synchronized Bitmap filmArt(Context c, Recipes.Recipe r, File cardRoot) {
        if (c == null || r == null) return null;
        if (cardRoot != null && !SD_FILMS.isEmpty()) {
            for (String cand : FilmRoll.sdFilmCandidates(r)) {
                File f = SD_FILMS.get(cand.toUpperCase(Locale.US));
                if (f != null) {
                    String key = f.getPath() + ":" + f.lastModified();
                    if (key.equals(activeSdFilmKey) && activeSdFilmBmp != null) return activeSdFilmBmp;
                    Bitmap sdBmp = decodeSdFilm(f);
                    if (sdBmp != null) {
                        if (activeSdFilmBmp != null) activeSdFilmBmp.recycle();
                        activeSdFilmKey = key;
                        activeSdFilmBmp = sdBmp;
                        return activeSdFilmBmp;
                    }
                }
            }
        }
        String assetKey = FilmRoll.filmArtKey(r);
        if (FILM_ARTS.containsKey(assetKey)) return FILM_ARTS.get(assetKey);
        Bitmap b = loadPng(c, "ml/films/" + assetKey + ".png");
        if (FILM_ARTS.size() >= 12) FILM_ARTS.clear();
        FILM_ARTS.put(assetKey, b);
        return b;
    }

    /** Pre-scaled 64x48 thumbnail for PickerView list rows to avoid software Skia downscaling on every draw. */
    static synchronized Bitmap filmThumb(Context c, Recipes.Recipe r, File cardRoot) {
        if (c == null || r == null) return null;
        String assetKey = FilmRoll.filmArtKey(r);
        if (FILM_THUMBS.containsKey(assetKey)) return FILM_THUMBS.get(assetKey);
        Bitmap full = filmArt(c, r, cardRoot);
        if (full == null || full.getWidth() <= 0 || full.getHeight() <= 0) return null;
        Bitmap thumb = full;
        if (full.getWidth() > 72 || full.getHeight() > 54) {
            try { thumb = Bitmap.createScaledBitmap(full, 64, 48, true); }
            catch (Throwable ignored) { thumb = full; }
        }
        FILM_THUMBS.put(assetKey, thumb);
        return thumb;
    }

    /** Warms bundled fonts, logo, and 20 stock artworks + thumbnails on a low-priority daemon thread. */
    static void preloadAsync(final Context appCtx, final File cardRoot) {
        if (preloaded || appCtx == null) return;
        if (Runtime.getRuntime().maxMemory() < 24L * 1024L * 1024L) return;
        preloaded = true;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                osdFont(appCtx);
                filmFont(appCtx);
                logo(appCtx);
                for (int i = 0; i < Recipes.ALL.length; i++) {
                    filmThumb(appCtx, Recipes.ALL[i], cardRoot);
                    if ((i & 3) == 3) {
                        try { Thread.sleep(5); } catch (InterruptedException ignored) { return; }
                    }
                }
            }
        }, "ml-preload");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private static Bitmap decodeSdFilm(File f) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), bounds);
            int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
            int sample = 1;
            while (maxDim / sample > 240) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeFile(f.getPath(), opts);
        } catch (Throwable t) {
            return null;
        }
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
