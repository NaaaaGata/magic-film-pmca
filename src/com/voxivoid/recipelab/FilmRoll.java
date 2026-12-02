package com.voxivoid.recipelab;

import java.util.List;

/**
 * M-Film style analog film roll state: 12 / 24 / 36-exposure roll counter, stock lock,
 * optional DX-code ISO synchronization, 7-segment display formatting, and film-canister metadata.
 * Pure Java, no android.* imports (tools/test.sh).
 */
final class FilmRoll {
    static final int OFF = 0, EXP_12 = 1, EXP_24 = 2, EXP_36 = 3, MODES = 4;
    static final int[] LIMITS = { 0, 12, 24, 36 };

    private int mode = OFF;
    private int shot = 0;
    private boolean lockStock = true;
    private String lockedKey = null;
    private boolean dxIsoSync = false;

    int mode() { return mode; }
    int shot() { return shot; }
    boolean lockStock() { return lockStock; }
    String lockedKey() { return lockedKey; }
    boolean dxIsoSync() { return dxIsoSync; }

    boolean enabled() { return mode != OFF; }
    int limit() { return LIMITS[mode]; }
    boolean finished() { return enabled() && shot >= limit(); }
    boolean blocksRecipeChange() { return enabled() && lockStock && shot > 0; }

    void setMode(int m) {
        mode = clampMode(m);
        if (mode == OFF) {
            shot = 0;
            lockedKey = null;
        } else if (shot > limit()) {
            shot = limit();
        }
    }

    void stepMode(int dir) {
        setMode((mode + MODES + dir) % MODES);
    }

    void setLockStock(boolean lock) {
        lockStock = lock;
    }

    void toggleLockStock() {
        lockStock = !lockStock;
    }

    void setDxIsoSync(boolean on) {
        dxIsoSync = on;
    }

    void toggleDxIsoSync() {
        dxIsoSync = !dxIsoSync;
    }

    /**
     * Advances the roll by one exposure, locking to {@code recipeKey} on the first frame.
     * Returns true if this exposure finished the roll.
     */
    boolean advance(String recipeKey) {
        if (!enabled() || finished()) return false;
        if (shot == 0 && recipeKey != null && !recipeKey.isEmpty()) lockedKey = recipeKey;
        shot++;
        return finished();
    }

    void rewind() {
        shot = 0;
        lockedKey = null;
    }

    /** Two-character ASCII readout for the red 7-segment LED counter. */
    String sevenSegText() {
        if (!enabled()) return "--";
        if (shot == 0) return " S";
        if (finished()) return "En";
        return pad2(shot);
    }

    /** Compact ASCII telemetry badge for the Magic Lantern OSD bar; null when roll mode is off. */
    String statusBadge() {
        if (!enabled()) return null;
        if (finished()) return "ROLL END " + limit() + "/" + limit();
        if (shot == 0) return "ROLL S/" + limit();
        return "ROLL " + pad2(shot) + "/" + limit();
    }

    String encode() {
        return mode + ";" + shot + ";" + (lockStock ? "1" : "0") + ";"
                + (lockedKey == null ? "" : lockedKey) + ";" + (dxIsoSync ? "1" : "0");
    }

    static FilmRoll decode(String s) {
        FilmRoll r = new FilmRoll();
        if (s == null || s.isEmpty()) return r;
        String[] p = s.split(";", 5);
        try {
            if (p.length >= 1) r.mode = clampMode(Integer.parseInt(p[0].trim()));
            if (p.length >= 2) r.shot = Math.max(0, Math.min(r.limit(), Integer.parseInt(p[1].trim())));
            if (p.length >= 3) r.lockStock = !"0".equals(p[2].trim());
            if (p.length >= 4 && !p[3].isEmpty() && r.shot > 0 && r.enabled()) r.lockedKey = p[3];
            if (p.length >= 5) r.dxIsoSync = "1".equals(p[4].trim());
        } catch (NumberFormatException ignored) {
            return new FilmRoll();
        }
        if (!r.enabled()) { r.shot = 0; r.lockedKey = null; }
        return r;
    }

