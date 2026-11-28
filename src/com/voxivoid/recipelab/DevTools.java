package com.voxivoid.recipelab;

import com.voxivoid.recipelab.transfer.Protocol;
import com.voxivoid.recipelab.transfer.Stats;
import com.voxivoid.recipelab.transfer.TransferState;

/**
 * The Magic Lantern 6-tab firmware menu (MENU hold), the developer submenu under it,
 * and the sample run it can start.
 *
 * No android.* import may appear in this class (tools/test.sh).
 */
final class DevTools {
    private DevTools() {}

    /** the app menu's title: the app's name, which no language translates */
    static final String APP_TITLE = "MAGIC RECIPE LAB";
    static String title() { return Lang.t("dev_title"); }
    static String aboutTitle() { return Lang.t("about_title"); }

    /** the two menu levels: the Magic Lantern tabbed menu and the developer submenu under it */
    static final int LEVEL_APP = 0, LEVEL_DEV = 1;

    /** Magic Lantern top-level module tabs */
    static final int TAB_FILM = 0, TAB_OVL = 1, TAB_SHOOT = 2, TAB_EXPO = 3, TAB_LINK = 4, TAB_SYS = 5, TABS = 6;

    /** status LED dot states on menu rows */
    static final int DOT_NONE = 0, DOT_OFF = 1, DOT_ON = 2, DOT_WARN = 3;

    /** TAB_FILM rows */
    static final int FILM_BROWSE = 0, FILM_NEW = 1, FILM_DX_ISO = 2, FILM_ROLL = 3, FILM_LOCK = 4, FILM_REWIND = 5, FILM_ROWS = 6;
    /** TAB_OVL rows */
    static final int OVL_VF = 0, OVL_EVF = 1, OVL_PANEL = 2, OVL_CROP = 3, OVL_MASK = 4, OVL_GRID = 5, OVL_SAFE = 6, OVL_ROWS = 7;
    /** TAB_SHOOT rows */
    static final int SHOOT_INTV_RUN = 0, SHOOT_INTV_SEC = 1, SHOOT_INTV_FRAMES = 2, SHOOT_AEB = 3, SHOOT_ROWS = 4;
    /** TAB_EXPO rows */
    static final int EXPO_MODE = 0, EXPO_SHUTTER = 1, EXPO_APERTURE = 2, EXPO_ISO = 3, EXPO_DIAL = 4,
            EXPO_QUAL = 5, EXPO_WB = 6, EXPO_DRO = 7, EXPO_RESET = 8, EXPO_ROWS = 9;
    /** TAB_LINK rows */
    static final int LINK_QR = 0, LINK_TRANSFER = 1, LINK_SYNC = 2, LINK_ROWS = 3;
    /** TAB_SYS rows */
    static final int SYS_LANG = 0, SYS_REPORT = 1, SYS_ABOUT = 2, SYS_DEV = 3, SYS_ROWS = 4;

    /** the icons the menus draw beside their rows (MenuView draws them: the camera font has no symbol glyphs) */
    static final int IC_BROWSE = 0, IC_NEW = 1, IC_PANEL = 2, IC_LANGUAGE = 3, IC_RESET = 4, IC_ABOUT = 5, IC_DEV = 6,
            IC_SNAPSHOT = 7, IC_LOCK = 8, IC_SAMPLES = 9, IC_CLOCK = 10, IC_KEYS = 11, IC_REPORT = 12, IC_TRANSFER = 13,
            IC_SYNC = 14, IC_QR = 15, IC_REEL = 16, IC_FINDER = 17, IC_CROP = 18, IC_MASK = 19, IC_GRID = 20,
            IC_SAFE = 21, IC_INTV = 22, IC_BRACKET = 23, IC_QUALITY = 24, IC_WB = 25, IC_DRO = 26,
            IC_TAB_LINK = 27, IC_TAB_SYS = 28, IC_EVF = 29, IC_DX = 30,
            IC_PASM = 31, IC_SHUTTER = 32, IC_APERTURE = 33, IC_ISO = 34, IC_DIAL = 35;

