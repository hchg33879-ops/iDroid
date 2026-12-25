// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

/** The iPad's launcher icon (SystemIcons): opens iPadOS. */
public final class SystemPadActivity extends SystemEntry {
    @Override
    Device device() {
        return Device.PAD;
    }
}
