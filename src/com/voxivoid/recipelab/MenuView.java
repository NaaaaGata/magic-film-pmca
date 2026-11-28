package com.voxivoid.recipelab;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

/**
 * Full-screen Magic Lantern console menu & pages, Canvas-drawn:
 * - 6-tab module bar ([FILM], [OVL], [SHOOT], [EXPO], [LINK], [SYS]) with status LED dots
 * - Developer submenu, read-only About/Key-logger pages, and Transfer to phone page
 */
public class MenuView extends View {
    private static final int ACCENT = 0xFF38BDF8, INK = 0xFF061018, LED_ON = 0xFF22C55E, LED_WARN = 0xFFF59E0B, LED_OFF = 0x44FFFFFF;

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), head = new Paint(Paint.ANTI_ALIAS_FLAG),
            item = new Paint(Paint.ANTI_ALIAS_FLAG), small = new Paint(Paint.ANTI_ALIAS_FLAG), row = new Paint(Paint.ANTI_ALIAS_FLAG),
            key = new Paint(Paint.ANTI_ALIAS_FLAG), value = new Paint(Paint.ANTI_ALIAS_FLAG), arrow = new Paint(Paint.ANTI_ALIAS_FLAG),
            rule = new Paint(), track = new Paint(Paint.ANTI_ALIAS_FLAG), thumb = new Paint(Paint.ANTI_ALIAS_FLAG),
            tabPaint = new Paint(Paint.ANTI_ALIAS_FLAG), tabText = new Paint(Paint.ANTI_ALIAS_FLAG), led = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path tri = new Path(), shape = new Path();
    private final Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Legend legend;
    private final float d;
    private String title = "";
    private String[] labels = new String[0], details = new String[0], values = new String[0];
    private Typeface face = Typeface.DEFAULT;
    private Typeface[] valueFaces = new Typeface[0];
    private boolean page = false;
    private boolean tabbed = false;
    private int activeTab = 0;
    private String[] tabNames = new String[0];
    private int[] tabIcons = new int[0];
    private int[] dots = null;
    private int selected = 0;
    private int[] icons;
    private Keys.Hints hints = Keys.hints(Keys.H_MENU_TOP, Keys.Caps.UNKNOWN);
    private DevTools.TransferPage transfer;
    private final Paint chip = new Paint(Paint.ANTI_ALIAS_FLAG), chipText = new Paint(Paint.ANTI_ALIAS_FLAG),
            card = new Paint(Paint.ANTI_ALIAS_FLAG), cardEdge = new Paint(Paint.ANTI_ALIAS_FLAG), big = new Paint(Paint.ANTI_ALIAS_FLAG),
            label = new Paint(Paint.ANTI_ALIAS_FLAG), body = new Paint(Paint.ANTI_ALIAS_FLAG), foot = new Paint(Paint.ANTI_ALIAS_FLAG),
            bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG),
            logoPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final ColorFilter accentTint = new LightingColorFilter(0, ACCENT), inkTint = new LightingColorFilter(0, INK);
    private final RectF iconDst = new RectF();
    private final String[] wrapped = new String[3];
    private static final int READY_GREEN = 0xFF22C55E, ERROR_RED = 0xFFEF4444, ERROR_TEXT = 0xFFFF8A7A;

    public MenuView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        legend = new Legend(d);
        bg.setColor(0xF2080B10);
        head.setColor(ACCENT); head.setTextSize(9 * d); head.setFakeBoldText(true);
        item.setTextSize(13 * d); item.setFakeBoldText(true);
        small.setTextSize(10 * d);
        key.setTextSize(10 * d); key.setFakeBoldText(true); key.setColor(ACCENT);
        value.setTextSize(12.5f * d); value.setFakeBoldText(true); value.setTextAlign(Paint.Align.CENTER);
        arrow.setStyle(Paint.Style.FILL);
        glyph.setStyle(Paint.Style.STROKE); glyph.setStrokeWidth(1.5f * d); glyph.setStrokeCap(Paint.Cap.ROUND);
        rule.setColor(0x3338BDF8);
        track.setColor(0x26FFFFFF); thumb.setColor(0xCC38BDF8);
        tabText.setTextSize(9.5f * d); tabText.setFakeBoldText(true);
        chipText.setTextSize(9.5f * d); chipText.setFakeBoldText(true);
        card.setColor(0x14FFFFFF);
        cardEdge.setStyle(Paint.Style.STROKE); cardEdge.setStrokeWidth(d); cardEdge.setColor(0x5538BDF8);
        big.setFakeBoldText(true); big.setTypeface(MlAssets.osdFont(c));
        head.setTypeface(MlAssets.osdFont(c));
        label.setTextSize(9 * d); label.setColor(0x99FFFFFF);
        body.setTextSize(11 * d);
        foot.setTextSize(9.5f * d);
    }

    /** the display language's typeface ({@link UiFont}) */
    public void setTypeface(Typeface tf) {
        face = tf;
        head.setTypeface(tf); item.setTypeface(tf); small.setTypeface(tf); key.setTypeface(tf); value.setTypeface(tf); legend.setTypeface(tf);
        tabText.setTypeface(tf); chipText.setTypeface(tf); label.setTypeface(tf); body.setTypeface(tf); foot.setTypeface(tf);
        invalidate();
    }

    /** Magic Lantern 6-tab menu mode */
    public void setTabbed(int tab, String[] tabNames, int[] tabIcons, String[] labels, String[] details,
                          String[] values, Typeface[] valueFaces, int[] icons, int[] dots, int selected, Keys.Hints hints) {
        this.tabbed = true; this.activeTab = tab;
        this.tabNames = tabNames != null ? tabNames : new String[0];
        this.tabIcons = tabIcons != null ? tabIcons : new int[0];
        this.dots = dots;
        this.title = DevTools.APP_TITLE; this.labels = labels; this.details = details;
        this.selected = selected; this.hints = hints; page = false; this.icons = icons; transfer = null;
        this.values = values != null ? values : new String[labels.length];
        this.valueFaces = valueFaces != null ? valueFaces : new Typeface[labels.length];
        requestLayout(); invalidate();
    }

    public void set(String title, String[] labels, String[] details, String[] values, Typeface[] valueFaces, int[] icons, int selected, Keys.Hints hints) {
        this.tabbed = false; this.dots = null;
        this.title = title; this.labels = labels; this.details = details; this.selected = selected; this.hints = hints; page = false;
        this.icons = icons; transfer = null;
        this.values = values != null ? values : new String[labels.length];
        this.valueFaces = valueFaces != null ? valueFaces : new Typeface[labels.length];
        requestLayout(); invalidate();
    }

    /** a read-only page: one {name, value} line each */
    public void setPage(String title, String[][] lines, Keys.Hints hints) {
        this.tabbed = false; this.dots = null;
        this.title = title; this.hints = hints; page = true; selected = -1; transfer = null;
        labels = new String[lines.length]; details = new String[lines.length]; values = new String[lines.length]; valueFaces = new Typeface[lines.length];
        for (int i = 0; i < lines.length; i++) { labels[i] = lines[i][0]; details[i] = lines[i][1]; }
        requestLayout(); invalidate();
    }

    /** the Transfer to phone page, drawn on its own layout */
    public void setTransfer(String title, DevTools.TransferPage p, Keys.Hints hints) {
        this.tabbed = false; this.dots = null;
        this.title = title; this.hints = hints; transfer = p; page = true; selected = -1;
        labels = new String[0]; details = new String[0]; values = new String[0]; valueFaces = new Typeface[0];
        invalidate();
    }

    private float rowHeight() { return page ? 20 * d : 36 * d; }

    /** the name column of a page: as wide as its widest name */
    private float keyColumn() { float w = 0; for (String l : labels) w = Math.max(w, key.measureText(l)); return w + 12 * d; }

    @Override
    protected void onMeasure(int w, int hh) { setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getSize(hh)); }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), pad = 14 * d;
        c.drawRect(0, 0, w, h, bg);
        float legTop = h - pad - legend.height(legend.lines(w - 2 * pad, hints)) + 2 * d;
        float top = pad + 12 * d;
        if (transfer != null) {
            c.drawLine(pad, top, w - pad, top, rule);
            drawTransfer(c, transfer, w, pad, top, legTop);
            c.drawLine(pad, legTop - 2 * d, w - pad, legTop - 2 * d, rule);
            legend.drawWrapped(c, pad, legTop, w - 2 * pad, hints);
            return;
        }

        // Header with genuine Magic Lantern logo
        Bitmap logo = MlAssets.logo(getContext());
        float titleX = pad;
        if (logo != null && logo.getHeight() > 0) {
            float lh = 13 * d;
            float lw = lh * logo.getWidth() / (float) logo.getHeight();
            iconDst.set(pad, pad - 4 * d, pad + lw, pad - 4 * d + lh);
            c.drawBitmap(logo, null, iconDst, logoPaint);
            titleX = pad + lw + 6 * d;
        }
        c.drawText(title, titleX, pad + 6 * d, head);
        if (tabbed && tabNames.length > 0) {
            float tabTop = pad + 13 * d, tabH = 22 * d;
            drawTabs(c, pad, tabTop, w - 2 * pad, tabH);
            top = tabTop + tabH + 4 * d;
        }
        c.drawLine(pad, top, w - pad, top, rule);

        float bottom = legTop - 6 * d;
        float y = top + 6 * d, rh = rowHeight();
        int visible = Math.max(1, (int) ((bottom - y) / rh)), n = labels.length;
        int first = n > visible && selected >= 0 ? Math.max(0, Math.min(selected - visible / 2, n - visible)) : 0;
        boolean scroll = n > visible && !page;
        float sbW = 4 * d, right = w - pad - (scroll ? sbW + 8 * d : 0), listTop = y;
        if (page) {
            float kc = keyColumn();
            small.setColor(0xDDFFFFFF);
            for (int i = first; i < Math.min(n, first + visible); i++, y += rh) {
                c.drawText(labels[i], pad, y + 13 * d, key);
                c.drawText(details[i], pad + kc, y + 13 * d, small);
            }
            if (logo != null && logo.getHeight() > 0 && labels.length <= 8) {
                float lh = Math.min(48 * d, bottom - top - 8 * d);
                float lw = lh * logo.getWidth() / (float) logo.getHeight();
                iconDst.set(w - pad - lw, bottom - lh - 4 * d, w - pad, bottom - 4 * d);
                logoPaint.setAlpha(210);
                c.drawBitmap(logo, null, iconDst, logoPaint);
                logoPaint.setAlpha(255);
            }
        } else {
            for (int i = first; i < Math.min(n, first + visible); i++, y += rh) {
                boolean on = i == selected;
                if (on) {
                    r.set(pad - 4 * d, y, right + 4 * d, y + rh - 3 * d);
                    row.setColor(ACCENT);
                    c.drawRoundRect(r, 2.5f * d, 2.5f * d, row);
                }
                item.setColor(on ? INK : 0xFFFFFFFF);
                float tx = pad;
                if (dots != null && i < dots.length) {
                    int dt = dots[i];
                    if (dt != DevTools.DOT_NONE) {
                        led.setColor(dt == DevTools.DOT_ON ? LED_ON : dt == DevTools.DOT_WARN ? LED_WARN : LED_OFF);
                        c.drawCircle(tx + 4 * d, y + rh / 2f - 1.5f * d, 3 * d, led);
                    }
                    tx += 12 * d;
                }
                if (icons != null && i < icons.length) {
                    drawMenuIcon(c, icons[i], tx + 8 * d, y + rh / 2f - 1.5f * d, 6.5f * d, on);
                    tx += 23 * d;
                }
                float valW = 0;
                if (values[i] != null) {
                    value.setTypeface(valueFaces[i] != null ? valueFaces[i] : face);
                    valW = drawValue(c, values[i], right, y + rh / 2f - 1.5f * d, on);
                }
                float maxTextW = Math.max(40 * d, right - valW - 8 * d - tx);
                c.drawText(ellipsize(labels[i], item, maxTextW), tx, y + 15 * d, item);
                small.setColor(on ? 0xCC061018 : 0x99FFFFFF);
                c.drawText(ellipsize(details[i], small, maxTextW), tx, y + 27 * d, small);
            }
            if (scroll) scrollbar(c, w - pad - sbW + 4 * d, listTop, visible * rh, sbW, first, visible, n);
        }
        c.drawLine(pad, legTop - 2 * d, w - pad, legTop - 2 * d, rule);
        legend.drawWrapped(c, pad, legTop, w - 2 * pad, hints);
    }

    private void drawTabs(Canvas c, float x, float y, float totalW, float h) {
        int n = tabNames.length;
        float gap = 3 * d, tw = (totalW - (n - 1) * gap) / n;
        for (int i = 0; i < n; i++) {
            boolean on = i == activeTab;
            float tx = x + i * (tw + gap);
            r.set(tx, y, tx + tw, y + h);
            tabPaint.setStyle(Paint.Style.FILL);
            tabPaint.setColor(on ? ACCENT : 0xFF111824);
            c.drawRoundRect(r, 2 * d, 2 * d, tabPaint);
            if (!on) {
                tabPaint.setStyle(Paint.Style.STROKE);
                tabPaint.setStrokeWidth(d);
                tabPaint.setColor(0x33FFFFFF);
                c.drawRoundRect(r, 2 * d, 2 * d, tabPaint);
            }
            float iconS = 4.5f * d;
            float labelW = tabText.measureText(tabNames[i]);
            float contentW = iconS * 2 + 4 * d + labelW;
            float cx0 = tx + Math.max(4 * d, (tw - contentW) / 2f);
            if (i < tabIcons.length) {
                drawMenuIcon(c, tabIcons[i], cx0 + iconS, y + h / 2f, iconS, on);
            }
            tabText.setColor(on ? INK : 0xCCFFFFFF);
            float base = y + h / 2f - (tabText.ascent() + tabText.descent()) / 2f;
            c.drawText(ellipsize(tabNames[i], tabText, Math.max(10 * d, tw - iconS * 2 - 8 * d)), cx0 + iconS * 2 + 4 * d, base, tabText);
        }
        tabPaint.setStyle(Paint.Style.FILL);
    }

    private void drawTransfer(Canvas c, DevTools.TransferPage p, float w, float pad, float top, float legTop) {
        float inner = w - 2 * pad;
        Bitmap bm = MlAssets.icon(getContext(), DevTools.IC_TRANSFER);
        if (bm != null) drawMenuIcon(c, DevTools.IC_TRANSFER, pad + 6 * d, pad + 3.5f * d, 5.5f * d, false);
        else { glyph.setColor(ACCENT); drawIcon(c, DevTools.IC_TRANSFER, pad + 6 * d, pad + 3.5f * d, 5.5f * d); }
        int chipFill = p.tone == DevTools.TransferPage.READY ? READY_GREEN : p.tone == DevTools.TransferPage.ERROR ? ERROR_RED : 0x33FFFFFF;
        int chipInk = p.tone == DevTools.TransferPage.READY ? INK : 0xFFFFFFFF;
        float chipW = chipText.measureText(p.chip) + 22 * d, chipR = w - pad, chipL = chipR - chipW;
        r.set(chipL, pad - 3.5f * d, chipR, pad + 10.5f * d);
        chip.setColor(chipFill);
        c.drawRoundRect(r, 3 * d, 3 * d, chip);
        chip.setColor(p.tone == DevTools.TransferPage.STARTING ? ACCENT : chipInk);
        c.drawCircle(chipL + 8 * d, r.centerY(), 2.5f * d, chip);
        chipText.setColor(chipInk);
        c.drawText(p.chip, chipL + 14 * d, r.centerY() - (chipText.ascent() + chipText.descent()) / 2f, chipText);
        float titleX = pad + 16 * d;
        c.drawText(ellipsize(title, head, chipL - 8 * d - titleX), titleX, pad + 7 * d, head);

        float cardTop = top + 9 * d, cardBottom = cardTop + 92 * d, cx = pad + 12 * d, cw = inner - 24 * d;
        r.set(pad, cardTop, w - pad, cardBottom);
        c.drawRoundRect(r, 3 * d, 3 * d, card);
        cardEdge.setColor(p.tone == DevTools.TransferPage.READY ? 0x8022C55E : 0x5538BDF8);
        c.drawRoundRect(r, 3 * d, 3 * d, cardEdge);
        c.drawLine(cx, cardTop + 46 * d, w - pad - 12 * d, cardTop + 46 * d, rule);
        c.drawText(p.networkLabel, cx, cardTop + 14 * d, label);
        bigLine(c, p.network, cx, cardTop + 38 * d, cw);
        c.drawText(p.passwordLabel, cx, cardTop + 60 * d, label);
        bigLine(c, p.password, cx, cardTop + 84 * d, cw);

        float y = cardBottom + 17 * d;
        if (p.problem != null) {
            body.setColor(ERROR_TEXT); body.setFakeBoldText(true);
            c.drawText(ellipsize(p.problem, body, inner), pad, y, body);
            body.setFakeBoldText(false);
            y += 15 * d;
        }
        body.setColor(0xDDFFFFFF);
        float footTop = legTop - 34 * d;
        int maxLines = Math.max(1, Math.min(wrapped.length, (int) ((footTop - y) / (14 * d)) + 1));
        int n = wrap(p.instruction, body, inner, maxLines);
        for (int i = 0; i < n; i++, y += 14 * d) c.drawText(wrapped[i], pad, y, body);

        float fy = legTop - 21 * d;
        foot.setColor(0xCC38BDF8);
        String addr = p.address + "   ";
        c.drawText(addr, pad, fy, foot);
        float ax = pad + foot.measureText(addr);
        foot.setColor(0x99FFFFFF);
        c.drawText(ellipsize(p.last, foot, w - pad - ax), ax, fy, foot);
        c.drawText(ellipsize(p.totals, foot, inner), pad, fy + 13 * d, foot);
    }

    private void bigLine(Canvas c, String text, float x, float baseline, float width) {
        big.setTextSize(22 * d);
        float tw = big.measureText(text);
        if (tw > width) big.setTextSize(Math.max(10 * d, 22 * d * width / tw));
        big.setColor("—".equals(text) ? 0x55FFFFFF : 0xFFFFFFFF);
        c.drawText(ellipsize(text, big, width), x, baseline, big);
    }

    private static String ellipsize(String s, Paint p, float max) {
        if (s == null || s.isEmpty()) return "";
        if (p.measureText(s) <= max) return s;
        return TextFit.ellipsize(s, width(p), max);
    }
    private int wrap(String s, Paint p, float max, int maxLines) { return TextFit.wrap(s, width(p), max, wrapped, maxLines); }

    private static TextFit.Width width(final Paint p) {
        return new TextFit.Width() {
            @Override public float of(String s, int start, int end) { return p.measureText(s, start, end); }
        };
    }

    /** "◀ value ▶" ending at {@code right}, centred on {@code cy}; returns total width used */
    private float drawValue(Canvas c, String text, float right, float cy, boolean on) {
        float a = 4 * d, gap = 6 * d, tw = Math.max(value.measureText(text), value.measureText("English"));
        float rx = right - 4 * d, lx = rx - a - gap - tw - gap - a;
        int col = on ? INK : 0xDDFFFFFF;
        arrow.setColor(on ? INK : 0x8838BDF8); value.setColor(col);
        triangle(c, lx, cy, lx + a, cy - a, lx + a, cy + a);
        triangle(c, rx, cy, rx - a, cy - a, rx - a, cy + a);
        c.drawText(text, lx + a + gap + tw / 2, cy - (value.ascent() + value.descent()) / 2f, value);
        return right - lx + 4 * d;
    }

    private void drawMenuIcon(Canvas c, int icon, float cx, float cy, float s, boolean dark) {
        Bitmap bm = MlAssets.icon(getContext(), icon);
        if (bm != null && bm.getWidth() > 0 && bm.getHeight() > 0) {
            float maxW = s * 2.7f, maxH = s * 2.3f;
            float sc = Math.min(maxW / bm.getWidth(), maxH / bm.getHeight());
            float iw = bm.getWidth() * sc, ih = bm.getHeight() * sc;
            iconDst.set(cx - iw / 2f, cy - ih / 2f, cx + iw / 2f, cy + ih / 2f);
            bmpPaint.setColorFilter(dark ? inkTint : accentTint);
            c.drawBitmap(bm, null, iconDst, bmpPaint);
            return;
        }
        glyph.setColor(dark ? INK : ACCENT);
        drawIcon(c, icon, cx, cy, s);
    }

    private void drawIcon(Canvas c, int icon, float cx, float cy, float s) {
        glyph.setStyle(Paint.Style.STROKE);
        switch (icon) {
            case DevTools.IC_BROWSE:
                for (int k = -1; k <= 1; k++) {
                    float y = cy + k * s * 0.65f;
                    c.drawCircle(cx - s * 0.75f, y, d * 0.9f, glyph);
                    c.drawLine(cx - s * 0.35f, y, cx + s, y, glyph);
                }
                return;
            case DevTools.IC_NEW:
                c.drawCircle(cx, cy, s, glyph);
                c.drawLine(cx - s * 0.5f, cy, cx + s * 0.5f, cy, glyph);
                c.drawLine(cx, cy - s * 0.5f, cx, cy + s * 0.5f, glyph);
                return;
            case DevTools.IC_PANEL:
                box.set(cx - s, cy - s * 0.75f, cx + s, cy + s * 0.75f);
                c.drawRoundRect(box, 2 * d, 2 * d, glyph);
                c.drawLine(cx - s * 0.6f, cy + s * 0.35f, cx + s * 0.6f, cy + s * 0.35f, glyph);
                return;
            case DevTools.IC_LANGUAGE:
                c.drawCircle(cx, cy, s, glyph);
                box.set(cx - s * 0.45f, cy - s, cx + s * 0.45f, cy + s);
                c.drawOval(box, glyph);
                c.drawLine(cx - s, cy, cx + s, cy, glyph);
                return;
            case DevTools.IC_RESET: {
                box.set(cx - s * 0.85f, cy - s * 0.85f, cx + s * 0.85f, cy + s * 0.85f);
                c.drawArc(box, -60, 300, false, glyph);
                float ax = cx + s * 0.85f * 0.5f, ay = cy - s * 0.85f * 0.866f;
                shape.reset(); shape.moveTo(ax + s * 0.45f, ay - s * 0.05f); shape.lineTo(ax - s * 0.05f, ay - s * 0.4f); shape.lineTo(ax - s * 0.05f, ay + s * 0.3f); shape.close();
                glyph.setStyle(Paint.Style.FILL); c.drawPath(shape, glyph);
                return;
            }
            case DevTools.IC_ABOUT:
                c.drawCircle(cx, cy, s, glyph);
                c.drawLine(cx, cy - s * 0.1f, cx, cy + s * 0.5f, glyph);
                glyph.setStyle(Paint.Style.FILL); c.drawCircle(cx, cy - s * 0.45f, d, glyph);
                return;
            case DevTools.IC_REPORT:
                shape.reset(); shape.moveTo(cx - s * 0.7f, cy - s); shape.lineTo(cx + s * 0.25f, cy - s); shape.lineTo(cx + s * 0.7f, cy - s * 0.55f);
                shape.lineTo(cx + s * 0.7f, cy + s); shape.lineTo(cx - s * 0.7f, cy + s); shape.close();
                c.drawPath(shape, glyph);
                for (int k = 0; k < 3; k++) { float y = cy - s * 0.2f + k * s * 0.35f; c.drawLine(cx - s * 0.4f, y, cx + s * 0.4f, y, glyph); }
                return;
            case DevTools.IC_DEV:
                c.drawLine(cx - s * 0.3f, cy - s * 0.6f, cx - s, cy, glyph); c.drawLine(cx - s, cy, cx - s * 0.3f, cy + s * 0.6f, glyph);
                c.drawLine(cx + s * 0.3f, cy - s * 0.6f, cx + s, cy, glyph); c.drawLine(cx + s, cy, cx + s * 0.3f, cy + s * 0.6f, glyph);
                return;
            case DevTools.IC_SNAPSHOT:
                box.set(cx - s, cy - s * 0.5f, cx + s, cy + s * 0.75f);
                c.drawRoundRect(box, 2 * d, 2 * d, glyph);
                c.drawCircle(cx, cy + s * 0.12f, s * 0.38f, glyph);
                c.drawLine(cx - s * 0.35f, cy - s * 0.5f, cx - s * 0.2f, cy - s * 0.8f, glyph);
                c.drawLine(cx - s * 0.2f, cy - s * 0.8f, cx + s * 0.2f, cy - s * 0.8f, glyph);
                c.drawLine(cx + s * 0.2f, cy - s * 0.8f, cx + s * 0.35f, cy - s * 0.5f, glyph);
                return;
            case DevTools.IC_LOCK:
                box.set(cx - s * 0.75f, cy - s * 0.1f, cx + s * 0.75f, cy + s * 0.9f);
                c.drawRoundRect(box, 1.5f * d, 1.5f * d, glyph);
                box.set(cx - s * 0.45f, cy - s * 0.9f, cx + s * 0.45f, cy + s * 0.2f);
                c.drawArc(box, 180, 180, false, glyph);
                c.drawLine(cx - s * 0.45f, cy - s * 0.35f, cx - s * 0.45f, cy - s * 0.1f, glyph);
                c.drawLine(cx + s * 0.45f, cy - s * 0.35f, cx + s * 0.45f, cy - s * 0.1f, glyph);
                return;
            case DevTools.IC_SAMPLES:
                for (int k = 0; k < 4; k++) {
                    float x0 = cx + (k % 2 == 0 ? -s : s * 0.12f), y0 = cy + (k < 2 ? -s : s * 0.12f);
                    box.set(x0, y0, x0 + s * 0.88f, y0 + s * 0.88f);
                    c.drawRoundRect(box, d, d, glyph);
                }
                return;
            case DevTools.IC_CLOCK:
                c.drawCircle(cx, cy, s, glyph);
                c.drawLine(cx, cy, cx, cy - s * 0.6f, glyph);
                c.drawLine(cx, cy, cx + s * 0.45f, cy + s * 0.2f, glyph);
                return;
            case DevTools.IC_TRANSFER: {
                box.set(cx - s, cy - s * 0.8f, cx - s * 0.2f, cy + s * 0.8f);
                c.drawRoundRect(box, 1.5f * d, 1.5f * d, glyph);
                float ax = cx + s * 0.05f, ay = cy + s * 0.25f;
                for (int k = 1; k <= 2; k++) {
                    float rr = s * 0.45f * k;
                    box.set(ax - rr, ay - rr, ax + rr, ay + rr);
                    c.drawArc(box, -80, 70, false, glyph);
                }
                glyph.setStyle(Paint.Style.FILL); c.drawCircle(ax + s * 0.12f, ay - s * 0.12f, d * 0.9f, glyph);
                return;
            }
            case DevTools.IC_SYNC: {
                float y1 = cy - s * 0.4f, y2 = cy + s * 0.4f, h = s * 0.35f;
                c.drawLine(cx - s, y1, cx + s, y1, glyph);
                c.drawLine(cx + s, y1, cx + s - h, y1 - h, glyph);
                c.drawLine(cx + s, y1, cx + s - h, y1 + h, glyph);
                c.drawLine(cx - s, y2, cx + s, y2, glyph);
                c.drawLine(cx - s, y2, cx - s + h, y2 - h, glyph);
                c.drawLine(cx - s, y2, cx - s + h, y2 + h, glyph);
                return;
            }
            case DevTools.IC_QR: {
                float q = s * 0.8f, m = s * 0.3f;
                for (int i = 0; i < 3; i++) {
                    float x = i == 1 ? cx + s - q : cx - s, y = i == 2 ? cy + s - q : cy - s;
                    box.set(x, y, x + q, y + q);
                    c.drawRect(box, glyph);
                }
                glyph.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 3; i++) {
                    float x = i == 1 ? cx + s - q : cx - s, y = i == 2 ? cy + s - q : cy - s;
                    box.set(x + q * 0.3f, y + q * 0.3f, x + q * 0.7f, y + q * 0.7f);
                    c.drawRect(box, glyph);
                }
                box.set(cx + s * 0.25f, cy + s * 0.25f, cx + s * 0.25f + m, cy + s * 0.25f + m); c.drawRect(box, glyph);
                box.set(cx + s - m, cy + s - m, cx + s, cy + s); c.drawRect(box, glyph);
                box.set(cx - m / 2, cy - m / 2, cx + m / 2, cy + m / 2); c.drawRect(box, glyph);
                return;
            }
            case DevTools.IC_KEYS:
                box.set(cx - s, cy - s * 0.65f, cx + s, cy + s * 0.65f);
                c.drawRoundRect(box, 2 * d, 2 * d, glyph);
                glyph.setStyle(Paint.Style.FILL);
                for (int k = 0; k < 4; k++) {
                    float kx = cx - s * 0.6f + k * s * 0.4f;
                    c.drawCircle(kx, cy - s * 0.25f, d * 0.8f, glyph);
                    c.drawCircle(kx, cy + s * 0.05f, d * 0.8f, glyph);
                }
                glyph.setStyle(Paint.Style.STROKE);
                c.drawLine(cx - s * 0.4f, cy + s * 0.35f, cx + s * 0.4f, cy + s * 0.35f, glyph);
                return;
            case DevTools.IC_REEL:
                box.set(cx - s * 0.6f, cy - s * 0.65f, cx + s * 0.6f, cy + s * 0.85f);
                c.drawRoundRect(box, 1.5f * d, 1.5f * d, glyph);
                c.drawLine(cx - s * 0.25f, cy - s * 0.9f, cx + s * 0.25f, cy - s * 0.9f, glyph);
                c.drawLine(cx, cy - s * 0.9f, cx, cy - s * 0.65f, glyph);
                c.drawLine(cx + s * 0.6f, cy - s * 0.2f, cx + s, cy - s * 0.2f, glyph);
                return;
            case DevTools.IC_DX:
                box.set(cx - s * 0.85f, cy - s * 0.7f, cx + s * 0.85f, cy + s * 0.7f);
                c.drawRoundRect(box, 1.5f * d, 1.5f * d, glyph);
                glyph.setStyle(Paint.Style.FILL);
                for (int row = 0; row < 2; row++) {
                    for (int col = 0; col < 3; col++) {
                        if ((row + col) % 2 == 0) {
                            float kx = cx - s * 0.45f + col * s * 0.45f;
                            float ky = cy - s * 0.25f + row * s * 0.5f;
                            c.drawRect(kx - s * 0.14f, ky - s * 0.14f, kx + s * 0.14f, ky + s * 0.14f, glyph);
                        }
                    }
                }
                return;
            case DevTools.IC_FINDER:
                box.set(cx - s, cy - s * 0.7f, cx + s, cy + s * 0.7f);
                c.drawRect(box, glyph);
                c.drawCircle(cx, cy, s * 0.35f, glyph);
                return;
            case DevTools.IC_EVF:
                box.set(cx - s, cy - s * 0.55f, cx + s, cy + s * 0.55f);
                c.drawOval(box, glyph);
                c.drawCircle(cx, cy, s * 0.28f, glyph);
                return;
            case DevTools.IC_CROP:
                box.set(cx - s, cy - s * 0.55f, cx + s, cy + s * 0.55f);
                c.drawRect(box, glyph);
                c.drawLine(cx - s * 0.5f, cy - s * 0.85f, cx - s * 0.5f, cy + s * 0.85f, glyph);
                return;
            case DevTools.IC_MASK:
                box.set(cx - s, cy - s * 0.75f, cx + s, cy + s * 0.75f);
                c.drawRect(box, glyph);
                c.drawLine(cx - s, cy - s * 0.35f, cx + s, cy - s * 0.35f, glyph);
                c.drawLine(cx - s, cy + s * 0.35f, cx + s, cy + s * 0.35f, glyph);
                return;
            case DevTools.IC_GRID:
                box.set(cx - s, cy - s * 0.8f, cx + s, cy + s * 0.8f);
                c.drawRect(box, glyph);
                c.drawLine(cx - s * 0.33f, cy - s * 0.8f, cx - s * 0.33f, cy + s * 0.8f, glyph);
                c.drawLine(cx + s * 0.33f, cy - s * 0.8f, cx + s * 0.33f, cy + s * 0.8f, glyph);
                c.drawLine(cx - s, cy - s * 0.27f, cx + s, cy - s * 0.27f, glyph);
                c.drawLine(cx - s, cy + s * 0.27f, cx + s, cy + s * 0.27f, glyph);
                return;
            case DevTools.IC_SAFE:
                box.set(cx - s, cy - s * 0.8f, cx + s, cy + s * 0.8f);
                c.drawRect(box, glyph);
                box.set(cx - s * 0.6f, cy - s * 0.45f, cx + s * 0.6f, cy + s * 0.45f);
                c.drawRect(box, glyph);
                return;
            case DevTools.IC_INTV:
                c.drawCircle(cx, cy, s * 0.85f, glyph);
                glyph.setStyle(Paint.Style.FILL);
                shape.reset();
                shape.moveTo(cx - s * 0.25f, cy - s * 0.4f);
                shape.lineTo(cx + s * 0.45f, cy);
                shape.lineTo(cx - s * 0.25f, cy + s * 0.4f);
                shape.close();
                c.drawPath(shape, glyph);
                return;
            case DevTools.IC_BRACKET:
                c.drawLine(cx - s * 0.8f, cy - s * 0.5f, cx - s * 0.8f, cy + s * 0.5f, glyph);
                c.drawLine(cx, cy - s * 0.8f, cx, cy + s * 0.8f, glyph);
                c.drawLine(cx + s * 0.8f, cy - s * 0.5f, cx + s * 0.8f, cy + s * 0.5f, glyph);
                return;
            case DevTools.IC_QUALITY:
                box.set(cx - s, cy - s * 0.7f, cx + s, cy + s * 0.7f);
                c.drawRoundRect(box, 1.5f * d, 1.5f * d, glyph);
                c.drawLine(cx - s * 0.5f, cy - s * 0.2f, cx + s * 0.5f, cy - s * 0.2f, glyph);
                c.drawLine(cx - s * 0.5f, cy + s * 0.25f, cx + s * 0.2f, cy + s * 0.25f, glyph);
                return;
            case DevTools.IC_WB:
                c.drawCircle(cx, cy, s * 0.45f, glyph);
                for (int k = 0; k < 4; k++) {
                    double ang = Math.toRadians(k * 90);
                    c.drawLine(cx + (float) Math.cos(ang) * s * 0.65f, cy + (float) Math.sin(ang) * s * 0.65f,
                            cx + (float) Math.cos(ang) * s, cy + (float) Math.sin(ang) * s, glyph);
                }
                return;
            case DevTools.IC_DRO:
                c.drawCircle(cx, cy, s * 0.85f, glyph);
                glyph.setStyle(Paint.Style.FILL);
                box.set(cx - s * 0.85f, cy - s * 0.85f, cx + s * 0.85f, cy + s * 0.85f);
                c.drawArc(box, -90, 180, true, glyph);
                return;
            case DevTools.IC_PASM:
                c.drawCircle(cx, cy, s * 0.85f, glyph);
                c.drawLine(cx, cy - s * 0.85f, cx, cy - s * 0.35f, glyph);
                c.drawLine(cx - s * 0.4f, cy - s * 0.4f, cx + s * 0.4f, cy + s * 0.4f, glyph);
                return;
            case DevTools.IC_SHUTTER:
                box.set(cx - s * 0.85f, cy - s * 0.7f, cx + s * 0.85f, cy + s * 0.7f);
                c.drawRect(box, glyph);
                c.drawLine(cx - s * 0.45f, cy - s * 0.7f, cx + s * 0.15f, cy + s * 0.7f, glyph);
                c.drawLine(cx - s * 0.05f, cy - s * 0.7f, cx + s * 0.55f, cy + s * 0.7f, glyph);
                return;
            case DevTools.IC_APERTURE:
                c.drawCircle(cx, cy, s * 0.85f, glyph);
                c.drawCircle(cx, cy, s * 0.35f, glyph);
                for (int k = 0; k < 6; k++) {
                    double a = Math.toRadians(k * 60);
                    double b = Math.toRadians(k * 60 + 50);
                    c.drawLine(cx + (float) Math.cos(a) * s * 0.35f, cy + (float) Math.sin(a) * s * 0.35f,
                            cx + (float) Math.cos(b) * s * 0.85f, cy + (float) Math.sin(b) * s * 0.85f, glyph);
                }
                return;
            case DevTools.IC_ISO:
                box.set(cx - s * 0.9f, cy - s * 0.65f, cx + s * 0.9f, cy + s * 0.65f);
                c.drawRoundRect(box, 1.5f * d, 1.5f * d, glyph);
                glyph.setStyle(Paint.Style.FILL);
                c.drawCircle(cx - s * 0.42f, cy, d * 1.1f, glyph);
                c.drawCircle(cx, cy, d * 1.1f, glyph);
                c.drawCircle(cx + s * 0.42f, cy, d * 1.1f, glyph);
                return;
            case DevTools.IC_DIAL:
                box.set(cx - s * 0.9f, cy - s * 0.35f, cx + s * 0.9f, cy + s * 0.45f);
                c.drawRoundRect(box, 1.5f * d, 1.5f * d, glyph);
                for (int k = -2; k <= 2; k++) {
                    float kx = cx + k * s * 0.32f;
                    c.drawLine(kx, cy - s * 0.35f, kx, cy + s * 0.45f, glyph);
                }
                return;
        }
    }

    private void scrollbar(Canvas c, float x, float top, float height, float width, int first, int visible, int total) {
        r.set(x, top, x + width, top + height); c.drawRoundRect(r, width / 2, width / 2, track);
        float thumbH = Math.max(12 * d, height * visible / total);
        float thumbY = top + (height - thumbH) * first / Math.max(1, total - visible);
        r.set(x, thumbY, x + width, thumbY + thumbH); c.drawRoundRect(r, width / 2, width / 2, thumb);
    }

    private void triangle(Canvas c, float x1, float y1, float x2, float y2, float x3, float y3) {
        tri.reset(); tri.moveTo(x1, y1); tri.lineTo(x2, y2); tri.lineTo(x3, y3); tri.close(); c.drawPath(tri, arrow);
    }
}
