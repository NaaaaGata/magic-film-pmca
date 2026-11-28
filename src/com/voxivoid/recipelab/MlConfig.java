package com.voxivoid.recipelab;

/**
 * Magic Lantern + M-Film configuration state: viewfinder style, genuine ML .BMP & aspect cropmarks,
 * framing grids, safe-area guides, intervalometer timing, and 3-frame AE bracketing.
 * Pure Java, no android.* imports (tools/test.sh).
 */
final class MlConfig {
    // Viewfinder modes
    static final int VF_ML_OSD = 0, VF_SLR = 1, VF_FILM_PEEK = 2, VF_FILM_PURE = 3, VF_COUNT = 4;

    // EVF eye-sensor behavior: Clean hides bottom recipe menu in EVF; Pure hides HUD too; LCD keeps same layout
    static final int EVF_CLEAN = 0, EVF_PURE = 1, EVF_LCD = 2, EVF_COUNT = 3;

    // Built-in cropmark modes (0 = off; 1..8 map to official ML .BMP assets; 9..10 vector aspect frames)
    static final int CROP_OFF = 0,
            CROP_239 = 1,
            CROP_200 = 2,
            CROP_169 = 3,
            CROP_HD_SAFE = 4,
            CROP_PHI_PHOTO = 5,
            CROP_PHI_VIDEO = 6,
            CROP_CROSSMETER = 7,
            CROP_PASSPORT = 8,
            CROP_11 = 9,
            CROP_45 = 10,
            CROP_COUNT = 11;

    // Crop mask style
    static final int MASK_DIM = 0, MASK_LINE = 1, MASK_COUNT = 2;

    // Framing grids
    static final int GRID_OFF = 0, GRID_THIRDS = 1, GRID_PHI = 2, GRID_CROSS = 3, GRID_THIRDS_CROSS = 4, GRID_COUNT = 5;

    // Safe area guides
    static final int SAFE_OFF = 0, SAFE_90 = 1, SAFE_80 = 2, SAFE_COUNT = 3;

    // Intervalometer
    static final int[] INTV_SEC = { 2, 3, 5, 10, 15, 30, 60 };
    static final int INTV_SEC_DEFAULT = 2; // 5 s
    static final int[] INTV_FRAMES = { 10, 24, 36, 60, 120, 0 }; // 0 = unlimited
    static final int INTV_FRAMES_DEFAULT = 1; // 24 frames

    // 3-frame AE bracketing (in 1/3 EV steps)
    static final int AEB_OFF = 0, AEB_07 = 1, AEB_10 = 2, AEB_20 = 3, AEB_COUNT = 4;
    static final int[] AEB_THIRDS = { 0, 2, 3, 6 };

    // Top-dial exposure control on live view (Auto = active when body has separate rear wheel)
    static final int DIAL_EXPO_AUTO = 0, DIAL_EXPO_ON = 1, DIAL_EXPO_OFF = 2, DIAL_EXPO_COUNT = 3;

    int vfStyle = VF_ML_OSD;
    int evfMode = EVF_CLEAN;
    int crop = CROP_OFF;
    int cropMask = MASK_DIM;
    int grid = GRID_OFF;
    int safe = SAFE_OFF;
    int intvSecIdx = INTV_SEC_DEFAULT;
    int intvFramesIdx = INTV_FRAMES_DEFAULT;
    int aeb = AEB_OFF;
    int dialExpo = DIAL_EXPO_AUTO;

    private String[] sdCrops = new String[0];
    private String customCrop = "";

    void stepVf(int dir) { vfStyle = wrap(vfStyle, dir, VF_COUNT); }
    void stepEvf(int dir) { evfMode = wrap(evfMode, dir, EVF_COUNT); }

    void setSdCrops(String[] files) {
        sdCrops = files != null ? files.clone() : new String[0];
        if (!customCrop.isEmpty()) {
            for (int i = 0; i < sdCrops.length; i++) {
                if (customCrop.equalsIgnoreCase(sdCrops[i])) {
                    crop = CROP_COUNT + i;
                    customCrop = sdCrops[i];
                    return;
                }
            }
            customCrop = "";
            if (crop >= CROP_COUNT) crop = CROP_OFF;
        } else if (crop >= CROP_COUNT) {
            crop = CROP_OFF;
        }
    }

