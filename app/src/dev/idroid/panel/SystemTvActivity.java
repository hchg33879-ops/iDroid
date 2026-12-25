// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

/** The Apple TV's launcher icon (SystemIcons): opens tvOS. */
public final class SystemTvActivity extends SystemEntry {
    @Override
    Device device() {
        return Device.TV;
    }
}