    private static final int[] TAB_ICONS = { IC_REEL, IC_FINDER, IC_INTV, IC_QUALITY, IC_TAB_LINK, IC_TAB_SYS };
    private static final int[] FILM_ICONS = { IC_BROWSE, IC_NEW, IC_DX, IC_REEL, IC_LOCK, IC_RESET };
    private static final int[] OVL_ICONS = { IC_FINDER, IC_EVF, IC_PANEL, IC_CROP, IC_MASK, IC_GRID, IC_SAFE };
    private static final int[] SHOOT_ICONS = { IC_INTV, IC_CLOCK, IC_SAMPLES, IC_BRACKET };
    private static final int[] EXPO_ICONS = { IC_PASM, IC_SHUTTER, IC_APERTURE, IC_ISO, IC_DIAL, IC_QUALITY, IC_WB, IC_DRO, IC_RESET };
    private static final int[] LINK_ICONS = { IC_QR, IC_TRANSFER, IC_SYNC };
    private static final int[] SYS_ICONS = { IC_LANGUAGE, IC_REPORT, IC_ABOUT, IC_DEV };
    private static final int[] DEV_ICONS = { IC_SNAPSHOT, IC_LOCK, IC_SAMPLES, IC_CLOCK, IC_KEYS };

    /** developer menu rows, in display order */
    static final int ROW_SNAPSHOT = 0, ROW_LOCKS = 1, ROW_SAMPLES = 2, ROW_SETTLE = 3, ROW_KEYS = 4, ROWS = 5;

    static final int[] SETTLE_MS = { 800, 1200, 2000, 3000, 5000 };
    static final int SETTLE_DEFAULT = 1;
    static final int SHUTTER_MS = 2500;

    static final String MANIFEST = "samples.txt";
    static final String SEP = "|";

    // ------------------------------------------------------------ Magic Lantern tabbed menu
    static int nextTab(int tab, int dir) { return (tab + TABS + dir) % TABS; }

    static int tabRows(int tab) {
        switch (tab) {
            case TAB_FILM: return FILM_ROWS;
            case TAB_OVL: return OVL_ROWS;
            case TAB_SHOOT: return SHOOT_ROWS;
            case TAB_EXPO: return EXPO_ROWS;
            case TAB_LINK: return LINK_ROWS;
            case TAB_SYS: return SYS_ROWS;
            default: return 0;
        }
    }

    static int nextTabRow(int tab, int row, int dir) {
        int n = tabRows(tab);
        return n <= 0 ? 0 : (row + n + dir) % n;
    }

    static String tabTitle(int tab) {
        switch (tab) {
            case TAB_FILM: return Lang.t("ml_tab_film");
            case TAB_OVL: return Lang.t("ml_tab_ovl");
            case TAB_SHOOT: return Lang.t("ml_tab_shoot");
            case TAB_EXPO: return Lang.t("ml_tab_expo");
            case TAB_LINK: return Lang.t("ml_tab_link");
            case TAB_SYS: return Lang.t("ml_tab_sys");
            default: return "?";
        }
    }

    static String[] tabTitles() {
        String[] out = new String[TABS];
        for (int i = 0; i < TABS; i++) out[i] = tabTitle(i);
        return out;
    }

    static int[] tabHeaderIcons() { return TAB_ICONS.clone(); }

    static int[] tabIcons(int tab) {
        switch (tab) {
            case TAB_FILM: return FILM_ICONS.clone();
            case TAB_OVL: return OVL_ICONS.clone();
            case TAB_SHOOT: return SHOOT_ICONS.clone();
            case TAB_EXPO: return EXPO_ICONS.clone();
            case TAB_LINK: return LINK_ICONS.clone();
            case TAB_SYS: return SYS_ICONS.clone();
            default: return new int[0];
        }
    }

