package com.mowtiie.dearest.security;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.security.GeneralSecurityException;
import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
public class KeyManagerTest {

    private KeyManager keys;
    private FakeDeviceKey deviceKey;
    private SharedPreferences prefs;

    @Before
    public void setUp() {
        prefs = ApplicationProvider.getApplicationContext()
                .getSharedPreferences(KeyStorage.PREFS_NAME, Context.MODE_PRIVATE);
        deviceKey = new FakeDeviceKey();
        keys = new KeyManager(new KeyStorage(prefs), deviceKey);
    }

    /** A new journal with a passphrase. */
    private void setup(char[] passphrase) {
        keys.setupWithoutPassphrase();
        keys.setPassphrase(passphrase);
    }

    /** Stands in for the Android Keystore, and can be made to fail the way it does. */
    private static final class FakeDeviceKey implements DeviceKey {
        byte[] key;
        boolean wrapFails;
        boolean unwrapFails;

        @Override
        public byte[] wrap(byte[] databaseKey) throws GeneralSecurityException {
            if (wrapFails) throw new GeneralSecurityException("no Keystore");
            key = CryptoPrimitives.randomBytes(32);
            return CryptoPrimitives.aesGcmEncrypt(key, databaseKey);
        }

        @Override
        public byte[] unwrap(byte[] wrapped) throws GeneralSecurityException {
            if (unwrapFails || key == null) throw new GeneralSecurityException("no Keystore");
            return CryptoPrimitives.aesGcmDecrypt(key, wrapped);
        }

        @Override
        public void delete() {
            key = null;
        }
    }

    private static char[] pw(String s) {
        return s.toCharArray();
    }

    @Test
    public void setupUnlocksAndWipesPassphrase() {
        char[] passphrase = pw("first passphrase");
        assertFalse(keys.isInitialized());
        setup(passphrase);
        assertTrue(keys.isInitialized());
        assertTrue(keys.isUnlocked());
        assertArrayEquals(new char[passphrase.length], passphrase);
    }

    @Test
    public void lockZeroesKeyAndUnlockRestoresSameKey() {
        setup(pw("first passphrase"));
        byte[] original = keys.getDatabaseKey();
        keys.lock();
        assertFalse(keys.isUnlocked());

        assertTrue(keys.unlock(pw("first passphrase")));
        assertArrayEquals(original, keys.getDatabaseKey());
    }

    @Test
    public void wrongPassphraseDoesNotUnlock() {
        setup(pw("first passphrase"));
        keys.lock();
        assertFalse(keys.unlock(pw("not the passphrase")));
        assertFalse(keys.isUnlocked());
    }

    @Test(expected = KeyManagerException.class)
    public void lockedManagerRefusesToReturnKey() {
        setup(pw("first passphrase"));
        keys.lock();
        keys.getDatabaseKey();
    }

    @Test
    public void changePassphraseRewrapsSameDek() {
        setup(pw("first passphrase"));
        byte[] dek = keys.getDatabaseKey();

        assertTrue(keys.changePassphrase(pw("first passphrase"), pw("second passphrase")));
        keys.lock();

        assertFalse(keys.unlock(pw("first passphrase")));
        assertTrue(keys.unlock(pw("second passphrase")));
        assertArrayEquals("database key must not change with the passphrase", dek, keys.getDatabaseKey());
    }

    @Test
    public void changePassphraseRejectsWrongCurrentPassphrase() {
        setup(pw("first passphrase"));
        assertFalse(keys.changePassphrase(pw("bad guess"), pw("second passphrase")));
        keys.lock();
        assertTrue(keys.unlock(pw("first passphrase")));
    }

    @Test
    public void everyVaultGetsAFreshKey() {
        setup(pw("first passphrase"));
        byte[] first = keys.getDatabaseKey();
        keys.resetVault();
        setup(pw("first passphrase"));
        assertFalse(Arrays.equals(first, keys.getDatabaseKey()));
    }

    @Test(expected = KeyManagerException.class)
    public void setupTwiceIsRejected() {
        keys.setupWithoutPassphrase();
        keys.setupWithoutPassphrase();
    }