    String[] sdCrops() { return sdCrops.clone(); }

    void stepCrop(int dir) {
        int total = CROP_COUNT + sdCrops.length;
        crop = wrap(crop, dir, total);
        customCrop = crop >= CROP_COUNT ? sdCrops[crop - CROP_COUNT] : "";
    }

    void stepMask(int dir) { cropMask = wrap(cropMask, dir, MASK_COUNT); }
    void stepGrid(int dir) { grid = wrap(grid, dir, GRID_COUNT); }
    void stepSafe(int dir) { safe = wrap(safe, dir, SAFE_COUNT); }
    void stepIntvSec(int dir) { intvSecIdx = wrap(intvSecIdx, dir, INTV_SEC.length); }
    void stepIntvFrames(int dir) { intvFramesIdx = wrap(intvFramesIdx, dir, INTV_FRAMES.length); }
    void stepAeb(int dir) { aeb = wrap(aeb, dir, AEB_COUNT); }
    void stepDialExpo(int dir) { dialExpo = wrap(dialExpo, dir, DIAL_EXPO_COUNT); }

    int intvSeconds() { return INTV_SEC[clamp(intvSecIdx, INTV_SEC.length, INTV_SEC_DEFAULT)]; }
    int intvFrames() { return INTV_FRAMES[clamp(intvFramesIdx, INTV_FRAMES.length, INTV_FRAMES_DEFAULT)]; }

    /** True when the M-Film rear film door covers LiveView. Looking into EVF opens it unless EVF mode is Same as LCD. */
    boolean filmCurtain(boolean s1Held) {
        return filmCurtain(s1Held, false);
    }

    boolean filmCurtain(boolean s1Held, boolean inEvf) {
        if (inEvf && evfMode != EVF_LCD) return false;
        return vfStyle == VF_FILM_PURE || (vfStyle == VF_FILM_PEEK && !s1Held);
    }

    boolean hidesPanelInEvf(boolean inEvf) {
        return inEvf && evfMode != EVF_LCD;
    }

    boolean hidesHudInEvf(boolean inEvf) {
        return inEvf && evfMode == EVF_PURE;
    }

    /** Bundled Magic Lantern .BMP asset path for built-in cropmarks, or null for Off / vector frames / SD cropmarks. */
    static String cropAsset(int crop) {
        switch (crop) {
            case CROP_239: return "ml/cropmks/CineSco2.bmp";
            case CROP_200: return "ml/cropmks/2_1.bmp";
            case CROP_169: return "ml/cropmks/16x9_blk.bmp";
            case CROP_HD_SAFE: return "ml/cropmks/hd_ta.bmp";
            case CROP_PHI_PHOTO: return "ml/cropmks/PhiPhoto.bmp";
            case CROP_PHI_VIDEO: return "ml/cropmks/PhiVideo.bmp";
            case CROP_CROSSMETER: return "ml/cropmks/CrssMtr2.bmp";
            case CROP_PASSPORT: return "ml/cropmks/Passport.bmp";
            default: return null;
        }
    }

    /** Filename under RECIPLAB/CROPMKS when a custom SD cropmark is selected, or null otherwise. */
    String sdCropFile() {
        if (crop >= CROP_COUNT && (crop - CROP_COUNT) < sdCrops.length) {
            return sdCrops[crop - CROP_COUNT];
        }
        return null;
    }

    String currentCropLabel() {
        String sd = sdCropFile();
        if (sd != null) {
            int dot = sd.lastIndexOf('.');
            return dot > 0 ? sd.substring(0, dot) : sd;
        }
        return cropLabel(crop);
    }

    static float cropAspect(int crop) {
        switch (crop) {
            case CROP_239: return 2.39f;
            case CROP_200: return 2.0f;
            case CROP_169: return 16f / 9f;
            case CROP_11: return 1.0f;
            case CROP_45: return 0.8f;
            default: return 0f;
        }
    }

    static float safeFraction(int safe) {
        switch (safe) {
            case SAFE_90: return 0.90f;
            case SAFE_80: return 0.80f;
            default: return 0f;
        }
    }

