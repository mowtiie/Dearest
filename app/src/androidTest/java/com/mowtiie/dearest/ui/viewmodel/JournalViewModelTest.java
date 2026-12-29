package com.mowtiie.dearest.ui.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.mowtiie.dearest.data.TestRepository;
import com.mowtiie.dearest.data.model.Entry;
import com.mowtiie.dearest.data.model.Notebook;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** The journal's filters against a real (throwaway) repository. */
@RunWith(AndroidJUnit4.class)
public class JournalViewModelTest {

    private TestRepository t;
    private JournalViewModel vm;
    private String first;

    @Before
    public void setUp() {
        t = new TestRepository().open();
        first = t.firstNotebookId();
        AtomicReference<JournalViewModel> ref = new AtomicReference<>();
        TestRepository.runOnMain(() ->
                ref.set(new JournalViewModel(t.application, t.repository)));
        vm = ref.get();
        TestRepository.runOnMain(() -> vm.entries().observeForever(list -> { }));
    }

    @After
    public void tearDown() {
        t.close();
    }

    @Test
    public void deletingTheFilteredNotebookDropsTheFilter() {
        Notebook other = Notebook.createNew("Other", null, 1);
        t.repository.saveNotebook(other);
        t.observeOnce(vm.notebooks(), v -> v.size() == 2);
        t.save(new Entry("e-1", first, "kept", "body", 100L, 100L));
        TestRepository.runOnMain(() -> vm.selectNotebook(other.getId()));

        t.repository.deleteNotebook(other.getId(), null, null);

        List<Entry> shown = t.observeOnce(vm.entries(), v -> !v.isEmpty());
        assertEquals("e-1", shown.get(0).getId());
        assertNull(vm.selectedNotebookId().getValue());
        assertEquals(first, vm.notebookForNewEntry());
    }

    @Test
    public void onlyAnOpenJournalIsCalledEmpty() {
        TestRepository.runOnMain(() -> vm.journalEmpty().observeForever(empty -> { }));
        t.observeOnce(vm.journalEmpty(), empty -> empty);

        t.lock();

        t.observeOnce(vm.journalEmpty(), empty -> !empty);
    }

    @Test
    public void lockingDoesNotDropTheFilter() {
        TestRepository.runOnMain(() -> vm.selectNotebook(first));

        t.lock();
        TestRepository.settle();

        assertEquals(first, vm.selectedNotebookId().getValue());
    }
}
