package com.mowtiie.dearest.backup;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.net.Uri;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.mowtiie.dearest.R;
import com.mowtiie.dearest.data.TestRepository;
import com.mowtiie.dearest.data.TestRepository.Outcome;
import com.mowtiie.dearest.data.model.Entry;
import com.mowtiie.dearest.security.BackupCrypto;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

@RunWith(AndroidJUnit4.class)
public class BackupExportTest {

    /** Deriving the backup key is slow on purpose, and takes many seconds on an emulator. */
    private static final long EXPORT_TIMEOUT_MS = 60_000;
    private static final String PREVIOUS_CONTENT = "an earlier backup";

    private TestRepository t;
    private BackupManager manager;
    private File target;

    @Before
    public void setUp() throws Exception {
        t = new TestRepository().open();
        manager = new BackupManager(t.context, t.repository);
        target = File.createTempFile("export", ".dearest", t.context.getCacheDir());
        Files.write(target.toPath(), PREVIOUS_CONTENT.getBytes(StandardCharsets.UTF_8));
        t.save(new Entry("e-1", t.firstNotebookId(), "title", "the body", 100L, 200L));
    }

    @After
    public void tearDown() {
        t.close();
        target.delete();
    }

    @Test
    public void encryptedExportHoldsTheJournal() throws Exception {
        Outcome outcome = exportEncrypted("password".toCharArray());

        assertTrue(outcome.success);
        byte[] json = BackupCrypto.decrypt(content(), "password".toCharArray());
        BackupData data = BackupSerializer.fromJson(new String(json, StandardCharsets.UTF_8));
        assertEquals("the body", data.entries.get(0).getBody());
    }

    @Test
    public void encryptedExportFailsWhileLockedAndLeavesTheFileAlone() throws Exception {
        t.lock();
        char[] password = "password".toCharArray();

        assertLockedFailure(exportEncrypted(password));

        assertArrayEquals("the password must be wiped", new char[password.length], password);
    }

    @Test
    public void plainExportFailsWhileLockedAndLeavesTheFileAlone() throws Exception {
        t.lock();

        for (BackupManager.Format format : BackupManager.Format.values()) {
            assertLockedFailure(t.blocking(cb -> manager.exportPlain(Uri.fromFile(target), format,
                    (ok, error) -> cb.set(new Outcome(ok, error)))));
        }
    }

    @Test
    public void exportingOverALongerFileLeavesNothingOfIt() throws Exception {
        try (OutputStream os = t.context.getContentResolver()
                .openOutputStream(KeepingProvider.URI, "wt")) {
            os.write(new byte[100_000]);
        }

        Outcome outcome = t.blocking(cb -> manager.exportPlain(KeepingProvider.URI,
                BackupManager.Format.JSON, (ok, error) -> cb.set(new Outcome(ok, error))));

        assertTrue(outcome.success);
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        try (InputStream is = t.context.getContentResolver()
                .openInputStream(KeepingProvider.URI)) {
            byte[] buffer = new byte[8192];
            for (int read; (read = is.read(buffer)) != -1; ) written.write(buffer, 0, read);
        }
        BackupData data = BackupSerializer.fromJson(written.toString("UTF-8"));
        assertEquals("the body", data.entries.get(0).getBody());
        assertEquals('}', written.toByteArray()[written.size() - 1]);
    }

    private Outcome exportEncrypted(char[] password) {
        return t.blocking(EXPORT_TIMEOUT_MS, cb -> manager.exportEncrypted(Uri.fromFile(target), password,
                (ok, error) -> cb.set(new Outcome(ok, error))));
    }

    private void assertLockedFailure(Outcome outcome) throws Exception {
        assertFalse(outcome.success);
        assertEquals(t.context.getString(R.string.error_vault_locked), outcome.error);
        assertEquals(PREVIOUS_CONTENT, content());
    }

    private String content() throws Exception {
        return new String(Files.readAllBytes(target.toPath()), StandardCharsets.UTF_8);
    }
}
