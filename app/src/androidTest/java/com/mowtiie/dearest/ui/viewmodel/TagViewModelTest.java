package com.mowtiie.dearest.ui.viewmodel;

import static org.junit.Assert.assertEquals;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.mowtiie.dearest.data.TestRepository;
import com.mowtiie.dearest.data.model.Entry;
import com.mowtiie.dearest.data.model.TagUsage;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** The Tags page's search, sort and entry counts. */
@RunWith(AndroidJUnit4.class)
public class TagViewModelTest {

    private TestRepository t;
    private TagViewModel vm;

    @Before
    public void setUp() {
        t = new TestRepository().open();
        String notebook = t.firstNotebookId();
        t.save(new Entry("e-1", notebook, "one", "body", 1L, 1L), "work", "travel");
        t.save(new Entry("e-2", notebook, "two", "body", 2L, 2L), "travel");
        t.save(new Entry("e-3", notebook, "three", "body", 3L, 3L), "Books");

        AtomicReference<TagViewModel> ref = new AtomicReference<>();
        TestRepository.runOnMain(() -> ref.set(new TagViewModel(t.application, t.repository)));
        vm = ref.get();
    }

    @After
    public void tearDown() {
        t.close();
    }

    @Test
    public void tagsAreListedByNameWithTheirEntryCounts() {
        assertEquals(Arrays.asList("Books 1", "travel 2", "work 1"), listed(3));
    }

    @Test
    public void namesCanBeSortedBackwards() {
        TestRepository.runOnMain(() -> vm.setSort(TagViewModel.Sort.NAME_DESC));

        assertEquals(Arrays.asList("work 1", "travel 2", "Books 1"), listed(3));
    }

    @Test
    public void mostUsedComesFirstAndTiesGoByName() {
        TestRepository.runOnMain(() -> vm.setSort(TagViewModel.Sort.MOST_USED));

        assertEquals(Arrays.asList("travel 2", "Books 1", "work 1"), listed(3));
    }

    @Test
    public void searchIgnoresCase() {
        TestRepository.runOnMain(() -> vm.setQuery("BOO"));

        assertEquals(Arrays.asList("Books 1"), listed(1));
    }

    @Test
    public void aRenameThatOnlyChangesCapitalsIsSaved() {
        TagUsage work = t.observeOnce(vm.listed(), v -> v.size() == 3).get(2);

        TestRepository.runOnMain(() -> vm.renameTag(work.tag, "Work", (ok, error) -> { }));

        t.observeOnce(vm.listed(),
                v -> v.stream().anyMatch(u -> u.tag.getName().equals("Work")));
    }

    @Test
    public void theChosenOrderIsRemembered() {
        TestRepository.runOnMain(() -> vm.setSort(TagViewModel.Sort.MOST_USED));

        AtomicReference<TagViewModel> next = new AtomicReference<>();
        TestRepository.runOnMain(() -> next.set(new TagViewModel(t.application, t.repository)));

        assertEquals(TagViewModel.Sort.MOST_USED, next.get().sort().getValue());
    }

    private List<String> listed(int size) {
        // Tags and their links load separately, so wait for both.
        List<TagUsage> usages = t.observeOnce(vm.listed(),
                v -> v.size() == size && v.stream().allMatch(u -> u.entryCount > 0));
        List<String> out = new ArrayList<>();
        for (TagUsage u : usages) out.add(u.tag.getName() + " " + u.entryCount);
        return out;
    }
}