    static String tabRowLabel(int tab, int row, boolean intvRunning) {
        switch (tab) {
            case TAB_FILM:
                switch (row) {
                    case FILM_BROWSE: return Lang.t("menu_browse");
                    case FILM_NEW: return Lang.t("menu_new");
                    case FILM_DX_ISO: return Lang.t("ml_row_dx_iso");
                    case FILM_ROLL: return Lang.t("ml_row_roll");
                    case FILM_LOCK: return Lang.t("ml_row_lock_stock");
                    case FILM_REWIND: return Lang.t("ml_row_rewind");
                }
                break;
            case TAB_OVL:
                switch (row) {
                    case OVL_VF: return Lang.t("ml_row_vf");
                    case OVL_EVF: return Lang.t("ml_row_evf");
                    case OVL_PANEL: return Lang.t("menu_panel");
                    case OVL_CROP: return Lang.t("ml_row_crop");
                    case OVL_MASK: return Lang.t("ml_row_mask");
                    case OVL_GRID: return Lang.t("ml_row_grid");
                    case OVL_SAFE: return Lang.t("ml_row_safe");
                }
                break;
            case TAB_SHOOT:
                switch (row) {
                    case SHOOT_INTV_RUN: return Lang.t(intvRunning ? "ml_row_intv_stop" : "ml_row_intv_start");
                    case SHOOT_INTV_SEC: return Lang.t("ml_row_intv_sec");
                    case SHOOT_INTV_FRAMES: return Lang.t("ml_row_intv_frames");
                    case SHOOT_AEB: return Lang.t("ml_row_aeb");
                }
                break;
            case TAB_EXPO:
                switch (row) {
                    case EXPO_MODE: return Lang.t("ml_row_expo_mode");
                    case EXPO_SHUTTER: return Lang.t("ml_row_shutter");
                    case EXPO_APERTURE: return Lang.t("ml_row_aperture");
                    case EXPO_ISO: return Lang.t("ml_row_iso");
                    case EXPO_DIAL: return Lang.t("ml_row_dial_expo");
                    case EXPO_QUAL: return Params.rowName(Params.R_QUAL);
                    case EXPO_WB: return Params.rowName(Params.R_WBMODE);
                    case EXPO_DRO: return Params.rowName(Params.R_DRO);
                    case EXPO_RESET: return Lang.t("menu_reset");
                }
                break;
            case TAB_LINK:
                switch (row) {
                    case LINK_QR: return Lang.t("menu_read_qr");
                    case LINK_TRANSFER: return Lang.t("menu_transfer");
                    case LINK_SYNC: return Lang.t("menu_sync");
                }
                break;
            case TAB_SYS:
                switch (row) {
                    case SYS_LANG: return Lang.t("menu_language");
                    case SYS_REPORT: return Lang.t("menu_report");
                    case SYS_ABOUT: return Lang.t("menu_about");
                    case SYS_DEV: return Lang.t("menu_dev");
                }
                break;
        }
        return "?" + tab + ":" + row;
    }

