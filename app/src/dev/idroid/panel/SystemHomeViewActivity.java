// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

/** The HomeView's launcher icon (SystemIcons): opens HomeView. */
public final class SystemHomeViewActivity extends SystemEntry {
    @Override
    Device device() {
        return Device.HOMEVIEW;
    }
}
