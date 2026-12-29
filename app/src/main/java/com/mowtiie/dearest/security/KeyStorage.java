package com.mowtiie.dearest.security;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Holds exactly one wrapped copy of the database key: under the passphrase, or under the device
 * key when there is no passphrase. Writes are committed, so a caller never drops a key it still
 * needs on the strength of a write that did not reach the disk.
 */
final class KeyStorage {

    static final String PREFS_NAME = "dearest_keys";
    private static final String KEY_SALT = "kdf_salt";
    private static final String KEY_ITERATIONS = "kdf_iterations";
    private static final String KEY_WRAPPED_DEK = "wrapped_dek";
    private static final String KEY_DEVICE_WRAPPED_DEK = "device_wrapped_dek";

    private final SharedPreferences prefs;

    KeyStorage(Context context) {
        this(context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE));
    }

    KeyStorage(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    boolean isInitialized() {
        return hasPassphrase() || prefs.contains(KEY_DEVICE_WRAPPED_DEK);
    }

    boolean hasPassphrase() {
        return prefs.contains(KEY_WRAPPED_DEK);
    }

    void savePassphraseVault(byte[] salt, int iterations, byte[] wrappedDek) {
        write(prefs.edit()
                .putString(KEY_SALT, CryptoPrimitives.toBase64(salt))
                .putInt(KEY_ITERATIONS, iterations)
                .putString(KEY_WRAPPED_DEK, CryptoPrimitives.toBase64(wrappedDek))
                .remove(KEY_DEVICE_WRAPPED_DEK));
    }

    void saveDeviceVault(byte[] wrappedDek) {
        write(prefs.edit()
                .putString(KEY_DEVICE_WRAPPED_DEK, CryptoPrimitives.toBase64(wrappedDek))
                .remove(KEY_SALT)
                .remove(KEY_ITERATIONS)
                .remove(KEY_WRAPPED_DEK));
    }

    byte[] getSalt() {
        return CryptoPrimitives.fromBase64(require(KEY_SALT));
    }

    int getIterations() {
        int iterations = prefs.getInt(KEY_ITERATIONS, 0);
        if (iterations <= 0) {
            throw new KeyManagerException("Stored iteration count is missing or invalid");
        }
        return iterations;
    }

    byte[] getWrappedDek() {
        return CryptoPrimitives.fromBase64(require(KEY_WRAPPED_DEK));
    }

    byte[] getDeviceWrappedDek() {
        return CryptoPrimitives.fromBase64(require(KEY_DEVICE_WRAPPED_DEK));
    }

    void clear() {
        write(prefs.edit().clear());
    }

    private void write(SharedPreferences.Editor edit) {
        String salt = prefs.getString(KEY_SALT, null);
        int iterations = prefs.getInt(KEY_ITERATIONS, 0);
        String wrapped = prefs.getString(KEY_WRAPPED_DEK, null);
        String deviceWrapped = prefs.getString(KEY_DEVICE_WRAPPED_DEK, null);
        if (edit.commit()) return;

        // A failed commit still changes the copy in memory, so put the old vault back there.
        SharedPreferences.Editor restore = prefs.edit()
                .putString(KEY_SALT, salt)
                .putString(KEY_WRAPPED_DEK, wrapped)
                .putString(KEY_DEVICE_WRAPPED_DEK, deviceWrapped);
        if (iterations > 0) restore.putInt(KEY_ITERATIONS, iterations);
        else restore.remove(KEY_ITERATIONS);
        restore.commit();
        throw new KeyManagerException("Could not save the key");
    }

    private String require(String key) {
        String value = prefs.getString(key, null);
        if (value == null) {
            throw new KeyManagerException("Missing key material: " + key);
        }
        return value;
    }
}
