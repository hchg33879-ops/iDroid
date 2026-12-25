// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

/**
 * Which of the causes this app can tell apart a report should name first. Its signals are
 * what the app already records: the stored exit report (ExitReport), the GPU's own logs,
 * the installed firmware's build (Device.installedBuild), Android's child-process limit
 * (Setup) and the guest's app crashes (AppCrashes). Nothing here reads a file or a device,
 * so the choice can be tested without one (tests/android/DiagnosisRulesTest.java).
 */
final class DiagnosisRules {
    /** In the order they are looked for: the first that applies is the likely cause. */
    static final int NONE = 0, NO_FIRMWARE = 1, STALE_REPORT = 2, PHANTOM_KILL = 3,
            LAUNCH_FAILED = 4, GPU_LOST = 5, GPU_FLOOR = 6, ENDED = 7, FIRMWARE_MISMATCH = 8,
            APP_CRASHES = 9;

    /** What the rules read. Plain values, filled by Diagnosis from the records. */
    static final class Signals {
        int sdk;
        /** The system that runs now, and this install's version. */
        String system, version;
        boolean firmwareInstalled;
        /** The build the installed root says it is, and the one this version prepares. */
        String installedBuild, expectedBuild;
        /** Whether ExitReport kept an unexpected end, and which install recorded it. */
        boolean failureRecorded;
        String reportSystem, reportVersion, reportTime;
        int exitCode;
        int exitCategory;
        long exitSeconds;
        boolean phantomMonitorOn;
        /** The GPU host's log names a lost device. */
        boolean hostLost;
        /** What the GPU check said the device lacks, or null when it said nothing. */
        String floorLacks;
        int appCrashes;
        String crashApp, crashSignal;
    }

    private DiagnosisRules() { }

    static int cause(Signals s) {
        // Nothing to start at all: the firmware is the first thing to look at.
        if (!s.firmwareInstalled) return NO_FIRMWARE;
        // A report from another version or system is a lead, not this boot's cause.
        if (s.failureRecorded && (!same(s.reportVersion, s.version) || !same(s.reportSystem, s.system)))
            return STALE_REPORT;
        // Android 12+ ends an app's children beyond 32: a SIGKILL with the monitor on.
        if (s.failureRecorded && s.exitCode == ExitSummary.SIGKILL_STATUS && s.sdk >= 31
                && s.phantomMonitorOn) return PHANTOM_KILL;
        // A stored zero records a failure to launch the kernel, not a child's zero status.
        if (s.failureRecorded && s.exitCode == 0) return LAUNCH_FAILED;
        if (s.hostLost) return GPU_LOST;
        if (s.floorLacks != null) return GPU_FLOOR;
        if (s.failureRecorded) return ENDED;
        // Nothing failed: a root another version prepared is then what is left to say.
        if (s.installedBuild != null && s.expectedBuild != null
                && !s.installedBuild.equals(s.expectedBuild)) return FIRMWARE_MISMATCH;
        if (s.appCrashes > 0) return APP_CRASHES;
        return NONE;
    }

    private static boolean same(String a, String b) {
        return a != null && b != null && a.equals(b);
    }
}
