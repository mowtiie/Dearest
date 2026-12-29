package com.mowtiie.dearest.data.repository;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.mowtiie.dearest.data.TestRepository;
import com.mowtiie.dearest.data.db.DearestDatabase;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class DatabaseOpenFailureTest {

    @Test
    public void aDatabaseThatCannotBeOpenedIsReportedAndKept() throws Exception {
        try (TestRepository t = new TestRepository()) {
            String name = "test-" + UUID.randomUUID() + ".db";
            try {
                assertTrue(open(t, name, 1));

                assertFalse(open(t, name, 2));
                assertTrue(t.context.getDatabasePath(name).exists());

                assertTrue("still readable with its own key", open(t, name, 1));
            } finally {
                t.context.deleteDatabase(name);
            }
        }
    }

    private static boolean open(TestRepository t, String name, int keyByte) {
        byte[] key = new byte[32];
        Arrays.fill(key, (byte) keyByte);
        DearestDatabase.loadLibrary();
        DearestRepository repository =
                DearestRepository.createForTest(t.context, () -> true, key::clone, name);
        boolean opened = t.blocking(cb -> repository.open(cb::set));
        repository.close();
        TestRepository.await("closes", () -> !repository.isOpen());
        return opened;
    }
}
