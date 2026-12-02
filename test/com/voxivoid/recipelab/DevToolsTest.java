package com.voxivoid.recipelab;

import static org.junit.jupiter.api.Assertions.*;

import com.voxivoid.recipelab.transfer.Stats;
import com.voxivoid.recipelab.transfer.TransferState;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The app menu, the developer menu and the sample run: the rows, About, the key logger, the settle delay, the progress lines and the manifest. */
class DevToolsTest {

    // ---- menu rows
    @Test void everyRowHasALabelAndADetailLine() {
        for (int r = 0; r < DevTools.ROWS; r++) {
            for (boolean snapshotTaken : new boolean[] { false, true }) {
                assertFalse(DevTools.rowLabel(r, snapshotTaken, DevTools.SETTLE_DEFAULT).isEmpty(), "row " + r);
                assertFalse(DevTools.rowDetail(r, snapshotTaken).isEmpty(), "row " + r);
            }
        }
    }

    @Test void theSnapshotRowSaysWhichHalfOfTheToolItWillRun() {
        assertEquals("Settings snapshot", DevTools.rowLabel(DevTools.ROW_SNAPSHOT, false, 0));
        assertEquals("Settings diff", DevTools.rowLabel(DevTools.ROW_SNAPSHOT, true, 0), "a snapshot is on disk, so the next press diffs against it");
    }

    @Test void theReadOnlyRowCountsTheSlotsItWillTest() {
        assertEquals("Read-only check — 26 slots", DevTools.rowLabel(DevTools.ROW_LOCKS, false, 0));
        assertEquals(Params.allSlots().size(), 26, "the label counts the slots, so the slots are what it must count");
    }

    @Test void theSampleRowNamesTheWholeTable() {
        assertEquals("Shoot samples — 33 recipes", DevTools.rowLabel(DevTools.ROW_SAMPLES, false, 0));
        assertEquals(33, Recipes.ALL.length, "the label counts the table, so the table is what it must count");
    }

    @Test void oneTurnOfTheMenuVisitsEveryRowItDefines() {
        // ROWS is what the menu can reach: a row defined past it is dead, and nothing else would say so
        Set<Integer> visited = new HashSet<Integer>();
        int r = DevTools.ROW_SNAPSHOT;
        for (int i = 0; i < DevTools.ROWS; i++) { visited.add(r); r = DevTools.nextRow(r, +1); }
        assertEquals(new HashSet<Integer>(Arrays.asList(DevTools.ROW_SNAPSHOT, DevTools.ROW_LOCKS, DevTools.ROW_SAMPLES, DevTools.ROW_SETTLE, DevTools.ROW_KEYS)), visited);
        assertEquals(DevTools.ROW_SNAPSHOT, r, "and comes back to the first row");
    }

    @Test void rowsWrapInBothDirections() {
        assertEquals(1, DevTools.nextRow(0, +1));
        assertEquals(0, DevTools.nextRow(DevTools.ROWS - 1, +1));
        assertEquals(DevTools.ROWS - 1, DevTools.nextRow(0, -1));
    }

    @Test void theKeyLoggerRowSaysHowToLeaveIt() {
        assertEquals("Key logger", DevTools.rowLabel(DevTools.ROW_KEYS, false, 0));
        assertTrue(DevTools.rowDetail(DevTools.ROW_KEYS, false).contains("hold MENU"), "every other key is logged, so the way out has to be said");
    }