    /** Bracketed EV values (in 1/3 EV steps, clamped to [-15, +15]). */
    static int[] aebOffsets(int aebMode, int baseEv) {
        int m = clamp(aebMode, AEB_COUNT, AEB_OFF);
        if (m == AEB_OFF) return new int[] { clampEv(baseEv) };
        int d = AEB_THIRDS[m];
        return new int[] { clampEv(baseEv - d), clampEv(baseEv), clampEv(baseEv + d) };
    }

    static String modeCode(String sceneMode) {
        if (sceneMode == null) return "CAM";
        if ("manual-exposure".equals(sceneMode)) return "M";
        if ("aperture-priority".equals(sceneMode)) return "A";
        if ("shutter-speed".equals(sceneMode)) return "S";
        if ("program-auto".equals(sceneMode)) return "P";
        if ("auto".equals(sceneMode)) return "AUTO";
        return "CAM";
    }

    static String pipelineCode(int[] edit) {
        if (edit == null || edit.length < Params.N) return "CS";
        if (edit[Params.R_GAMMA] != IspProfiles.OFF) return "ISP:" + IspProfiles.curveLabel(edit[Params.R_GAMMA]);
        if (edit[Params.R_PE] != 0) {
            int pe = edit[Params.R_PE];
            String name = pe >= 0 && pe < Recipes.PE_LABEL.length ? Recipes.PE_LABEL[pe] : String.valueOf(pe);
            return "PE:" + name;
        }
        int st = edit[Params.R_STYLE];
        String name = st >= 0 && st < Recipes.STYLE_LABEL.length && Recipes.STYLE_LABEL[st] != null
                ? Recipes.STYLE_LABEL[st] : "STD";
        return "CS:" + name;
    }

    static String vfLabel(int vf) {
        switch (clamp(vf, VF_COUNT, VF_ML_OSD)) {
            case VF_SLR: return Lang.t("ml_vf_slr");
            case VF_FILM_PEEK: return Lang.t("ml_vf_film_peek");
            case VF_FILM_PURE: return Lang.t("ml_vf_film_pure");
            default: return Lang.t("ml_vf_osd");
        }
    }

    static String evfLabel(int mode) {
        switch (clamp(mode, EVF_COUNT, EVF_CLEAN)) {
            case EVF_PURE: return Lang.t("ml_evf_pure");
            case EVF_LCD: return Lang.t("ml_evf_lcd");
            default: return Lang.t("ml_evf_clean");
        }
    }

    static String dialExpoLabel(int mode) {
        switch (clamp(mode, DIAL_EXPO_COUNT, DIAL_EXPO_AUTO)) {
            case DIAL_EXPO_ON: return Lang.t("value_on");
            case DIAL_EXPO_OFF: return Lang.t("value_off");
            default: return Lang.t("ml_dial_auto");
        }
    }

    static String cropLabel(int crop) {
        switch (clamp(crop, CROP_COUNT, CROP_OFF)) {
            case CROP_239: return "2.39 Scope";
            case CROP_200: return "2:1 Univis.";
            case CROP_169: return "16:9 Matte";
            case CROP_HD_SAFE: return "HD Safe";
            case CROP_PHI_PHOTO: return "Phi Photo";
            case CROP_PHI_VIDEO: return "Phi Video";
            case CROP_CROSSMETER: return "CrossMeter";
            case CROP_PASSPORT: return "Passport";
            case CROP_11: return "1:1";
            case CROP_45: return "4:5";
            default: return Lang.t("value_off");
        }
    }

    static String maskLabel(int mask) {
        return clamp(mask, MASK_COUNT, MASK_DIM) == MASK_LINE ? Lang.t("ml_mask_line") : Lang.t("ml_mask_dim");
    }

    static String gridLabel(int grid) {
        switch (clamp(grid, GRID_COUNT, GRID_OFF)) {
            case GRID_THIRDS: return Lang.t("ml_grid_thirds");
            case GRID_PHI: return Lang.t("ml_grid_phi");
            case GRID_CROSS: return Lang.t("ml_grid_cross");
            case GRID_THIRDS_CROSS: return Lang.t("ml_grid_both");
            default: return Lang.t("value_off");
        }
    }

