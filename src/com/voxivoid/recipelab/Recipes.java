package com.voxivoid.recipelab;

/**
 * Film-look approximations built ONLY from settings the A6000 can store persistently. Names follow the popular
 * film-simulation lists; values are original. No gamma / per-hue colour depth / split-toning exists on this body,
 * so log profiles (S-Log, V-Log, Blackmagic Film) and tinted monochromes (selenium, cyanotype) are not included.
 *
 * style   : Creative Style (stored enum verified on camera: 1 standard, 2 vivid, 3 neutral, 6 mono, 14 sepia; 13 is some style we have not identified, 4..12 still guessed from the runtime list order)
 * sat/con/sharp : Creative Style adjustments (-3..+3: the live preview takes more, but the store keeps only the menu range)
 * wbMode  : 0 = leave WB as is · 1 = auto · 14 = colour temperature (kelvin)
 * ab / gm : WB fine tune  amber(+)/blue(-)  green(+)/magenta(-)  (-7..+7)
 * pe      : Picture Effect (persistent; when on, Creative Style is ignored by the camera and RAW is disabled)
 * ev      : exposure bias in 1/3 EV steps (persistent)
 * dro     : DRO 0 off, 1..5, 6 auto (persistent)
 * sub     : effect sub-parameter — Soft High-key tint 0 blue / 1 pink / 2 green, Toy tone 0..4, Partial hue 0..3, Posterization 0 colour / 1 b&w
 */
public class Recipes {
    public static class Recipe {
        public final int group; public final String name; public final int iso; public final int style, sat, con, sharp, wbMode, kelvin, ab, gm, pe, ev, dro, sub;
        /** the picture profile the recipe applies on top ({@link IspProfiles}); null for a recipe without one */
        public final IspProfiles.Look look;
        Recipe(int group, String name, int style, int sat, int con, int sharp, int wbMode, int kelvin, int ab, int gm) {
            this(group, name, 400, style, sat, con, sharp, wbMode, kelvin, ab, gm, 0, 0, DRO_AUTO, 0, null);
        }
        Recipe(int group, String name, int style, int sat, int con, int sharp, int wbMode, int kelvin, int ab, int gm, int pe, int ev, int dro) {
            this(group, name, 400, style, sat, con, sharp, wbMode, kelvin, ab, gm, pe, ev, dro, 0, null);
        }
        Recipe(int group, String name, int style, int sat, int con, int sharp, int wbMode, int kelvin, int ab, int gm, int pe, int ev, int dro, int sub) {
            this(group, name, 400, style, sat, con, sharp, wbMode, kelvin, ab, gm, pe, ev, dro, sub, null);
        }
        Recipe(int group, String name, int style, int sat, int con, int sharp, int wbMode, int kelvin, int ab, int gm, int pe, int ev, int dro, int sub, IspProfiles.Look look) {
            this(group, name, 400, style, sat, con, sharp, wbMode, kelvin, ab, gm, pe, ev, dro, sub, look);
        }
        Recipe(int group, String name, int iso, int style, int sat, int con, int sharp, int wbMode, int kelvin, int ab, int gm, int pe, int ev, int dro, int sub, IspProfiles.Look look) {
            this.iso = iso > 0 ? iso : 400;
            this.sub = sub; this.look = look;
            this.group = group; this.name = name; this.style = style; this.sat = sat; this.con = con; this.sharp = sharp;
            this.wbMode = wbMode; this.kelvin = kelvin; this.ab = ab; this.gm = gm; this.pe = pe; this.ev = ev; this.dro = dro;
        }
        public boolean isEffect() { return pe != 0; }
        /** a recipe with a picture profile: it writes the image processor's curve and matrix as well as the settings store */
        public boolean hasProfile() { return look != null; }
        /** a recipe the user made, kept on the memory card ({@link CustomRecipes}), rather than one of the table below */
        public boolean isCustom() { return group == CUSTOM; }
        /** one-line summary for lists, in the display language: "Neutral  -4/-1  A1" */
        public String summary() {
            StringBuilder s = new StringBuilder();
            if (look != null) s.append(IspProfiles.curveLabel(look.curve)).append("  ");
            if (pe != 0) { s.append(peLabel(pe)); String sl = subLabel(pe, sub); if (sl != null) s.append(' ').append(sl); } else s.append(styleLabel(style)).append("  ").append(sat > 0 ? "+" : "").append(sat).append('/').append(con > 0 ? "+" : "").append(con);
            if (ev != 0) s.append("  ").append(evLabel(ev));
            if (dro != DRO_AUTO) s.append("  DRO ").append(droLabel(dro));
            if (wbMode == 14) s.append("  ").append(kelvin).append('K');
            if (ab != 0) s.append("  ").append(ab > 0 ? "A" + ab : "B" + (-ab));
            if (gm != 0) s.append("  ").append(gm > 0 ? "G" + gm : "M" + (-gm));
            return s.toString();
        }
    }

