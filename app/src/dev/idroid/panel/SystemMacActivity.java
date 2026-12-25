// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

/** The Mac's launcher icon (SystemIcons): opens macOS. */
public final class SystemMacActivity extends SystemEntry {
    @Override
    Device device() {
        return Device.MAC;
    }
}