    // ---- Key arrays are wiped, not just dropped ----------------------------------------------

    /** The manager's own key array (not a clone), to check what happens to it. */
    private byte[] heldKey() throws Exception {
        java.lang.reflect.Field field = KeyManager.class.getDeclaredField("dek");
        field.setAccessible(true);
        return (byte[]) field.get(keys);
    }

    private static void assertWiped(byte[] array) {
        assertArrayEquals(new byte[array.length], array);
    }

    @Test
    public void lockWipesTheHeldKeyArray() throws Exception {
        setup(pw("first passphrase"));
        byte[] held = heldKey();

        keys.lock();

        assertWiped(held);
    }

    @Test
    public void changingThePassphraseWipesTheReplacedKeyAndKeepsTheKey() throws Exception {
        setup(pw("first passphrase"));
        byte[] before = heldKey();
        byte[] keyValue = keys.getDatabaseKey();

        assertTrue(keys.changePassphrase(pw("first passphrase"), pw("second passphrase")));

        assertWiped(before);
        assertArrayEquals(keyValue, keys.getDatabaseKey());
    }

    @Test
    public void aWrongCurrentPassphraseWipesBothPassphrasesAndLeavesTheKeyAlone() throws Exception {
        setup(pw("first passphrase"));
        byte[] held = heldKey();
        byte[] keyValue = keys.getDatabaseKey();
        char[] current = pw("not the passphrase");
        char[] next = pw("brand new passphrase");

        assertFalse(keys.changePassphrase(current, next));

        assertArrayEquals(new char[current.length], current);
        assertArrayEquals(new char[next.length], next);
        assertArrayEquals(keyValue, held);
    }

    @Test
    public void aFailedUnlockWhileUnlockedWipesTheHeldKey() throws Exception {
        setup(pw("first passphrase"));
        byte[] held = heldKey();

        assertFalse(keys.unlock(pw("not the passphrase")));

        assertWiped(held);
        assertFalse(keys.isUnlocked());
    }

    @Test
    public void unlockingWithABiometricKeyWipesTheOneItReplaces() throws Exception {
        setup(pw("first passphrase"));
        byte[] held = heldKey();

        keys.unlockWithDek(new byte[32]);

        assertWiped(held);
        assertTrue(keys.isUnlocked());
    }

    @Test
    public void aRejectedSecondPassphraseIsStillWiped() {
        setup(pw("first passphrase"));
        char[] again = pw("another passphrase");

        try {
            keys.setPassphrase(again);
            fail("expected a second passphrase to be rejected");
        } catch (KeyManagerException expected) {
            // rejected
        }

        assertArrayEquals(new char[again.length], again);
    }

    // ---- Without a passphrase -----------------------------------------------------------------

    @Test
    public void aJournalWithoutAPassphraseReopensWithTheSameKey() {
        keys.setupWithoutPassphrase();
        assertTrue(keys.isInitialized());
        assertFalse(keys.hasPassphrase());
        byte[] original = keys.getDatabaseKey();
        keys.lock();

        assertTrue(keys.unlockWithDeviceKey());

        assertArrayEquals(original, keys.getDatabaseKey());
    }

    @Test
    public void aFailingDeviceKeyChangesNothingAndCanBeRetried() {
        keys.setupWithoutPassphrase();
        byte[] original = keys.getDatabaseKey();
        keys.lock();

        deviceKey.unwrapFails = true;
        assertFalse(keys.unlockWithDeviceKey());
        assertFalse(keys.isUnlocked());
        assertTrue(keys.isInitialized());

        deviceKey.unwrapFails = false;
        assertTrue(keys.unlockWithDeviceKey());
        assertArrayEquals(original, keys.getDatabaseKey());
    }

    @Test(expected = KeyManagerException.class)
    public void aLostDeviceKeyNeverLetsANewKeyReplaceTheJournal() {
        keys.setupWithoutPassphrase();
        keys.lock();
        deviceKey.delete();
        assertFalse(keys.unlockWithDeviceKey());

        keys.setupWithoutPassphrase();
    }

