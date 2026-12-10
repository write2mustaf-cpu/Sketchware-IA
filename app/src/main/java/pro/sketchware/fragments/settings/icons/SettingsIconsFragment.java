package pro.sketchware.fragments.settings.icons;

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.card.MaterialCardView;

import java.util.LinkedHashMap;
import java.util.Map;

import pro.sketchware.R;
import pro.sketchware.databinding.FragmentSettingsIconsBinding;
import pro.sketchware.editor.BaseEditorFragment;
import pro.sketchware.utility.ThemeUtils;
import pro.sketchware.utility.theme.AppIconManager;

public class SettingsIconsFragment extends BaseEditorFragment {
    private FragmentSettingsIconsBinding binding;
    private final Map<Integer, MaterialCardView> cards = new LinkedHashMap<>();

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentSettingsIconsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupToolbar();
        renderIconCards();

        View content = binding.content;
        int left = content.getPaddingLeft();
        int top = content.getPaddingTop();
        int right = content.getPaddingRight();
        int bottom = content.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(left + bars.left, top, right + bars.right, bottom + bars.bottom);
            return insets;
        });
    }

    private void setupToolbar() {
        binding.toolbar.setNavigationOnClickListener(v -> {
            if (requireActivity().getSupportFragmentManager().getBackStackEntryCount() > 0) {
                requireActivity().getSupportFragmentManager().popBackStack();
            } else {
                requireActivity().getOnBackPressedDispatcher().onBackPressed();
            }
        });

        View appBar = binding.appBarLayout;
        int left = appBar.getPaddingLeft();
        int top = appBar.getPaddingTop();
        int right = appBar.getPaddingRight();
        int bottom = appBar.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(appBar, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(left + bars.left, top + bars.top, right + bars.right, bottom);
            return insets;
        });
    }

    private void renderIconCards() {
        binding.iconContainer.removeAllViews();
        cards.clear();
        for (int icon : AppIconManager.ICONS) {
            MaterialCardView card = buildCard(icon);
            cards.put(icon, card);
            binding.iconContainer.addView(card);
        }
        updateSelection(AppIconManager.getSelected(requireContext()));
    }

    private MaterialCardView buildCard(int icon) {
        MaterialCardView card = new MaterialCardView(requireContext());
        card.setCheckable(true);
        card.setClickable(true);
        card.setFocusable(true);
        card.setCardBackgroundColor(ThemeUtils.getColor(requireContext(), R.attr.colorSurfaceContainer));
        card.setRadius(dp(20));
        card.setCardElevation(0);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);

        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));

        ImageView preview = new ImageView(requireContext());
        preview.setImageResource(AppIconManager.iconRes(icon));
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        row.addView(preview, new LinearLayout.LayoutParams(dp(64), dp(64)));

        LinearLayout text = new LinearLayout(requireContext());
        text.setOrientation(LinearLayout.VERTICAL);
        text.setPadding(dp(16), 0, dp(12), 0);
        TextView name = new TextView(requireContext());
        name.setText(AppIconManager.nameRes(icon));
        name.setTextSize(16);
        name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
        name.setTextColor(ThemeUtils.getColor(requireContext(), R.attr.colorOnSurface));
        TextView description = new TextView(requireContext());
        description.setText(AppIconManager.descriptionRes(icon));
        description.setTextSize(12);
        description.setTextColor(ThemeUtils.getColor(requireContext(), R.attr.colorOnSurfaceVariant));
        text.addView(name);
        text.addView(description);
        row.addView(text, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        ImageView check = new ImageView(requireContext());
        check.setImageResource(R.drawable.ic_mtrl_check);
        check.setPadding(dp(5), dp(5), dp(5), dp(5));
        GradientDrawable badge = new GradientDrawable();
        badge.setShape(GradientDrawable.OVAL);
        badge.setColor(ThemeUtils.getColor(requireContext(), R.attr.colorPrimaryContainer));
        check.setBackground(badge);
        check.setImageTintList(ColorStateList.valueOf(
                ThemeUtils.getColor(requireContext(), R.attr.colorOnPrimaryContainer)));
        check.setTag("check");
        row.addView(check, new LinearLayout.LayoutParams(dp(28), dp(28)));

        card.addView(row);
        card.setOnClickListener(v -> {
            v.animate().scaleX(0.985f).scaleY(0.985f).setDuration(70)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(110).start())
                    .start();
            selectIcon(icon);
        });
        return card;
    }

    private void selectIcon(int icon) {
        int previous = AppIconManager.getSelected(requireContext());
        if (previous == icon) {
            return;
        }
        if (!AppIconManager.applyIcon(requireContext(), icon)) {
            Toast.makeText(requireContext(), R.string.settings_app_icon_failed, Toast.LENGTH_LONG).show();
            return;
        }
        updateSelection(icon);
        Toast.makeText(requireContext(), R.string.settings_app_icon_applied, Toast.LENGTH_LONG).show();
    }

    private void updateSelection(int selected) {
        int primary = ThemeUtils.getColor(requireContext(), R.attr.colorPrimary);
        int outline = ThemeUtils.getColor(requireContext(), R.attr.colorOutlineVariant);
        for (Map.Entry<Integer, MaterialCardView> entry : cards.entrySet()) {
            MaterialCardView card = entry.getValue();
            boolean isSelected = entry.getKey() == selected;
            card.setChecked(isSelected);
            card.setStrokeColor(isSelected ? primary : outline);
            card.setStrokeWidth(isSelected ? dp(2) : dp(1));
            View check = card.findViewWithTag("check");
            if (check != null) {
                check.setVisibility(isSelected ? View.VISIBLE : View.INVISIBLE);
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