    // ---- the Magic Lantern 6-tab app menu
    @Test void theAppMenuHasSixTabsWithLabelsDetailsAndUniqueIcons() {
        assertEquals(6, DevTools.TABS);
        assertEquals(DevTools.TABS, DevTools.tabTitles().length);
        assertEquals(DevTools.TABS, DevTools.tabHeaderIcons().length);
        FilmRoll roll = new FilmRoll();
        MlConfig ml = new MlConfig();
        int[] cur = Fixtures.factoryRows();
        for (int tab = 0; tab < DevTools.TABS; tab++) {
            int rows = DevTools.tabRows(tab);
            assertTrue(rows >= 3, "tab " + tab);
            int[] icons = DevTools.tabIcons(tab);
            assertEquals(rows, icons.length, "one icon per row, tab " + tab);
            Set<Integer> seen = new HashSet<Integer>();
            for (int ic : icons) assertTrue(seen.add(ic), "tab " + tab + " repeats icon " + ic);
            for (int r = 0; r < rows; r++) {
                assertFalse(DevTools.tabRowLabel(tab, r, false).isEmpty(), "tab " + tab + " row " + r);
                assertFalse(DevTools.tabRowDetail(tab, r, roll, false).isEmpty(), "tab " + tab + " row " + r);
            }
        }
        assertEquals(DevTools.FILM_BROWSE, 0, "the menu opens on Browse");
        assertEquals(DevTools.IC_QR, DevTools.tabIcons(DevTools.TAB_LINK)[DevTools.LINK_QR]);
        assertEquals(DevTools.IC_TRANSFER, DevTools.tabIcons(DevTools.TAB_LINK)[DevTools.LINK_TRANSFER]);
        assertEquals(DevTools.IC_SYNC, DevTools.tabIcons(DevTools.TAB_LINK)[DevTools.LINK_SYNC]);
        assertEquals("Full", DevTools.tabRowValue(DevTools.TAB_OVL, DevTools.OVL_PANEL, roll, ml, Params.OV_FULL, Lang.AUTO, cur));
        assertEquals("No keys", DevTools.tabRowValue(DevTools.TAB_OVL, DevTools.OVL_PANEL, roll, ml, Params.OV_QUIET, Lang.AUTO, cur));
        assertEquals("Label", DevTools.tabRowValue(DevTools.TAB_OVL, DevTools.OVL_PANEL, roll, ml, Params.OV_PILL, Lang.AUTO, cur));
        assertEquals("Hidden", DevTools.tabRowValue(DevTools.TAB_OVL, DevTools.OVL_PANEL, roll, ml, Params.OV_HIDDEN, Lang.AUTO, cur));
        assertEquals("off", DevTools.tabRowValue(DevTools.TAB_FILM, DevTools.FILM_DX_ISO, roll, ml, Params.OV_FULL, Lang.AUTO, cur));
        assertEquals(DevTools.DOT_OFF, DevTools.tabRowDot(DevTools.TAB_FILM, DevTools.FILM_DX_ISO, roll, ml, Params.OV_FULL, cur, cur, false));
        roll.setDxIsoSync(true);
        assertEquals("on", DevTools.tabRowValue(DevTools.TAB_FILM, DevTools.FILM_DX_ISO, roll, ml, Params.OV_FULL, Lang.AUTO, cur));
        assertEquals(DevTools.DOT_ON, DevTools.tabRowDot(DevTools.TAB_FILM, DevTools.FILM_DX_ISO, roll, ml, Params.OV_FULL, cur, cur, false));
        assertEquals("Auto", DevTools.tabRowValue(DevTools.TAB_SYS, DevTools.SYS_LANG, roll, ml, Params.OV_FULL, Lang.AUTO, cur));
        assertEquals("日本語", DevTools.tabRowValue(DevTools.TAB_SYS, DevTools.SYS_LANG, roll, ml, Params.OV_FULL, Lang.JA, cur));

        ExposureState exp = new ExposureState(ExposureState.MODE_M, 1, 250, 280, 400);
        assertEquals("M", DevTools.tabRowValue(DevTools.TAB_EXPO, DevTools.EXPO_MODE, roll, ml, Params.OV_FULL, Lang.EN, cur, exp, 400));
        assertEquals("1/250", DevTools.tabRowValue(DevTools.TAB_EXPO, DevTools.EXPO_SHUTTER, roll, ml, Params.OV_FULL, Lang.EN, cur, exp, 400));
        assertEquals("F2.8", DevTools.tabRowValue(DevTools.TAB_EXPO, DevTools.EXPO_APERTURE, roll, ml, Params.OV_FULL, Lang.EN, cur, exp, 400));
        assertEquals("DX 400", DevTools.tabRowValue(DevTools.TAB_EXPO, DevTools.EXPO_ISO, roll, ml, Params.OV_FULL, Lang.EN, cur, exp, 400));
        assertEquals("Auto (F/SS)", DevTools.tabRowValue(DevTools.TAB_EXPO, DevTools.EXPO_DIAL, roll, ml, Params.OV_FULL, Lang.EN, cur, exp, 400));
        assertEquals(DevTools.DOT_ON, DevTools.tabRowDot(DevTools.TAB_EXPO, DevTools.EXPO_SHUTTER, roll, ml, Params.OV_FULL, cur, cur, false, exp));
        assertEquals(DevTools.DOT_ON, DevTools.tabRowDot(DevTools.TAB_EXPO, DevTools.EXPO_APERTURE, roll, ml, Params.OV_FULL, cur, cur, false, exp));
    }