    static String tabRowDetail(int tab, int row, FilmRoll roll, boolean intvRunning) {
        switch (tab) {
            case TAB_FILM:
                switch (row) {
                    case FILM_BROWSE: return Lang.t("menu_browse_detail");
                    case FILM_NEW: return Lang.t("menu_new_detail");
                    case FILM_DX_ISO: return Lang.t("ml_row_dx_iso_detail");
                    case FILM_ROLL: return Lang.t("ml_row_roll_detail");
                    case FILM_LOCK: return Lang.t("ml_row_lock_stock_detail");
                    case FILM_REWIND: {
                        String b = roll != null ? roll.statusBadge() : null;
                        return b != null ? b + "  ·  " + Lang.t("ml_row_rewind_detail") : Lang.t("ml_row_rewind_detail");
                    }
                }
                break;
            case TAB_OVL:
                switch (row) {
                    case OVL_VF: return Lang.t("ml_row_vf_detail");
                    case OVL_EVF: return Lang.t("ml_row_evf_detail");
                    case OVL_PANEL: return Lang.t("menu_panel_detail");
                    case OVL_CROP: return Lang.t("ml_row_crop_detail");
                    case OVL_MASK: return Lang.t("ml_row_mask_detail");
                    case OVL_GRID: return Lang.t("ml_row_grid_detail");
                    case OVL_SAFE: return Lang.t("ml_row_safe_detail");
                }
                break;
            case TAB_SHOOT:
                switch (row) {
                    case SHOOT_INTV_RUN: return Lang.t(intvRunning ? "ml_row_intv_running_detail" : "ml_row_intv_start_detail");
                    case SHOOT_INTV_SEC: return Lang.t("ml_row_intv_sec_detail");
                    case SHOOT_INTV_FRAMES: return Lang.t("ml_row_intv_frames_detail");
                    case SHOOT_AEB: return Lang.t("ml_row_aeb_detail");
                }
                break;
            case TAB_EXPO:
                switch (row) {
                    case EXPO_MODE: return Lang.t("ml_row_expo_mode_detail");
                    case EXPO_SHUTTER: return Lang.t("ml_row_shutter_detail");
                    case EXPO_APERTURE: return Lang.t("ml_row_aperture_detail");
                    case EXPO_ISO: return Lang.t("ml_row_iso_detail");
                    case EXPO_DIAL: return Lang.t("ml_row_dial_expo_detail");
                    case EXPO_QUAL: return Lang.t("ml_row_qual_detail");
                    case EXPO_WB: return Lang.t("ml_row_wb_detail");
                    case EXPO_DRO: return Lang.t("ml_row_dro_detail");
                    case EXPO_RESET: return Lang.t("menu_reset_detail");
                }
                break;
            case TAB_LINK:
                switch (row) {
                    case LINK_QR: return Lang.t("menu_read_qr_detail");
                    case LINK_TRANSFER: return Lang.t("menu_transfer_detail");
                    case LINK_SYNC: return Lang.t("menu_sync_detail");
                }
                break;
            case TAB_SYS:
                switch (row) {
                    case SYS_LANG: return Lang.t("menu_language_detail");
                    case SYS_REPORT: return Lang.t("menu_report_detail");
                    case SYS_ABOUT: return Lang.t("menu_about_detail");
                    case SYS_DEV: return Lang.t("menu_dev_detail");
                }
                break;
        }
        return "";
    }

    static String tabRowValue(int tab, int row, FilmRoll roll, MlConfig ml, int overlay, int langChoice, int[] edit) {
        return tabRowValue(tab, row, roll, ml, overlay, langChoice, edit, ExposureState.UNKNOWN, 0);
    }

    static String tabRowValue(int tab, int row, FilmRoll roll, MlConfig ml, int overlay, int langChoice, int[] edit,
                              ExposureState exp, int nominalIso) {
        switch (tab) {
            case TAB_FILM:
                if (row == FILM_DX_ISO) return Lang.t(roll != null && roll.dxIsoSync() ? "value_on" : "value_off");
                if (row == FILM_ROLL) return roll != null ? FilmRoll.modeLabel(roll.mode()) : Lang.t("value_off");
                if (row == FILM_LOCK) return Lang.t(roll != null && roll.lockStock() ? "value_on" : "value_off");
                return null;
            case TAB_OVL:
                switch (row) {
                    case OVL_VF: return ml != null ? MlConfig.vfLabel(ml.vfStyle) : MlConfig.vfLabel(MlConfig.VF_ML_OSD);
                    case OVL_EVF: return ml != null ? MlConfig.evfLabel(ml.evfMode) : MlConfig.evfLabel(MlConfig.EVF_CLEAN);
                    case OVL_PANEL: return panelLabel(overlay);
                    case OVL_CROP: return ml != null ? ml.currentCropLabel() : Lang.t("value_off");
                    case OVL_MASK: return ml != null ? MlConfig.maskLabel(ml.cropMask) : MlConfig.maskLabel(MlConfig.MASK_DIM);
                    case OVL_GRID: return ml != null ? MlConfig.gridLabel(ml.grid) : Lang.t("value_off");
                    case OVL_SAFE: return ml != null ? MlConfig.safeLabel(ml.safe) : Lang.t("value_off");
                    default: return null;
                }
            case TAB_SHOOT:
                switch (row) {
                    case SHOOT_INTV_SEC: return ml != null ? MlConfig.intvSecLabel(ml.intvSecIdx) : MlConfig.intvSecLabel(MlConfig.INTV_SEC_DEFAULT);
                    case SHOOT_INTV_FRAMES: return ml != null ? MlConfig.intvFramesLabel(ml.intvFramesIdx) : MlConfig.intvFramesLabel(MlConfig.INTV_FRAMES_DEFAULT);
                    case SHOOT_AEB: return ml != null ? MlConfig.aebLabel(ml.aeb) : Lang.t("value_off");
                    default: return null;
                }
            case TAB_EXPO: {
                ExposureState e = exp != null ? exp : ExposureState.UNKNOWN;
                switch (row) {
                    case EXPO_MODE: return ExposureState.modeCode(e.sceneMode);
                    case EXPO_SHUTTER: return e.shutterMenuValue();
                    case EXPO_APERTURE: return e.apertureMenuValue();
                    case EXPO_ISO: return ExposureState.formatIso(e.iso, roll != null && roll.dxIsoSync(), nominalIso);
                    case EXPO_DIAL: return ml != null ? MlConfig.dialExpoLabel(ml.dialExpo) : MlConfig.dialExpoLabel(MlConfig.DIAL_EXPO_AUTO);
                    case EXPO_QUAL: return edit != null && edit.length >= Params.N ? Params.fmt(Params.R_QUAL, edit[Params.R_QUAL], edit) : null;
                    case EXPO_WB: return edit != null && edit.length >= Params.N ? Params.fmt(Params.R_WBMODE, edit[Params.R_WBMODE], edit) : null;
                    case EXPO_DRO: return edit != null && edit.length >= Params.N ? Params.fmt(Params.R_DRO, edit[Params.R_DRO], edit) : null;
                    default: return null;
                }
            }
            case TAB_SYS:
                return row == SYS_LANG ? Lang.choiceLabel(langChoice) : null;
            default:
                return null;
        }
    }

