package com.mowtiie.dearest.ui.activities;

import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;

import com.mowtiie.dearest.DearestApp;
import com.mowtiie.dearest.R;
import com.mowtiie.dearest.backup.BackupManager;
import com.mowtiie.dearest.backup.BackupManager.Format;
import com.mowtiie.dearest.databinding.ActivityBackupBinding;
import com.mowtiie.dearest.databinding.DialogBackupPasswordBinding;
import com.mowtiie.dearest.databinding.DialogImportBinding;
import com.mowtiie.dearest.ui.InsetsUtil;
import com.mowtiie.dearest.ui.LoadingDialog;
import com.mowtiie.dearest.ui.viewmodel.BackupViewModel;
import com.mowtiie.dearest.ui.viewmodel.UnlockViewModel;
import com.mowtiie.dearest.ui.SecureDialogBuilder;

import java.time.LocalDate;
import java.util.Arrays;

public class BackupActivity extends DearestActivity {

    private ActivityBackupBinding binding;
    private BackupManager backupManager;
    private LoadingDialog loadingDialog;
    private BackupViewModel viewModel;
    private Uri pendingImportUri;

    private final ActivityResultLauncher<String> createEncrypted =
            registerForActivityResult(
                    new ActivityResultContracts.CreateDocument("application/octet-stream"),
                    uri -> viewModel.saveBackup(uri));

    private final ActivityResultLauncher<String> createJson =
            registerForActivityResult(
                    new ActivityResultContracts.CreateDocument("application/json"),
                    uri -> viewModel.savePlain(uri, Format.JSON));

    private final ActivityResultLauncher<String> createCsv =
            registerForActivityResult(
                    new ActivityResultContracts.CreateDocument("text/csv"),
                    uri -> viewModel.savePlain(uri, Format.CSV));

    private final ActivityResultLauncher<String> createText =
            registerForActivityResult(
                    new ActivityResultContracts.CreateDocument("text/plain"),
                    uri -> viewModel.savePlain(uri, Format.TEXT));

    private final ActivityResultLauncher<String[]> openBackup =
            registerForActivityResult(
                    new ActivityResultContracts.OpenDocument(),
                    this::onImportSource);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityBackupBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setSupportActionBar(binding.backupToolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        InsetsUtil.applyToolbarAndBottom(binding.backupRoot, binding.backupAppBar);
        InsetsUtil.limitContentWidth(binding.backupScroll);

        backupManager = DearestApp.from(this).backupManager();
        loadingDialog = new LoadingDialog(this);

        viewModel = new ViewModelProvider(this).get(BackupViewModel.class);
        viewModel.busy().observe(this, busy -> {
            if (Boolean.TRUE.equals(busy)) loadingDialog.show();
            else loadingDialog.dismiss();
        });
        viewModel.message().observe(this, message -> {
            if (message == null) return;
            toast(message);
            viewModel.messageShown();
        });
        DearestApp.from(this).lockState().observe(this, locked -> {
            if (Boolean.FALSE.equals(locked)) viewModel.onUnlocked();
        });

        binding.btnCreateBackup.setOnClickListener(v -> promptBackupPassword());
        binding.btnRestore.setOnClickListener(v -> openBackup.launch(new String[]{"*/*"}));
        binding.btnExportPlain.setOnClickListener(v -> warnThenExportPlain());
    }

    private void promptBackupPassword() {
        DialogBackupPasswordBinding dialogBinding =
                DialogBackupPasswordBinding.inflate(getLayoutInflater());

        AlertDialog dialog = new SecureDialogBuilder(this)
                .setTitle(R.string.backup_password_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            dialogBinding.backupPasswordLayout.setError(null);
            dialogBinding.backupPasswordConfirmLayout.setError(null);

            char[] p = extractChars(dialogBinding.backupPassword.getText());
            char[] c = extractChars(dialogBinding.backupPasswordConfirm.getText());
            if (!Arrays.equals(p, c)) {
                wipe(p); wipe(c);
                dialogBinding.backupPasswordConfirmLayout.setError(getString(R.string.backup_password_mismatch));
                return;
            }
            if (p.length < UnlockViewModel.MIN_PASSPHRASE_LENGTH) {
                wipe(p); wipe(c);
                dialogBinding.backupPasswordLayout.setError(getString(R.string.backup_password_short,
                        UnlockViewModel.MIN_PASSPHRASE_LENGTH));
                return;
            }
            wipe(c);
            viewModel.setPassword(p);
            dialog.dismiss();
            createEncrypted.launch(fileName("dearest-backup", "dearest"));
        }));

        dialog.show();
    }

    private void warnThenExportPlain() {
        new SecureDialogBuilder(this)
                .setTitle(R.string.backup_export_warning_title)
                .setMessage(R.string.backup_export_warning_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.backup_export_warning_continue, (d, w) -> chooseFormat())
                .show();
    }

    private void chooseFormat() {
        String[] formats = {"JSON", "CSV", getString(R.string.backup_format_text)};
        new SecureDialogBuilder(this)
                .setTitle(R.string.backup_choose_format)
                .setItems(formats, (d, which) -> {
                    switch (which) {
                        case 0: createJson.launch(fileName("dearest-entries", "json")); break;
                        case 1: createCsv.launch(fileName("dearest-entries", "csv")); break;
                        default: createText.launch(fileName("dearest-entries", "txt")); break;
                    }
                })
                .show();
    }

    private void onImportSource(@Nullable Uri uri) {
        if (uri == null) return;
        pendingImportUri = uri;

        DialogImportBinding dialogBinding = DialogImportBinding.inflate(getLayoutInflater());

        AlertDialog dialog = new SecureDialogBuilder(this)
                .setTitle(R.string.import_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.import_action, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            dialogBinding.importPasswordLayout.setError(null);

            char[] p = extractChars(dialogBinding.importPassword.getText());
            if (p.length == 0) {
                wipe(p);
                dialogBinding.importPasswordLayout.setError(getString(R.string.import_password_required));
                return;
            }

            boolean replaceAll = dialogBinding.replaceCheckbox.isChecked();
            Uri source = pendingImportUri;
            pendingImportUri = null;
            dialog.dismiss();
            loadingDialog.show();
            backupManager.importEncrypted(source, p, replaceAll, (ok, msg) -> {
                loadingDialog.dismiss();
                toast(ok ? getString(R.string.backup_restored) : orError(msg));
            });
        }));

        dialog.show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    protected void onDestroy() {
        loadingDialog.dismiss();
        super.onDestroy();
    }

    private String fileName(String prefix, String extension) {
        return prefix + "-" + LocalDate.now() + "." + extension;
    }

    private String orError(@Nullable String message) {
        return message != null ? message : getString(R.string.backup_import_failed);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private static char[] extractChars(Editable editable) {
        if (editable == null) return new char[0];
        char[] out = new char[editable.length()];
        editable.getChars(0, editable.length(), out, 0);
        return out;
    }

    private static void wipe(char[] array) {
        if (array != null) Arrays.fill(array, '\0');
    }
}