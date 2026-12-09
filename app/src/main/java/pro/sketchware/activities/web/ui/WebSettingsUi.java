package pro.sketchware.activities.web.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * Small builder used by the web app settings screen: collapsible cards with rows that stay
 * readable on small screens and never overflow the window.
 */
public final class WebSettingsUi {

    public interface Group {
        LinearLayout content();

        void add(View view);
    }

    private WebSettingsUi() {
    }

    public static String t(String english, String arabic) {
        return "ar".equals(Locale.getDefault().getLanguage()) ? arabic : english;
    }

    public static MaterialCardView card(Context context) {
        MaterialCardView card = new MaterialCardView(context);
        card.setRadius(dp(context, 16));
        card.setCardElevation(dp(context, 1));
        card.setStrokeWidth(dp(context, 1));
        card.setStrokeColor(0x1A000000);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(context, 10);
        card.setLayoutParams(params);
        return card;
    }

    public static Group addGroup(Context context, LinearLayout parent, String title, String subtitle,
                                 boolean expanded) {
        MaterialCardView card = card(context);
        LinearLayout wrapper = new LinearLayout(context);
        wrapper.setOrientation(LinearLayout.VERTICAL);

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
        header.setBackgroundColor(Color.TRANSPARENT);

        LinearLayout titles = new LinearLayout(context);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titlesParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titles.setLayoutParams(titlesParams);

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextSize(16f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setTextColor(0xFF111827);
        titles.addView(titleView);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subtitleView = new TextView(context);
            subtitleView.setText(subtitle);
            subtitleView.setTextSize(12f);
            subtitleView.setTextColor(0xFF6B7280);
            subtitleView.setPadding(0, dp(context, 2), 0, 0);
            titles.addView(subtitleView);
        }
        header.addView(titles);

        TextView chevron = new TextView(context);
        chevron.setText(expanded ? "▾" : "▸");
        chevron.setTextSize(16f);
        chevron.setTextColor(0xFF6B7280);
        chevron.setPadding(dp(context, 8), 0, 0, 0);
        header.addView(chevron);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(context, 16), 0, dp(context, 16), dp(context, 12));
        content.setVisibility(expanded ? View.VISIBLE : View.GONE);

        header.setOnClickListener(v -> {
            boolean show = content.getVisibility() != View.VISIBLE;
            content.setVisibility(show ? View.VISIBLE : View.GONE);
            chevron.setText(show ? "▾" : "▸");
        });

        wrapper.addView(header);
        wrapper.addView(content);
        card.addView(wrapper);
        parent.addView(card);