    @Test void tabsAndTabRowsWrapInBothDirections() {
        int t = DevTools.TAB_FILM;
        for (int i = 0; i < DevTools.TABS; i++) t = DevTools.nextTab(t, +1);
        assertEquals(DevTools.TAB_FILM, t);
        assertEquals(DevTools.TAB_SYS, DevTools.nextTab(DevTools.TAB_FILM, -1));
        for (int tab = 0; tab < DevTools.TABS; tab++) {
            int r = 0, n = DevTools.tabRows(tab);
            for (int i = 0; i < n; i++) r = DevTools.nextTabRow(tab, r, +1);
            assertEquals(0, r);
            assertEquals(n - 1, DevTools.nextTabRow(tab, 0, -1));
        }
    }

    @Test void leftRightWalkThePanelStatesAndWrap() {
        assertEquals(Params.OV_QUIET, DevTools.nextPanel(Params.OV_FULL, +1), "the panel without its key legend comes second");
        assertEquals(Params.OV_PILL, DevTools.nextPanel(Params.OV_QUIET, +1));
        assertEquals(Params.OV_HIDDEN, DevTools.nextPanel(Params.OV_PILL, +1));
        assertEquals(Params.OV_FULL, DevTools.nextPanel(Params.OV_HIDDEN, +1));
        assertEquals(Params.OV_HIDDEN, DevTools.nextPanel(Params.OV_FULL, -1));
        assertEquals(Params.OV_QUIET, DevTools.nextPanel(Params.OV_BROWSER, +1), "never lands on the browser; from it, starts at full");
    }

    @Test void theSettleRowShowsItsDelayAsAValue() {
        assertEquals("Settle delay", DevTools.rowLabel(DevTools.ROW_SETTLE, false, 1));
        assertEquals("1.2 s", DevTools.rowValue(DevTools.ROW_SETTLE, 1));
        assertEquals("0.8 s", DevTools.rowValue(DevTools.ROW_SETTLE, 0));
        for (int r = 0; r < DevTools.ROWS; r++) if (r != DevTools.ROW_SETTLE) assertNull(DevTools.rowValue(r, 1), "row " + r);
    }

    // ---- Transfer to phone
    @Test void theTransferRowSaysWhatGoesWhere() {
        assertEquals("Transfer to phone", DevTools.tabRowLabel(DevTools.TAB_LINK, DevTools.LINK_TRANSFER, false));
        assertEquals("Send RAWs and JPEGs to Recipe Lab Studio over Wi-Fi", DevTools.tabRowDetail(DevTools.TAB_LINK, DevTools.LINK_TRANSFER, new FilmRoll(), false));
        assertNull(DevTools.tabRowValue(DevTools.TAB_LINK, DevTools.LINK_TRANSFER, new FilmRoll(), new MlConfig(), Params.OV_FULL, Lang.AUTO, null));
        assertEquals("TRANSFER TO PHONE", DevTools.transferTitle());
    }

    @Test void theSyncRowSitsUnderTransferAndOpensTheSamePageInItsOwnWords() {
        assertEquals(DevTools.LINK_TRANSFER + 1, DevTools.LINK_SYNC);
        assertEquals("Sync recipes", DevTools.tabRowLabel(DevTools.TAB_LINK, DevTools.LINK_SYNC, false));
        assertEquals("Exchange custom recipes with Recipe Lab Studio over Wi-Fi", DevTools.tabRowDetail(DevTools.TAB_LINK, DevTools.LINK_SYNC, new FilmRoll(), false));
        assertNull(DevTools.tabRowValue(DevTools.TAB_LINK, DevTools.LINK_SYNC, new FilmRoll(), new MlConfig(), Params.OV_FULL, Lang.AUTO, null));
        assertEquals("SYNC RECIPES", DevTools.syncTitle());
        TransferState s = started();
        assertTrue(DevTools.transferPage(s, new Stats(), 0, true).instruction.contains("Import → Sync recipes"));
        assertTrue(DevTools.transferPage(s, new Stats(), 0, false).instruction.contains("From camera (Wi-Fi)"));
        assertEquals(DevTools.transferPage(s, new Stats(), 0).instruction, DevTools.transferPage(s, new Stats(), 0, false).instruction);
    }

    private static TransferState started() {
        TransferState s = new TransferState();
        s.start(0);
        return s;
    }

