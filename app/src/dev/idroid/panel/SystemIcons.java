// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

/**
 * A launcher icon for each system: one entry point (SystemEntry) per device, each declared
 * disabled in the manifest and turned on here for the systems that are installed, while the
 * setting is on. Off by default: the app's own icon opens the device the app is
 * (Device.selected), and an icon per system is for someone who keeps more than one and would
 * rather not go through the Device page each time.
 */
final class SystemIcons {

    /** One system's entry point: the activity in the manifest that opens it. */
    static final class Entry {
        final Device device;
        final String activity;

        Entry(Device device, String activity) {
            this.device = device;
            this.activity = activity;
        }

        ComponentName component(Context c) {
            return new ComponentName(c, activity);
        }
    }

    /** In the order the guide lists the devices (Device.listed). */
    static final Entry[] ENTRIES = {
            new Entry(Device.PHONE, "dev.idroid.panel.SystemPhoneActivity"),
            new Entry(Device.PAD, "dev.idroid.panel.SystemPadActivity"),
            new Entry(Device.MAC, "dev.idroid.panel.SystemMacActivity"),
            new Entry(Device.WATCH, "dev.idroid.panel.SystemWatchActivity"),
            new Entry(Device.TV, "dev.idroid.panel.SystemTvActivity"),
            new Entry(Device.HOMEVIEW, "dev.idroid.panel.SystemHomeViewActivity"),
    };

    private static final String PREFS = "panel";
    private static final String ENABLED = "system_icons";

    private SystemIcons() { }

    /** Whether the launcher shows an icon for each installed system. */
    static boolean on(Context c) {
        return prefs(c).getBoolean(ENABLED, false);
    }

    static void set(Context c, boolean on) {
        prefs(c).edit().putBoolean(ENABLED, on).apply();
        sync(c);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /**
     * Makes the launcher's list what the setting and the installed systems say: an icon for
     * each system that has its firmware, none for the rest and none while the setting is off.
     * The manifest declares them disabled, so a component this never touched is already right
     * and is left alone; Settings renders often, and only a change costs a write.
     */
    static void sync(Context c) {
        boolean on = on(c);
        PackageManager pm = c.getPackageManager();
        for (Entry entry : ENTRIES) {
            ComponentName component = entry.component(c);
            int now = pm.getComponentEnabledSetting(component);
            boolean wanted = on && entry.device.installed(c);
            if (wanted) {
                if (now != PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
                    pm.setComponentEnabledSetting(component,
                            PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
            } else if (now == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(component,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
            }
        }
    }
}
