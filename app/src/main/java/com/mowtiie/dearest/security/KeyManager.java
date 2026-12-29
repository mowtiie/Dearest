package com.mowtiie.dearest.security;

import android.content.Context;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;

public final class KeyManager {

    private static final int PBKDF2_ITERATIONS = 600_000;

    private final KeyStorage storage;
    private final DeviceKey deviceKey;

    private byte[] dek;

    public KeyManager(Context context) {
        this(new KeyStorage(context), new KeystoreDeviceKey());
    }

    /** For tests, which have no Android Keystore. */
    KeyManager(KeyStorage storage, DeviceKey deviceKey) {
        this.storage = storage;
        this.deviceKey = deviceKey;
    }

    public boolean isInitialized() {
        return storage.isInitialized();
    }

    public boolean hasPassphrase() {
        return storage.hasPassphrase();
    }

    public boolean isUnlocked() {
        return dek != null;
    }

    public void setup(char[] passphrase) {
        if (isInitialized()) {
            CryptoPrimitives.zero(passphrase);
            throw new KeyManagerException("Vault already initialised");
        }
        byte[] salt   = CryptoPrimitives.randomBytes(CryptoPrimitives.SALT_LENGTH_BYTES);
        byte[] newDek = CryptoPrimitives.randomBytes(CryptoPrimitives.DEK_LENGTH_BYTES);
        byte[] kek = null;
        boolean adopted = false;
        try {
            kek = CryptoPrimitives.deriveKek(passphrase, salt, PBKDF2_ITERATIONS);
            byte[] wrapped = CryptoPrimitives.aesGcmEncrypt(kek, newDek);
            storage.savePassphraseVault(salt, PBKDF2_ITERATIONS, wrapped);
            replaceDek(newDek);
            adopted = true;
        } finally {
            CryptoPrimitives.zero(kek);
            CryptoPrimitives.zero(passphrase);
            if (!adopted) CryptoPrimitives.zero(newDek);
        }
    }

    /** Creates the journal's key and guards it with the device key only. */
    public void setupWithoutPassphrase() {
        if (isInitialized()) {
            throw new KeyManagerException("Vault already initialised");
        }
        byte[] newDek = CryptoPrimitives.randomBytes(CryptoPrimitives.DEK_LENGTH_BYTES);
        boolean adopted = false;
        try {
            storage.saveDeviceVault(wrapForDevice(newDek));
            replaceDek(newDek);
            adopted = true;
        } finally {
            if (!adopted) CryptoPrimitives.zero(newDek);
        }
    }

    /**
     * Opens a journal that has no passphrase. Returns false if the device key can no longer open
     * it; nothing stored is changed, so it can be tried again.
     */
    public boolean unlockWithDeviceKey() {
        if (!isInitialized() || hasPassphrase()) {
            throw new KeyManagerException("Vault is not guarded by the device key");
        }
        try {
            replaceDek(deviceKey.unwrap(storage.getDeviceWrappedDek()));
            return true;
        } catch (GeneralSecurityException | IOException | RuntimeException deviceKeyFailed) {
            replaceDek(null);
            return false;
        }
    }

    /** Puts an unlocked journal behind a passphrase. */
    public void setPassphrase(char[] newPassphrase) {
        if (!isUnlocked() || hasPassphrase()) {
            CryptoPrimitives.zero(newPassphrase);
            throw new KeyManagerException("A passphrase can only be set on an open journal without one");
        }
        byte[] salt = CryptoPrimitives.randomBytes(CryptoPrimitives.SALT_LENGTH_BYTES);
        byte[] current = getDatabaseKey();
        byte[] kek = null;
        try {
            kek = CryptoPrimitives.deriveKek(newPassphrase, salt, PBKDF2_ITERATIONS);
            storage.savePassphraseVault(salt, PBKDF2_ITERATIONS,
                    CryptoPrimitives.aesGcmEncrypt(kek, current));
            deviceKey.delete();
        } finally {
            CryptoPrimitives.zero(kek);
            CryptoPrimitives.zero(current);
            CryptoPrimitives.zero(newPassphrase);
        }
    }

