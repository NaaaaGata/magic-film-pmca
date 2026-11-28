package com.voxivoid.recipelab;

/**
 * M-Film style analog film roll state: 12 / 24 / 36-exposure roll counter, stock lock,
 * 7-segment display formatting, and brand film-canister / box metadata.
 * Pure Java, no android.* imports (tools/test.sh).
 */
final class FilmRoll {
    static final int OFF = 0, EXP_12 = 1, EXP_24 = 2, EXP_36 = 3, MODES = 4;
    static final int[] LIMITS = { 0, 12, 24, 36 };

    private int mode = OFF;
    private int shot = 0;
    private boolean lockStock = true;
    private String lockedKey = null;

    int mode() { return mode; }
    int shot() { return shot; }
    boolean lockStock() { return lockStock; }
    String lockedKey() { return lockedKey; }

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
        return mode + ";" + shot + ";" + (lockStock ? "1" : "0") + ";" + (lockedKey == null ? "" : lockedKey);
    }

    static FilmRoll decode(String s) {
        FilmRoll r = new FilmRoll();
        if (s == null || s.isEmpty()) return r;
        String[] p = s.split(";", 4);
        try {
            if (p.length >= 1) r.mode = clampMode(Integer.parseInt(p[0].trim()));
            if (p.length >= 2) r.shot = Math.max(0, Math.min(r.limit(), Integer.parseInt(p[1].trim())));
            if (p.length >= 3) r.lockStock = !"0".equals(p[2].trim());
            if (p.length >= 4 && !p[3].isEmpty() && r.shot > 0 && r.enabled()) r.lockedKey = p[3];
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

    /** Brand accent colour for 35mm film canisters and the analog film-box reminder tab. */
    static int stockAccent(int group) {
        if (group == Recipes.CUSTOM) return 0xFF34D399;
        switch (group) {
            case 0: return 0xFFF97316;  // Sony
            case 1:
            case 2: return 0xFF10B981;  // Fuji Sim / Fuji Film
            case 3: return 0xFFF5B82E;  // Kodak
            case 4: return 0xFFEF4444;  // Cine
            case 5: return 0xFF60A5FA;  // Ricoh GR
            case 6: return 0xFFE11D48;  // Leica
            case 7: return 0xFFD97706;  // Hasselblad
            case 8: return 0xFFEC4899;  // Canon / Nikon
            case 9: return 0xFF06B6D4;  // Pana / Olympus
            case 10: return 0xFFA855F7; // Other Stocks
            case 11: return 0xFFE5E7EB; // Ilford
            case 12: return 0xFF38BDF8; // Pic Profiles
            default: return 0xFF38BDF8;
        }
    }

    /** Short uppercase ASCII maker label for the rear film-door cartridge reminder tab. */
    static String brandCode(Recipes.Recipe r) {
        if (r == null) return "FILM";
        if (r.isCustom()) return "CUSTOM";
        if (r.group == 4 && r.name.startsWith("CineStill")) return "CINESTILL";
        switch (r.group) {
            case 0: return "SONY";
            case 1:
            case 2: return "FUJIFILM";
            case 3: return "KODAK";
            case 4: return "CINEMA";
            case 5: return "RICOH GR";
            case 6: return "LEICA";
            case 7: return "HASSELBLAD";
            case 8: return "CANON/NIKON";
            case 9: return "PANA/OLY";
            case 10: return "FILM STOCK";
            case 11: return "ILFORD";
            case 12: return "PIC PROFILE";
            default: return "FILM";
        }
    }

    static final String FILM_SD_SUBDIR = "FILMS";

    /** Maps any recipe to one of the 17 bundled 35mm film-box & canister PNG keys under assets/ml/films/. */
    static String filmArtKey(Recipes.Recipe r) {
        if (r == null || r.group == 12 || r.hasProfile()) return "sony_isp";
        if (r.isCustom()) return "kodak_portra";
        String n = r.name != null ? r.name : "";
        switch (r.group) {
            case 0: return "sony_isp";
            case 1:
                if (n.contains("Velvia")) return "fuji_velvia";
                if (n.contains("Provia")) return "fuji_provia";
                if (n.contains("Acros")) return "fuji_acros";
                if (n.contains("Sepia")) return "fuji_chrome";
                return "fuji_chrome";
            case 2:
                if (n.contains("Fortia")) return "fuji_velvia";
                if (n.contains("Pro 400H") || n.contains("Natura")) return "fuji_chrome";
                return "fuji_superia";
            case 3:
                if (n.contains("Portra")) return "kodak_portra";
                if (n.contains("Ektar") || n.contains("Ektachrome") || n.contains("Kodachrome")) return "kodak_ektar";
                if (n.contains("Vision")) return "kodak_vision";
                if (n.contains("Tri-X") || n.contains("T-Max")) return "kodak_trix";
                return "kodak_gold";
            case 4:
                return n.contains("Cinestill") ? "cinestill_800t" : "kodak_vision";
            case 5: return "ricoh_gr";
            case 6: return "leica_range";
            case 7: return "kodak_portra";
            case 8: return n.contains("Nikon") ? "kodak_ektar" : "agfa_vista";
            case 9: return n.contains("Monochrome") ? "ilford_hp5" : "fuji_superia";
            case 10: return n.contains("Polaroid") ? "polaroid_instax" : "agfa_vista";
            case 11: return "ilford_hp5";
            default: return "sony_isp";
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
