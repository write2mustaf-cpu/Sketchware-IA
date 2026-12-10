package pro.sketchware.fragments.settings.appearance;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.card.MaterialCardView;

import pro.sketchware.R;
import pro.sketchware.utility.ThemeUtils;
import pro.sketchware.utility.theme.ThemeManager;

final class ThemePreviewCard extends MaterialCardView {

    private final ImageView check;
    private final int theme;

    ThemePreviewCard(Context context, int theme, String title, String description,
                     boolean selected, View.OnClickListener listener) {
        super(context);
        this.theme = theme;
        setCheckable(true);
        setClickable(true);
        setFocusable(true);
        setCardBackgroundColor(ThemeUtils.getColor(context, R.attr.colorSurfaceContainer));
        setRadius(dp(20));
        setUseCompatPadding(false);
        setCardElevation(0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(12);
        setLayoutParams(params);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        FrameLayout preview = buildPreview(context, theme);
        root.addView(preview, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(112)));

        LinearLayout info = new LinearLayout(context);
        info.setOrientation(LinearLayout.HORIZONTAL);
        info.setGravity(Gravity.CENTER_VERTICAL);
        info.setPadding(dp(16), dp(12), dp(16), dp(14));

        ImageView icon = new ImageView(context);
        icon.setImageResource(ThemeManager.iconFor(theme));
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(
                ThemeUtils.getColor(context, R.attr.colorOnSurfaceVariant)));
        info.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));

        LinearLayout text = new LinearLayout(context);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setPadding(dp(14), 0, dp(12), 0);
        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextSize(16);
        titleView.setTypeface(titleView.getTypeface(), android.graphics.Typeface.BOLD);
        titleView.setTextColor(ThemeUtils.getColor(context, R.attr.colorOnSurface));
        TextView descriptionView = new TextView(context);
        descriptionView.setText(description);
        descriptionView.setTextSize(12);
        descriptionView.setTextColor(ThemeUtils.getColor(context, R.attr.colorOnSurfaceVariant));
        text.addView(titleView);
        text.addView(descriptionView);
        info.addView(text, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        check = new ImageView(context);
        check.setImageResource(R.drawable.ic_mtrl_check);
        check.setContentDescription(context.getString(R.string.settings_theme_selected));
        check.setPadding(dp(5), dp(5), dp(5), dp(5));
        info.addView(check, new LinearLayout.LayoutParams(dp(28), dp(28)));

        root.addView(info);
        addView(root);
        setSelected(selected);
        setOnClickListener(v -> {
            animate().scaleX(0.985f).scaleY(0.985f).setDuration(70)
                    .withEndAction(() -> animate().scaleX(1f).scaleY(1f).setDuration(110).start())
                    .start();
            listener.onClick(v);
        });
    }

    void setSelectedState(boolean selected) {
        setSelected(selected);
        setChecked(selected);
        int primary = ThemeUtils.getColor(getContext(), R.attr.colorPrimary);
        int outline = ThemeUtils.getColor(getContext(), R.attr.colorOutlineVariant);
        setStrokeColor(selected ? primary : outline);
        setStrokeWidth(selected ? dp(2) : dp(1));
        check.setVisibility(selected ? VISIBLE : INVISIBLE);
        check.setImageTintList(android.content.res.ColorStateList.valueOf(
                ThemeUtils.getColor(getContext(), R.attr.colorOnPrimaryContainer)));
        GradientDrawable badge = new GradientDrawable();
        badge.setShape(GradientDrawable.OVAL);
        badge.setColor(ThemeUtils.getColor(getContext(),
                R.attr.colorPrimaryContainer));
        check.setBackground(badge);
    }

    int getThemeId() {
        return theme;
    }

    private FrameLayout buildPreview(Context context, int themeId) {
        ThemeManager.PreviewPalette palette = ThemeManager.paletteFor(context, themeId);
        FrameLayout frame = new FrameLayout(context);
        GradientDrawable background = new GradientDrawable();
        background.setColor(palette.background());
        background.setCornerRadii(new float[]{dp(20), dp(20), dp(20), dp(20), 0, 0, 0, 0});
        frame.setBackground(background);
        frame.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout sample = new LinearLayout(context);
        sample.setOrientation(LinearLayout.VERTICAL);
        sample.setPadding(dp(10), dp(9), dp(10), dp(9));
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(palette.surface());
        surface.setCornerRadius(dp(12));
        sample.setBackground(surface);
        frame.addView(sample, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout top = new LinearLayout(context);
        top.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < 3; i++) {
            View dot = new View(context);
            GradientDrawable dotBackground = new GradientDrawable();
            dotBackground.setShape(GradientDrawable.OVAL);
            dotBackground.setColor(i == 0 ? palette.primary()
                    : i == 1 ? palette.primaryContainer() : palette.secondaryText());
            dot.setBackground(dotBackground);
            LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(6), dp(6));
            dotParams.setMarginEnd(dp(4));
            top.addView(dot, dotParams);
        }
        View spacer = new View(context);
        top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        View accentPill = new View(context);
        GradientDrawable pillBackground = new GradientDrawable();
        pillBackground.setColor(palette.primary());
        pillBackground.setCornerRadius(dp(4));
        accentPill.setBackground(pillBackground);
        top.addView(accentPill, new LinearLayout.LayoutParams(dp(34), dp(8)));
        sample.addView(top, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        View title = new View(context);
        GradientDrawable titleBackground = new GradientDrawable();
        titleBackground.setColor(palette.text());
        titleBackground.setCornerRadius(dp(3));
        title.setBackground(titleBackground);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(dp(116), dp(7));
        titleParams.topMargin = dp(9);
        sample.addView(title, titleParams);

        View subtitle = new View(context);
        GradientDrawable subtitleBackground = new GradientDrawable();
        subtitleBackground.setColor(palette.secondaryText());
        subtitleBackground.setCornerRadius(dp(2));
        subtitle.setBackground(subtitleBackground);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(dp(78), dp(4));
        subtitleParams.topMargin = dp(5);
        sample.addView(subtitle, subtitleParams);

        View button = new View(context);
        GradientDrawable buttonBackground = new GradientDrawable();
        buttonBackground.setColor(palette.primaryContainer());
        buttonBackground.setCornerRadius(dp(5));
        button.setBackground(buttonBackground);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(dp(52), dp(12));
        buttonParams.topMargin = dp(9);
        sample.addView(button, buttonParams);

        if (themeId == ThemeManager.THEME_SYSTEM) {
            View split = new View(context);
            GradientDrawable splitBackground = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0xFFFFFFFF, 0xFF101418});
            splitBackground.setCornerRadius(dp(8));
            split.setBackground(splitBackground);
            FrameLayout.LayoutParams splitParams = new FrameLayout.LayoutParams(dp(38), dp(70));
            splitParams.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
            frame.addView(split, splitParams);
        }
        return frame;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
