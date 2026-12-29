package com.mowtiie.dearest.display;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class DisplayPrefsTest {

    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        stored().edit().clear().commit();
    }

    private android.content.SharedPreferences stored() {
        return context.getSharedPreferences("dearest_display", Context.MODE_PRIVATE);
    }

    @Test
    public void thePrivacyScreenIsOnForANewInstall() {
        assertTrue(new DisplayPrefs(context).isPrivacyScreenEnabled());
    }

    @Test
    public void someoneWhoHadAllowedScreenshotsKeepsThemAllowed() {
        stored().edit().putBoolean("allow_screenshots", true).commit();

        assertFalse(new DisplayPrefs(context).isPrivacyScreenEnabled());
    }

    @Test
    public void turningOnlyTheOldCoverOffDoesNotAllowScreenshots() {
        stored().edit().putBoolean("privacy_screen", false).commit();

        assertTrue(new DisplayPrefs(context).isPrivacyScreenEnabled());
    }

    @Test
    public void theNewChoiceWinsOverTheOldOne() {
        stored().edit().putBoolean("allow_screenshots", true).commit();
        DisplayPrefs prefs = new DisplayPrefs(context);

        prefs.setPrivacyScreenEnabled(true);

        assertTrue(new DisplayPrefs(context).isPrivacyScreenEnabled());
    }
}
