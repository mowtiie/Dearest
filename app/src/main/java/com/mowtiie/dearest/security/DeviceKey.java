package com.mowtiie.dearest.security;

import java.io.IOException;
import java.security.GeneralSecurityException;

/** Guards the database key while the journal has no passphrase. */
interface DeviceKey {

    /**
     * Encrypts the database key with a new device key. Only call this while nothing stored depends
     * on the previous one.
     */
    byte[] wrap(byte[] databaseKey) throws GeneralSecurityException, IOException;

    byte[] unwrap(byte[] wrapped) throws GeneralSecurityException, IOException;

    void delete();
}
