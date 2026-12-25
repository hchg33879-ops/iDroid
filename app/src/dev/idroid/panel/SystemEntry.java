// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * A system's launcher icon (SystemIcons): the icon the user tapped is the system this opens.
 * The app runs one device at a time (Device), so opening another one is a switch: what runs is
 * powered off first and the app opens again as the other, as Settings' Device page does. An
 * icon tapped while nothing runs goes straight there; while a system does run it asks first,
 * since the switch turns that one off.
 */
public abstract class SystemEntry extends Activity {

    /** The device this entry point opens. */
    abstract Device device();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final Device target = device();
        if (target == Device.current(this)) {  // the app is this device already: just open it
            open(false);
            return;
        }
        if (DownloadService.running() || Installer.busy()) {  // the running device's, not this one's
            Toast.makeText(this, R.string.settings_device_busy, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        if (!Kernel.panelAnswers(this) && !Kernel.companionRunning(this)) {  // nothing to turn off
            switchTo(target);
            return;
        }
        Dialogs.builder(this)
                .setTitle(getString(R.string.settings_device_switch, target.name))
                .setMessage(Kernel.companionRunning(this)
                        ? getString(R.string.companion_switch)
                        : getString(R.string.settings_device_switch_detail, Device.current(this).name))
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> finish())
                .setPositiveButton(android.R.string.ok, (dialog, which) -> switchTo(target))
                .setOnCancelListener(dialog -> finish())
                .show();
    }

    /** Powers off what runs and opens the app as the other device. */
    private void switchTo(final Device target) {
        setContentView(opening(target));
        new Thread(() -> {
            Kernel.switchTo(getApplicationContext(), target);
            runOnUiThread(() -> open(true));
        }, "system icon").start();
    }

    /** The app, as the device it is now; with the task cleared after a switch. */
    private void open(boolean switched) {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | (switched ? Intent.FLAG_ACTIVITY_CLEAR_TASK : 0)));
        finish();
    }

    /** What the switch shows meanwhile: a boot's black, its spinner and what is opening. */
    private View opening(Device target) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        ProgressBar spinner = new ProgressBar(this);
        box.addView(spinner, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView text = new TextView(this);
        text.setText(getString(R.string.system_icon_opening, target.name));
        text.setTextColor(0xfff5f5f7);
        text.setTextSize(15);
        text.setGravity(Gravity.CENTER);
        float dp = getResources().getDisplayMetrics().density;
        text.setPadding(0, Math.round(16 * dp), 0, 0);
        box.addView(text);
        FrameLayout all = new FrameLayout(this);
        all.setBackgroundColor(Color.BLACK);
        all.addView(box, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return all;
    }
}