    public static final int STD = 1, VIVID = 2, NEUTRAL = 3, PORTRAIT = 4, LANDSCAPE = 5, MONO = 6, CLEAR = 7, DEEP = 8, LIGHT = 9, SUNSET = 10, NIGHT = 11, AUTUMN = 12, SEPIA = 14;
    /** index = stored enum; value = runtime color-mode name (API); null = an enum value the camera uses for something we have not identified */
    public static final String[] STYLE_NAMES = { null, "standard", "vivid", "neutral", "portrait", "landscape", "mono", "clear", "deep", "light", "sunset", "night", "red-leaves", null, "sepia" };
    public static final String[] STYLE_LABEL = { "?", "Standard", "Vivid", "Neutral", "Portrait", "Landscape", "B&W", "Clear", "Deep", "Light", "Sunset", "Night", "Autumn", "?", "Sepia" };

    private static final int AUTO = 1, K = 14;

    /** Picture Effect: stored byte = index in the runtime list (verified) */
    public static final String[] PE_KEYS = { "off", "toy-camera", "pop-color", "posterization", "retro-photo", "soft-high-key", "part-color", "rough-mono", "soft-focus", "hdr-art", "richtone-mono", "miniature", "illust", "watercolor" };
    public static final String[] PE_LABEL = { "off", "Toy", "Pop", "Poster", "Retro", "High-key", "Part col", "HC mono", "Soft foc", "HDR art", "Rich mono", "Miniature", "Illust", "Watercol" };
    public static final int PE_OFF = 0, PE_TOY = 1, PE_POP = 2, PE_RETRO = 4, PE_HIGHKEY = 5, PE_HCMONO = 7;
    /** a style whose runtime name we know — the others are enum values seen in the store but never identified */
    public static boolean styleKnown(int v) { return v >= 1 && v < STYLE_NAMES.length && STYLE_NAMES[v] != null; }
    /**
     * Chip / HUD labels in the display language, with a "?n" fallback for an unidentified or out-of-table stored value.
     * STYLE_LABEL and PE_LABEL are the English; a translation keys them by the runtime name (see {@link Lang}).
     */
    public static String styleLabel(int v) { return styleKnown(v) ? Lang.label("style_" + Lang.slug(STYLE_NAMES[v]), STYLE_LABEL[v]) : "?" + v; }
    public static String peLabel(int v) { return v >= 0 && v < PE_LABEL.length ? Lang.label("effect_" + Lang.slug(PE_KEYS[v]), PE_LABEL[v]) : "?" + v; }
    /** effect sub-parameter (tint / tone / hue / mode): runtime key, stored slot, value names — index = stored byte */
    public static String subKey(int pe) { switch (pe) { case 5: return "pe-soft-high-key-effect"; case 1: return "pe-toy-camera-effect"; case 6: return "pe-part-color-effect"; case 3: return "pe-posterization-effect"; default: return null; } }
    public static int subId(int pe) { switch (pe) { case 5: return 0x010709d8; case 1: return 0x010706f3; case 6: return 0x010706ee; case 3: return 0x010706ef; default: return 0; } }
    public static String[] subValues(int pe) {
        switch (pe) {
            case 5: return new String[] { "blue", "pink", "green" };
            case 1: return new String[] { "normal", "cool", "warm", "green", "magenta" };
            case 6: return new String[] { "red", "green", "blue", "yellow" };
            case 3: return new String[] { "posterization-color", "posterization-bw" };
            default: return null;
        }
    }
    /**
     * The value the camera's runtime takes for an effect sub-parameter (the {@code pe-…-effect-values} list it reports):
     * the recipe's value, except B&W posterization, which recipe files spell {@code posterization-bw} and the camera
     * {@code posterization-mono}. The camera ignores a value not in its list, so before this B&W posterization shot in
     * colour. Null for an effect without a sub-parameter or an index out of range.
     */
    public static String subRuntime(int pe, int sub) {
        String[] v = subValues(pe);
        if (v == null || sub < 0 || sub >= v.length) return null;
        return v[sub].equals("posterization-bw") ? "posterization-mono" : v[sub];
    }
    public static String subLabel(int pe, int sub) {
        String[] v = subValues(pe);
        if (v == null) return null;
        return sub >= 0 && sub < v.length ? Lang.label("sub_" + Lang.slug(v[sub]), v[sub].replace("posterization-", "")) : "?" + sub;
    }
    /** DRO: 0 off, 1..5 level, 6 auto */
    public static final int DRO_OFF = 0, DRO_AUTO = 6;
    public static String droLabel(int v) { return v == DRO_AUTO ? Lang.t("value_auto") : v == 0 ? Lang.t("value_off") : Lang.t("value_level", v); }
    /** exposure bias in 1/3 EV steps -> "+0.7" */
    public static String evLabel(int ev) {
        if (ev == 0) return "0";
        int a = Math.abs(ev); String frac = a % 3 == 0 ? ".0" : a % 3 == 1 ? ".3" : ".7";
        return (ev > 0 ? "+" : "-") + (a / 3) + frac;
    }

