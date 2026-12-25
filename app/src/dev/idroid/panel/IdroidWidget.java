// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import java.io.File;
import java.io.IOException;

/**
 * The home screen widget: which system the app is on, and whether it is running. Tapping it
 * opens the app.
 *
 * It cannot show the guest itself. A widget draws in the launcher's process from views of its
 * own, and the panel's frames go to the app's own surface, so the widget says what the app
 * knows before anything is drawn. That state is read when the widget updates: when the app
 * switches device (Device.select), when a boot starts (Kernel.boot) and when the app comes to
 * the front (MainActivity.onResume), plus the interval the launcher keeps.
 */
public final class IdroidWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, views(c));
    }

    /** Brings every widget of this app up to date; one binder call, so the places that call it need not ask first. */
    static void refresh(Context c) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        int[] ids = manager.getAppWidgetIds(new ComponentName(c, IdroidWidget.class));
        if (ids == null || ids.length == 0) return;
        RemoteViews views = views(c);
        for (int id : ids) manager.updateAppWidget(id, views);
    }

    private static RemoteViews views(Context c) {
        Device device = Device.current(c);
        boolean installed = device.installed(c);
        boolean running = installed && answers(c);
        RemoteViews views = new RemoteViews(c.getPackageName(), R.layout.idroid_widget);
        views.setTextViewText(R.id.widget_device, device.name);
        views.setTextViewText(R.id.widget_system, device.system + " " + device.version);
        views.setTextViewText(R.id.widget_state, c.getString(!installed ? R.string.widget_no_system
                : running ? R.string.widget_running : R.string.widget_stopped));
        views.setTextColor(R.id.widget_state, c.getColor(running ? R.color.ok : R.color.text_secondary));
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(c, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return views;
    }

    /**
     * Whether the selected system's panel answers, as Kernel.panelAnswers asks it, without
     * Kernel's native shortcut: a widget in a launcher's process should not load the panel's
     * library to read one bit.
     */
    private static boolean answers(Context c) {
        File socket = PanelLink.socketPath(c);
        if (!socket.exists()) return false;
        try {
            HostSocket.connect(socket).close();
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }
}