    static int tabRowDot(int tab, int row, FilmRoll roll, MlConfig ml, int overlay, int[] cur, int[] edit, boolean intvRunning) {
        return tabRowDot(tab, row, roll, ml, overlay, cur, edit, intvRunning, ExposureState.UNKNOWN);
    }

    static int tabRowDot(int tab, int row, FilmRoll roll, MlConfig ml, int overlay, int[] cur, int[] edit, boolean intvRunning,
                         ExposureState exp) {
        switch (tab) {
            case TAB_FILM:
                if (row == FILM_DX_ISO) return roll != null && roll.dxIsoSync() ? DOT_ON : DOT_OFF;
                if (row == FILM_ROLL) return roll != null && roll.enabled() ? (roll.finished() ? DOT_WARN : DOT_ON) : DOT_OFF;
                if (row == FILM_LOCK) return roll != null && roll.lockStock() ? DOT_ON : DOT_OFF;
                if (row == FILM_REWIND) return roll != null && roll.finished() ? DOT_WARN : (roll != null && roll.shot() > 0 ? DOT_ON : DOT_OFF);
                return DOT_NONE;
            case TAB_OVL:
                if (row == OVL_VF) return ml != null && ml.vfStyle != MlConfig.VF_ML_OSD ? DOT_ON : DOT_OFF;
                if (row == OVL_EVF) return ml != null && ml.evfMode != MlConfig.EVF_LCD ? DOT_ON : DOT_OFF;
                if (row == OVL_PANEL) return Params.panelUp(overlay) ? DOT_ON : DOT_OFF;
                if (row == OVL_CROP) return ml != null && ml.crop != MlConfig.CROP_OFF ? DOT_ON : DOT_OFF;
                if (row == OVL_MASK) return ml != null && ml.crop != MlConfig.CROP_OFF ? DOT_ON : DOT_OFF;
                if (row == OVL_GRID) return ml != null && ml.grid != MlConfig.GRID_OFF ? DOT_ON : DOT_OFF;
                if (row == OVL_SAFE) return ml != null && ml.safe != MlConfig.SAFE_OFF ? DOT_ON : DOT_OFF;
                return DOT_NONE;
            case TAB_SHOOT:
                if (row == SHOOT_INTV_RUN) return intvRunning ? DOT_WARN : DOT_OFF;
                if (row == SHOOT_AEB) return ml != null && ml.aeb != MlConfig.AEB_OFF ? DOT_WARN : DOT_OFF;
                return DOT_NONE;
            case TAB_EXPO: {
                ExposureState e = exp != null ? exp : ExposureState.UNKNOWN;
                if (row == EXPO_MODE) return e.sceneMode != null ? DOT_ON : DOT_OFF;
                if (row == EXPO_SHUTTER) return ExposureState.canAdjustShutter(e.sceneMode) ? DOT_ON : DOT_OFF;
                if (row == EXPO_APERTURE) return e.hasElectronicAperture() && ExposureState.canAdjustAperture(e.sceneMode) ? DOT_ON : DOT_OFF;
                if (row == EXPO_ISO) return roll != null && roll.dxIsoSync() ? DOT_WARN : (e.iso > 0 ? DOT_ON : DOT_OFF);
                if (row == EXPO_DIAL) return ml == null || ml.dialExpo != MlConfig.DIAL_EXPO_OFF ? DOT_ON : DOT_OFF;
                if (cur == null || edit == null || edit.length < Params.N) return DOT_NONE;
                if (row == EXPO_QUAL) return edit[Params.R_QUAL] != cur[Params.R_QUAL] ? DOT_WARN : DOT_ON;
                if (row == EXPO_WB) return edit[Params.R_WBMODE] == Params.WB_KELVIN ? DOT_ON : DOT_OFF;
                if (row == EXPO_DRO) return edit[Params.R_DRO] != 0 ? DOT_ON : DOT_OFF;
                return DOT_NONE;
            }
            default:
                return DOT_NONE;
        }
    }