    static String safeLabel(int safe) {
        switch (clamp(safe, SAFE_COUNT, SAFE_OFF)) {
            case SAFE_90: return "90%";
            case SAFE_80: return "80%";
            default: return Lang.t("value_off");
        }
    }

    static String intvSecLabel(int idx) {
        int s = INTV_SEC[clamp(idx, INTV_SEC.length, INTV_SEC_DEFAULT)];
        return Lang.t("ml_val_sec", s);
    }

    static String intvFramesLabel(int idx) {
        int f = INTV_FRAMES[clamp(idx, INTV_FRAMES.length, INTV_FRAMES_DEFAULT)];
        return f == 0 ? Lang.t("ml_val_inf") : String.valueOf(f);
    }

    static String aebLabel(int aeb) {
        switch (clamp(aeb, AEB_COUNT, AEB_OFF)) {
            case AEB_07: return "+/-0.7 EV";
            case AEB_10: return "+/-1.0 EV";
            case AEB_20: return "+/-2.0 EV";
            default: return Lang.t("value_off");
        }
    }

    static String aebBadge(int aeb) {
        switch (clamp(aeb, AEB_COUNT, AEB_OFF)) {
            case AEB_07: return "AEB +/-0.7";
            case AEB_10: return "AEB +/-1.0";
            case AEB_20: return "AEB +/-2.0";
            default: return null;
        }
    }

    String encode() {
        String safeCustom = customCrop.replace(';', '_');
        return vfStyle + ";" + crop + ";" + cropMask + ";" + grid + ";" + safe + ";"
                + intvSecIdx + ";" + intvFramesIdx + ";" + aeb + ";" + safeCustom + ";" + evfMode + ";" + dialExpo;
    }

    static MlConfig decode(String s) {
        MlConfig c = new MlConfig();
        if (s == null || s.isEmpty()) return c;
        String[] p = s.split(";", -1);
        try {
            if (p.length >= 1 && !p[0].isEmpty()) c.vfStyle = clamp(Integer.parseInt(p[0].trim()), VF_COUNT, VF_ML_OSD);
            if (p.length >= 2 && !p[1].isEmpty()) c.crop = Math.max(0, Integer.parseInt(p[1].trim()));
            if (p.length >= 3 && !p[2].isEmpty()) c.cropMask = clamp(Integer.parseInt(p[2].trim()), MASK_COUNT, MASK_DIM);
            if (p.length >= 4 && !p[3].isEmpty()) c.grid = clamp(Integer.parseInt(p[3].trim()), GRID_COUNT, GRID_OFF);
            if (p.length >= 5 && !p[4].isEmpty()) c.safe = clamp(Integer.parseInt(p[4].trim()), SAFE_COUNT, SAFE_OFF);
            if (p.length >= 6 && !p[5].isEmpty()) c.intvSecIdx = clamp(Integer.parseInt(p[5].trim()), INTV_SEC.length, INTV_SEC_DEFAULT);
            if (p.length >= 7 && !p[6].isEmpty()) c.intvFramesIdx = clamp(Integer.parseInt(p[6].trim()), INTV_FRAMES.length, INTV_FRAMES_DEFAULT);
            if (p.length >= 8 && !p[7].isEmpty()) c.aeb = clamp(Integer.parseInt(p[7].trim()), AEB_COUNT, AEB_OFF);
            if (p.length >= 9) c.customCrop = p[8].trim();
            if (p.length >= 10 && !p[9].isEmpty()) c.evfMode = clamp(Integer.parseInt(p[9].trim()), EVF_COUNT, EVF_CLEAN);
            if (p.length >= 11 && !p[10].isEmpty()) c.dialExpo = clamp(Integer.parseInt(p[10].trim()), DIAL_EXPO_COUNT, DIAL_EXPO_AUTO);
            if (c.crop >= CROP_COUNT && c.customCrop.isEmpty()) c.crop = CROP_OFF;
        } catch (NumberFormatException ignored) {
            return new MlConfig();
        }
        return c;
    }

    private static int wrap(int cur, int dir, int count) { return count <= 0 ? 0 : (cur + count + dir) % count; }
    private static int clamp(int v, int count, int def) { return v >= 0 && v < count ? v : def; }
    private static int clampEv(int ev) { return Math.max(-15, Math.min(15, ev)); }
}