    // ---- groups (brands) — recipes below MUST be listed in group order
    public static final String[] GROUPS = { "Kodak", "Fuji Film", "Fuji Sim", "Cine", "Ilford", "Other Stocks" };
    /** the group of a custom recipe: not a brand, so never an index into GROUPS */
    public static final int CUSTOM = -2;
    private static final int KODAK = 0, FFILM = 1, FSIM = 2, CINE = 3, ILFORD = 4, OTHER = 5;

    /** Neutral factory look used by Reset settings and as custom recipe baseline (not listed in the curated film list). */
    public static final Recipe FACTORY_LOOK = new Recipe(-1, "Factory Standard", 100, STD, 0, 0, 0, AUTO, 0, 0, 0, 0, 0, DRO_AUTO, 0, null);

    public static final Recipe[] ALL = {
        // ---- Kodak (12)
        film(KODAK,  "Kodak Portra 400",                400,  PORTRAIT,-1, -1,  0, AUTO, 0,     3,  1,  0,  2, 6),
        film(KODAK,  "Kodak Portra 160",                160,  PORTRAIT,-3, -2,  0, AUTO, 0,     1, -1,  0,  2, 6),
        film(KODAK,  "Kodak Portra 800",                800,  PORTRAIT,-2, -2,  0, AUTO, 0,     1,  1,  0,  1, 6),
        film(KODAK,  "Kodak Gold 200",                  200,  STD,      2,  1,  0, AUTO, 0,     3,  1,  0,  1, 6),
        film(KODAK,  "Kodak Color Plus 200",            200,  STD,      1,  1,  0, AUTO, 0,     2,  1,  0,  1, 6),
        film(KODAK,  "Kodak Pro Image 100",             100,  PORTRAIT, 0, -1,  1, AUTO, 0,     2,  0,  0,  1, 6),
        film(KODAK,  "Kodak Ultra Max 400",             400,  STD,      0,  0,  0, AUTO, 0,     0,  1,  0,  1, 6),
        film(KODAK,  "Kodak Ektar 100",                 100,  STD,      3,  1,  1, AUTO, 0,     0,  0,  0, -1, 6),
        film(KODAK,  "Kodak Ektachrome E100",           100,  CLEAR,    3,  1,  0, AUTO, 0,    -1,  0,  0, -1, 6),
        film(KODAK,  "Kodachrome 64",                    64,  DEEP,     3,  2,  1, AUTO, 0,    -1,  0,  0, -1, 6),
        film(KODAK,  "Kodak Tri-X 400",                 400,  MONO,     0,  2,  2, AUTO, 0,     0,  0,  0,  1, 6),
        film(KODAK,  "Kodak T-Max 400",                 400,  MONO,     0,  2,  3, AUTO, 0,     0,  0,  0,  0, 6),
        // ---- Fuji Film (8)
        film(FFILM,  "Fujicolor 100",                   100,  STD,      0,  0,  1, AUTO, 0,     0,  1,  0,  1, 6),
        film(FFILM,  "Fuji C200",                       200,  STD,      0,  0,  0, AUTO, 0,    -1,  1),
        film(FFILM,  "Fuji Reala 100",                  100,  LIGHT,   -1, -1,  1, AUTO, 0,     0,  1,  0,  1, 6),
        film(FFILM,  "Fuji Pro 400H",                   400,  LIGHT,   -2, -2,  0, AUTO, 0,    -1,  1,  0,  2, 6),
        film(FFILM,  "Fuji Superia 400",                400,  STD,      1,  1,  0, AUTO, 0,     1,  1,  0,  1, 6),
        film(FFILM,  "Fuji Superia Premium 400",        400,  PORTRAIT, 1,  1,  0, AUTO, 0,     2,  1,  0,  1, 6),
        film(FFILM,  "Fuji Simple Ace 400",             400,  STD,      1,  2, -2, AUTO, 0,     1,  2,  0,  1, 6),
        film(FFILM,  "Fuji Natura 1600",               1600,  PORTRAIT,-2, -2,  0, AUTO, 0,     1,  0,  0,  1, 6),
        // ---- Fuji Sim (7)
        film(FSIM,   "Provia",                          100,  STD,      1,  0,  0, AUTO, 0,     0,  0,  0,  0, 6),
        film(FSIM,   "Velvia",                           50,  VIVID,    3,  2,  0, AUTO, 0,     0,  0),
        film(FSIM,   "Astia",                           100,  PORTRAIT, 0, -1,  0, AUTO, 0,     1,  0,  0,  1, 6),
        film(FSIM,   "Classic Chrome",                  200,  STD,     -1,  2,  0, AUTO, 0,     3,  1,  0, -1, 6),
        film(FSIM,   "Classic Negative",                200,  STD,     -3,  3,  1, AUTO, 0,    -1,  1,  0,  0, 6),
        film(FSIM,   "Eterna",                          400,  NEUTRAL, -3, -2, -1, AUTO, 0,     0,  0,  0, -1, 3),
        film(FSIM,   "Acros",                           100,  MONO,     0,  1,  1, AUTO, 0,     0,  0),
        // ---- Cine (2)
        film(CINE,   "Cinestill 800T",                  800,  NEUTRAL,  0,  0,  0, K,    3200,  0, -1,  0,  1, 6),
        film(CINE,   "Cinestill 50D (Blue Velvet)",      50,  STD,     -2, -1,  0, K,    5500, -1, -1),
        // ---- Ilford (2)
        film(ILFORD, "Ilford HP5",                      400,  MONO,     0,  1,  0, AUTO, 0,     0,  0,  0,  1, 6),
        film(ILFORD, "Ilford Delta 3200",              3200,  MONO,     0,  3, -2, AUTO, 0,     0,  0,  0,  2, 6),
        // ---- Other Stocks (2)
        film(OTHER,  "Agfa Vista 200",                  200,  STD,      2,  1,  0, AUTO, 0,     2, -1,  0,  1, 6),
        film(OTHER,  "Polaroid / Instax",               800,  STD,     -3, -2,  0, AUTO, 0,     1, -2,  4,  1, 6),
    };