    // ------------------------------------------------------------ legacy / developer menu
    /** the icon of each row of a level, in row order */
    static int[] icons(int level) { return level == LEVEL_APP ? FILM_ICONS.clone() : DEV_ICONS.clone(); }

    /** how many rows a level has */
    static int rows(int level) { return level == LEVEL_APP ? FILM_ROWS : ROWS; }

    /** the row above / below on a level, wrapping */
    static int nextRow(int level, int row, int dir) { int n = rows(level); return (row + n + dir) % n; }

    /** a panel state as the menu names it */
    static String panelLabel(int overlay) {
        switch (overlay) {
            case Params.OV_FULL: return Lang.t("panel_full");
            case Params.OV_QUIET: return Lang.t("panel_no_keys");
            case Params.OV_PILL: return Lang.t("panel_label");
            case Params.OV_HIDDEN: return Lang.t("panel_hidden");
            default: return "?";
        }
    }

    static final int[] PANELS = { Params.OV_FULL, Params.OV_QUIET, Params.OV_PILL, Params.OV_HIDDEN };

    static int nextPanel(int overlay, int dir) {
        int pos = 0;
        for (int i = 0; i < PANELS.length; i++) if (PANELS[i] == overlay) pos = i;
        return PANELS[(pos + PANELS.length + dir) % PANELS.length];
    }

    /** The About page: {name, value}. The version comes from the installed package at runtime, never from here. */
    static String[][] about(String version, String model, String firmware, String platform) {
        return new String[][] {
            { Lang.t("about_version"), orShown(version) },
            { Lang.t("about_camera"), orShown(model) },
            { Lang.t("about_firmware"), orShown(firmware) },
            { Lang.t("about_platform"), orShown(platform) },
            { Lang.t("about_source"), "github.com/voxivoid/recipe-lab-sony-pmca" },
            { Lang.t("about_base"), "Based on Recipe Lab by Andre Domingues" },
            { Lang.t("about_ml"), "Magic Lantern (GPLv2+) · Barlow (OFL 1.1)" },
        };
    }

    // ------------------------------------------------------------ Transfer to phone
    static String transferTitle() { return Lang.t("transfer_title"); }
    static String syncTitle() { return Lang.t("sync_title"); }

    static final class TransferPage {
        static final int STARTING = 0, READY = 1, ERROR = 2;
        int tone;
        String chip, networkLabel, network, passwordLabel, password;
        String problem;
        String instruction;
        String address, last, totals;
    }

