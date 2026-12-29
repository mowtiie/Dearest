package com.mowtiie.dearest.ui.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.mowtiie.dearest.data.TestRepository;
import com.mowtiie.dearest.data.model.Notebook;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** Creating a notebook tells the caller which one it made, so a picker can select it. */
@RunWith(AndroidJUnit4.class)
public class NotebookViewModelTest {

    private TestRepository t;
    private NotebookViewModel vm;

    @Before
    public void setUp() {
        t = new TestRepository().open();
        AtomicReference<NotebookViewModel> ref = new AtomicReference<>();
        TestRepository.runOnMain(() -> ref.set(new NotebookViewModel(t.application, t.repository)));
        vm = ref.get();
    }

    @After
    public void tearDown() {
        t.close();
    }

    @Test
    public void theReturnedIdIsTheNewNotebooks() {
        t.observeOnce(vm.notebooks(), v -> !v.isEmpty());

        AtomicReference<String> id = new AtomicReference<>();
        TestRepository.runOnMain(() -> id.set(vm.createNotebook(" Dreams ", "")));

        List<Notebook> all = t.observeOnce(vm.notebooks(), v -> v.size() == 2);
        assertEquals(id.get(), all.get(1).getId());
        assertEquals("Dreams", all.get(1).getName());
    }

    @Test
    public void aBlankNameMakesNothing() {
        AtomicReference<String> id = new AtomicReference<>("unset");
        TestRepository.runOnMain(() -> id.set(vm.createNotebook("  ", null)));

        assertNull(id.get());
    }
}