        return new Group() {
            @Override
            public LinearLayout content() {
                return content;
            }

            @Override
            public void add(View view) {
                content.addView(view);
            }
        };
    }

    public static void divider(Context context, Group group) {
        View line = new View(context);
        line.setBackgroundColor(0x14000000);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(context, 0.6f)));
        params.topMargin = dp(context, 6);
        params.bottomMargin = dp(context, 2);
        line.setLayoutParams(params);
        group.add(line);
    }

    public static void switchRow(Context context, Group group, String label, String hint,
                                 boolean value, Consumer<Boolean> onChange) {
        LinearLayout row = row(context);
        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(context);
        title.setText(label);
        title.setTextSize(14f);
        title.setTextColor(0xFF111827);
        texts.addView(title);

        if (hint != null && !hint.isEmpty()) {
            TextView subtitle = new TextView(context);
            subtitle.setText(hint);
            subtitle.setTextSize(11.5f);
            subtitle.setTextColor(0xFF6B7280);
            subtitle.setPadding(0, dp(context, 2), dp(context, 8), 0);
            texts.addView(subtitle);
        }
        row.addView(texts);

        SwitchMaterial toggle = new SwitchMaterial(context);
        toggle.setChecked(value);
        toggle.setOnCheckedChangeListener((buttonView, checked) -> onChange.accept(checked));
        row.addView(toggle);
        group.add(row);
    }

    public static EditText textRow(Context context, Group group, String label, String hint,
                                   String value, Consumer<String> onChanged) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, dp(context, 8), 0, dp(context, 6));

        TextView title = new TextView(context);
        title.setText(label);
        title.setTextSize(13f);
        title.setTextColor(0xFF374151);
        column.addView(title);

        EditText input = new EditText(context);
        input.setHint(hint);
        input.setText(value == null ? "" : value);
        input.setTextSize(14f);
        input.setSingleLine(true);
        input.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10));
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xFFF9FAFB);
        background.setCornerRadius(dp(context, 10));
        background.setStroke(dp(context, 1), 0xFFD1D5DB);
        input.setBackground(background);
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputParams.topMargin = dp(context, 4);
        input.setLayoutParams(inputParams);
        input.addTextChangedListener(new SimpleWatcher(onChanged));
        column.addView(input);
        group.add(column);
        return input;
    }

    public static EditText multilineRow(Context context, Group group, String label, String hint,
                                        String value, Consumer<String> onChanged) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, dp(context, 8), 0, dp(context, 6));

        TextView title = new TextView(context);
        title.setText(label);
        title.setTextSize(13f);
        title.setTextColor(0xFF374151);
        column.addView(title);

        EditText input = new EditText(context);
        input.setHint(hint);
        input.setText(value == null ? "" : value);
        input.setTextSize(13f);
        input.setMinLines(3);
        input.setMaxLines(8);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10));
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xFFF9FAFB);
        background.setCornerRadius(dp(context, 10));
        background.setStroke(dp(context, 1), 0xFFD1D5DB);
        input.setBackground(background);
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputParams.topMargin = dp(context, 4);
        input.setLayoutParams(inputParams);
        input.addTextChangedListener(new SimpleWatcher(onChanged));
        column.addView(input);
        group.add(column);
        return input;
    }

    public static void numberRow(Context context, Group group, String label, int value,
                                 Consumer<Integer> onChanged) {
        EditText input = textRow(context, group, label, "", String.valueOf(value), raw -> {
            try {
                onChanged.accept(Integer.parseInt(raw.trim()));
            } catch (NumberFormatException ignored) {
            }
        });
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
    }

    public static void choiceRow(Context context, Group group, String label, String[] options,
                                 int selected, Consumer<Integer> onSelected) {
        LinearLayout row = row(context);
        TextView title = new TextView(context);
        title.setText(label);
        title.setTextSize(14f);
        title.setTextColor(0xFF111827);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(title);

        TextView value = new TextView(context);
        value.setText(selected >= 0 && selected < options.length ? options[selected] : "");
        value.setTextSize(13f);
        value.setTextColor(0xFF1F6FEB);
        row.addView(value);
        group.add(row);

        row.setOnClickListener(v -> {
            int checked = selected;
            new android.app.AlertDialog.Builder(context)
                    .setTitle(label)
                    .setSingleChoiceItems(options, checked, (dialog, which) -> {
                        value.setText(options[which]);
                        onSelected.accept(which);
                        dialog.dismiss();
                    })
                    .setNegativeButton(t("Cancel", "إلغاء"), null)
                    .show();
        });
    }

    public static void colorRow(Context context, Group group, String label, String value,
                                Consumer<String> onChanged) {
        LinearLayout row = row(context);
        TextView title = new TextView(context);
        title.setText(label);
        title.setTextSize(14f);
        title.setTextColor(0xFF111827);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(title);

        View swatch = new View(context);
        LinearLayout.LayoutParams swatchParams = new LinearLayout.LayoutParams(dp(context, 24), dp(context, 24));
        swatchParams.rightMargin = dp(context, 8);
        swatch.setLayoutParams(swatchParams);
        GradientDrawable swatchBg = new GradientDrawable();
        swatchBg.setCornerRadius(dp(context, 6));
        swatchBg.setColor(safeColor(value, 0xFF1F6FEB));
        swatchBg.setStroke(dp(context, 1), 0x33000000);
        swatch.setBackground(swatchBg);
        row.addView(swatch);

        TextView current = new TextView(context);
        current.setText(value);
        current.setTextSize(12f);
        current.setTextColor(0xFF6B7280);
        row.addView(current);
        group.add(row);

        row.setOnClickListener(v -> {
            EditText input = new EditText(context);
            input.setText(value);
            input.setSingleLine(true);
            new android.app.AlertDialog.Builder(context)
                    .setTitle(label)
                    .setView(input)
                    .setPositiveButton(t("Apply", "تطبيق"), (dialog, which) -> {
                        String raw = input.getText().toString().trim();
                        if (!raw.startsWith("#")) {
                            raw = "#" + raw;
                        }
                        if (raw.matches("#[0-9a-fA-F]{6,8}")) {
                            current.setText(raw);
                            swatchBg.setColor(safeColor(raw, 0xFF1F6FEB));
                            onChanged.accept(raw);
                        }
                    })
                    .setNegativeButton(t("Cancel", "إلغاء"), null)
                    .show();
        });
    }

    public static void actionRow(Context context, Group group, String label, String valueLabel, Runnable action) {
        LinearLayout row = row(context);
        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(context);
        title.setText(label);
        title.setTextSize(14f);
        title.setTextColor(0xFF111827);
        texts.addView(title);

        if (valueLabel != null && !valueLabel.isEmpty()) {
            TextView value = new TextView(context);
            value.setText(valueLabel);
            value.setTextSize(11.5f);
            value.setTextColor(0xFF6B7280);
            value.setSingleLine(true);
            value.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            texts.addView(value);
        }
        row.addView(texts);

        TextView arrow = new TextView(context);
        arrow.setText("›");
        arrow.setTextSize(20f);
        arrow.setTextColor(0xFF9CA3AF);
        row.addView(arrow);
        group.add(row);
        row.setOnClickListener(v -> action.run());
    }

    public static void note(Context context, Group group, String text) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(11.5f);
        view.setTextColor(0xFF6B7280);
        view.setPadding(0, dp(context, 6), 0, dp(context, 8));
        group.add(view);
    }

    public static void sectionTitle(Context context, Group group, String title) {
        TextView view = new TextView(context);
        view.setText(title);
        view.setTextSize(12f);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setTextColor(0xFF1F6FEB);
        view.setPadding(0, dp(context, 12), 0, dp(context, 4));
        group.add(view);
    }

    private static LinearLayout row(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(context, 10), 0, dp(context, 10));
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    public static int dp(Context context, float value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static int safeColor(String raw, int fallback) {
        try {
            return Color.parseColor(raw);
        } catch (Exception e) {
            return fallback;
        }
    }

    public static void imagePreview(Context context, Group group, android.graphics.Bitmap bitmap) {
        ImageView image = new ImageView(context);
        image.setImageBitmap(bitmap);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(context, 72), dp(context, 72));
        params.gravity = Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(context, 8);
        image.setLayoutParams(params);
        group.add(image);
    }

    private static final class SimpleWatcher implements android.text.TextWatcher {
        private final Consumer<String> consumer;

        SimpleWatcher(Consumer<String> consumer) {
            this.consumer = consumer;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
            consumer.accept(s == null ? "" : s.toString());
        }

        @Override
        public void afterTextChanged(android.text.Editable s) {
        }
    }
}
