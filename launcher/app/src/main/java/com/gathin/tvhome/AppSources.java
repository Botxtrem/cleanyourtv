package com.gathin.tvhome;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The apps the home screen shows as tiles.
 *
 * On Android TV and Google TV a home screen shows the apps that declare
 * {@link Intent#CATEGORY_LEANBACK_LAUNCHER}: that is the TV app list, and it is what upstream ships.
 *
 * Fire OS (Amazon Fire TV) is different. It declares no leanback feature, and only a few apps use the
 * leanback category, so a leanback-only query leaves the grid empty or nearly so. There the plain
 * {@link Intent#CATEGORY_LAUNCHER} list is the real app list: the Amazon Appstore, Prime Video and the
 * device Settings among them. This house runs a Fire TV Stick 4K on Fire OS 5.1.1 (API 22), which
 * cannot hand its HOME slot to a third-party launcher either, so the launcher runs there as an
 * ordinary app opened from the Fire TV app row.
 *
 * The mode is read from {@code R.string.apps_source} (config.xml, and a theme may set the same key):
 * <ul>
 *   <li>{@code auto} - TV apps only on an Android TV, every app on Fire OS (see the note on the
 *       leanback feature below).</li>
 *   <li>{@code leanback} - only apps that declare the leanback category (upstream behaviour).</li>
 *   <li>{@code launcher} - only apps with the plain launcher category.</li>
 *   <li>{@code both} - the TV apps first, then every other app.</li>
 * </ul>
 *
 * The leanback feature is not enough to tell an Android TV from a Fire TV: Fire OS declares
 * {@code android.software.leanback} as well. What tells them apart is the stock Amazon home.
 */
final class AppSources {

    /** The activities the grid shows, in order. */
    final List<ResolveInfo> tiles;
    /** Packages that declare the leanback category: their tiles launch with it, so the app resumes. */
    final Set<String> leanbackPackages;
    /** True when the device is an Android TV / Google TV (it declares the leanback feature). */
    final boolean tv;

    private AppSources(List<ResolveInfo> tiles, Set<String> leanbackPackages, boolean tv) {
        this.tiles = Collections.unmodifiableList(tiles);
        this.leanbackPackages = Collections.unmodifiableSet(leanbackPackages);
        this.tv = tv;
    }

    static AppSources of(Context ctx) {
        return of(ctx, ctx.getString(R.string.apps_source));
    }

    static AppSources of(Context ctx, String mode) {
        PackageManager pm = ctx.getPackageManager();
        String self = ctx.getPackageName();
        // An Android TV declares the leanback feature and its apps use the leanback category. Fire OS
        // declares the leanback feature too, but its own app row is the plain launcher list and only a
        // few apps use the leanback category, so the stock Amazon home is what tells the two apart.
        boolean amazonTv = hasPackage(pm, "com.amazon.tv.launcher") || hasPackage(pm, "com.amazon.firehomestarter");
        boolean tv = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) && !amazonTv;
        String wanted = mode == null ? "auto" : mode.trim().toLowerCase(Locale.ROOT);
        if ("leanback".equals(wanted)) wanted = "leanback";
        else if ("launcher".equals(wanted)) wanted = "launcher";
        else if ("both".equals(wanted)) wanted = "both";
        else wanted = "auto";

        boolean wantLeanback;
        boolean wantLauncher;
        if ("leanback".equals(wanted)) {
            wantLeanback = true;
            wantLauncher = false;
        } else if ("launcher".equals(wanted)) {
            wantLeanback = false;
            wantLauncher = true;
        } else if ("both".equals(wanted)) {
            wantLeanback = true;
            wantLauncher = true;
        } else {
            // auto: a device that declares the leanback feature is an Android TV, so it keeps the TV
            // app list and nothing else. Anything else (Fire OS) shows every app: the plain launcher
            // list plus the TV apps it has, which declare the leanback category and would otherwise
            // be missing from the grid.
            wantLeanback = true;
            wantLauncher = !tv;
        }

        // The TV apps, and the packages that really declare the leanback category.
        List<ResolveInfo> leanback = query(pm, Intent.CATEGORY_LEANBACK_LAUNCHER);
        Set<String> leanbackPackages = new HashSet<>();
        for (ResolveInfo ri : leanback) {
            if (ri.activityInfo != null) leanbackPackages.add(ri.activityInfo.packageName);
        }
        if (wantLeanback && !wantLauncher) {
            return new AppSources(filter(leanback, self), leanbackPackages, tv);
        }
        if (!wantLeanback) {
            return new AppSources(filter(query(pm, Intent.CATEGORY_LAUNCHER), self), leanbackPackages, tv);
        }
        // Both: the TV app first (so a TV app keeps its leanback entry point), then the rest.
        Map<String, ResolveInfo> merged = new LinkedHashMap<>();
        for (ResolveInfo ri : leanback) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(self)) continue;
            if (!merged.containsKey(pkg)) merged.put(pkg, ri);
        }
        for (ResolveInfo ri : query(pm, Intent.CATEGORY_LAUNCHER)) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(self) || merged.containsKey(pkg)) continue;
            merged.put(pkg, ri);
        }
        return new AppSources(filter(new ArrayList<>(merged.values()), self), leanbackPackages, tv);
    }

    private static List<ResolveInfo> query(PackageManager pm, String category) {
        try {
            return pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0);
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /** Whether a package is installed. */
    private static boolean hasPackage(PackageManager pm, String pkg) {
        try {
            pm.getPackageInfo(pkg, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * The Android internals that are never a tile: the installer, the download manager, the files app,
     * the VPN dialog, the provisioning helpers, the setup wizard. They are apps the owner never opens
     * and a home screen that shows them looks broken. Amazon's own apps are left alone: the Appstore,
     * Prime Video and the device Settings belong on a Fire TV home.
     */
    private static final Set<String> NEVER_A_TILE = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "com.android.backupconfirm",
            "com.android.captiveportallogin",
            "com.android.certinstaller",
            "com.android.dreams",
            "com.android.documentsui",
            "com.android.gesture",
            "com.android.managedprovisioning",
            "com.android.one-timeinitializer",
            "com.android.packageinstaller",
            "com.android.pacprocessor",
            "com.android.phone",
            "com.android.providers.downloads",
            "com.android.providers.settings",
            "com.android.proxyhandler",
            "com.android.shell",
            "com.android.sharedstoragebackup",
            "com.android.vpndialogs",
            "com.android.wallpapercropper",
            "com.google.android.packageinstaller",
            "com.google.android.projection.gearhead",
            "com.amazon.tv.oobe",
            "com.amazon.tv.easyupgrade",
            "com.amazon.tv.forcedotaupdater.v2",
            "com.amazon.ftv.screensaver",
            "com.amazon.screensaver")));

    private static List<ResolveInfo> filter(List<ResolveInfo> list, String self) {
        List<ResolveInfo> out = new ArrayList<>(list.size());
        for (ResolveInfo ri : list) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(self)) continue;
            if (NEVER_A_TILE.contains(pkg)) continue;
            out.add(ri);
        }
        return out;
    }
}