    private static Recipe film(int group, String name, int iso, int style, int sat, int con, int sharp, int wbMode, int kelvin, int ab, int gm) {
        return new Recipe(group, name, iso, style, sat, con, sharp, wbMode, kelvin, ab, gm, 0, 0, DRO_AUTO, 0, null);
    }
    private static Recipe film(int group, String name, int iso, int style, int sat, int con, int sharp, int wbMode, int kelvin, int ab, int gm, int pe, int ev, int dro) {
        return new Recipe(group, name, iso, style, sat, con, sharp, wbMode, kelvin, ab, gm, pe, ev, dro, 0, null);
    }

    /** picture profile helper for custom recipes and unit tests: Standard, auto WB, DRO off */
    static Recipe profile(String name, int curve, int gamut) {
        return new Recipe(CUSTOM, name, 400, STD, 0, 0, 0, AUTO, 0, 0, 0, 0, 0, DRO_OFF, 0, new IspProfiles.Look(curve, gamut));
    }

    /** First built-in recipe index (Kodak Portra 400). Reset settings uses {@link #FACTORY_LOOK}. */
    public static final int FACTORY = 0;
    /** how many recipes the wheel and the brand list walk: the whole table */
    public static final int LISTED = ALL.length;

    /** first recipe index of each group, and how many it lists */
    public static final int[] GROUP_START = new int[GROUPS.length];
    public static final int[] GROUP_COUNT = new int[GROUPS.length];
    static {
        for (int g = 0; g < GROUPS.length; g++) GROUP_START[g] = -1;
        for (int i = 0; i < ALL.length; i++) {
            int g = ALL[i].group;
            if (GROUP_START[g] < 0) GROUP_START[g] = i;
            GROUP_COUNT[g]++;
        }
    }

