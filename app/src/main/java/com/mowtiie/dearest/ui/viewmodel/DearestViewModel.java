package com.mowtiie.dearest.ui.viewmodel;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;

import com.mowtiie.dearest.DearestApp;
import com.mowtiie.dearest.data.repository.DearestRepository;
import com.mowtiie.dearest.security.KeyManager;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public abstract class DearestViewModel extends AndroidViewModel {

    protected final ExecutorService io = Executors.newSingleThreadExecutor();
    protected final Handler main = new Handler(Looper.getMainLooper());

    private final DearestRepository repository;

    protected DearestViewModel(@NonNull Application application) {
        this(application, null);
    }

    /** For tests: use the given repository instead of the application's. */
    protected DearestViewModel(@NonNull Application application, DearestRepository repository) {
        super(application);
        this.repository = repository;
    }

    protected DearestApp app() {
        return (DearestApp) getApplication();
    }

    protected KeyManager keyManager() {
        return app().keyManager();
    }

    protected DearestRepository repository() {
        return repository != null ? repository : app().repository();
    }

    /** The order last chosen on a page. An unknown one, say from a newer version, is ignored. */
    protected <E extends Enum<E>> E savedSort(String page, E fallback) {
        String saved = app().displayPrefs().getSort(page);
        for (E order : fallback.getDeclaringClass().getEnumConstants()) {
            if (order.name().equals(saved)) return order;
        }
        return fallback;
    }

    protected void saveSort(String page, Enum<?> order) {
        app().displayPrefs().setSort(page, order.name());
    }

    @Override
    protected void onCleared() {
        io.shutdownNow();
    }
}