    @Test
    public void setupWithoutAWorkingDeviceKeyStoresNothing() {
        deviceKey.wrapFails = true;
        try {
            keys.setupWithoutPassphrase();
            fail("expected setup to fail");
        } catch (KeyManagerException expected) {
            // rejected
        }
        assertFalse(keys.isInitialized());
        assertFalse(keys.isUnlocked());
    }

    @Test
    public void settingAPassphraseKeepsTheKeyAndDropsTheDeviceKey() {
        keys.setupWithoutPassphrase();
        byte[] original = keys.getDatabaseKey();
        char[] passphrase = pw("first passphrase");

        keys.setPassphrase(passphrase);

        assertArrayEquals(new char[passphrase.length], passphrase);
        assertTrue(keys.hasPassphrase());
        assertNull(deviceKey.key);
        keys.lock();
        assertTrue(keys.unlock(pw("first passphrase")));
        assertArrayEquals(original, keys.getDatabaseKey());
    }

    @Test(expected = KeyManagerException.class)
    public void theDeviceKeyCannotOpenAJournalWithAPassphrase() {
        setup(pw("first passphrase"));
        keys.lock();
        keys.unlockWithDeviceKey();
    }

    @Test
    public void removingThePassphraseKeepsTheKey() {
        setup(pw("first passphrase"));
        byte[] original = keys.getDatabaseKey();
        char[] current = pw("first passphrase");

        assertTrue(keys.removePassphrase(current));

        assertArrayEquals(new char[current.length], current);
        assertFalse(keys.hasPassphrase());
        keys.lock();
        assertTrue(keys.unlockWithDeviceKey());
        assertArrayEquals(original, keys.getDatabaseKey());
    }

    @Test
    public void aWrongPassphraseCannotRemoveIt() {
        setup(pw("first passphrase"));

        assertFalse(keys.removePassphrase(pw("bad guess")));

        assertTrue(keys.hasPassphrase());
        keys.lock();
        assertTrue(keys.unlock(pw("first passphrase")));
    }

    @Test
    public void thePassphraseStaysIfTheDeviceKeyFails() {
        setup(pw("first passphrase"));
        deviceKey.unwrapFails = true;
        char[] current = pw("first passphrase");

        try {
            keys.removePassphrase(current);
            fail("expected removal to fail");
        } catch (KeyManagerException expected) {
            // rejected
        }

        assertArrayEquals(new char[current.length], current);
        assertTrue(keys.hasPassphrase());
        keys.lock();
        assertTrue(keys.unlock(pw("first passphrase")));
    }

    @Test
    public void aFailedWriteKeepsTheOldVault() {
        keys.setupWithoutPassphrase();
        byte[] original = keys.getDatabaseKey();
        KeyManager failing = new KeyManager(new KeyStorage(new UncommittablePrefs(prefs)), deviceKey);
        assertTrue(failing.unlockWithDeviceKey());

        try {
            failing.setPassphrase(pw("first passphrase"));
            fail("expected the write to fail");
        } catch (KeyManagerException expected) {
            // rejected
        }

        assertFalse(keys.hasPassphrase());
        keys.lock();
        assertTrue(keys.unlockWithDeviceKey());
        assertArrayEquals(original, keys.getDatabaseKey());
    }

    /** A 1.0 journal is a passphrase wrap under the same names, with no device key. */
    @Test
    public void aVaultFromVersionOneStillUnlocks() {
        byte[] salt = CryptoPrimitives.randomBytes(16);
        byte[] databaseKey = CryptoPrimitives.randomBytes(32);
        byte[] kek = CryptoPrimitives.deriveKek(pw("first passphrase"), salt, 600_000);
        prefs.edit()
                .putString("kdf_salt", CryptoPrimitives.toBase64(salt))
                .putInt("kdf_iterations", 600_000)
                .putString("wrapped_dek",
                        CryptoPrimitives.toBase64(CryptoPrimitives.aesGcmEncrypt(kek, databaseKey)))
                .commit();

        assertTrue(keys.isInitialized());
        assertTrue(keys.hasPassphrase());
        assertTrue(keys.unlock(pw("first passphrase")));
        assertArrayEquals(databaseKey, keys.getDatabaseKey());
    }
}
