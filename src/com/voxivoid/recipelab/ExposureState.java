package com.voxivoid.recipelab;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure Java immutable snapshot and formatter for camera exposure state (PASM mode, shutter speed,
 * aperture F-number, ISO sensitivity) plus top-dial routing rules. No {@code android.*} imports (tools/test.sh).
 */
final class ExposureState {
    static final String MODE_P = "program-auto";
    static final String MODE_A = "aperture-priority";
    static final String MODE_S = "shutter-speed";
    static final String MODE_M = "manual-exposure";
    static final String MODE_AUTO = "auto";
    static final String[] PASM_MODES = { MODE_P, MODE_A, MODE_S, MODE_M };

    static final int ACT_NONE = 0, ACT_SHUTTER = 1, ACT_APERTURE = 2, ACT_PROGRAM_SHIFT = 3;

    static final ExposureState UNKNOWN = new ExposureState(null, 0, 0, 0, -1);

    private static final int[] FALLBACK_ISOS = {
            100, 125, 160, 200, 250, 320, 400, 500, 640, 800, 1000, 1250, 1600,
            2000, 2500, 3200, 4000, 5000, 6400, 8000, 10000, 12800, 16000, 20000, 25600
    };

    private static final String[] MULTI_DIAL_PREFIXES = {
            "ILCE-7", "ILCE-6", "ILCE-9", "ILCA-", "SLT-", "NEX-7", "NEX-6", "DSC-RX1", "DSC-RX100M"
    };

    final String sceneMode;
    final int shutterN;
    final int shutterD;
    final int aperture;
    final int iso;

    ExposureState(String sceneMode, int shutterN, int shutterD, int aperture, int iso) {
        this.sceneMode = sceneMode;
        this.shutterN = shutterN;
        this.shutterD = shutterD;
        this.aperture = aperture;
        this.iso = iso;
    }

    static String modeCode(String sceneMode) {
        return MlConfig.modeCode(sceneMode);
    }

    static String formatShutter(int n, int d) {
        if (n <= 0 || d <= 0) return "--";
        if (d == 1 && n >= 65535) return "BULB";
        if (n == 1 && d > 2) return "1/" + d;
        if (d == 1) return n + "\"";
        return String.format(Locale.US, "%.1f\"", (float) n / (float) d);
    }

    static String formatAperture(int ap) {
        if (ap <= 0 || ap >= 60000) return "F--";
        if (ap >= 1000 && ap % 100 == 0) return "F" + (ap / 100);
        return String.format(Locale.US, "F%.1f", ap / 100.0f);
    }

    static String formatIso(int iso, boolean dxSync, int nominalIso) {
        if (dxSync && nominalIso > 0) return "DX " + (iso > 0 ? iso : nominalIso);
        if (iso == 0) return "ISO AUTO";
        if (iso > 0) return "ISO " + iso;
        return "ISO --";
    }

    boolean hasElectronicAperture() {
        return aperture > 0 && aperture < 60000;
    }

    static boolean canAdjustShutter(String sceneMode) {
        return MODE_M.equals(sceneMode) || MODE_S.equals(sceneMode);
    }

    static boolean canAdjustAperture(String sceneMode) {
        return MODE_M.equals(sceneMode) || MODE_A.equals(sceneMode);
    }

    static boolean canProgramShift(String sceneMode) {
        return MODE_P.equals(sceneMode);
    }

    String shutterText() {
        return formatShutter(shutterN, shutterD);
    }

    String apertureText() {
        return formatAperture(aperture);
    }

    String shutterMenuValue() {
        if (shutterN <= 0 || shutterD <= 0) return "--";
        return canAdjustShutter(sceneMode) ? shutterText() : shutterText() + " (AUTO)";
    }

    String apertureMenuValue() {
        if (!hasElectronicAperture()) return "F--";
        return canAdjustAperture(sceneMode) ? apertureText() : apertureText() + " (AUTO)";
    }

    String panelSummary(boolean dxSync, int nominalIso) {
        return modeCode(sceneMode) + " · " + shutterText() + " · " + apertureText() + " · "
                + formatIso(iso, dxSync, nominalIso);
    }

