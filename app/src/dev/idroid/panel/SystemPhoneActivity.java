// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

/** The iPhone's launcher icon (SystemIcons): opens iOS, whichever device the app was. */
public final class SystemPhoneActivity extends SystemEntry {
    @Override
    Device device() {
        return Device.PHONE;
    }
}
