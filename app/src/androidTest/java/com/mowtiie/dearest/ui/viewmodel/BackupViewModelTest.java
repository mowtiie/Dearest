package com.mowtiie.dearest.ui.viewmodel;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.net.Uri;

import androidx.lifecycle.ViewModelStore;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.mowtiie.dearest.R;
import com.mowtiie.dearest.backup.BackupData;
import com.mowtiie.dearest.backup.BackupManager;
import com.mowtiie.dearest.backup.BackupSerializer;
import com.mowtiie.dearest.data.TestRepository;
import com.mowtiie.dearest.data.model.Entry;
import com.mowtiie.dearest.security.BackupCrypto;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

@RunWith(AndroidJUnit4.class)
public class BackupViewModelTest {

    private static final long EXPORT_TIMEOUT_MS = 60_000;

    private TestRepository t;
    private BackupViewModel viewModel;
    private File target;

    @Before
    public void setUp() throws Exception {
        t = new TestRepository().open();
        t.save(new Entry("e-1", t.firstNotebookId(), "title", "the body", 100L, 200L));
        target = File.createTempFile("export", ".dearest", t.context.getCacheDir());
        TestRepository.runOnMain(() -> viewModel = new BackupViewModel(t.application,
                new BackupManager(t.context, t.repository), () -> !t.repository.isOpen()));
    }

    @After
    public void tearDown() {
        t.close();
        target.delete();
    }

    @Test
    public void aBackupChosenWhileLockedIsSavedAfterUnlocking() throws Exception {
        t.lock();
        TestRepository.runOnMain(() -> {
            viewModel.setPassword("password".toCharArray());
            viewModel.saveBackup(Uri.fromFile(target));
        });
        TestRepository.settle();
        assertEquals("nothing is written while locked", 0, target.length());

        t.open();
        assertEquals(t.context.getString(R.string.backup_saved), unlockAndAwaitMessage());

        byte[] json = BackupCrypto.decrypt(content(), "password".toCharArray());
        BackupData data = BackupSerializer.fromJson(new String(json, StandardCharsets.UTF_8));
        assertEquals("the body", data.entries.get(0).getBody());
    }

    @Test
    public void aPlainExportChosenWhileLockedIsSavedAfterUnlocking() throws Exception {
        t.lock();
        TestRepository.runOnMain(() ->
                viewModel.savePlain(Uri.fromFile(target), BackupManager.Format.TEXT));
        TestRepository.settle();
        assertEquals("nothing is written while locked", 0, target.length());

        t.open();
        assertEquals(t.context.getString(R.string.export_saved), unlockAndAwaitMessage());
        assertTrue(content().contains("the body"));
    }

    @Test
    public void anUnlockedExportRunsAtOnce() throws Exception {
        TestRepository.runOnMain(() ->
                viewModel.savePlain(Uri.fromFile(target), BackupManager.Format.TEXT));

        assertEquals(t.context.getString(R.string.export_saved), awaitMessage());
        assertTrue(content().contains("the body"));
    }

    @Test
    public void closingTheScreenWhileLockedDropsTheExportAndWipesThePassword() {
        char[] password = "password".toCharArray();
        ViewModelStore store = new ViewModelStore();
        t.lock();
        TestRepository.runOnMain(() -> {
            store.put("backup", viewModel);
            viewModel.setPassword(password);
            viewModel.saveBackup(Uri.fromFile(target));
            store.clear();
        });
        t.open();
        TestRepository.runOnMain(viewModel::onUnlocked);
        TestRepository.settle();

        assertArrayEquals(new char[password.length], password);
        assertEquals(0, target.length());
    }

    @Test
    public void backingOutOfThePickerWipesThePassword() {
        char[] password = "password".toCharArray();
        TestRepository.runOnMain(() -> {
            viewModel.setPassword(password);
            viewModel.saveBackup(null);
        });

        assertArrayEquals(new char[password.length], password);
    }

    @Test
    public void aPlainExportImportedWhileLockedIsAppliedAfterUnlocking() throws Exception {
        write("{\"format\":\"dearest\",\"version\":2,"
                + "\"notebooks\":[{\"id\":\"nb-in\",\"name\":\"Imported\"}],\"tags\":[],"
                + "\"entries\":[{\"id\":\"e-in\",\"notebookId\":\"nb-in\",\"title\":\"hi\",\"body\":\"b\"}]}");
        t.lock();
        TestRepository.runOnMain(() -> viewModel.importFile(Uri.fromFile(target), null, false));
        TestRepository.settle();

        t.open();
        assertEquals(t.context.getString(R.string.backup_restored), unlockAndAwaitMessage());
        assertEquals("hi", t.getEntry("e-in").getTitle());
        assertEquals("title", t.getEntry("e-1").getTitle());
    }

    @Test
    public void aFileThatWouldLeaveNoNotebookChangesNothing() throws Exception {
        write("{\"format\":\"dearest\",\"version\":2,\"notebooks\":[],\"entries\":[]}");

        TestRepository.runOnMain(() -> viewModel.importFile(Uri.fromFile(target), null, true));

        assertEquals(t.context.getString(R.string.import_not_an_export), awaitMessage());
        assertEquals("title", t.getEntry("e-1").getTitle());
    }

    @Test
    public void anEntryWithoutItsNotebookRollsBackAReplacingImport() throws Exception {
        write("{\"format\":\"dearest\",\"version\":2,"
                + "\"notebooks\":[{\"id\":\"nb-in\",\"name\":\"Imported\"}],"
                + "\"entries\":[{\"id\":\"e-in\",\"notebookId\":\"missing\"}]}");

        TestRepository.runOnMain(() -> viewModel.importFile(Uri.fromFile(target), null, true));

        awaitMessage();
        assertEquals("title", t.getEntry("e-1").getTitle());
    }

    private void write(String content) throws Exception {
        Files.write(target.toPath(), content.getBytes(StandardCharsets.UTF_8));
    }

    private String unlockAndAwaitMessage() {
        TestRepository.runOnMain(viewModel::onUnlocked);
        return awaitMessage();
    }

    private String awaitMessage() {
        return t.blocking(EXPORT_TIMEOUT_MS, cb -> TestRepository.runOnMain(() ->
                viewModel.message().observeForever(m -> { if (m != null) cb.set(m); })));
    }

    private String content() throws Exception {
        return new String(Files.readAllBytes(target.toPath()), StandardCharsets.UTF_8);
    }
}