    static TransferPage transferPage(TransferState s, Stats stats, double rate) { return transferPage(s, stats, rate, false); }

    static TransferPage transferPage(TransferState s, Stats stats, double rate, boolean sync) {
        TransferPage p = new TransferPage();
        p.problem = transferProblem(s);
        p.tone = p.problem != null ? TransferPage.ERROR : s.ready() ? TransferPage.READY : TransferPage.STARTING;
        p.chip = Lang.t(p.tone == TransferPage.ERROR ? "transfer_chip_error" : p.tone == TransferPage.READY ? "transfer_chip_ready" : "transfer_chip_starting");
        p.networkLabel = Lang.t("transfer_network");
        p.passwordLabel = Lang.t("transfer_password");
        p.network = s.ready() && s.ssid() != null ? s.ssid() : "—";
        p.password = s.ready() && s.password() != null ? s.password() : "—";
        p.instruction = Lang.t(s.failed() ? "transfer_hint_retry" : sync ? "sync_instruction" : "transfer_instruction");
        p.address = TransferState.address();
        String last = stats.lastRequest();
        if (last.isEmpty()) last = Lang.t(s.note() == TransferState.NOTE_PHONE_JOINED ? "transfer_phone_joined"
                : s.note() == TransferState.NOTE_PHONE_LEFT ? "transfer_phone_left" : "transfer_waiting");
        p.last = last;
        p.totals = Lang.t(stats.active() > 0 ? "transfer_totals_active" : "transfer_totals",
                stats.requests(), Stats.megabytes(stats.bytesSent()), Stats.rate(rate), stats.active());
        return p;
    }

    static String transferProblem(TransferState s) {
        String d = s.detail();
        switch (s.status()) {
            case TransferState.UNAVAILABLE: return Lang.t("transfer_hotspot_unavailable");
            case TransferState.REFUSED: return Lang.t("transfer_hotspot_refused");
            case TransferState.NO_CONFIG: return Lang.t("transfer_hotspot_no_config");
            case TransferState.ERROR: return Lang.t("transfer_hotspot_error", orShown(d));
            case TransferState.FAILED: return Lang.t("transfer_hotspot_failed", orShown(d));
            case TransferState.TIMEOUT: return Lang.t("transfer_hotspot_timeout");
            default: break;
        }
        if (s.server() == TransferState.SERVER_NO_CARD) return Lang.t("transfer_no_card", orShown(s.serverDetail()));
        if (s.server() == TransferState.SERVER_PORT) return Lang.t("transfer_port_failed", String.valueOf(Protocol.HTTP_PORT), orShown(s.serverDetail()));
        return null;
    }

    // ------------------------------------------------------------ the reset question (hold trash, or Reset settings)
    static String resetTitle() { return Lang.t("reset_title"); }
    static String resetBody() { return Lang.t("reset_body"); }
    static String[] resetOptions() { return new String[] { Lang.t("button_reset"), Lang.t("button_cancel") }; }
    static final int RESET_DEFAULT = 1;

    static String keysFound(int[] scans, Boolean[] has) {
        StringBuilder yes = new StringBuilder(), no = new StringBuilder(), unk = new StringBuilder();
        for (int i = 0; i < scans.length; i++) {
            StringBuilder b = has[i] == null ? unk : has[i] ? yes : no;
            b.append(b.length() == 0 ? "" : " ").append(Keys.name(scans[i]));
        }
        if (yes.length() == 0 && no.length() == 0) return "the camera would not say";
        StringBuilder out = new StringBuilder();
        if (yes.length() > 0) out.append("has ").append(yes);
        if (no.length() > 0) out.append(out.length() == 0 ? "" : "  ·  ").append("lacks ").append(no);
        if (unk.length() > 0) out.append(out.length() == 0 ? "" : "  ·  ").append("unknown ").append(unk);
        return out.toString();
    }

    private static String orUnknown(String s) { return s == null || s.isEmpty() ? "unknown" : s; }
    private static String orShown(String s) { return s == null || s.isEmpty() ? Lang.t("value_unknown") : s; }