    @Test void whileStartingTheCardHoldsPlaceholdersAndTheStepsAreAlreadyThere() {
        DevTools.TransferPage p = DevTools.transferPage(started(), new Stats(), 0);
        assertEquals(DevTools.TransferPage.STARTING, p.tone);
        assertEquals("Starting…", p.chip);
        assertEquals("Network", p.networkLabel);
        assertEquals("Password", p.passwordLabel);
        assertEquals("—", p.network);
        assertEquals("—", p.password);
        assertNull(p.problem);
        assertTrue(p.instruction.contains("join this Wi-Fi") && p.instruction.contains("Import → From camera (Wi-Fi)")
                && p.instruction.endsWith("Already on the camera's Wi-Fi"), p.instruction);
        assertEquals("192.168.122.1:8080", p.address);
        assertEquals("Waiting for the phone…", p.last);
        assertEquals("0 requests  ·  0.0 MB  ·  0 KB/s", p.totals);
    }

    @Test void whenReadyTheCardShowsTheNetworkAndPassword() {
        TransferState s = started();
        s.up("\"DIRECT-xY:ILCE-6000\"", "abcd1234");
        s.note(TransferState.NOTE_PHONE_JOINED);
        DevTools.TransferPage p = DevTools.transferPage(s, new Stats(), 1_050_000);
        assertEquals(DevTools.TransferPage.READY, p.tone);
        assertEquals("Ready", p.chip);
        assertEquals("DIRECT-xY:ILCE-6000", p.network);
        assertEquals("abcd1234", p.password);
        assertEquals("A phone joined the camera's Wi-Fi", p.last, "until a request comes in");
        assertTrue(p.totals.endsWith("1.05 MB/s"), p.totals);
    }

    @Test void everyHotspotFailureSaysWhyAndHowToTryAgain() {
        Set<String> seen = new HashSet<String>();
        for (int why = TransferState.UNAVAILABLE; why <= TransferState.TIMEOUT; why++) {
            TransferState s = started();
            if (why == TransferState.TIMEOUT) s.tick(TransferState.START_TIMEOUT_MS + 1);
            else s.failed(why, "7");
            assertEquals(why, s.status());
            DevTools.TransferPage p = DevTools.transferPage(s, new Stats(), 0);
            assertEquals(DevTools.TransferPage.ERROR, p.tone, "status " + why);
            assertEquals("Error", p.chip);
            assertNotNull(p.problem, "status " + why);
            assertTrue(seen.add(p.problem), "status " + why + " says the same as another: " + p.problem);
            assertTrue(p.instruction.contains("Press MENU"), p.instruction);
            assertEquals("—", p.network);
        }
        TransferState s = started();
        s.failed(TransferState.FAILED, "7");
        assertEquals("The camera's Wi-Fi failed (error 7)", DevTools.transferProblem(s));
    }

    @Test void aMissingCardOrPortIsAnErrorEvenWithTheHotspotUp() {
        TransferState s = started();
        s.up("Cam", "pw");
        s.serverProblem(TransferState.SERVER_NO_CARD, "removed");
        DevTools.TransferPage p = DevTools.transferPage(s, new Stats(), 0);
        assertEquals(DevTools.TransferPage.ERROR, p.tone);
        assertEquals("No memory card (removed)", p.problem);
        assertEquals("Cam", p.network, "the network is still worth showing");
        s.serverProblem(TransferState.SERVER_PORT, "Address in use");
        assertEquals("Cannot serve on port 8080: Address in use", DevTools.transferProblem(s));
    }

    @Test void theTransferPageFollowsTheLanguage() {
        TransferState s = started();
        s.up("DIRECT-xY:ILCE-6000", "abcd1234");
        Lang.use(Lang.ZH_HANS);
        try {
            DevTools.TransferPage p = DevTools.transferPage(s, new Stats(), 0);
            assertEquals("网络", p.networkLabel);
            assertEquals("就绪", p.chip);
            assertEquals("DIRECT-xY:ILCE-6000", p.network, "the network's name stays the camera's own");
        } finally {
            Lang.use(Lang.EN);
        }
    }

    // ---- the reset question
    @Test void theResetQuestionAsksAndDefaultsToCancel() {
        assertTrue(DevTools.resetTitle().endsWith("?"), DevTools.resetTitle());
        assertEquals("Reset", DevTools.resetOptions()[0], "option 0 is the one that writes");
        assertEquals("Cancel", DevTools.resetOptions()[DevTools.RESET_DEFAULT], "a stray centre press cancels");
        assertFalse(DevTools.resetBody().isEmpty());
    }

