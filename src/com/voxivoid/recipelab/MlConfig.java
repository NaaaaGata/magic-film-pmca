package com.voxivoid.recipelab;

/**
 * Magic Lantern + M-Film configuration state: viewfinder style, aspect cropmarks,
 * framing grids, safe-area guides, intervalometer timing, and 3-frame AE bracketing.
 * Pure Java, no android.* imports (tools/test.sh).
 */
final class MlConfig {
    // Viewfinder modes
    static final int VF_ML_OSD = 0, VF_SLR = 1, VF_FILM_PEEK = 2, VF_FILM_PURE = 3, VF_COUNT = 4;

    // Aspect ratio cropmarks
    static final int CROP_OFF = 0, CROP_239 = 1, CROP_185 = 2, CROP_169 = 3, CROP_11 = 4, CROP_45 = 5, CROP_COUNT = 6;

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

    int vfStyle = VF_ML_OSD;
    int crop = CROP_OFF;
    int cropMask = MASK_DIM;
    int grid = GRID_OFF;
    int safe = SAFE_OFF;
    int intvSecIdx = INTV_SEC_DEFAULT;
    int intvFramesIdx = INTV_FRAMES_DEFAULT;
    int aeb = AEB_OFF;

    void stepVf(int dir) { vfStyle = wrap(vfStyle, dir, VF_COUNT); }
    void stepCrop(int dir) { crop = wrap(crop, dir, CROP_COUNT); }
    void stepMask(int dir) { cropMask = wrap(cropMask, dir, MASK_COUNT); }
    void stepGrid(int dir) { grid = wrap(grid, dir, GRID_COUNT); }
    void stepSafe(int dir) { safe = wrap(safe, dir, SAFE_COUNT); }
    void stepIntvSec(int dir) { intvSecIdx = wrap(intvSecIdx, dir, INTV_SEC.length); }
    void stepIntvFrames(int dir) { intvFramesIdx = wrap(intvFramesIdx, dir, INTV_FRAMES.length); }
    void stepAeb(int dir) { aeb = wrap(aeb, dir, AEB_COUNT); }

    int intvSeconds() { return INTV_SEC[clamp(intvSecIdx, INTV_SEC.length, INTV_SEC_DEFAULT)]; }
    int intvFrames() { return INTV_FRAMES[clamp(intvFramesIdx, INTV_FRAMES.length, INTV_FRAMES_DEFAULT)]; }

    /** True when the M-Film rear film door covers LiveView. */
    boolean filmCurtain(boolean s1Held) {
        return vfStyle == VF_FILM_PURE || (vfStyle == VF_FILM_PEEK && !s1Held);
    }

    static float cropAspect(int crop) {
        switch (crop) {
            case CROP_239: return 2.39f;
            case CROP_185: return 1.85f;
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

    static String cropLabel(int crop) {
        switch (clamp(crop, CROP_COUNT, CROP_OFF)) {
            case CROP_239: return "2.39:1";
            case CROP_185: return "1.85:1";
            case CROP_169: return "16:9";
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
        return vfStyle + ";" + crop + ";" + cropMask + ";" + grid + ";" + safe + ";" + intvSecIdx + ";" + intvFramesIdx + ";" + aeb;
    }

    static MlConfig decode(String s) {
        MlConfig c = new MlConfig();
        if (s == null || s.isEmpty()) return c;
        String[] p = s.split(";");
        try {
            if (p.length >= 1) c.vfStyle = clamp(Integer.parseInt(p[0].trim()), VF_COUNT, VF_ML_OSD);
            if (p.length >= 2) c.crop = clamp(Integer.parseInt(p[1].trim()), CROP_COUNT, CROP_OFF);
            if (p.length >= 3) c.cropMask = clamp(Integer.parseInt(p[2].trim()), MASK_COUNT, MASK_DIM);
            if (p.length >= 4) c.grid = clamp(Integer.parseInt(p[3].trim()), GRID_COUNT, GRID_OFF);
            if (p.length >= 5) c.safe = clamp(Integer.parseInt(p[4].trim()), SAFE_COUNT, SAFE_OFF);
            if (p.length >= 6) c.intvSecIdx = clamp(Integer.parseInt(p[5].trim()), INTV_SEC.length, INTV_SEC_DEFAULT);
            if (p.length >= 7) c.intvFramesIdx = clamp(Integer.parseInt(p[6].trim()), INTV_FRAMES.length, INTV_FRAMES_DEFAULT);
            if (p.length >= 8) c.aeb = clamp(Integer.parseInt(p[7].trim()), AEB_COUNT, AEB_OFF);
        } catch (NumberFormatException ignored) {
            return new MlConfig();
        }
        return c;
    }

    private static int wrap(int cur, int dir, int count) { return (cur + count + dir) % count; }
    private static int clamp(int v, int count, int def) { return v >= 0 && v < count ? v : def; }
    private static int clampEv(int ev) { return Math.max(-15, Math.min(15, ev)); }
}
