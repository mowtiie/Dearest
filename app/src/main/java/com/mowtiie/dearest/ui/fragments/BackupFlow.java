package com.mowtiie.dearest.ui.fragments;

import android.content.Context;
import android.net.Uri;
import android.text.Editable;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.mowtiie.dearest.DearestApp;
import com.mowtiie.dearest.R;
import com.mowtiie.dearest.backup.BackupManager.FileKind;
import com.mowtiie.dearest.backup.BackupManager.Format;
import com.mowtiie.dearest.databinding.DialogBackupPasswordBinding;
import com.mowtiie.dearest.databinding.DialogImportBinding;
import com.mowtiie.dearest.ui.SecureDialogBuilder;
import com.mowtiie.dearest.ui.viewmodel.BackupViewModel;
import com.mowtiie.dearest.ui.viewmodel.UnlockViewModel;

import java.time.LocalDate;
import java.util.Arrays;

/**
 * The dialogs and file pickers behind Import and Export in Settings. The work itself belongs to
 * the activity's {@link BackupViewModel}, so it finishes even if Settings is left.
 */
final class BackupFlow {

    private final Fragment fragment;

    private final ActivityResultLauncher<String> createEncrypted;
    private final ActivityResultLauncher<String> createJson;
    private final ActivityResultLauncher<String> createCsv;
    private final ActivityResultLauncher<String> createText;
    private final ActivityResultLauncher<String[]> openFile;

    /** Must be built with the fragment, which is when launchers may be registered. */
    BackupFlow(Fragment fragment) {
        this.fragment = fragment;
        createEncrypted = create("application/octet-stream", uri -> viewModel().saveBackup(uri));
        createJson = create("application/json", uri -> viewModel().savePlain(uri, Format.JSON));
        createCsv = create("text/csv", uri -> viewModel().savePlain(uri, Format.CSV));
        createText = create("text/plain", uri -> viewModel().savePlain(uri, Format.TEXT));
        openFile = fragment.registerForActivityResult(
                new ActivityResultContracts.OpenDocument(), this::onImportSource);
    }

    private ActivityResultLauncher<String> create(
            String mimeType, androidx.activity.result.ActivityResultCallback<Uri> onChosen) {
        return fragment.registerForActivityResult(
                new ActivityResultContracts.CreateDocument(mimeType), onChosen);
    }

    void startImport() {
        openFile.launch(new String[]{"*/*"});
    }

    void startExport() {
        String[] kinds = {
                fragment.getString(R.string.export_encrypted),
                fragment.getString(R.string.export_plain)};
        new SecureDialogBuilder(fragment.requireContext())
                .setTitle(R.string.settings_export)
                .setItems(kinds, (d, which) -> {
                    if (which == 0) promptBackupPassword();
                    else warnThenExportPlain();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private BackupViewModel viewModel() {
        return new ViewModelProvider(fragment.requireActivity()).get(BackupViewModel.class);
    }

    private void promptBackupPassword() {
        DialogBackupPasswordBinding binding =
                DialogBackupPasswordBinding.inflate(fragment.getLayoutInflater());

        AlertDialog dialog = new SecureDialogBuilder(fragment.requireContext())
                .setTitle(R.string.backup_password_title)
                .setView(binding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            binding.backupPasswordLayout.setError(null);
            binding.backupPasswordConfirmLayout.setError(null);

            char[] p = extractChars(binding.backupPassword.getText());
            char[] c = extractChars(binding.backupPasswordConfirm.getText());
            if (!Arrays.equals(p, c)) {
                wipe(p); wipe(c);
                binding.backupPasswordConfirmLayout.setError(
                        fragment.getString(R.string.backup_password_mismatch));
                return;
            }
            if (p.length < UnlockViewModel.MIN_PASSPHRASE_LENGTH) {
                wipe(p); wipe(c);
                binding.backupPasswordLayout.setError(fragment.getResources().getQuantityString(
                        R.plurals.backup_password_short, UnlockViewModel.MIN_PASSPHRASE_LENGTH,
                        UnlockViewModel.MIN_PASSPHRASE_LENGTH));
                return;
            }
            wipe(c);
            viewModel().setPassword(p);
            dialog.dismiss();
            createEncrypted.launch(fileName("dearest-backup", "dearest"));
        }));

        dialog.show();
    }

    private void warnThenExportPlain() {
        new SecureDialogBuilder(fragment.requireContext())
                .setTitle(R.string.backup_export_warning_title)
                .setMessage(R.string.backup_export_warning_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.backup_export_warning_continue, (d, w) -> chooseFormat())
                .show();
    }

    private void chooseFormat() {
        String[] formats = {"JSON", "CSV", fragment.getString(R.string.backup_format_text)};
        new SecureDialogBuilder(fragment.requireContext())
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
        Context context = fragment.requireContext();
        DearestApp.from(context).backupManager().inspect(uri, kind -> {
            if (fragment.getContext() == null) return;
            if (kind == FileKind.UNKNOWN) {
                Toast.makeText(fragment.getContext(), R.string.import_not_an_export,
                        Toast.LENGTH_LONG).show();
                return;
            }
            confirmImport(uri, kind == FileKind.ENCRYPTED);
        });
    }

    private void confirmImport(Uri source, boolean encrypted) {
        DialogImportBinding binding = DialogImportBinding.inflate(fragment.getLayoutInflater());
        binding.importPasswordLayout.setVisibility(encrypted ? View.VISIBLE : View.GONE);

        AlertDialog dialog = new SecureDialogBuilder(fragment.requireContext())
                .setTitle(R.string.import_title)
                .setView(binding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.import_action, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            char[] password = null;
            if (encrypted) {
                binding.importPasswordLayout.setError(null);
                password = extractChars(binding.importPassword.getText());
                if (password.length == 0) {
                    binding.importPasswordLayout.setError(
                            fragment.getString(R.string.import_password_required));
                    return;
                }
            }
            viewModel().importFile(source, password, binding.replaceCheckbox.isChecked());
            dialog.dismiss();
        }));

        dialog.show();
    }

    private static String fileName(String prefix, String extension) {
        return prefix + "-" + LocalDate.now() + "." + extension;
    }

    private static char[] extractChars(@Nullable Editable editable) {
        if (editable == null) return new char[0];
        char[] out = new char[editable.length()];
        editable.getChars(0, editable.length(), out, 0);
        return out;
    }

    private static void wipe(char[] array) {
        Arrays.fill(array, '\0');
    }
}