    static String modeLabel(int mode) {
        switch (clampMode(mode)) {
            case EXP_12: return "12 EXP";
            case EXP_24: return "24 EXP";
            case EXP_36: return "36 EXP";
            default: return Lang.t("value_off");
        }
    }

    /**
     * Nominal DX box speed for any recipe. Built-in stocks carry their explicit speed; custom recipes
     * parse an embedded film speed (50..12800) from their name if present, else fall back to {@code r.iso}.
     */
    static int nominalIso(Recipes.Recipe r) {
        if (r == null) return 400;
        if (!r.isCustom() && r.iso > 0) return r.iso;
        String name = r.name;
        if (name != null) {
            int i = 0, len = name.length();
            while (i < len) {
                char c = name.charAt(i);
                if (c >= '0' && c <= '9') {
                    int start = i;
                    while (i < len && name.charAt(i) >= '0' && name.charAt(i) <= '9') i++;
                    boolean leftOk = start == 0 || !Character.isLetterOrDigit(name.charAt(start - 1));
                    boolean rightOk = i == len || !Character.isLetterOrDigit(name.charAt(i))
                            || name.charAt(i) == 'H' || name.charAt(i) == 'T' || name.charAt(i) == 'D' || name.charAt(i) == 'F';
                    if (leftOk && rightOk) {
                        try {
                            int v = Integer.parseInt(name.substring(start, i));
                            if (v >= 50 && v <= 12800) return v;
                        } catch (NumberFormatException ignored) {}
                    }
                } else {
                    i++;
                }
            }
        }
        return r.iso > 0 ? r.iso : 400;
    }

    /**
     * Maps a film's nominal DX speed onto the closest ISO sensitivity supported by the camera
     * (in log space so 1/3-stop increments such as ISO 64 or 160 snap cleanly).
     * {@code targetIso <= 0} returns {@code 0} (ISO AUTO).
     */
    static int resolveCameraIso(int targetIso, List<Integer> supported) {
        if (targetIso <= 0) return 0;
        if (supported == null || supported.isEmpty()) return Math.max(100, targetIso);
        int best = -1;
        double bestErr = Double.MAX_VALUE;
        for (int i = 0; i < supported.size(); i++) {
            Integer vObj = supported.get(i);
            if (vObj == null) continue;
            int v = vObj.intValue();
            if (v <= 0) continue;
            double err = Math.abs(Math.log((double) v / (double) targetIso));
            if (err < bestErr - 1e-9 || (Math.abs(err - bestErr) <= 1e-9 && v > best)) {
                bestErr = err;
                best = v;
            }
        }
        return best > 0 ? best : Math.max(100, targetIso);
    }

    /** Brand accent colour for 35mm film canisters and the analog film-box reminder tab. */
    static int stockAccent(int group) {
        if (group == Recipes.CUSTOM) return 0xFF34D399;
        switch (group) {
            case 0: return 0xFFF5B82E;  // Kodak
            case 1: return 0xFF10B981;  // Fuji Film
            case 2: return 0xFF22C55E;  // Fuji Sim
            case 3: return 0xFFEF4444;  // Cine
            case 4: return 0xFFE5E7EB;  // Ilford
            case 5: return 0xFFA855F7;  // Other Stocks
            default: return 0xFF38BDF8;
        }
    }

    /** Short uppercase ASCII maker label for the rear film-door cartridge reminder tab. */
    static String brandCode(Recipes.Recipe r) {
        if (r == null) return "FILM";
        if (r.isCustom()) return "CUSTOM";
        if (r.group == 3 && r.name.startsWith("Cinestill")) return "CINESTILL";
        switch (r.group) {
            case 0: return "KODAK";
            case 1:
            case 2: return "FUJIFILM";
            case 3: return "CINEMA";
            case 4: return "ILFORD";
            case 5:
                if (r.name.contains("Polaroid")) return "POLAROID";
                if (r.name.contains("Agfa")) return "AGFA";
                return "FILM STOCK";
            default: return "FILM";
        }
    }

