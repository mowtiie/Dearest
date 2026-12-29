package com.mowtiie.dearest.security;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * A hardware-backed AES key that never leaves the Android Keystore. It needs no authentication, so
 * it keeps a copied database unreadable elsewhere but does not lock the journal on this device.
 */
final class KeystoreDeviceKey implements DeviceKey {

    static final String KEY_ALIAS = "dearest_device_key";

    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private final String alias;

    KeystoreDeviceKey() {
        this(KEY_ALIAS);
    }

    /** For tests, which must never touch the real journal's key. */
    KeystoreDeviceKey(String alias) {
        this.alias = alias;
    }

    @Override
    public byte[] wrap(byte[] databaseKey) throws GeneralSecurityException, IOException {
        delete();
        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        generator.init(new KeyGenParameterSpec.Builder(
                alias, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());

        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, generator.generateKey());
        byte[] ciphertext = cipher.doFinal(databaseKey);
        byte[] iv = cipher.getIV();

        byte[] out = Arrays.copyOf(iv, iv.length + ciphertext.length);
        System.arraycopy(ciphertext, 0, out, iv.length, ciphertext.length);
        return out;
    }

    @Override
    public byte[] unwrap(byte[] wrapped) throws GeneralSecurityException, IOException {
        SecretKey key = (SecretKey) keyStore().getKey(alias, null);
        if (key == null) throw new GeneralSecurityException("Device key is missing");
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, key,
                new GCMParameterSpec(GCM_TAG_BITS, wrapped, 0, GCM_IV_BYTES));
        return cipher.doFinal(wrapped, GCM_IV_BYTES, wrapped.length - GCM_IV_BYTES);
    }

    @Override
    public void delete() {
        try {
            KeyStore keyStore = keyStore();
            if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias);
        } catch (GeneralSecurityException | IOException ignored) {
            // A leftover key wraps nothing; the next wrap replaces it.
        }
    }

    private static KeyStore keyStore() throws GeneralSecurityException, IOException {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        return keyStore;
    }
}
