// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

import android.content.Context;
import android.os.StatFs;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * What the systems take on the storage, measured for Settings' storage page: each device's
 * installed root, the firmware it downloaded, an installation that stopped before it replaced
 * the root (FirmwareStaging), and what a deletion moved aside (Kernel.trash).
 *
 * The sizes are walked from the trees themselves. Nothing records them as they are written,
 * and a system that grew inside the guest changes without the app hearing of it. A walk over
 * gigabytes of small files takes a while on a phone, so callers run it off the main thread.
 */
final class StorageUse {
    /** One device's share of the storage. */
    static final class Use {
        final Device device;
        /** Whether its system is installed: its root is one that boots. */
        boolean installed;
        /** The installed root, with the guest's apps and data on it. */
        long root;
        /** The firmware it downloaded, kept so that an install does not download it again. */
        long download;
        /** An installation that stopped before it replaced the root. */
        long unfinished;

        Use(Device device) {
            this.device = device;
        }

        long total() {
            return root + download + unfinished;
        }

        /** Whether anything of this device is on the storage at all. */
        boolean any() {
            return root > 0 || download > 0 || unfinished > 0;
        }
    }

    private StorageUse() {
    }

    /** Every device with something on the storage, in the order the guide lists them. */
    static List<Use> devices(Context c) {
        List<Use> all = new ArrayList<>();
        for (Device d : Device.listed()) {
            File home = d.homePath(c);
            Use use = new Use(d);
            use.installed = d.installed(c);
            if (use.installed) use.root = size(new File(home, "root"));
            use.download = size(new File(home, "firmware"));
            use.unfinished = size(FirmwareStaging.dir(home));
            if (use.any()) all.add(use);
        }
        return all;
    }

    /** What a deletion moved aside and has not deleted yet. */
    static long trash(Context c) {
        return size(Kernel.trash(c));
    }

    /**
     * The bytes a tree holds. A symbolic link counts as nothing and is not followed: a guest
     * root links out of itself, and following one would count another tree's bytes twice.
     */
    static long size(File tree) {
        if (tree == null) return 0;
        try {
            if (java.nio.file.Files.isSymbolicLink(tree.toPath())) return 0;
        } catch (RuntimeException e) {
            return 0;
        }
        File[] children = tree.listFiles();
        if (children == null) return tree.isFile() ? tree.length() : 0;
        long bytes = 0;
        for (File child : children) bytes += size(child);
        return bytes;
    }

    /** The storage the app's files are on, in all. */
    static long total(Context c) {
        return new StatFs(Kernel.home(c).getPath()).getTotalBytes();
    }

    /** Discards an installation that never finished, leaving the installed system as it is. */
    static boolean discardUnfinished(Context c, Device d) {
        try {
            FirmwareStaging.clear(d.homePath(c));
            return true;
        } catch (java.io.IOException | RuntimeException e) {
            android.util.Log.w("iDroid", "cannot discard the unfinished installation of " + d.name, e);
            return false;
        }
    }

    /** Deletes a device's downloaded firmware; the installed system stays as it is. */
    static boolean deleteDownload(Context c, Device d) {
        return FirmwareInstall.deleteTree(new File(d.homePath(c), "firmware"));
    }
}