    static final String FILM_SD_SUBDIR = "FILMS";

    /** Maps any recipe to one of the bundled 35mm film-box & canister PNG keys under assets/ml/films/. */
    static String filmArtKey(Recipes.Recipe r) {
        if (r == null || r.hasProfile()) return "sony_isp";
        if (r.isCustom()) return "kodak_portra";
        String n = r.name != null ? r.name : "";
        switch (r.group) {
            case 0: // Kodak
                if (n.contains("160")) return "kodak_portra160";
                if (n.contains("800")) return "kodak_portra800";
                if (n.contains("Portra")) return "kodak_portra";
                if (n.contains("Color Plus")) return "kodak_colorplus";
                if (n.contains("Pro Image")) return "kodak_proimage";
                if (n.contains("Ultra")) return "kodak_ultramax";
                if (n.contains("Ektachrome") || n.contains("E100")) return "kodak_e100";
                if (n.contains("Ektar")) return "kodak_ektar";
                if (n.contains("Kodachrome")) return "kodachrome_64";
                if (n.contains("T-Max")) return "kodak_tmax";
                if (n.contains("Tri-X")) return "kodak_trix";
                return "kodak_gold";
            case 1: // Fuji Film
                if (n.contains("Fujicolor 100")) return "fujicolor_100";
                if (n.contains("C200")) return "fuji_c200";
                if (n.contains("Reala")) return "fuji_reala";
                if (n.contains("Pro 400H")) return "fuji_pro400h";
                if (n.contains("Premium")) return "fuji_premium400";
                if (n.contains("Simple Ace")) return "fuji_simpleace";
                if (n.contains("Natura")) return "fuji_natura";
                return "fuji_superia";
            case 2: // Fuji Sim
                if (n.contains("Velvia")) return "fuji_velvia";
                if (n.contains("Provia")) return "fuji_provia";
                if (n.contains("Astia")) return "fuji_astia";
                if (n.contains("Classic Negative")) return "fuji_classicneg";
                if (n.contains("Eterna")) return "fuji_eterna";
                if (n.contains("Acros")) return "fuji_acros";
                return "fuji_chrome";
            case 3: // Cine
                if (n.contains("50D")) return "cinestill_50d";
                return "cinestill_800t";
            case 4: // Ilford
                if (n.contains("Delta")) return "ilford_delta3200";
                return "ilford_hp5";
            case 5: // Other Stocks
                if (n.contains("Polaroid")) return "polaroid_instax";
                return "agfa_vista";
            default:
                return "kodak_portra";
        }
    }

    /** DOS 8.3 candidate filenames checked under RECIPLAB/FILMS on the SD card before bundled artwork. */
    static String[] sdFilmCandidates(Recipes.Recipe r) {
        if (r == null) return new String[0];
        String s1 = shortDosStem(r.name);
        String s2 = shortDosStem(filmArtKey(r));
        if (s1.equals(s2)) {
            return new String[] { s1 + ".PNG", s1 + ".JPG" };
        }
        return new String[] { s1 + ".PNG", s1 + ".JPG", s2 + ".PNG", s2 + ".JPG" };
    }

    private static String shortDosStem(String raw) {
        if (raw == null) return "FILM";
        StringBuilder sb = new StringBuilder(8);
        for (int i = 0; i < raw.length() && sb.length() < 8; i++) {
            char ch = raw.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9')) {
                sb.append(Character.toUpperCase(ch));
            }
        }
        return sb.length() == 0 ? "FILM" : sb.toString();
    }

    private static int clampMode(int m) { return m >= 0 && m < MODES ? m : OFF; }
    private static String pad2(int n) { return n < 10 ? "0" + n : String.valueOf(n); }
}