    @Test void oneTurnOfTheAppMenuVisitsEveryRowAndWraps() {
        Set<Integer> visited = new HashSet<Integer>();
        int r = DevTools.FILM_BROWSE;
        for (int i = 0; i < DevTools.tabRows(DevTools.TAB_FILM); i++) { visited.add(r); r = DevTools.nextTabRow(DevTools.TAB_FILM, r, +1); }
        assertEquals(DevTools.tabRows(DevTools.TAB_FILM), visited.size());
        assertEquals(DevTools.FILM_BROWSE, r);
        assertEquals(DevTools.FILM_REWIND, DevTools.nextTabRow(DevTools.TAB_FILM, DevTools.FILM_BROWSE, -1));
    }

    // ---- About
    @Test void aboutShowsVersionCameraFirmwarePlatformSourceAndAttributionWithoutSponsorAsk() {
        String[][] a = DevTools.about("9.8.7", null, "3.21", "");
        assertEquals(7, a.length);
        assertEquals("version", a[0][0]); assertEquals("9.8.7", a[0][1]);
        assertEquals("camera", a[1][0]); assertEquals("unknown", a[1][1], "no model from the camera");
        assertEquals("firmware", a[2][0]); assertEquals("3.21", a[2][1]);
        assertEquals("platform", a[3][0]); assertEquals("unknown", a[3][1], "an empty platform string");
        assertEquals("source", a[4][0]);
        assertEquals("attribution", a[5][0]);
        assertTrue(a[5][1].contains("Recipe Lab"));
        assertEquals("assets", a[6][0]);
        assertTrue(a[6][1].contains("Magic Lantern"));
        assertEquals("unknown", DevTools.about(null, null, null, null)[2][1], "no firmware from the camera");
        assertEquals("ILCE-6000", DevTools.about(null, "ILCE-6000", null, "2.4")[1][1]);
    }

    @Test void theKeysLineSortsPresentAbsentAndUnknown() {
        int[] scans = { Keys.K_FN, Keys.K_AEL, Keys.K_C1, Keys.K_ZOOM_T };
        assertEquals("has FN C1  ·  lacks AEL  ·  unknown ZOOM_T", DevTools.keysFound(scans, new Boolean[] { true, false, true, null }));
        assertEquals("has FN AEL", DevTools.keysFound(new int[] { Keys.K_FN, Keys.K_AEL }, new Boolean[] { true, true }));
        assertEquals("the camera would not say", DevTools.keysFound(scans, new Boolean[4]), "a probe that failed says so, not an empty line");
        assertEquals("lacks FN AEL", DevTools.keysFound(new int[] { Keys.K_FN, Keys.K_AEL }, new Boolean[] { false, false }),
                "a body that answers with only absent keys did answer (an A5100 without Fn and AEL)");
    }

    // ---- the key logger
    @Test void aLogLineCarriesTheScanCodeFirst() {
        String[] down = DevTools.logLine(true, 595, 0, 1103);
        assertEquals("down 595", down[0]);
        assertEquals("DELETE  ·  repeat 0  ·  logic 1103", down[1]);
        String[] up = DevTools.logLine(false, 9999, 2, null);
        assertTrue(up[0].startsWith("up") && up[0].endsWith("9999"), up[0]);
        assertEquals("?  ·  repeat 2", up[1], "an unknown code and no logic code");
    }

    @Test void theLoggerTitleNamesTheBody() {
        assertEquals("KEY LOGGER  ·  ILCE-5100  ·  2.7", DevTools.logTitle("ILCE-5100", "2.7"));
        assertEquals("KEY LOGGER  ·  unknown  ·  unknown", DevTools.logTitle(null, null));
    }

    // ---- the settle delay
    @Test void delaysAreOrderedAndLabelledToOneDecimal() {
        for (int i = 1; i < DevTools.SETTLE_MS.length; i++) assertTrue(DevTools.SETTLE_MS[i] > DevTools.SETTLE_MS[i - 1], "delay " + i);
        assertEquals("2.0 s", DevTools.settleLabel(2));
        assertEquals("5.0 s", DevTools.settleLabel(DevTools.SETTLE_MS.length - 1));
    }

