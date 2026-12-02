package com.voxivoid.recipelab;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Two-column recipe browser: groups left, recipes of the highlighted group right. Canvas-drawn.
 * The first group is All (every recipe), the second Favorites (the marked recipes, in marking order), the third Custom
 * (the custom recipes from the memory card, A to Z); the rest are the brands.
 */
public class PickerView extends View {
    private static final int ACCENT = 0xFF38BDF8, INK = 0xFF061018, STAR_AMBER = 0xFFF59E0B;

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG), sel = new Paint(Paint.ANTI_ALIAS_FLAG),
            head = new Paint(Paint.ANTI_ALIAS_FLAG), item = new Paint(Paint.ANTI_ALIAS_FLAG), small = new Paint(Paint.ANTI_ALIAS_FLAG),
            heroTitle = new Paint(Paint.ANTI_ALIAS_FLAG), heroCard = new Paint(Paint.ANTI_ALIAS_FLAG),
            rule = new Paint(), track = new Paint(Paint.ANTI_ALIAS_FLAG), thumb = new Paint(Paint.ANTI_ALIAS_FLAG),
            tagBg = new Paint(Paint.ANTI_ALIAS_FLAG), star = new Paint(Paint.ANTI_ALIAS_FLAG), can = new Paint(Paint.ANTI_ALIAS_FLAG),
            bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final RectF r = new RectF();
    private final String[] heroLines = new String[2];
    private final float d;
    private final Legend legend;
    private Keys.Caps caps = Keys.Caps.UNKNOWN;
    private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int selected = 0, column = 1, group = 0;              // column: 0 groups, 1 recipes · group: Favorites.ALL, .GROUP, .CUSTOM or a brand
    private List<Integer> favs = new ArrayList<Integer>();
    private Library lib = new Library();
    private boolean card = true;                                  // a memory card is in, so custom recipes can be kept
    private boolean dxIsoSync = false;

    public PickerView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        legend = new Legend(d);
        bg.setColor(0xF2080B10);
        heroCard.setColor(0xFF101622);
        edge.setColor(0x6638BDF8); edge.setStyle(Paint.Style.STROKE); edge.setStrokeWidth(d);
        sel.setColor(ACCENT);
        outline.setColor(ACCENT); outline.setStyle(Paint.Style.STROKE); outline.setStrokeWidth(1.5f * d);
        head.setColor(0x99FFFFFF); head.setTextSize(9.5f * d); head.setFakeBoldText(true);
        item.setColor(0xFFFFFFFF); item.setTextSize(14 * d);
        small.setColor(0x99FFFFFF); small.setTextSize(10.5f * d);
        heroTitle.setColor(0xFFFFFFFF); heroTitle.setTextSize(18 * d); heroTitle.setFakeBoldText(true);
        rule.setColor(0x3338BDF8);
        track.setColor(0x26FFFFFF); thumb.setColor(0xCC38BDF8);
    }

    /** what the key probe found; until it is set only the universal keys are named */
    public void setCaps(Keys.Caps k) { caps = k; invalidate(); }

    /** the display language's typeface ({@link UiFont}) */
    public void setTypeface(Typeface tf) {
        head.setTypeface(tf); item.setTypeface(tf); small.setTypeface(tf); heroTitle.setTypeface(tf);
        legend.setTypeface(tf); invalidate();
    }

    /**
     * The highlighted recipe, the active column, the group the left column is on, the favorites in
     * marking order, the recipes with the custom ones, and whether a memory card is in.
     */
    public void set(int recipe, int col, int grp, List<Integer> favorites, Library library, boolean cardIn) {
        set(recipe, col, grp, favorites, library, cardIn, false);
    }

    public void set(int recipe, int col, int grp, List<Integer> favorites, Library library, boolean cardIn, boolean dxSync) {
        selected = recipe; column = col; group = grp; favs = favorites; lib = library; card = cardIn; dxIsoSync = dxSync; invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), pad = 8 * d;
        c.drawRect(0, 0, w, h, bg);

        int g = group;
        boolean favGroup = g == Favorites.GROUP, mixed = favGroup || g == Favorites.ALL;   // mixed: rows of several brands
        int count = Favorites.groupCount(g, favs, lib);
        float colX = w * 0.23f;                                 // narrowed left brand column for bigger film showcase
        int mode = column == 0 ? Keys.H_BRANDS : lib.isCustom(selected) ? Keys.H_RECIPES_CUSTOM : Keys.H_RECIPES;
        Keys.Hints hints = Keys.hints(mode, caps);
        float legTop = h - pad - legend.height(legend.lines(w - 2 * pad, hints)) + 2 * d;   // the legend, on as many lines as it needs
        float top = pad + 12 * d, bottom = legTop - 5 * d;      // header / footer reserved
        float sbW = 4 * d;                                      // scrollbar width
        head.setColor(column == 0 ? ACCENT : 0x99FFFFFF);
        c.drawText(Lang.t("picker_brand"), pad, pad + 7 * d, head);
        head.setColor(column == 1 ? ACCENT : 0x99FFFFFF);
        c.drawText(Favorites.groupName(g).toUpperCase() + "  ·  " + count, colX + pad, pad + 7 * d, head);
        head.setColor(0x99FFFFFF);
        c.drawLine(colX, pad, colX, h - pad, rule);
        c.drawLine(pad, top + 3 * d, w - pad, top + 3 * d, rule);

        // ---- left: All, Favorites, Custom, then the brands
        int ng = Favorites.groupRows(), gRow = Favorites.groupRow(g);
        float listTop = top + 6 * d, listH = bottom - listTop;
        float rowH = 22 * d;
        int gVisible = Math.max(1, (int) (listH / rowH));
        int gFirst = ng > gVisible ? Math.max(0, Math.min(gRow - gVisible / 2, ng - gVisible)) : 0;
        float gRight = colX - 6 * d - (ng > gVisible ? sbW + 3 * d : 0);
        float y = listTop;
        item.setTextSize(12 * d);
        for (int i = gFirst; i < Math.min(ng, gFirst + gVisible); i++, y += rowH) {
            int gi = Favorites.groupAt(i);
            boolean on = i == gRow, active = on && column == 0;
            if (on) { r.set(pad - 3 * d, y, gRight, y + rowH); c.drawRoundRect(r, 3 * d, 3 * d, active ? sel : outline); }
            item.setColor(active ? INK : on || gi < 0 ? ACCENT : 0xCCFFFFFF); item.setFakeBoldText(on);   // All, Favorites and Custom in the accent
            c.drawText(ellipsize(Favorites.groupName(gi), item, Math.max(20 * d, gRight - pad - 18 * d)),
                    pad, y + rowH / 2 + item.getTextSize() * 0.36f, item);
            small.setColor(active ? 0xAA061018 : 0x66FFFFFF);
            String n = String.valueOf(Favorites.groupCount(gi, favs, lib));
            c.drawText(n, gRight - 5 * d - small.measureText(n), y + rowH / 2 + small.getTextSize() * 0.36f, small);
            if (i == Favorites.SPECIAL_ROWS - 1) c.drawLine(pad, y + rowH - d, gRight, y + rowH - d, rule);   // set apart from the brands
        }
        item.setFakeBoldText(false);
        if (ng > gVisible) scrollbar(c, colX - 5 * d - sbW, listTop, listH, sbW, gFirst, gVisible, ng);

        // ---- right: large hero film showcase + enlarged film list
        float x = colX + pad;
        if (count == 0) {                                       // an empty Favorites or Custom group says so, and how to fill it
            item.setTextSize(14 * d);
            item.setColor(0xCCFFFFFF);
            c.drawText(Favorites.emptyTitle(g, card), x, listTop + 20 * d, item);
            small.setColor(0x99FFFFFF);
            c.drawText(Favorites.emptyHint(g), x, listTop + 36 * d, small);
        } else {
            float heroW = w - pad - x;
            float heroH = 70 * d;
            Recipes.Recipe selRc = lib.get(selected);
            int accent = selRc != null ? FilmRoll.stockAccent(selRc.group) : ACCENT;
            r.set(x, listTop, x + heroW, listTop + heroH);
            c.drawRoundRect(r, 4 * d, 4 * d, heroCard);
            edge.setColor(0x6638BDF8);
            c.drawRoundRect(r, 4 * d, 4 * d, edge);
            // Left brand accent bar
            tagBg.setColor(accent);
            r.set(x, listTop, x + 4 * d, listTop + heroH);
            c.drawRoundRect(r, 2 * d, 2 * d, tagBg);

            float artW = 74 * d, artH = 56 * d;
            Bitmap selArt = MlAssets.filmArt(getContext(), selRc, null);
            if (selArt != null && selArt.getWidth() > 0 && selArt.getHeight() > 0) {
                r.set(x + 7 * d, listTop + (heroH - artH) / 2f, x + 7 * d + artW, listTop + (heroH + artH) / 2f);
                c.drawBitmap(selArt, null, r, bmpPaint);
            }
            float hx = x + 7 * d + artW + 7 * d;
            float hr = x + heroW - 8 * d;
            float textMaxHero = Math.max(40 * d, hr - hx);
            int selIso = FilmRoll.nominalIso(selRc);
            String isoChip = (dxIsoSync ? "DX " : "") + "ISO " + selIso;
            tag(c, isoChip, hr, listTop + 2 * d, false, dxIsoSync ? 0xFFD97706 : 0x33FFFFFF, 0xFFFFFFFF);
            head.setColor(accent);
            c.drawText(FilmRoll.brandCode(selRc), hx, listTop + 15 * d, head);
            heroTitle.setColor(0xFFFFFFFF);
            String selTitle = selRc != null ? Recipes.stockDisplayName(selRc) : "";
            heroTitle.setTextSize(17.5f * d);
            float tw = heroTitle.measureText(selTitle);
            if (tw <= textMaxHero) {
                c.drawText(selTitle, hx, listTop + 38 * d, heroTitle);
            } else if (tw * (12.5f / 17.5f) <= textMaxHero) {
                heroTitle.setTextSize(17.5f * d * textMaxHero / tw);
                c.drawText(selTitle, hx, listTop + 37 * d, heroTitle);
            } else {
                heroTitle.setTextSize(12.5f * d);
                int lines = TextFit.wrap(selTitle, new TextFit.Width() {
                    public float of(String s, int a, int b) { return heroTitle.measureText(s, a, b); }
                }, textMaxHero, heroLines, 2);
                for (int li = 0; li < lines; li++) {
                    c.drawText(heroLines[li], hx, listTop + (30 + li * 14) * d, heroTitle);
                }
            }
            small.setColor(0xB3FFFFFF);
            String heroSub = selRc != null ? selRc.summary() : "";
            small.setTextSize(10 * d);
            float sw = small.measureText(heroSub);
            if (sw > textMaxHero) small.setTextSize(Math.max(8.5f * d, 10 * d * textMaxHero / sw));
            c.drawText(ellipsize(heroSub, small, textMaxHero), hx, listTop + 59 * d, small);
            small.setTextSize(10.5f * d);

            float itemsTop = listTop + heroH + 6 * d;
            float itemsH = Math.max(30 * d, bottom - itemsTop);
            float rh = 30 * d;
            int visible = Math.max(1, (int) (itemsH / rh));
            int selPos = Math.max(0, Favorites.positionIn(g, selected, favs, lib));
            int first = 0;
            boolean scroll = count > visible;
            if (scroll) { first = Math.max(0, Math.min(selPos - visible / 2, count - visible)); }
            float xr = w - pad - (scroll ? sbW + 6 * d : 0);
            y = itemsTop;
            for (int k = first; k < Math.min(count, first + visible); k++, y += rh) {
                int idx = Favorites.recipeAt(g, k, favs, lib);
                boolean on = idx == selected, active = on && column == 1;
                if (on) { r.set(x - 3 * d, y, xr, y + rh); c.drawRoundRect(r, 3 * d, 3 * d, active ? sel : outline); }
                Recipes.Recipe rc = lib.get(idx);
                Bitmap art = MlAssets.filmThumb(getContext(), rc, null);
                float tx0;
                if (art != null && art.getWidth() > 0 && art.getHeight() > 0) {
                    float aw = 28 * d, ah = 21 * d;
                    r.set(x + 1 * d, y + (rh - ah) / 2f, x + 1 * d + aw, y + (rh + ah) / 2f);
                    c.drawBitmap(art, null, r, bmpPaint);
                    tx0 = x + aw + 6 * d;
                } else {
                    drawCanister(c, x, y + rh / 2f, rc.group, active);
                    tx0 = x + 16 * d;
                }
                float tx = xr - 4 * d;
                String rowIso = "ISO " + FilmRoll.nominalIso(rc);
                head.setColor(active ? 0xCC061018 : 0x99FFFFFF);
                float isoW = head.measureText(rowIso);
                c.drawText(rowIso, tx - isoW, y + rh / 2f + head.getTextSize() * 0.36f, head);
                tx -= isoW + 6 * d;
                if (rc.isEffect()) tx = tag(c, Lang.t("tag_jpeg_only"), tx, y + 2 * d, active, active ? 0x33061018 : 0x55D97706, active ? INK : 0xCCFFFFFF) - 4 * d;
                if (!favGroup && favs.contains(idx)) { star.setColor(active ? INK : STAR_AMBER); Legend.star(c, tx - 6 * d, y + rh / 2f, 6 * d, star); tx -= 14 * d; }

                item.setColor(active ? INK : on ? ACCENT : 0xFFFFFFFF); item.setFakeBoldText(on);
                String disp = Recipes.stockDisplayName(rc);
                String original = Recipes.stockOriginalName(rc);
                String brand = mixed ? ((rc.group == 3 || rc.group == 5) ? FilmRoll.brandCode(rc) : Recipes.groupLabel(rc.group)) : null;
                String detail = brand != null && original != null ? brand + "  ·  " + original : brand != null ? brand : original;
                float textMax = Math.max(30 * d, tx - tx0);
                item.setTextSize(14 * d);
                float dw = item.measureText(disp);
                if (dw > textMax) item.setTextSize(Math.max(10.5f * d, 14 * d * textMax / dw));
                c.drawText(ellipsize(disp, item, textMax), tx0, detail == null ? y + rh / 2 + item.getTextSize() * 0.36f : y + 14.5f * d, item);
                small.setColor(active ? 0xAA061018 : 0x80FFFFFF);
                if (detail != null) c.drawText(ellipsize(detail, small, textMax), tx0, y + 25.5f * d, small);
            }
            item.setFakeBoldText(false);
            if (scroll) scrollbar(c, w - pad - sbW, itemsTop, itemsH, sbW, first, visible, count);
        }

        // ---- footer: icon legend
        c.drawLine(pad, legTop - 2 * d, w - pad, legTop - 2 * d, rule);
        legend.drawWrapped(c, pad, legTop, w - 2 * pad, hints);
    }

    private static String ellipsize(String s, final Paint p, float max) {
        if (s == null || s.isEmpty()) return "";
        if (p.measureText(s) <= max) return s;
        return TextFit.ellipsize(s, new TextFit.Width() {
            @Override public float of(String str, int a, int b) { return p.measureText(str, a, b); }
        }, max);
    }

    /** a small pill ending at {@code right} on the row at {@code y}; returns its left edge */
    private float tag(Canvas c, String text, float right, float y, boolean active, int bgColor, int textColor) {
        float tw = head.measureText(text) + 8 * d, tx = right - tw;
        r.set(tx, y + 5 * d, tx + tw, y + 17 * d);
        tagBg.setColor(bgColor);
        c.drawRoundRect(r, 2 * d, 2 * d, tagBg);
        head.setColor(textColor);
        c.drawText(text, tx + 4 * d, y + 14 * d, head);
        head.setColor(0x99FFFFFF);
        return tx;
    }

    /** compact 35mm film canister icon beside each recipe on the Film Shelf */
    private void drawCanister(Canvas c, float left, float cy, int grp, boolean active) {
        float w = 9 * d, h = 14 * d, top = cy - h / 2f;
        can.setColor(active ? INK : 0xFFCFD8DC);
        r.set(left + 2.5f * d, top - 2 * d, left + w - 2.5f * d, top);
        c.drawRect(r, can);
        r.set(left, top, left + w, top + h);
        can.setColor(FilmRoll.stockAccent(grp));
        c.drawRoundRect(r, 1.5f * d, 1.5f * d, can);
        can.setColor(active ? 0xCC061018 : 0xCC080B10);
        c.drawRect(left, top + h * 0.62f, left + w, top + h, can);
    }

    /** vertical scrollbar: track + thumb proportional to the visible window */
    private void scrollbar(Canvas c, float x, float top, float height, float width, int first, int visible, int total) {
        r.set(x, top, x + width, top + height); c.drawRoundRect(r, width / 2, width / 2, track);
        float thumbH = Math.max(12 * d, height * visible / total);
        float thumbY = top + (height - thumbH) * first / Math.max(1, total - visible);
        r.set(x, thumbY, x + width, thumbY + thumbH); c.drawRoundRect(r, width / 2, width / 2, thumb);
    }
}
