package com.seel.widget.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SeelClientKeyStorageTest {

    private Context context;
    private SharedPreferences prefs;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().clear().commit();
        SeelClient.getInstance().reset();
    }

    @After
    public void tearDown() {
        SeelClient.getInstance().reset();
    }

    @Test
    public void configureKeepsKeyInMemoryOnly() {
        SeelClient.getInstance().configure(context, "sk_test_secret", SeelEnvironment.DEVELOPMENT, null);

        assertEquals("sk_test_secret", SeelClient.getInstance().getApiKey());
        assertTrue(SeelClient.getInstance().isConfigured());
        assertFalse("API key must not be written to SharedPreferences", prefs.contains(Constants.KEY_API_KEY));
        assertFalse(prefs.getAll().containsValue("sk_test_secret"));
    }

    @Test
    public void configurePurgesKeyLeftOnDiskByOlderSdkVersions() {
        prefs.edit().putString(Constants.KEY_API_KEY, "sk_left_by_1_1_0").commit();

        SeelClient.getInstance().configure(context, "sk_new", SeelEnvironment.PRODUCTION, null);

        assertFalse(prefs.contains(Constants.KEY_API_KEY));
    }

    @Test
    public void configureStillPersistsNonSecretSettings() {
        SeelClient.getInstance().configure(context, "sk_test", SeelEnvironment.DEVELOPMENT, null);

        assertEquals(SeelEnvironment.DEVELOPMENT.name(), prefs.getString(Constants.KEY_ENVIRONMENT, null));
    }

    @Test
    public void loadConfigurationNeverRestoresKeyFromDisk() {
        prefs.edit()
                .putString(Constants.KEY_API_KEY, "sk_left_by_1_1_0")
                .putString(Constants.KEY_ENVIRONMENT, SeelEnvironment.DEVELOPMENT.name())
                .commit();

        SeelClient.getInstance().loadConfiguration(context);

        assertNull(SeelClient.getInstance().getApiKey());
        assertFalse(SeelClient.getInstance().isConfigured());
        assertEquals(SeelEnvironment.DEVELOPMENT, SeelClient.getInstance().getEnvironment());
        assertFalse(prefs.contains(Constants.KEY_API_KEY));
    }

    @Test
    public void loadConfigurationKeepsKeyAlreadyConfiguredInThisProcess() {
        SeelClient.getInstance().configure(context, "sk_live_process", SeelEnvironment.PRODUCTION, null);

        SeelClient.getInstance().loadConfiguration(context);

        assertEquals("sk_live_process", SeelClient.getInstance().getApiKey());
        assertTrue(SeelClient.getInstance().isConfigured());
    }
}
