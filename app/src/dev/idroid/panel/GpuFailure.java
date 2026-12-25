// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The GPU's host ending while iOS still runs: a driver that loses the device (Mali's
 * ERROR_DEVICE_LOST among them), a GPU the system took away under memory pressure, a host the
 * system killed. The panel then stops changing with nothing said, and what the user sees reads
 * as iDroid being broken. Gpu records it here as the host ends, with the driver's own last
 * words; MainActivity shows it once it is back in front, and a notification says it happened
 * even when the user is elsewhere. SafeModeNotice has the same shape, for a file the guest
 * writes itself.
 */
final class GpuFailure {
    static final String NAME = "gpu-failure.txt";
    private static final String CHANNEL = "gpu";
    private static final int NOTIFICATION = 4;

    private GpuFailure() { }

    private static File file(Context c) {
        return new File(Kernel.home(c), NAME);
    }

    /** Removes a report left from an earlier boot, before a fresh system starts. */
    static synchronized void forget(Context c) {
        file(c).delete();
        NotificationManager nm = c.getApplicationContext().getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(NOTIFICATION);
    }

    /**
     * Keeps the host's end for the next time the app is in front: the status it ended with,
     * the driver that was drawing, and what its log said last. Off the main thread (Gpu's
     * watcher), and never while a report of the same kind is still waiting to be read.
     */
    static synchronized void record(Context c, int status, String driver, String detail) {
        String text = status + "\n" + driver + "\n" + detail;
        try {
            Files.write(file(c).toPath(), text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            android.util.Log.w("iDroid", "cannot record the GPU host ending", e);
        }
    }

    /** Reads and consumes a report if there is one, then says it: a notification and a dialog. */
    static synchronized void checkAndShow(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        File f = file(activity);
        if (!f.isFile()) return;
        String[] lines;
        try {
            lines = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).split("\n", 3);
        } catch (IOException | RuntimeException e) {
            f.delete();
            return;
        }
        // Consumed once, so a later resume does not say it again.
        if (!f.delete() && f.exists()) return;
        if (lines.length < 3) return;
        int status;
        try {
            status = Integer.parseInt(lines[0].trim());
        } catch (NumberFormatException e) {
            return;
        }
        final Context app = activity.getApplicationContext();
        final String title = app.getString(R.string.gpu_stopped_title);
        final String detail = lines[2].trim();
        final String message = app.getString(R.string.gpu_stopped_body, status,
                detail.isEmpty() ? app.getString(R.string.gpu_stopped_no_detail) : detail);
        postNotification(app, title, message);
        activity.runOnUiThread(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            Dialogs.builder(activity)
                    .setTitle(title)
                    .setMessage(message)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.gpu_stopped_share,
                            (dialog, which) -> LogShare.shareSummary(activity, title + "\n" + message))
                    .show();
        });
    }

    private static void postNotification(Context app, String title, String message) {
        if (Build.VERSION.SDK_INT >= 33
                && app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        NotificationManager nm = app.getApplicationContext().getSystemService(NotificationManager.class);
        if (nm == null) return;
        nm.createNotificationChannel(new NotificationChannel(
                CHANNEL, app.getString(R.string.gpu_stopped_channel),
                NotificationManager.IMPORTANCE_HIGH));

        PendingIntent open = PendingIntent.getActivity(
                app, 4,
                new Intent(app, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE);

        Notification n = new Notification.Builder(app, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(title)
                .setContentText(app.getString(R.string.gpu_stopped_short))
                .setStyle(new Notification.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .setContentIntent(open)
                .build();
        nm.notify(NOTIFICATION, n);
    }
}
