package com.mowtiie.dearest.display;

import android.content.Context;
import android.content.SharedPreferences;

public class DisplayPrefs {

    private static final String PREFS = "dearest_display";

    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_CONTRAST = "contrast";
    private static final String KEY_DYNAMIC_COLOR = "dynamic_color";
    private static final String KEY_PRIVACY_SCREEN = "screen_protection";
    private static final String KEY_ALLOW_SCREENSHOTS_1_0 = "allow_screenshots";

    private static final String KEY_PASSPHRASE_CARD_DISMISSED = "passphrase_card_dismissed";
    private static final String KEY_SORT = "sort_";

    public static final String THEME_SYSTEM = "system";
    public static final String THEME_LIGHT  = "light";
    public static final String THEME_DARK   = "dark";

    public static final String CONTRAST_STANDARD = "standard";
    public static final String CONTRAST_MEDIUM   = "medium";
    public static final String CONTRAST_HIGH     = "high";

    private final SharedPreferences prefs;

    public DisplayPrefs(Context context) {
        prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public String getThemeMode() {
        return prefs.getString(KEY_THEME_MODE, THEME_SYSTEM);
    }

    public void setThemeMode(String mode) {
        prefs.edit().putString(KEY_THEME_MODE, mode).apply();
    }

    public String getContrast() {
        return prefs.getString(KEY_CONTRAST, CONTRAST_STANDARD);
    }

    public void setContrast(String contrast) {
        prefs.edit().putString(KEY_CONTRAST, contrast).apply();
    }

    public boolean isDynamicColorEnabled() {
        return prefs.getBoolean(KEY_DYNAMIC_COLOR, false);
    }

    public void setDynamicColorEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply();
    }

    /**
     * Whether the journal is kept out of screenshots, recordings and the app switcher. Until it is
     * chosen here, it follows the "Allow screenshots" switch of 1.0: off only for those who had
     * allowed them.
     */
    public boolean isPrivacyScreenEnabled() {
        return prefs.getBoolean(KEY_PRIVACY_SCREEN, !prefs.getBoolean(KEY_ALLOW_SCREENSHOTS_1_0, false));
    }

    public void setPrivacyScreenEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_PRIVACY_SCREEN, enabled).apply();
    }

    /** The order last chosen on a page, or null if none was. */
    public String getSort(String page) {
        return prefs.getString(KEY_SORT + page, null);
    }

    public void setSort(String page, String order) {
        prefs.edit().putString(KEY_SORT + page, order).apply();
    }

    public boolean isPassphraseCardDismissed() {
        return prefs.getBoolean(KEY_PASSPHRASE_CARD_DISMISSED, false);
    }

    public void dismissPassphraseCard() {
        prefs.edit().putBoolean(KEY_PASSPHRASE_CARD_DISMISSED, true).apply();
    }
}