    // ---- navigation: every step wraps over the list, dir is +1 / -1
    /** the recipe after / before i over the whole list */
    public static int next(int i, int dir) { return (i + LISTED + dir) % LISTED; }
    /** the first recipe of the brand after / before i's */
    public static int nextGroupStart(int i, int dir) { return GROUP_START[(ALL[i].group + GROUPS.length + dir) % GROUPS.length]; }
    /** the recipe after / before i within its brand */
    public static int nextInGroup(int i, int dir) {
        int g = ALL[i].group, start = GROUP_START[g], n = GROUP_COUNT[g];
        return start + ((i - start + n + dir) % n);
    }

    /** where a recipe sits in the list, as the panel shows it: "12 / 77" */
    public static String position(int i) { return (i + 1) + " / " + LISTED; }

    // ---- names on screen: the display language's, where it has one. The canonical English above stays the identifier
    // that favorites, the sample manifest and the tests use, so a change of language never loses a mark.
    /** a recipe's name as the panel and the list show it; a custom recipe's is the user's own, never translated */
    public static String displayName(Recipe r) { return r.isCustom() ? r.name : Lang.label("recipe_" + Lang.slug(r.name), r.name); }
    /** the canonical name, shown small under a translated one; null when the display name is the canonical one */
    public static String originalName(Recipe r) { String d = displayName(r); return d.equals(r.name) ? null : r.name; }
    /** a brand as the list shows it, or "Custom" for a custom recipe */
    public static String groupLabel(int g) { return g == CUSTOM ? Lang.t("group_custom") : Lang.label("group_" + Lang.slug(GROUPS[g]), GROUPS[g]); }

    private static final String[] MAKER_PREFIXES = {
        "Kodak ", "コダック ", "柯达 ", "柯達 ", "코닥 ",
        "Fuji ", "フジ ", "富士 ", "후지 ",
        "Cinestill ", "CineStill ",
        "Ilford ", "イルフォード ", "伊尔福 ", "伊爾福 ", "일포드 ",
        "Agfa ", "アグファ ", "爱克发 ", "愛克發 ", "아그파 "
    };

    /** Strips redundant maker prefix ("Kodak ", "Fuji ", etc.) when a brand header is already shown above the title. */
    public static String stripMakerPrefix(String s, Recipe r) {
        if (s == null || r == null || r.isCustom()) return s;
        if (s.startsWith("フジカラー ") && !s.equals("フジカラー 100")) {
            return s.substring("フジカラー ".length());
        }
        for (int i = 0; i < MAKER_PREFIXES.length; i++) {
            String p = MAKER_PREFIXES[i];
            if (s.startsWith(p) && s.length() > p.length()) {
                return s.substring(p.length());
            }
        }
        return s;
    }

    /** Film model name without redundant maker prefix, for cards/panels that already display the maker above it. */
    public static String stockDisplayName(Recipe r) {
        if (r == null) return "";
        return r.isCustom() ? r.name : stripMakerPrefix(displayName(r), r);
    }

    /** Canonical English model name (without maker prefix) when stockDisplayName is translated; null when identical. */
    public static String stockOriginalName(Recipe r) {
        if (r == null || r.isCustom()) return null;
        String d = stockDisplayName(r);
        String canon = stripMakerPrefix(r.name, r);
        return d.equalsIgnoreCase(canon) ? null : canon;
    }
}
