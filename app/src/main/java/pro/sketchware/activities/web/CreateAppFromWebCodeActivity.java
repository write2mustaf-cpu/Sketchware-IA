package pro.sketchware.activities.web;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import pro.sketchware.R;
import pro.sketchware.activities.web.ui.WebAppSettingsActivity;
import pro.sketchware.activities.web.ui.WebSettingsUi;

/** Creates a web code project from one of the bundled templates and opens the editor. */
public class CreateAppFromWebCodeActivity extends AppCompatActivity {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TextInputLayout tilName;
    private TextInputLayout tilPackage;
    private TextInputEditText etName;
    private TextInputEditText etPackage;
    private MaterialButton btnCreate;
    private LinearLayout templatesContainer;
    private List<WebTemplates.Template> templates;
    private int selected = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_web_code);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(WebSettingsUi.t("Create app from web code", "إنشاء تطبيق من كود الويب"));
        toolbar.setNavigationOnClickListener(v -> finish());

        tilName = findViewById(R.id.til_name);
        tilPackage = findViewById(R.id.til_package);
        etName = findViewById(R.id.et_name);
        etPackage = findViewById(R.id.et_package);
        btnCreate = findViewById(R.id.btn_create);
        templatesContainer = findViewById(R.id.templates_container);

        templates = WebTemplates.all();
        renderTemplates();
        btnCreate.setOnClickListener(v -> create());
    }

    private void renderTemplates() {
        templatesContainer.removeAllViews();
        for (int i = 0; i < templates.size(); i++) {
            templatesContainer.addView(buildTemplateCard(templates.get(i), i));
        }
    }

    private View buildTemplateCard(WebTemplates.Template template, int index) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(WebSettingsUi.dp(this, 14));
        card.setStrokeWidth(WebSettingsUi.dp(this, index == selected ? 2 : 1));
        card.setStrokeColor(index == selected ? 0xFF1F6FEB : 0xFFE5E7EB);
        card.setCardElevation(0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = WebSettingsUi.dp(this, 8);
        card.setLayoutParams(params);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(WebSettingsUi.dp(this, 14), WebSettingsUi.dp(this, 12),
                WebSettingsUi.dp(this, 14), WebSettingsUi.dp(this, 12));

        TextView badge = new TextView(this);
        badge.setText(String.valueOf(index + 1));
        badge.setTextSize(13f);
        badge.setTextColor(0xFFFFFFFF);
        badge.setGravity(android.view.Gravity.CENTER);
        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
        background.setColor(android.graphics.Color.parseColor(template.accent));
        background.setCornerRadius(WebSettingsUi.dp(this, 10));
        badge.setBackground(background);
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                WebSettingsUi.dp(this, 30), WebSettingsUi.dp(this, 30));
        badgeParams.rightMargin = WebSettingsUi.dp(this, 12);
        badge.setLayoutParams(badgeParams);
        row.addView(badge);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(this);
        title.setText("ar".equals(java.util.Locale.getDefault().getLanguage())
                ? template.nameAr : template.nameEn);
        title.setTextSize(14.5f);
        title.setTextColor(0xFF111827);
        texts.addView(title);

        TextView description = new TextView(this);
        description.setText("ar".equals(java.util.Locale.getDefault().getLanguage())
                ? template.descriptionAr : template.descriptionEn);
        description.setTextSize(11.5f);
        description.setTextColor(0xFF6B7280);
        texts.addView(description);
        row.addView(texts);

        TextView check = new TextView(this);
        check.setText(index == selected ? "✓" : "");
        check.setTextSize(16f);
        check.setTextColor(0xFF1F6FEB);
        row.addView(check);

        card.addView(row);
        card.setOnClickListener(v -> {
            selected = index;
            renderTemplates();
        });
        return card;
    }

    private void create() {
        tilName.setError(null);
        tilPackage.setError(null);
        String name = etName.getText() == null ? "" : etName.getText().toString().trim();
        if (name.isEmpty()) {
            tilName.setError(getString(R.string.web_error_name_required));
            return;
        }
        WebProjectConfig config = new WebProjectConfig();
        config.mode = WebProjectConfig.MODE_CODE;
        config.appName = name;
        config.packageName = etPackage.getText() == null ? "" : etPackage.getText().toString().trim();
        WebTemplates.Template template = templates.get(selected);

        btnCreate.setEnabled(false);
        executor.execute(() -> {
            try {
                String scId = WebProjectStore.createProject(this, config, null);
                WebTemplates.writeTo(scId, template);
                config.save(scId);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(WebSettingsUi.t("Project created", "تم إنشاء المشروع"))
                            .setMessage(WebSettingsUi.t("Start with the code editor or configure the app first.",
                                    "ابدأ بمحرر الأكواد أو اضبط إعدادات التطبيق أولاً."))
                            .setPositiveButton(WebSettingsUi.t("Open editor", "فتح المحرر"), (d, w) -> {
                                WebAppEditorActivity.start(this, scId);
                                finish();
                            })
                            .setNeutralButton(WebSettingsUi.t("App settings", "إعدادات التطبيق"), (d, w) -> {
                                WebAppSettingsActivity.start(this, scId);
                                finish();
                            })
                            .setNegativeButton(WebSettingsUi.t("Later", "لاحقاً"), (d, w) -> finish())
                            .show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    btnCreate.setEnabled(true);
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(WebSettingsUi.t("Could not create project", "تعذر إنشاء المشروع"))
                            .setMessage(e.getMessage() == null ? e.toString() : e.getMessage())
                            .setPositiveButton(R.string.web_done, null)
                            .show();
                });
            }
        });
    }

    @Override
    protected void onDestroy() {
        executor.shutdown();
        super.onDestroy();
    }
}
