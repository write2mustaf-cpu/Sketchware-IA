package pro.sketchware.diagnostics;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import pro.sketchware.R;
import pro.sketchware.databinding.ActivityDiagnosticLogBinding;
import pro.sketchware.databinding.DialogDiagnosticDetailsBinding;

/** Settings screen that lists, filters, copies, shares, and clears diagnostic entries. */
public final class DiagnosticLogActivity extends BaseAppCompatActivity {
    private static final int REQUEST_NOTIFICATIONS = 4107;

    private ActivityDiagnosticLogBinding binding;
    private DiagnosticLogAdapter adapter;
    private List<DiagnosticEntry> allEntries = Collections.emptyList();
    private String query = "";
    private String levelFilter;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        binding = ActivityDiagnosticLogBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applyInsets();

        binding.toolbar.setNavigationOnClickListener(view -> finish());
        adapter = new DiagnosticLogAdapter(this::showDetails);
        binding.entriesList.setLayoutManager(new LinearLayoutManager(this));
        binding.entriesList.setAdapter(adapter);

        setupSearch();
        setupFilters();
        setupActions();
        requestNotificationPermission();
        DiagnosticLogger.breadcrumb("Diagnostic log opened");
        refresh();
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        refresh();
    }

    private void applyInsets() {
        View root = binding.getRoot();
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    private void setupSearch() {
        binding.searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence value, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence value, int start, int before, int count) {
                query = value == null ? "" : value.toString();
                refresh();
            }

            @Override
            public void afterTextChanged(Editable value) {
            }
        });
    }

    private void setupFilters() {
        binding.filterAll.setOnClickListener(view -> setLevelFilter(null));
        binding.filterCrash.setOnClickListener(view -> setLevelFilter(DiagnosticEntry.LEVEL_CRASH));
        binding.filterError.setOnClickListener(view -> setLevelFilter(DiagnosticEntry.LEVEL_ERROR));
        binding.filterWarning.setOnClickListener(view -> setLevelFilter(DiagnosticEntry.LEVEL_WARNING));
    }

    private void setLevelFilter(String level) {
        levelFilter = level;
        refresh();
    }

    private void setupActions() {
        binding.copyAll.setOnClickListener(view -> copyAll());
        binding.share.setOnClickListener(view -> shareAll());
        binding.clear.setOnClickListener(view -> confirmClear());
    }

    private void refresh() {
        if (binding == null) {
            return;
        }
        allEntries = DiagnosticStore.getInstance(this).snapshot();
        List<DiagnosticEntry> visible = filter(allEntries);
        adapter.submitList(visible);
        binding.emptyView.setText(allEntries.isEmpty()
                ? R.string.diagnostic_log_empty : R.string.diagnostic_log_no_results);
        binding.emptyView.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);
        binding.toolbar.setSubtitle(getString(R.string.diagnostic_log_entry_count, allEntries.size()));
    }

    private List<DiagnosticEntry> filter(List<DiagnosticEntry> entries) {
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<DiagnosticEntry> result = new ArrayList<>();
        for (DiagnosticEntry entry : entries) {
            if (levelFilter != null && !levelFilter.equals(entry.getLevel())) {
                continue;
            }
            if (!normalized.isEmpty() && !matches(entry, normalized)) {
                continue;
            }
            result.add(entry);
        }
        return result;
    }

    private boolean matches(DiagnosticEntry entry, String query) {
        String searchable = entry.getDisplayVersion() + '\n'
                + entry.getCategory() + '\n'
                + entry.getScreen() + '\n'
                + entry.getMessage() + '\n'
                + entry.getStackTrace() + '\n'
                + String.join("\n", entry.getBreadcrumbs());
        return searchable.toLowerCase(Locale.ROOT).contains(query);
    }

    private void showDetails(DiagnosticEntry entry) {
        DialogDiagnosticDetailsBinding details =
                DialogDiagnosticDetailsBinding.inflate(getLayoutInflater());
        details.detailsText.setText(DiagnosticFormatter.formatEntry(this, entry));
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.diagnostic_log_details_title)
                .setView(details.getRoot())
                .setPositiveButton(R.string.diagnostic_log_copy,
                        (dialog, which) -> copyText(DiagnosticFormatter.formatEntry(this, entry)))
                .setNeutralButton(R.string.diagnostic_log_share,
                        (dialog, which) -> shareText(DiagnosticFormatter.formatEntry(this, entry)))
                .setNegativeButton(R.string.diagnostic_log_close, null)
                .show();
    }

    private void copyAll() {
        List<DiagnosticEntry> entries = DiagnosticStore.getInstance(this).snapshot();
        if (entries.isEmpty()) {
            toast(R.string.diagnostic_log_nothing_to_copy);
            return;
        }
        copyText(DiagnosticFormatter.formatAll(this, entries));
    }

    private void shareAll() {
        List<DiagnosticEntry> entries = DiagnosticStore.getInstance(this).snapshot();
        if (entries.isEmpty()) {
            toast(R.string.diagnostic_log_nothing_to_copy);
            return;
        }
        shareText(DiagnosticFormatter.formatAll(this, entries));
    }

    private void copyText(String text) {
        try {
            ClipboardManager clipboard =
                    (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard == null) {
                return;
            }
            clipboard.setPrimaryClip(ClipData.newPlainText("diagnostic-log", text));
            toast(R.string.diagnostic_log_copied);
        } catch (RuntimeException exception) {
            DiagnosticLogger.logError("Diagnostics", "Clipboard copy failed", exception);
            toast(R.string.diagnostic_log_share_error);
        }
    }

    private void shareText(String text) {
        try {
            File file = new File(getCacheDir(), "diagnostic-log-" + System.currentTimeMillis() + ".txt");
            try (FileOutputStream output = new FileOutputStream(file)) {
                output.write(text.getBytes(StandardCharsets.UTF_8));
            }
            Uri uri = FileProvider.getUriForFile(
                    this, getPackageName() + ".provider", file);
            Intent intent = new Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.diagnostic_log_share_title))
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent,
                    getString(R.string.diagnostic_log_share_title)));
        } catch (Exception exception) {
            DiagnosticLogger.logError("Diagnostics", "Share failed", exception);
            toast(R.string.diagnostic_log_share_error);
        }
    }

    private void confirmClear() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.diagnostic_log_clear_title)
                .setMessage(R.string.diagnostic_log_clear_message)
                .setNegativeButton(R.string.common_word_cancel, null)
                .setPositiveButton(R.string.diagnostic_log_clear_confirm, (dialog, which) -> {
                    DiagnosticStore.getInstance(this).clear();
                    refresh();
                    toast(R.string.diagnostic_log_cleared);
                })
                .show();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
        }
    }

    private void toast(int message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            DiagnosticNotifier.ensureChannel(this);
        }
    }
}
