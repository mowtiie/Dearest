package com.mowtiie.dearest.ui.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;
import androidx.recyclerview.widget.RecyclerView;

import com.mowtiie.dearest.DearestApp;
import com.mowtiie.dearest.R;
import com.mowtiie.dearest.ui.InsetsUtil;
import com.mowtiie.dearest.ui.SearchHost;
import com.mowtiie.dearest.crash.CrashReporter;
import androidx.lifecycle.ViewModelProvider;
import com.mowtiie.dearest.ui.viewmodel.BackupViewModel;
import com.mowtiie.dearest.ui.LoadingDialog;
import com.mowtiie.dearest.data.model.DeletedEntry;
import com.mowtiie.dearest.data.repository.DearestRepository;
import com.mowtiie.dearest.databinding.ActivityMainBinding;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.navigationrail.NavigationRailView;
import com.google.android.material.search.SearchBar;
import com.google.android.material.search.SearchView;
import com.google.android.material.snackbar.Snackbar;

public class MainActivity extends DearestActivity implements SearchHost {

    private static final String STATE_RAIL_EXPANDED = "rail_expanded";

    private ActivityMainBinding binding;
    private NavController navController;
    private AppBarConfiguration appBarConfiguration;
    private boolean crashDialogShown;
    private BackupViewModel backupViewModel;
    private LoadingDialog loadingDialog;
    private Snackbar undoBar;
    /** The place picked in the drawer, opened once the drawer is out of the way. */
    private MenuItem pendingPlace;

    private final ActivityResultLauncher<Intent> saveCrashLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
                        android.net.Uri uri = result.getData().getData();
                        if (uri == null) return;

