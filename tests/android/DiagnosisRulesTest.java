// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

public class DiagnosisRulesTest {
    private static DiagnosisRules.Signals base() {
        DiagnosisRules.Signals s = new DiagnosisRules.Signals();
        s.sdk = 34;
        s.system = "iOS";
        s.version = "0.12.0";
        s.firmwareInstalled = true;
        s.installedBuild = "24B156";
        s.expectedBuild = "24B156";
        return s;
    }

    private static DiagnosisRules.Signals failed(int code) {
        DiagnosisRules.Signals s = base();
        s.failureRecorded = true;
        s.reportSystem = "iOS";
        s.reportVersion = "0.12.0";
        s.reportTime = "2026-12-25T05:00:00Z";
        s.exitCode = code;
        s.exitSeconds = 40;
        return s;
    }

    private static void expect(String what, int want, DiagnosisRules.Signals s) {
        int got = DiagnosisRules.cause(s);
        if (got != want) throw new AssertionError(what + ": expected " + want + ", got " + got);
    }

    public static void main(String[] args) {
        expect("a quiet install", DiagnosisRules.NONE, base());

        // The firmware is the first thing to look at, and it outranks every other finding.
        DiagnosisRules.Signals s = failed(137);
        s.phantomMonitorOn = true;
        s.firmwareInstalled = false;
        expect("no firmware", DiagnosisRules.NO_FIRMWARE, s);

        // Android 12+ SIGKILL with the monitor on is the phantom-process limit.
        s = failed(137);
        s.phantomMonitorOn = true;
        expect("phantom kill", DiagnosisRules.PHANTOM_KILL, s);
        s = failed(137);
        s.phantomMonitorOn = false;
        expect("monitor off", DiagnosisRules.ENDED, s);
        s = failed(137);
        s.phantomMonitorOn = true;
        s.sdk = 30;
        expect("Android 11 has no limit", DiagnosisRules.ENDED, s);

        // A report from another version or system is a lead, never this boot's cause.
        s = failed(137);
        s.phantomMonitorOn = true;
        s.reportVersion = "0.11.0";
        expect("another version", DiagnosisRules.STALE_REPORT, s);
        s = failed(137);
        s.phantomMonitorOn = true;
        s.reportSystem = "iPadOS";
        expect("another system", DiagnosisRules.STALE_REPORT, s);

        // A stored zero records a failure to launch, not a child's zero status.
        expect("launch failed", DiagnosisRules.LAUNCH_FAILED, failed(0));

        // The GPU's own words, when nothing failed, and ahead of the probe's older verdict.
        s = base();
        s.hostLost = true;
        s.floorLacks = "shaderOutputViewportIndex";
        expect("device lost", DiagnosisRules.GPU_LOST, s);
        s = base();
        s.floorLacks = "shaderOutputViewportIndex";
        expect("below the floor", DiagnosisRules.GPU_FLOOR, s);

        // Any other recorded failure says what the log's category says.
        expect("an abort", DiagnosisRules.ENDED, failed(134));

        // With nothing failed, a root another version prepared is what is left to say.
        s = base();
        s.installedBuild = "24A100";
        expect("firmware build mismatch", DiagnosisRules.FIRMWARE_MISMATCH, s);
        s = failed(139);
        s.installedBuild = "24A100";
        expect("a failure outranks a mismatch", DiagnosisRules.ENDED, s);

        // Guest app crashes, when nothing else explains the report.
        s = base();
        s.appCrashes = 3;
        s.crashApp = "MobileSafari";
        s.crashSignal = "SIGSEGV";
        expect("app crashes", DiagnosisRules.APP_CRASHES, s);
        s.installedBuild = "24A100";
        expect("a mismatch outranks app crashes", DiagnosisRules.FIRMWARE_MISMATCH, s);

        // An unknown build is not a mismatch.
        s = base();
        s.installedBuild = null;
        expect("unknown build", DiagnosisRules.NONE, s);
        System.out.println("DiagnosisRulesTest: ok");
    }
}
