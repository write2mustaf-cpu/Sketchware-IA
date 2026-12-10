package pro.sketchware.diagnostics;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.SwitchCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import pro.sketchware.BuildConfig;
import pro.sketchware.R;

public class DiagnosticsActivity extends com.besome.sketch.lib.base.BaseAppCompatActivity {

    private final List<DiagnosticEntry> visible = new ArrayList<>();
    private DiagnosticsAdapter adapter;
    private RecyclerView list;
    private View emptyState;
    private TextView summaryCrashes;
    private TextView summaryErrors;
    private TextView summaryWarnings;
    private TextView summaryVersion;
    private Spinner sectionSpinner;
    private Spinner versionSpinner;
    private Spinner dateSpinner;
    private TextInputEditText searchInput;
    private ChipGroup levelChips;
    private int levelFilter;
    private String sectionFilter = "";
    private String versionFilter = "";
    private int dateFilter;
    private String query = "";
    private boolean filtersReady;
    private boolean resumed;

    private final Diagnostics.Listener listener = this::refresh;

    public static void start(Context context, String entryId) {
        Intent intent = new Intent(context, DiagnosticsActivity.class);
        if (entryId != null) {
            intent.putExtra(Diagnostics.EXTRA_ENTRY_ID, entryId);
        }
        if (!(context instanceof Activity)) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        context.startActivity(intent);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_diagnostics);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(R.drawable.ic_mtrl_back);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.menu_diagnostics);
        MenuItem test = toolbar.getMenu().findItem(R.id.action_diagnostics_test);
        if (test != null) {
            test.setVisible(BuildConfig.DEBUG);
        }
        toolbar.setOnMenuItemClickListener(this::onMenuItem);

        summaryCrashes = findViewById(R.id.summary_crashes);
        summaryErrors = findViewById(R.id.summary_errors);
        summaryWarnings = findViewById(R.id.summary_warnings);
        summaryVersion = findViewById(R.id.summary_version);
        sectionSpinner = findViewById(R.id.section_spinner);
        versionSpinner = findViewById(R.id.version_spinner);
        dateSpinner = findViewById(R.id.date_spinner);
        searchInput = findViewById(R.id.search_input);
        levelChips = findViewById(R.id.level_chips);
        list = findViewById(R.id.diagnostics_list);
        emptyState = findViewById(R.id.empty_state);

        adapter = new DiagnosticsAdapter(entry ->
                DiagnosticsDetailActivity.start(this, entry.id));
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        findViewById(R.id.btn_copy_all).setOnClickListener(v -> Diagnostics.copyAll(this));
        findViewById(R.id.btn_export).setOnClickListener(v -> Diagnostics.shareAll(this));
        findViewById(R.id.btn_clear).setOnClickListener(v -> confirmClear());

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s == null ? "" : s.toString().trim().toLowerCase(Locale.ROOT);
                refresh();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        setupChips();
        setupSpinners();
        Diagnostics.addListener(listener);

        String entryId = getIntent().getStringExtra(Diagnostics.EXTRA_ENTRY_ID);
        if (entryId != null) {
            DiagnosticsDetailActivity.start(this, entryId);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        resumed = true;
        refresh();
    }

    @Override
    public void onPause() {
        resumed = false;
        super.onPause();
    }

    @Override
    public void onDestroy() {
        Diagnostics.removeListener(listener);
        super.onDestroy();
    }

    private boolean onMenuItem(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_diagnostics_copy_last) {
            String report = Diagnostics.buildLastReport();
            if (report.isEmpty()) {
                Toast.makeText(this, R.string.diagnostics_empty, Toast.LENGTH_SHORT).show();
            } else {
                Diagnostics.copyText(this, report, R.string.diagnostics_copied);
            }
            return true;
        }
        if (id == R.id.action_diagnostics_settings) {
            showSettingsDialog();
            return true;
        }
        if (id == R.id.action_diagnostics_test) {
            showTestDialog();
            return true;
        }
        return false;
    }

    private void setupChips() {
        addChip(R.string.diagnostics_all, 0);
        addChip(R.string.diagnostics_crashes, Diagnostics.CRASH);
        addChip(R.string.diagnostics_errors, Diagnostics.ERROR);
        addChip(R.string.diagnostics_warnings, Diagnostics.WARNING);
        addChip(R.string.diagnostics_info, Diagnostics.INFO);
        levelChips.setOnCheckedChangeListener((group, checkedId) -> {
            if (!filtersReady) {
                return;
            }
            Chip chip = group.findViewById(checkedId);
            levelFilter = chip == null || !(chip.getTag() instanceof Integer)
                    ? 0 : (Integer) chip.getTag();
            refresh();
        });
        filtersReady = true;
    }

    private void addChip(int textRes, int level) {
        Chip chip = new Chip(this);
        chip.setText(textRes);
        chip.setCheckable(true);
        chip.setTag(level);
        chip.setId(View.generateViewId());
        chip.setChecked(level == 0);
        levelChips.addView(chip);
    }

    private void setupSpinners() {
        List<String> sections = new ArrayList<>();
        sections.add(getString(R.string.diagnostics_all));
        List<String> sortedSections = new ArrayList<>(Diagnostics.getSections());
        Collections.sort(sortedSections);
        sections.addAll(sortedSections);
        setSpinner(sectionSpinner, sections, 0, index -> {
            sectionFilter = index <= 0 ? "" : sections.get(index);
            refresh();
        });

        List<String> versions = new ArrayList<>();
        versions.add(getString(R.string.diagnostics_all));
        List<String> sortedVersions = new ArrayList<>(Diagnostics.getVersions());
        Collections.sort(sortedVersions);
        versions.addAll(sortedVersions);
        setSpinner(versionSpinner, versions, 0, index -> {
            versionFilter = index <= 0 ? "" : versions.get(index);
            refresh();
        });

        List<String> dates = new ArrayList<>();
        dates.add(getString(R.string.diagnostics_all));
        dates.add(getString(R.string.diagnostics_today));
        dates.add(getString(R.string.diagnostics_week));
        dates.add(getString(R.string.diagnostics_month));
        setSpinner(dateSpinner, dates, 0, index -> {
            dateFilter = index;
            refresh();
        });
    }

    private void setSpinner(Spinner spinner, List<String> values, int selected,
                            java.util.function.IntConsumer onSelect) {
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, values);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(spinnerAdapter);
        spinner.setSelection(selected);
        spinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                       int position, long id) {
                onSelect.accept(position);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
    }

    private void refresh() {
        if (!resumed || adapter == null) {
            return;
        }
        List<DiagnosticEntry> all = Diagnostics.getEntries();
        visible.clear();
        for (DiagnosticEntry entry : all) {
            if (matches(entry)) {
                visible.add(entry);
            }
        }
        adapter.setItems(visible);
        emptyState.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);
        list.setVisibility(visible.isEmpty() ? View.GONE : View.VISIBLE);
        summaryCrashes.setText(String.valueOf(Diagnostics.countLevel(Diagnostics.CRASH)));
        summaryErrors.setText(String.valueOf(Diagnostics.countLevel(Diagnostics.ERROR)));
        summaryWarnings.setText(String.valueOf(Diagnostics.countLevel(Diagnostics.WARNING)));
        summaryVersion.setText(getString(R.string.diagnostics_version) + ": "
                + Diagnostics.getVersionName() + " (" + Diagnostics.getVersionCode() + ") - "
                + Diagnostics.getBuildType() + " · " + all.size() + " "
                + getString(R.string.diagnostics_count));
    }

    private boolean matches(DiagnosticEntry entry) {
        if (levelFilter != 0 && entry.level != levelFilter) {
            return false;
        }
        if (!sectionFilter.isEmpty() && !sectionFilter.equals(entry.section)) {
            return false;
        }
        if (!versionFilter.isEmpty()) {
            String version = entry.versionName + " (" + entry.versionCode + ")";
            if (!versionFilter.equals(version)) {
                return false;
            }
        }
        if (dateFilter > 0) {
            long cutoff;
            if (dateFilter == 1) {
                Calendar calendar = Calendar.getInstance();
                calendar.set(Calendar.HOUR_OF_DAY, 0);
                calendar.set(Calendar.MINUTE, 0);
                calendar.set(Calendar.SECOND, 0);
                calendar.set(Calendar.MILLISECOND, 0);
                cutoff = calendar.getTimeInMillis();
            } else {
                cutoff = System.currentTimeMillis()
                        - (dateFilter == 2 ? 7L : 30L) * 86_400_000L;
            }
            if (entry.timestamp < cutoff) {
                return false;
            }
        }
        if (!query.isEmpty()) {
            String haystack = (entry.message + " " + entry.section + " " + entry.screen + " "
                    + entry.type + " " + entry.stackTrace + " " + entry.breadcrumbs)
                    .toLowerCase(Locale.ROOT);
            if (!haystack.contains(query)) {
                return false;
            }
        }
        return true;
    }

    private void confirmClear() {
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.diagnostics_clear)
                .setMessage(R.string.diagnostics_clear_confirm)
                .setPositiveButton(R.string.common_word_delete, (dialog, which) -> {
                    Diagnostics.clearAll();
                    Toast.makeText(this, R.string.diagnostics_cleared,
                            Toast.LENGTH_SHORT).show();
                    refresh();
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showSettingsDialog() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        content.setPadding(padding, padding, padding, padding);

        SwitchCompat enabled = new SwitchCompat(this);
        enabled.setText(R.string.diagnostics_enabled);
        enabled.setChecked(Diagnostics.isEnabled());
        content.addView(enabled);

        SwitchCompat notify = new SwitchCompat(this);
        notify.setText(R.string.diagnostics_notifications);
        notify.setChecked(Diagnostics.isNotifyEnabled());
        content.addView(notify);

        TextView maxLabel = new TextView(this);
        maxLabel.setText(R.string.diagnostics_max_entries);
        content.addView(maxLabel);
        EditText max = new EditText(this);
        max.setInputType(InputType.TYPE_CLASS_NUMBER);
        max.setText(String.valueOf(Diagnostics.getMaxEntries()));
        content.addView(max);

        TextView retentionLabel = new TextView(this);
        retentionLabel.setText(R.string.diagnostics_retention);
        content.addView(retentionLabel);
        EditText retention = new EditText(this);
        retention.setInputType(InputType.TYPE_CLASS_NUMBER);
        retention.setText(String.valueOf(Diagnostics.getRetentionDays()));
        content.addView(retention);

        TextView detailLabel = new TextView(this);
        detailLabel.setText(R.string.diagnostics_detail);
        content.addView(detailLabel);
        Spinner detail = new Spinner(this);
        String[] detailValues = {getString(R.string.diagnostics_detail_full),
                getString(R.string.diagnostics_detail_basic)};
        ArrayAdapter<String> detailAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, detailValues);
        detailAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        detail.setAdapter(detailAdapter);
        detail.setSelection("basic".equals(Diagnostics.getDetailLevel()) ? 1 : 0);
        content.addView(detail, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.diagnostics_settings_title)
                .setView(content)
                .setPositiveButton(R.string.common_word_save, (dialog, which) -> {
                    Diagnostics.setEnabled(enabled.isChecked());
                    Diagnostics.setNotifyEnabled(notify.isChecked());
                    Diagnostics.setMaxEntries(parseInt(max.getText().toString(),
                            Diagnostics.getMaxEntries()));
                    Diagnostics.setRetentionDays(parseInt(retention.getText().toString(),
                            Diagnostics.getRetentionDays()));
                    Diagnostics.setDetailLevel(detail.getSelectedItemPosition() == 1
                            ? "basic" : "full");
                    Toast.makeText(this, R.string.diagnostics_saved,
                            Toast.LENGTH_SHORT).show();
                    refresh();
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private void showTestDialog() {
        if (!BuildConfig.DEBUG) {
            return;
        }
        String[] items = {
                getString(R.string.diagnostics_test_error),
                getString(R.string.diagnostics_test_crash),
                getString(R.string.diagnostics_test_network),
                getString(R.string.diagnostics_test_storage),
                getString(R.string.diagnostics_test_duplicate),
                getString(R.string.diagnostics_test_bulk)
        };
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.diagnostics_test)
                .setItems(items, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            Diagnostics.log(Diagnostics.ERROR, "test",
                                    "Test error from diagnostics screen",
                                    new RuntimeException("Diagnostics test error"));
                            break;
                        case 1:
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                                throw new RuntimeException("Diagnostics deliberate crash");
                            });
                            break;
                        case 2:
                            Diagnostics.network("GET",
                                    "https://example.com/api?token=secret", 500, 1200,
                                    new java.io.IOException("Test network failure"));
                            break;
                        case 3:
                            Diagnostics.storage("write", "/data/test/file.txt",
                                    new java.io.IOException("Test storage failure"));
                            break;
                        case 4:
                            for (int i = 0; i < 10; i++) {
                                Diagnostics.log(Diagnostics.WARNING, "test",
                                        "Repeated test warning", null);
                            }
                            break;
                        case 5:
                            new Thread(() -> {
                                for (int i = 0; i < 600; i++) {
                                    Diagnostics.log(Diagnostics.INFO, "test",
                                            "Bulk diagnostic record " + i);
                                }
                                runOnUiThread(() -> Toast.makeText(this,
                                        R.string.diagnostics_test_done,
                                        Toast.LENGTH_SHORT).show());
                            }, "diagnostics-test-bulk").start();
                            break;
                        default:
                            break;
                    }
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }
}
