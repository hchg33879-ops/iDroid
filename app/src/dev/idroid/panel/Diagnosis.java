// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

/**
 * What most likely went wrong, said in a few lines from what the app already keeps: the
 * stored exit report (ExitReport), the GPU's probe and host logs, the installed firmware's
 * build (Device.installedBuild), Android's child-process limit (Setup) and the guest's own
 * app crashes (AppCrashes). DiagnosisRules decides which of them to name; this class reads
 * them and words the answer. Nothing is collected here that LogShare's archive does not
 * already hold, and the archive carries this text as diagnosis.txt.
 */
final class Diagnosis {
    private static final int TAIL = 64 * 1024;
    /** The GPU host's own words for a device it lost: reims-vgpu's and the driver's. */
    private static final String[] LOST = {"(rt-device-lost)", "ERROR_DEVICE_LOST", "VK_ERROR_DEVICE_LOST"};
    /** What the GPU check's log says a refused device is missing (Gpu.FLOOR and its older wording). */
    private static final String[] FLOOR = {"below the runtime floor", "below the runtime's floor"};

    private Diagnosis() { }

    /** The report: the likely cause, then what it is based on. Safe off the main thread. */
    static String text(Context c) {
        DiagnosisRules.Signals s = read(c);
        StringBuilder out = new StringBuilder(c.getString(R.string.diagnose_likely))
                .append(": ").append(headline(c, s, DiagnosisRules.cause(s)));
        out.append("\n\n").append(c.getString(R.string.diagnose_based));
        out.append('\n').append(c.getString(R.string.diagnose_firmware, firmware(c, s)));
        out.append('\n').append(c.getString(R.string.diagnose_limit, Setup.phantomSummary(c)));
        out.append('\n').append(c.getString(R.string.diagnose_gpu,
                Gpu.driverSummary(c, Device.current(c).home(c))));
        if (s.floorLacks != null) out.append('\n').append(c.getString(R.string.diagnose_probe, s.floorLacks));
        if (s.hostLost) out.append('\n').append(c.getString(R.string.diagnose_host, hostLine(c)));
        out.append('\n').append(s.failureRecorded
                ? c.getString(R.string.diagnose_exit, s.reportTime, s.reportSystem, s.reportVersion)
                : c.getString(R.string.diagnose_no_exit));
        String why = s.failureRecorded ? Kernel.why(c) : null;
        if (why != null) out.append('\n').append(c.getString(R.string.diagnose_why, why));
        out.append('\n').append(c.getString(R.string.diagnose_crashes, s.appCrashes));
        return out.toString();
    }

    private static String headline(Context c, DiagnosisRules.Signals s, int cause) {
        switch (cause) {
            case DiagnosisRules.NO_FIRMWARE:
                return c.getString(R.string.diagnose_no_firmware, s.system);
            case DiagnosisRules.STALE_REPORT:
                return c.getString(R.string.diagnose_stale, s.reportSystem, s.reportVersion,
                        s.version, s.system);
            case DiagnosisRules.PHANTOM_KILL:
                return c.getString(R.string.diagnose_phantom);
            case DiagnosisRules.LAUNCH_FAILED:
                return c.getString(R.string.diagnose_launch_failed);
            case DiagnosisRules.GPU_LOST:
                return c.getString(R.string.diagnose_gpu_lost, hostLine(c));
            case DiagnosisRules.GPU_FLOOR:
                return c.getString(R.string.diagnose_gpu_floor, s.floorLacks);
            case DiagnosisRules.ENDED:
                return c.getString(R.string.diagnose_ended,
                        c.getResources().getStringArray(R.array.exit_categories)[s.exitCategory],
                        s.exitCode, s.exitSeconds);
            case DiagnosisRules.FIRMWARE_MISMATCH:
                return c.getString(R.string.diagnose_mismatch, s.installedBuild, s.expectedBuild);
            case DiagnosisRules.APP_CRASHES:
                return c.getString(R.string.diagnose_app_crashes, s.appCrashes, s.crashApp, s.crashSignal);
            default:
                return c.getString(R.string.diagnose_none);
        }
    }

    private static String firmware(Context c, DiagnosisRules.Signals s) {
        if (!s.firmwareInstalled) return c.getString(R.string.diagnose_firmware_missing);
        return s.installedBuild == null ? c.getString(R.string.diagnose_firmware_unknown)
                : c.getString(R.string.diagnose_firmware_installed, s.installedBuild);
    }

    /** Everything the rules read, from the records this app already keeps. */
    static DiagnosisRules.Signals read(Context c) {
        DiagnosisRules.Signals s = new DiagnosisRules.Signals();
        Device device = Device.current(c);
        File home = device.home(c);
        s.sdk = Build.VERSION.SDK_INT;
        s.system = device.system;
        s.version = UpdateCheck.currentVersion(c);
        s.expectedBuild = device.build;
        s.installedBuild = device.installedBuild(c);
        s.firmwareInstalled = Kernel.hasFirmware(c);
        Setup.Phantom limit = Setup.phantom(c);
        s.phantomMonitorOn = limit == Setup.Phantom.ON || limit == Setup.Phantom.ADB;
        ExitReport.Record record = ExitReport.record(c);
        if (record != null && ExitReport.storedFailure(record.code)) {
            s.failureRecorded = true;
            s.reportSystem = record.system;
            s.reportVersion = record.version;
            s.reportTime = record.time;
            s.exitCode = record.code;
            s.exitSeconds = record.seconds;
            s.exitCategory = record.category;
        }
        s.hostLost = !lost(home).isEmpty();
        s.floorLacks = floorLacks(home);
        List<AppCrashes.Entry> crashes;
        try {
            crashes = AppCrashes.read(new File(home, "ikernel.log"));
        } catch (IOException | SecurityException | UnsupportedOperationException e) {
            crashes = Collections.emptyList();
        }
        for (AppCrashes.Entry e : crashes) s.appCrashes += e.count;
        if (!crashes.isEmpty()) {
            s.crashApp = crashes.get(0).process;
            s.crashSignal = crashes.get(0).signal;
        }
        return s;
    }

    /** The GPU host's last line that names a lost device, or "" when its log says nothing of it. */
    private static String lost(File home) {
        String all = tail(new File(home, "gpu-host.log"));
        String said = "";
        for (String line : all.split("\n")) {
            line = line.trim();
            for (String what : LOST) if (line.contains(what)) said = line;
        }
        return shorten(said, 200);
    }

    private static String hostLine(Context c) {
        return lost(Device.current(c).home(c));
    }

    /** What the GPU check said the device lacks, or null. The log can be an earlier version's. */
    private static String floorLacks(File home) {
        String all = tail(new File(home, "gpu-probe.log"));
        String said = null;
        for (String line : all.split("\n")) {
            line = line.trim();
            for (String what : FLOOR) {
                int at = line.indexOf(what);
                if (at < 0) continue;
                int lacks = line.indexOf("lacks", at);
                if (lacks >= 0) said = line.substring(lacks + "lacks".length()).trim();
            }
        }
        return said == null ? null : shorten(said, 160);
    }

    /** The last TAIL bytes of a log, or "" when it is missing or unreadable. */
    private static String tail(File log) {
        try (RandomAccessFile r = new RandomAccessFile(log, "r")) {
            long from = Math.max(0, r.length() - TAIL);
            byte[] b = new byte[(int) (r.length() - from)];
            r.seek(from);
            r.readFully(b);
            return new String(b, StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            return "";
        }
    }

    private static String shorten(String line, int limit) {
        return line.length() > limit ? line.substring(0, limit - 1) + "…" : line;
    }
}
