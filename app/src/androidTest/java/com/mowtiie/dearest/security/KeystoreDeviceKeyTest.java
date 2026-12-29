package com.mowtiie.dearest.security;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.security.GeneralSecurityException;
import java.util.Arrays;

/** The real Android Keystore, under an alias of its own so the journal's key is never touched. */
@RunWith(AndroidJUnit4.class)
public class KeystoreDeviceKeyTest {

    private final KeystoreDeviceKey deviceKey = new KeystoreDeviceKey("dearest_device_key_test");

    @After
    public void tearDown() {
        deviceKey.delete();
    }

    @Test
    public void unwrapReturnsWhatWasWrapped() throws Exception {
        byte[] databaseKey = CryptoPrimitives.randomBytes(32);

        byte[] wrapped = deviceKey.wrap(databaseKey);

        assertFalse(Arrays.equals(databaseKey, Arrays.copyOfRange(wrapped, 12, 44)));
        assertArrayEquals(databaseKey, deviceKey.unwrap(wrapped));
    }

    @Test
    public void aDeletedKeyCannotUnwrap() throws Exception {
        byte[] wrapped = deviceKey.wrap(CryptoPrimitives.randomBytes(32));
        deviceKey.delete();

        try {
            deviceKey.unwrap(wrapped);
            fail("expected a deleted key to be unusable");
        } catch (GeneralSecurityException expected) {
            // no key
        }
    }
}
