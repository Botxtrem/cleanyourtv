package com.gathin.tvhome;

import android.content.Context;
import android.os.Build;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

/**
 * The launcher's typeface on the Android versions without font families.
 *
 * The weights in res/font are plain TrueType files, which every Android version can read, but the
 * framework cannot pick a font resource from a layout attribute before Android 8.0: there
 * {@code android:fontFamily="@font/outfit_medium"} is read as the name of a system family, and the
 * view quietly falls back to the default typeface.
 *
 * So on those versions the typeface is set while the layout is inflated: the factory creates each view
 * itself, reads the font family the layout asked for and applies the matching file. On Android 8.0 and
 * newer nothing is installed and the layouts work as they always did.
 */
final class Outfit {

    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";

    private Outfit() {
    }

    /** Installs the factory on the context's inflater. Android 8.0 and newer need nothing. */
    static void install(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) return;
        final LayoutInflater inflater = LayoutInflater.from(ctx);
        try {
            inflater.setFactory2(new LayoutInflater.Factory2() {
                @Override
                public View onCreateView(String name, Context context, AttributeSet attrs) {
                    return null;   // the inflater's own path creates the view
                }

                @Override
                public View onCreateView(View parent, String name, Context context, AttributeSet attrs) {
                    View view = create(context, name, attrs);
                    if (view == null) return null;   // the inflater's own path creates it
                    if (view instanceof TextView) apply((TextView) view, attrs, context);
                    return view;
                }
            });
        } catch (IllegalStateException alreadySet) {
            // The context's inflater already has a factory (the dream is attached more than once).
        }
    }

    /** The view the layout names, created the way the inflater would create it. */
    private static View create(Context ctx, String name, AttributeSet attrs) {
        try {
            Class<?> type = Class.forName(name);
            return (View) type.getConstructor(Context.class, AttributeSet.class).newInstance(ctx, attrs);
        } catch (Throwable notStandard) {
            return null;   // the inflater's own path knows more views than this does
        }
    }

    /** The typeface the layout asked for, or none when the view uses the system font. */
    private static void apply(TextView view, AttributeSet attrs, Context ctx) {
        int font = fontFor(attrs == null ? null : attrs.getAttributeValue(ANDROID_NS, "fontFamily"));
        if (font == 0) return;
        view.setTypeface(Fonts.of(ctx, font, font == R.font.outfit_medium));
    }

    /** The font resource behind a font family attribute ("@font/outfit_medium", "…:font/outfit_light"). */
    private static int fontFor(String value) {
        if (value == null) return 0;
        if (value.contains("outfit_extralight")) return R.font.outfit_extralight;
        if (value.contains("outfit_light")) return R.font.outfit_light;
        if (value.contains("outfit_medium")) return R.font.outfit_medium;
        if (value.contains("outfit_regular")) return R.font.outfit_regular;
        if (value.contains("outfit")) return R.font.outfit_regular;
        return 0;
    }
}