                        if (CrashReporter.writeReportToUri(this, uri)) {
                            Toast.makeText(this, R.string.toast_crash_save_success, Toast.LENGTH_SHORT).show();
                            CrashReporter.deleteReport(this);
                        } else {
                            Toast.makeText(this, R.string.toast_crash_save_failure, Toast.LENGTH_SHORT).show();
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setSupportActionBar(binding.toolbar);

        NavHostFragment host = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        navController = host.getNavController();

        Menu menu = navigationMenu();
        AppBarConfiguration.Builder places = new AppBarConfiguration.Builder(
                R.id.journalFragment, R.id.notebooksFragment, R.id.tagsFragment,
                R.id.calendarFragment, R.id.settingsFragment);
        // Narrow screens have a drawer at the root; wide ones have a rail instead.
        DrawerLayout drawer = binding.getRoot() instanceof DrawerLayout
                ? (DrawerLayout) binding.getRoot() : null;
        if (drawer != null) places.setOpenableLayout(drawer);
        appBarConfiguration = places.build();
        NavigationUI.setupActionBarWithNavController(this, navController, appBarConfiguration);

        setupSearch(drawer);
        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            MenuItem place = menu.findItem(destination.getId());
            if (place != null) place.setChecked(true);
            showBarFor(destination.getId());
        });
        if (drawer != null) setupDrawer(drawer);
        if (binding.navRail != null) setupRail(binding.navRail, savedInstanceState);

        applyInsets();

        DearestApp.from(this).repository().deletedEntry().observe(this, this::showUndoDelete);

        observeBackups();
        DearestApp.from(this).lockState().observe(this, locked -> {
            updateLockNow();
            if (Boolean.TRUE.equals(locked)) closeSearch();
            if (Boolean.FALSE.equals(locked)) backupViewModel.onUnlocked();
            if (Boolean.FALSE.equals(locked) && !crashDialogShown) {
                crashDialogShown = true;
                CrashReporter.showDialogIfPending(this, saveCrashLauncher);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The passphrase may have been set or removed on another screen.
        updateLockNow();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (binding.navRail != null) {
            outState.putBoolean(STATE_RAIL_EXPANDED, binding.navRail.isExpanded());
        }
    }

    /** The drawer's menu, or on wide screens the rail's. */
    private Menu navigationMenu() {
        return binding.navView != null ? binding.navView.getMenu() : binding.navRail.getMenu();
    }

    private void updateLockNow() {
        navigationMenu().findItem(R.id.action_lock_now)
                .setVisible(DearestApp.from(this).keyManager().hasPassphrase());
    }

    @NonNull
    @Override
    public SearchBar searchBar() {
        return binding.searchBar;
    }

    @NonNull
    @Override
    public SearchView searchView() {
        return binding.search.getRoot();
    }

    @NonNull
    @Override
    public RecyclerView searchResults() {
        return binding.search.searchResults;
    }

    @NonNull
    @Override
    public TextView searchEmpty() {
        return binding.search.searchEmpty;
    }

    private void setupSearch(@Nullable DrawerLayout drawer) {
        SearchBar bar = binding.searchBar;
        SearchView view = searchView();
        view.setupWithSearchBar(bar);
        // Keep what is searched for out of the keyboard's learned suggestions.
        EditText input = view.getEditText();
        input.setImeOptions(input.getImeOptions() | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        InsetsUtil.limitContentWidth(searchResults());

        // Wide screens keep the bar's own search icon, the rail being their menu.
        if (drawer != null) {
            bar.setNavigationIcon(R.drawable.ic_menu);
            bar.setNavigationContentDescription(R.string.cd_open_navigation);
            bar.setNavigationOnClickListener(v -> drawer.openDrawer(GravityCompat.START));
        }

        OnBackPressedCallback closeOnBack = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() {
                view.hide();
            }
        };
        view.addTransitionListener((v, previous, state) -> {
            if (state == SearchView.TransitionState.SHOWING
                    || state == SearchView.TransitionState.SHOWN) {
                if (!closeOnBack.isEnabled()) {
                    // Added again, so that it comes before the navigation controller's own.
                    closeOnBack.remove();
                    getOnBackPressedDispatcher().addCallback(this, closeOnBack);
                    closeOnBack.setEnabled(true);
                }
                if (drawer != null) drawer.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
            } else if (state == SearchView.TransitionState.HIDDEN) {
                closeOnBack.setEnabled(false);
                input.setText("");
                if (drawer != null) drawer.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED);
            }
        });
    }

    private void closeSearch() {
        if (searchView().isShowing()) searchView().hide();
    }

    /** Swaps the title bar for the search bar on the pages that can be searched, and empties it. */
    private void showBarFor(int destination) {
        boolean searchable = destination == R.id.journalFragment
                || destination == R.id.notebooksFragment || destination == R.id.tagsFragment;
        binding.toolbar.setVisibility(searchable ? View.GONE : View.VISIBLE);
        binding.searchBar.setVisibility(searchable ? View.VISIBLE : View.GONE);
        closeSearch();
        binding.searchBar.getMenu().clear();
        binding.searchBar.setOnMenuItemClickListener(null);
        searchResults().setAdapter(null);
        searchEmpty().setVisibility(View.GONE);
    }

    private void setupDrawer(DrawerLayout drawer) {
        View header = binding.navView.getHeaderView(0);
        ViewCompat.setOnApplyWindowInsetsListener(drawer, (v, wi) -> {
            header.setPadding(0, wi.getInsets(WindowInsetsCompat.Type.statusBars()).top, 0, 0);
            return wi;
        });

        OnBackPressedCallback closeOnBack = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() {
                drawer.closeDrawer(GravityCompat.START);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, closeOnBack);
        drawer.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
            @Override public void onDrawerOpened(@NonNull View drawerView) {
                // Added again, so that it comes before the navigation controller's own.
                closeOnBack.remove();
                getOnBackPressedDispatcher().addCallback(MainActivity.this, closeOnBack);
                closeOnBack.setEnabled(true);
            }

            @Override public void onDrawerClosed(@NonNull View drawerView) {
                closeOnBack.setEnabled(false);
                MenuItem place = pendingPlace;
                pendingPlace = null;
                if (place != null) select(place);
            }
        });
        binding.navView.setNavigationItemSelectedListener(item -> {
            pendingPlace = item;
            drawer.closeDrawer(GravityCompat.START);
            return false;
        });
    }

    private void setupRail(NavigationRailView rail, Bundle savedInstanceState) {
        View header = rail.getHeaderView();
        MaterialButton toggle = header.findViewById(R.id.rail_menu_button);
        if (savedInstanceState != null && savedInstanceState.getBoolean(STATE_RAIL_EXPANDED)) {
            rail.expand();
            showRailToggle(toggle, true);
        }
        toggle.setOnClickListener(v -> {
            boolean expand = !rail.isExpanded();
            if (expand) rail.expand(); else rail.collapse();
            showRailToggle(toggle, expand);
        });
        rail.setOnItemSelectedListener(item -> {
            select(item);
            return item.isCheckable();
        });
    }

    private void showRailToggle(MaterialButton toggle, boolean expanded) {
        toggle.setIconResource(expanded ? R.drawable.ic_menu_open : R.drawable.ic_menu);
        toggle.setContentDescription(getString(expanded
                ? R.string.cd_collapse_navigation : R.string.cd_expand_navigation));
    }

    private void select(MenuItem item) {
        if (item.getItemId() == R.id.action_lock_now) {
            DearestApp.from(this).lockNow();
        } else if (navController.getCurrentDestination() == null
                || navController.getCurrentDestination().getId() != item.getItemId()) {
            NavigationUI.onNavDestinationSelected(item, navController);
        }
    }

    private void showUndoDelete(DeletedEntry deleted) {
        if (deleted == null) {
            // Locked or discarded: the snapshot is gone, so the prompt must go too.
            if (undoBar != null) undoBar.dismiss();
            return;
        }
        DearestRepository repository = DearestApp.from(this).repository();
        // The prompt belongs to the page, which the search view would cover.
        closeSearch();
        // A snapshot redelivered after a rotation only gets what is left of its window.
        int remainingMs = (int) deleted.remainingMs();
        if (remainingMs <= 0) {
            repository.discardDeleted(deleted);
            return;
        }
        Snackbar bar = Snackbar.make(binding.mainContent, R.string.entry_deleted, remainingMs)
                .setAction(R.string.action_undo, v -> repository.restoreEntry(deleted, (ok, error) -> {
                    if (!ok) Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
                }))
                .addCallback(new Snackbar.Callback() {
                    @Override
                    public void onDismissed(Snackbar dismissed, int event) {
                        if (undoBar == dismissed) undoBar = null;
                        // Dismissed in code (lock, or this activity going away) leaves the
                        // snapshot for the next prompt; the repository expires it on its own.
                        if (event != DISMISS_EVENT_MANUAL) repository.discardDeleted(deleted);
                    }
                });
        View fab = findViewById(R.id.fab_new_entry);
        if (fab != null && fab.isShown()) bar.setAnchorView(fab);
        undoBar = bar;
        bar.show();
    }

    /** Import and export are started in Settings but can finish anywhere in the app. */
    private void observeBackups() {
        backupViewModel = new ViewModelProvider(this).get(BackupViewModel.class);
        loadingDialog = new LoadingDialog(this);
        backupViewModel.busy().observe(this, busy -> {
            if (Boolean.TRUE.equals(busy)) loadingDialog.show();
            else loadingDialog.dismiss();
        });
        backupViewModel.message().observe(this, message -> {
            if (message == null) return;
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            backupViewModel.messageShown();
        });
    }

    @Override
    protected void onDestroy() {
        loadingDialog.dismiss();
        undoBar = null;
        super.onDestroy();
    }

    /** The drawer and the rail look after themselves; this keeps the screens clear of the bars. */
    private void applyInsets() {
        View content = binding.mainContent;
        View appBar = binding.appBar;
        ViewCompat.setOnApplyWindowInsetsListener(binding.mainFrame, (v, wi) -> {
            Insets bars = wi.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            // Wide screens edit entries here, beside the list, so the keyboard counts too.
            int bottom = Math.max(bars.bottom, wi.getInsets(WindowInsetsCompat.Type.ime()).bottom);
            // The rail already covers the edge it stands on.
            boolean rtl = v.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            boolean rail = binding.navRail != null;
            appBar.setPadding(0, bars.top, 0, 0);
            content.setPadding(rail && !rtl ? 0 : bars.left, 0, rail && rtl ? 0 : bars.right, bottom);
            // Only the search view is given the insets; it covers the page and clears its own bars.
            searchResults().setPadding(searchResults().getPaddingLeft(), searchResults().getPaddingTop(),
                    searchResults().getPaddingRight(), bottom);
            ViewCompat.dispatchApplyWindowInsets(searchView(), wi);
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(binding.mainFrame);
    }

    @Override
    public boolean onSupportNavigateUp() {
        return NavigationUI.navigateUp(navController, appBarConfiguration) || super.onSupportNavigateUp();
    }
}