// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

/** The Apple Watch's launcher icon (SystemIcons): opens watchOS as its own system, not the companion window beside the iPhone. */
public final class SystemWatchActivity extends SystemEntry {
    @Override
    Device device() {
        return Device.WATCH;
    }
}