    // ------------------------------------------------------------ the key logger
    static final int LOG_LINES = 10;
    static final String KEY_LOG = "keys.txt";

    static String logTitle(String model, String platform) { return "KEY LOGGER  ·  " + orUnknown(model) + "  ·  " + orUnknown(platform); }

    static String[] logLine(boolean down, int scan, int repeat, Integer logic) {
        String name = Keys.name(scan);
        return new String[] { (down ? "down " : "up   ") + scan,
                (name.isEmpty() ? "?" : name) + "  ·  repeat " + repeat + (logic == null ? "" : "  ·  logic " + logic) };
    }

    // ------------------------------------------------------------ the developer menu
    static int nextRow(int row, int dir) { return nextRow(LEVEL_DEV, row, dir); }

    static String rowLabel(int row, boolean snapshotTaken, int settle) {
        switch (row) {
            case ROW_SNAPSHOT: return Lang.t(snapshotTaken ? "dev_settings_diff" : "dev_settings_snapshot");
            case ROW_LOCKS: return Lang.t("dev_read_only_check", Params.allSlots().size());
            case ROW_SAMPLES: return Lang.t("dev_shoot_samples", Recipes.ALL.length);
            case ROW_SETTLE: return Lang.t("dev_settle_delay");
            case ROW_KEYS: return Lang.t("dev_key_logger");
            default: return "?" + row;
        }
    }

    static String rowDetail(int row, boolean snapshotTaken) {
        switch (row) {
            case ROW_SNAPSHOT: return Lang.t(snapshotTaken ? "dev_snapshot_compare" : "dev_snapshot_store");
            case ROW_LOCKS: return Lang.t("dev_locks_detail");
            case ROW_SAMPLES: return Lang.t("dev_samples_detail");
            case ROW_SETTLE: return Lang.t("dev_settle_detail");
            case ROW_KEYS: return Lang.t("dev_keys_detail");
            default: return "";
        }
    }

    static String rowValue(int row, int settle) { return row == ROW_SETTLE ? settleLabel(settle) : null; }

    // ------------------------------------------------------------ the settle delay
    static int clampSettle(int idx) { return idx >= 0 && idx < SETTLE_MS.length ? idx : SETTLE_DEFAULT; }
    static int nextSettle(int idx, int dir) { return (clampSettle(idx) + SETTLE_MS.length + dir) % SETTLE_MS.length; }

    static String settleLabel(int idx) {
        int ms = SETTLE_MS[clampSettle(idx)];
        return Lang.t("value_seconds", (ms / 1000) + "." + (ms % 1000) / 100);
    }

    // ------------------------------------------------------------ the sample run
    static String noPreview() { return Lang.t("dev_no_preview"); }
    static String progress(int frame, int total, String recipeName) { return Lang.t("dev_progress", frame, total, recipeName); }
    static String doneMessage(int shot, int total) { return Lang.t("dev_done", shot, total, MANIFEST); }

    static String stoppedMessage(int shot, int total) {
        return shot == 0 ? Lang.t("dev_stopped_none") : Lang.t("dev_stopped", shot, total, MANIFEST);
    }

    static String shootFailed(int frame, int shot, String error) { return Lang.t("dev_shoot_failed", frame, error, shot, MANIFEST); }

    // ------------------------------------------------------------ the manifest
    static String manifestHeader(int total, int settleMs) {
        return "# recipe-lab samples  ·  " + total + " frames in recipe order  ·  settle " + settleMs + " ms"
                + "  ·  frame" + SEP + "recipe" + SEP + "brand" + SEP + "values";
    }

    static String manifestLine(int frame, int recipeIndex) {
        Recipes.Recipe r = Recipes.ALL[recipeIndex];
        int was = Lang.use(Lang.EN);
        try { return pad2(frame) + SEP + r.name + SEP + Recipes.GROUPS[r.group] + SEP + r.summary(); }
        finally { Lang.use(was); }
    }

    private static String pad2(int n) { return n < 10 ? "0" + n : String.valueOf(n); }
}
