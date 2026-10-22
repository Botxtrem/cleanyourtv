package com.gathin.tvhome;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * The launcher's typeface (Outfit) on every Android version.
 *
 * The weights in res/font are plain TrueType files, built by tools/make-font-instances.py from the
 * variable font in tools/fonts. Android 8.0 (API 26) and newer read them straight from the resource;
 * before that the file is copied out of the APK once and read from there.
 */
final class Fonts {

    private static final Map<Integer, Typeface> CACHE = new HashMap<>();

    private Fonts() {
    }

    /**
     * @param fontId the font resource (R.font.outfit_medium, R.font.outfit_regular, ...)
     * @param mediumWeight true for the medium weight, false for the other ones
     */
    static Typeface of(Context ctx, int fontId, boolean mediumWeight) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                return ctx.getResources().getFont(fontId);
            } catch (Exception ignored) {
                // no font family there: fall through to the plain file
            }
        }
        return plain(ctx, fontId, mediumWeight);
    }

    /**
     * The TrueType file behind a font resource, for the Android versions without font families.
     * Typeface.createFromStream is Android 8.0 as well, so the file is written out once and read from
     * disk, which every Android version understands.
     */
    @SuppressLint("ResourceType")   // a font file is a file resource: openRawResource reads it fine
    private static synchronized Typeface plain(Context ctx, int fontId, boolean mediumWeight) {
        Typeface cached = CACHE.get(fontId);
        if (cached != null) return cached;
        Resources res = ctx.getResources();
        Typeface loaded = null;
        try {
            File file = new File(ctx.getCacheDir(), "outfit-" + fontId + ".ttf");
            if (!file.isFile() || file.length() == 0) {
                try (InputStream in = res.openRawResource(fontId);
                     FileOutputStream out = new FileOutputStream(file)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
                }
            }
            loaded = Typeface.createFromFile(file);
        } catch (Exception | OutOfMemoryError ignored) {
            // the system font is fine
        }
        if (loaded == null) loaded = Typeface.DEFAULT;
        CACHE.put(fontId, loaded);
        return loaded;
    }
}