    String osdSummary(boolean dxSync, int nominalIso) {
        return modeCode(sceneMode) + "  " + shutterText() + "  " + apertureText() + "  "
                + formatIso(iso, dxSync, nominalIso);
    }

    static String nextSceneMode(String current, int dir, List<String> supported) {
        List<String> candidates = new ArrayList<String>();
        if (supported != null) {
            for (int i = 0; i < PASM_MODES.length; i++) {
                if (supported.contains(PASM_MODES[i])) candidates.add(PASM_MODES[i]);
            }
        }
        if (candidates.isEmpty()) {
            for (int i = 0; i < PASM_MODES.length; i++) candidates.add(PASM_MODES[i]);
        }
        int n = candidates.size();
        int idx = -1;
        if (current != null) {
            for (int i = 0; i < n; i++) {
                if (current.equals(candidates.get(i))) { idx = i; break; }
            }
        }
        if (idx < 0) idx = dir < 0 ? 0 : -1;
        int next = ((idx + dir) % n + n) % n;
        return candidates.get(next);
    }

    static int stepIso(int currentIso, int dir, List<Integer> supported) {
        List<Integer> stops = new ArrayList<Integer>();
        stops.add(0);
        if (supported != null) {
            for (int i = 0; i < supported.size(); i++) {
                Integer v = supported.get(i);
                if (v != null && v > 0 && !stops.contains(v)) stops.add(v);
            }
        }
        if (stops.size() == 1) {
            for (int i = 0; i < FALLBACK_ISOS.length; i++) stops.add(FALLBACK_ISOS[i]);
        }
        int idx = 0;
        if (currentIso > 0) {
            int bestDiff = Integer.MAX_VALUE;
            for (int i = 1; i < stops.size(); i++) {
                int diff = Math.abs(stops.get(i) - currentIso);
                if (diff < bestDiff) {
                    bestDiff = diff;
                    idx = i;
                }
            }
        }
        int n = stops.size();
        return stops.get(((idx + dir) % n + n) % n);
    }

    static boolean isMultiDialModel(String model) {
        if (model == null) return false;
        String m = model.trim().toUpperCase(Locale.US);
        for (int i = 0; i < MULTI_DIAL_PREFIXES.length; i++) {
            if (m.startsWith(MULTI_DIAL_PREFIXES[i])) return true;
        }
        return false;
    }

    static int dialAction(int scanCode, boolean hasWheel, int dialExpoMode, ExposureState exp) {
        boolean isDial1 = scanCode == Keys.K_DIAL_CW || scanCode == Keys.K_DIAL_CCW;
        boolean isDial2 = scanCode == Keys.K_DIAL2_CW || scanCode == Keys.K_DIAL2_CCW;
        if ((!isDial1 && !isDial2) || dialExpoMode == MlConfig.DIAL_EXPO_OFF || exp == null || exp.sceneMode == null) {
            return ACT_NONE;
        }
        if (dialExpoMode == MlConfig.DIAL_EXPO_AUTO && isDial1 && !hasWheel) {
            return ACT_NONE;
        }
        if (MODE_M.equals(exp.sceneMode)) {
            if (isDial1) return exp.hasElectronicAperture() ? ACT_APERTURE : ACT_SHUTTER;
            return ACT_SHUTTER;
        }
        if (MODE_A.equals(exp.sceneMode)) {
            return exp.hasElectronicAperture() ? ACT_APERTURE : ACT_NONE;
        }
        if (MODE_S.equals(exp.sceneMode)) {
            return ACT_SHUTTER;
        }
        if (MODE_P.equals(exp.sceneMode)) {
            return ACT_PROGRAM_SHIFT;
        }
        return ACT_NONE;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ExposureState)) return false;
        ExposureState that = (ExposureState) o;
        if (shutterN != that.shutterN || shutterD != that.shutterD || aperture != that.aperture || iso != that.iso) {
            return false;
        }
        return sceneMode == null ? that.sceneMode == null : sceneMode.equals(that.sceneMode);
    }

    @Override
    public int hashCode() {
        int result = sceneMode != null ? sceneMode.hashCode() : 0;
        result = 31 * result + shutterN;
        result = 31 * result + shutterD;
        result = 31 * result + aperture;
        result = 31 * result + iso;
        return result;
    }
}