    /**
     * Hands the journal back to the device key. Returns false on a wrong passphrase. The
     * passphrase keeps working unless the device key has been checked to open the journal.
     */
    public boolean removePassphrase(char[] currentPassphrase) {
        if (!hasPassphrase()) {
            CryptoPrimitives.zero(currentPassphrase);
            throw new KeyManagerException("No passphrase to remove");
        }
        byte[] currentDek = unwrapWithPassphrase(currentPassphrase);
        if (currentDek == null) return false;

        boolean adopted = false;
        try {
            storage.saveDeviceVault(wrapForDevice(currentDek));
            replaceDek(currentDek);
            adopted = true;
            return true;
        } finally {
            if (!adopted) CryptoPrimitives.zero(currentDek);
        }
    }

    public boolean unlock(char[] passphrase) {
        if (!hasPassphrase()) {
            CryptoPrimitives.zero(passphrase);
            throw new KeyManagerException("Vault has no passphrase");
        }
        byte[] salt       = storage.getSalt();
        int    iterations = storage.getIterations();
        byte[] wrapped    = storage.getWrappedDek();
        byte[] kek = null;
        try {
            kek = CryptoPrimitives.deriveKek(passphrase, salt, iterations);
            replaceDek(CryptoPrimitives.aesGcmDecrypt(kek, wrapped));
            return true;
        } catch (GeneralSecurityException wrongPassphrase) {
            replaceDek(null);
            return false;
        } finally {
            CryptoPrimitives.zero(kek);
            CryptoPrimitives.zero(passphrase);
        }
    }

    public boolean changePassphrase(char[] currentPassphrase, char[] newPassphrase) {
        if (!hasPassphrase()) {
            CryptoPrimitives.zero(currentPassphrase);
            CryptoPrimitives.zero(newPassphrase);
            throw new KeyManagerException("Vault has no passphrase");
        }
        byte[] currentDek = unwrapWithPassphrase(currentPassphrase);
        if (currentDek == null) {
            CryptoPrimitives.zero(newPassphrase);
            return false;
        }

        byte[] newSalt = CryptoPrimitives.randomBytes(CryptoPrimitives.SALT_LENGTH_BYTES);
        byte[] newKek = null;
        boolean adopted = false;
        try {
            newKek = CryptoPrimitives.deriveKek(newPassphrase, newSalt, PBKDF2_ITERATIONS);
            byte[] newWrapped = CryptoPrimitives.aesGcmEncrypt(newKek, currentDek);
            storage.savePassphraseVault(newSalt, PBKDF2_ITERATIONS, newWrapped);
            replaceDek(currentDek);
            adopted = true;
            return true;
        } finally {
            CryptoPrimitives.zero(newKek);
            CryptoPrimitives.zero(newPassphrase);
            if (!adopted) CryptoPrimitives.zero(currentDek);
        }
    }

    public byte[] getDatabaseKey() {
        if (dek == null) {
            throw new KeyManagerException("Locked — unlock before requesting the key");
        }
        return dek.clone();
    }

    void unlockWithDek(byte[] dek) {
        replaceDek(dek.clone());
    }

    public void lock() {
        replaceDek(null);
    }

    public void resetVault() {
        lock();
        storage.clear();
        deviceKey.delete();
    }

    /** The database key, or null on a wrong passphrase. Wipes the passphrase either way. */
    private byte[] unwrapWithPassphrase(char[] passphrase) {
        byte[] salt       = storage.getSalt();
        int    iterations = storage.getIterations();
        byte[] wrapped    = storage.getWrappedDek();
        byte[] kek = null;
        try {
            kek = CryptoPrimitives.deriveKek(passphrase, salt, iterations);
            return CryptoPrimitives.aesGcmDecrypt(kek, wrapped);
        } catch (GeneralSecurityException wrongPassphrase) {
            return null;
        } finally {
            CryptoPrimitives.zero(kek);
            CryptoPrimitives.zero(passphrase);
        }
    }

    /** Wraps with the device key and proves it can be opened again before anyone relies on it. */
    private byte[] wrapForDevice(byte[] databaseKey) {
        byte[] check = null;
        try {
            byte[] wrapped = deviceKey.wrap(databaseKey);
            check = deviceKey.unwrap(wrapped);
            if (!MessageDigest.isEqual(databaseKey, check)) {
                throw new KeyManagerException("The device key did not return the journal key");
            }
            return wrapped;
        } catch (GeneralSecurityException | IOException e) {
            throw new KeyManagerException("The device key is not usable", e);
        } finally {
            CryptoPrimitives.zero(check);
        }
    }

    /** Swaps in a new key (or none), wiping the one it replaces. */
    private void replaceDek(byte[] next) {
        byte[] previous = dek;
        dek = next;
        if (previous != null && previous != next) CryptoPrimitives.zero(previous);
    }
}