    @Test void aStoredDelayFromAnotherBuildFallsBackToTheDefault() {
        assertEquals(DevTools.SETTLE_DEFAULT, DevTools.clampSettle(-1));
        assertEquals(DevTools.SETTLE_DEFAULT, DevTools.clampSettle(DevTools.SETTLE_MS.length));
        assertEquals(2, DevTools.clampSettle(2));
    }

    @Test void theDelayCyclesThroughTheTable() {
        int idx = 0;
        for (int i = 0; i < DevTools.SETTLE_MS.length; i++) idx = DevTools.nextSettle(idx, +1);
        assertEquals(0, idx, "one turn through every delay comes back to the first");
        assertEquals(DevTools.SETTLE_MS.length - 1, DevTools.nextSettle(0, -1));
        assertEquals(DevTools.SETTLE_DEFAULT + 1, DevTools.nextSettle(DevTools.SETTLE_MS.length, +1), "an out-of-table index falls back to the default before it steps");
    }

    // ---- what the run says while it walks the table
    @Test void progressCountsFramesFromOneAndNamesTheWayOut() {
        String p = DevTools.progress(1, 77, "FACTORY (ST)");
        assertTrue(p.startsWith("Shooting 1 / 77"), p);
        assertTrue(p.contains("FACTORY (ST)"), p);
        assertTrue(p.contains("MENU"), p);
    }

    @Test void theEndOfARunSaysHowManyFramesAndWhereTheListIs() {
        assertTrue(DevTools.doneMessage(77, 77).contains("77 of 77"), DevTools.doneMessage(77, 77));
        assertTrue(DevTools.doneMessage(77, 77).contains(DevTools.MANIFEST));
        assertTrue(DevTools.stoppedMessage(12, 77).contains("12 of 77"), DevTools.stoppedMessage(12, 77));
        assertTrue(DevTools.stoppedMessage(0, 77).contains("before the first frame"), "nothing was shot, so there is nothing to point at");
        assertFalse(DevTools.stoppedMessage(0, 77).contains(DevTools.MANIFEST));
        assertTrue(DevTools.shootFailed(13, 12, "timeout").contains("frame 13"), DevTools.shootFailed(13, 12, "timeout"));
    }

    // ---- the manifest
    @Test void theHeaderRecordsTheFrameCountTheOrderAndTheDelay() {
        String h = DevTools.manifestHeader(77, 1200);
        assertTrue(h.startsWith("#"), h);
        assertTrue(h.contains("77 frames in recipe order"), h);
        assertTrue(h.contains("settle 1200 ms"), h);
        assertTrue(h.contains("frame" + DevTools.SEP + "recipe"), "the header names the columns of the lines below it");
    }

    @Test void aLineIsFrameRecipeBrandValues() {
        assertEquals("01" + DevTools.SEP + "Kodak Portra 400" + DevTools.SEP + "Kodak" + DevTools.SEP + Recipes.ALL[0].summary(),
                DevTools.manifestLine(1, 0));
        assertTrue(DevTools.manifestLine(10, 9).startsWith("10" + DevTools.SEP), "frames past nine are not padded further");
    }

    @Test void everyRecipeMakesOneParsableLineAndNoTwoNameTheSameRecipe() {
        Set<String> names = new HashSet<String>();
        for (int i = 0; i < Recipes.ALL.length; i++) {
            String[] f = DevTools.manifestLine(i + 1, i).split("\\" + DevTools.SEP);
            assertEquals(4, f.length, "line " + i + " must split into exactly the four columns");
            assertEquals(i + 1, Integer.parseInt(f[0]), "the frame number is the position in the run");
            assertEquals(Recipes.ALL[i].name, f[1]);
            assertEquals(Recipes.GROUPS[Recipes.ALL[i].group], f[2]);
            assertTrue(names.add(f[1]), f[1] + " is listed twice");
        }
        assertEquals(Recipes.ALL.length, names.size());
    }

    @Test void theMenuTitlesAndTheNoPreviewToastGoThroughLang() {
        assertEquals("DEV TOOLS", DevTools.title());
        assertEquals("ABOUT", DevTools.aboutTitle());
        assertEquals("No live preview \u2014 the sample run needs the camera", DevTools.noPreview());
        Lang.use(Lang.ZH_HANS);
        try {
            assertNotEquals("DEV TOOLS", DevTools.title());
            assertNotEquals("ABOUT", DevTools.aboutTitle());
            assertFalse(DevTools.noPreview().startsWith("No live preview"));
        } finally {
            Lang.use(Lang.EN);
        }
    }
}
