package pro.sketchware.ui;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageButton;

import androidx.annotation.DimenRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputLayout;

import pro.sketchware.R;
import pro.sketchware.utility.theme.ButtonStyleManager;

/**
 * Central runtime skin for interactive components.
 *
 * <p>Theme styles provide the baseline, while this class applies the parts XML
 * cannot express reliably: gradient backgrounds on MaterialButton (which owns
 * its background), pressed spring, haptics and loading overlays. It is
 * idempotent so it can run again whenever a screen or list creates new views.</p>
 */
public final class LuxeUi {
    public static final int KIND_PRIMARY = 0;
    public static final int KIND_SECONDARY = 1;
    public static final int KIND_DANGER = 2;
    public static final int KIND_SUCCESS = 3;
    public static final int KIND_ICON = 4;

    private static final String TAG = "LuxeUi";
    private static final long TAP_GUARD_MS = 450L;
    private static final long DECORATE_INTERVAL_MS = 180L;

    private LuxeUi() {
    }

    /** Installs the skin on an activity and keeps decorating views added later. */
    public static void install(@NonNull Activity activity) {
        try {
            View decor = activity.getWindow().getDecorView();
            if (decor.getTag(R.id.luxe_installed) == null) {
                decor.setTag(R.id.luxe_installed, Boolean.TRUE);
                ViewTreeObserver observer = decor.getViewTreeObserver();
                if (observer.isAlive()) {
                    observer.addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                        private long lastRun;

                        @Override
                        public void onGlobalLayout() {
                            long now = SystemClock.uptimeMillis();
                            if (now - lastRun < DECORATE_INTERVAL_MS) {
                                return;
                            }
                            lastRun = now;
                            decorateTree(decor);
                        }
                    });
                }
            }
            decorateTree(decor);
        } catch (RuntimeException error) {
            Log.w(TAG, "Unable to install the Luxe skin", error);
        }
    }

    /** Applies the skin to a dialog window once it becomes visible. */
    public static void decorateDialog(@Nullable Dialog dialog) {
        try {
            if (dialog == null || dialog.getWindow() == null) {
                return;
            }
            decorateTree(dialog.getWindow().getDecorView());
        } catch (RuntimeException error) {
            Log.w(TAG, "Unable to decorate dialog", error);
        }
    }

    /**
     * Decoration is best-effort: a third-party view or a screen that is mid-layout must never
     * take the app down because of a cosmetic skin.
     */
    public static void decorateTree(@Nullable View root) {
        if (root == null) {
            return;
        }
        try {
            decorateView(root);
        } catch (RuntimeException error) {
            Log.w(TAG, "Skipping " + root.getClass().getName(), error);
        }
        if (root instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                decorateTree(group.getChildAt(i));
            }
        }
    }

    private static void decorateView(View root) {
        if (root instanceof ExtendedFloatingActionButton fab) {
            decorateExtendedFab(fab);
        } else if (root instanceof FloatingActionButton fab) {
            decorateFab(fab);
        } else if (root instanceof MaterialButton button) {
            decorateButton(button);
        } else if (root instanceof BottomNavigationView bottomNavigation) {
            decorateBottomNav(bottomNavigation);
        } else if (root instanceof ImageButton imageButton) {
            if (!isInsideTextInput(imageButton) && !isInsideSearchView(imageButton)) {
                decorateImageButton(imageButton);
            }
        } else if (root instanceof Chip chip) {
            decorateChip(chip);
        }

        if (root instanceof MaterialCardView card) {
            decorateCard(card);
        } else if (root instanceof TextInputLayout field) {
            decorateField(field);
        } else if (root instanceof SwitchCompat switchView) {
            decorateSwitch(switchView);
        }
    }

    private static boolean isInsideTextInput(View view) {
        android.view.ViewParent parent = view.getParent();
        while (parent instanceof View parentView) {
            if (parentView instanceof TextInputLayout) {
                return true;
            }
            parent = parentView.getParent();
        }
        return false;
    }

    private static boolean isInsideSearchView(View view) {
        android.view.ViewParent parent = view.getParent();
        while (parent instanceof View parentView) {
            if (parentView instanceof androidx.appcompat.widget.SearchView) {
                return true;
            }
            parent = parentView.getParent();
        }
        return false;
    }

    private static boolean isInsideButtonGroup(View view) {
        ViewParent parent = view.getParent();
        while (parent != null) {
            if (parent instanceof com.google.android.material.button.MaterialButtonGroup) {
                return true;
            }
            parent = parent.getParent();
        }
        return false;
    }

    private static void decorateBottomNav(BottomNavigationView navigation) {
        if (navigation.getTag(R.id.luxe_decorated) != null) {
            return;
        }
        navigation.setTag(R.id.luxe_decorated, Boolean.TRUE);
        navigation.setItemIconSize(dimen(navigation.getContext(), R.dimen.luxe_bottom_nav_icon_size));
        ViewGroup.LayoutParams params = navigation.getLayoutParams();
        if (params != null && params.height != ViewGroup.LayoutParams.MATCH_PARENT) {
            params.height = dimen(navigation.getContext(), R.dimen.luxe_bottom_nav_height);
            navigation.setLayoutParams(params);
        }
    }

    private static int dimen(Context context, @DimenRes int resId) {
        return context.getResources().getDimensionPixelSize(resId);
    }

    private static void decorateButton(MaterialButton button) {
        if (button.getTag(R.id.luxe_decorated) != null) {
            button.setAlpha(button.isEnabled() ? 1f : 0.55f);
            return;
        }
        button.setTag(R.id.luxe_decorated, Boolean.TRUE);

        int kind = resolveKind(button);
        if (isInsideButtonGroup(button)) {
            // MaterialButtonGroup reads each child's ShapeAppearance while adding it, so a
            // custom drawable here would make a later addView throw.
            button.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(
                    button.getContext(), kind == KIND_SECONDARY || kind == KIND_ICON
                            ? R.color.luxe_accent_soft : R.color.luxe_accent_end)));
        } else {
            button.setBackgroundResource(buttonBackground(kind, button.getContext()));
        }
        button.setStrokeWidth(0);
        button.setCornerRadius(dimen(button.getContext(), R.dimen.luxe_button_corner_radius));
        button.setAllCaps(false);
        button.setTypeface(Typeface.create(button.getTypeface(), Typeface.BOLD));
        button.setLetterSpacing(0.01f);
        button.setGravity(android.view.Gravity.CENTER);
        button.setIncludeFontPadding(false);
        if (kind != KIND_ICON) {
            button.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                    dimen(button.getContext(), R.dimen.luxe_button_text_size));
        }
        button.setTextColor(kind == KIND_SECONDARY
                ? ContextCompat.getColor(button.getContext(), R.color.chat_text_primary)
                : ContextCompat.getColor(button.getContext(), R.color.luxe_text_on_accent));
        button.setRippleColor(ColorStateList.valueOf(ContextCompat.getColor(
                button.getContext(), R.color.luxe_ripple)));
        button.setHapticFeedbackEnabled(true);

        if (kind == KIND_ICON) {
            int inset = dimen(button.getContext(), R.dimen.luxe_icon_button_inset);
            button.setInsetLeft(inset);
            button.setInsetTop(inset);
            button.setInsetRight(inset);
            button.setInsetBottom(inset);
            applySquareSize(button, dimen(button.getContext(), R.dimen.luxe_icon_button_touch_size));
            int padding = dimen(button.getContext(), R.dimen.luxe_icon_button_padding);
            button.setPadding(padding, padding, padding, padding);
            button.setIconSize(dimen(button.getContext(), R.dimen.luxe_icon_size));
            button.setIconTint(ColorStateList.valueOf(ContextCompat.getColor(
                    button.getContext(), R.color.chat_accent)));
            button.setIconPadding(0);
        } else {
            int inset = dimen(button.getContext(), R.dimen.luxe_button_inset_vertical);
            button.setInsetLeft(0);
            button.setInsetTop(inset);
            button.setInsetRight(0);
            button.setInsetBottom(inset);
            applySize(button, dimen(button.getContext(), R.dimen.luxe_button_touch_height));
            int padding = dimen(button.getContext(), R.dimen.luxe_button_padding_horizontal);
            button.setPaddingRelative(padding, 0, padding, 0);
            if (button.getIcon() != null) {
                button.setIconSize(dimen(button.getContext(), R.dimen.luxe_icon_size));
                button.setIconTint(ColorStateList.valueOf(kind == KIND_SECONDARY
                        ? ContextCompat.getColor(button.getContext(), R.color.chat_accent)
                        : ContextCompat.getColor(button.getContext(), R.color.luxe_text_on_accent)));
            }
        }
        applyElevation(button, kind == KIND_ICON ? 4 : 6);
        installPressFeedback(button);
    }

    private static void decorateFab(FloatingActionButton fab) {
        if (fab.getTag(R.id.luxe_decorated) != null) {
            fab.setAlpha(fab.isEnabled() ? 1f : 0.55f);
            return;
        }
        fab.setTag(R.id.luxe_decorated, Boolean.TRUE);
        fab.setBackgroundResource(shapeVariant(fab.getContext(),
                R.drawable.bg_btn_fab,
                R.drawable.bg_btn_fab_rounded,
                R.drawable.bg_btn_fab_soft,
                R.drawable.bg_btn_fab_square));
        fab.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(
                fab.getContext(), R.color.luxe_text_on_accent)));
        fab.setRippleColor(ColorStateList.valueOf(ContextCompat.getColor(
                fab.getContext(), R.color.luxe_ripple)));
        fab.setCustomSize(dimen(fab.getContext(), R.dimen.luxe_fab_size));
        applySquareSize(fab, dimen(fab.getContext(), R.dimen.luxe_fab_size));
        applyElevation(fab, 10);
        installPressFeedback(fab);
    }

    private static void decorateExtendedFab(ExtendedFloatingActionButton fab) {
        if (fab.getTag(R.id.luxe_decorated) != null) {
            fab.setAlpha(fab.isEnabled() ? 1f : 0.55f);
            return;
        }
        fab.setTag(R.id.luxe_decorated, Boolean.TRUE);
        fab.setBackgroundResource(buttonBackground(KIND_PRIMARY, fab.getContext()));
        fab.setTextColor(ContextCompat.getColor(fab.getContext(), R.color.luxe_text_on_accent));
        fab.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                dimen(fab.getContext(), R.dimen.luxe_fab_text_size));
        fab.setIconSize(dimen(fab.getContext(), R.dimen.luxe_fab_icon_size));
        fab.setTypeface(Typeface.create(fab.getTypeface(), Typeface.BOLD));
        fab.setRippleColor(ColorStateList.valueOf(ContextCompat.getColor(
                fab.getContext(), R.color.luxe_ripple)));
        fab.setInsetTop(0);
        fab.setInsetBottom(0);
        applySize(fab, dimen(fab.getContext(), R.dimen.luxe_fab_size));
        int padding = dimen(fab.getContext(), R.dimen.luxe_button_padding_horizontal);
        fab.setPaddingRelative(padding, 0, padding, 0);
        applyElevation(fab, 10);
        installPressFeedback(fab);
    }

    private static void decorateImageButton(ImageButton button) {
        if (button.getTag(R.id.luxe_decorated) != null) {
            button.setAlpha(button.isEnabled() ? 1f : 0.55f);
            return;
        }
        button.setTag(R.id.luxe_decorated, Boolean.TRUE);
        button.setBackgroundResource(R.drawable.bg_btn_icon_inset);
        button.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        int padding = dimen(button.getContext(), R.dimen.luxe_icon_button_padding);
        button.setPadding(padding, padding, padding, padding);
        applySquareSize(button, dimen(button.getContext(), R.dimen.luxe_icon_button_touch_size));
        applyElevation(button, 4);
        installPressFeedback(button);
    }

    private static void decorateCard(MaterialCardView card) {
        if (card.getTag(R.id.luxe_decorated) != null) {
            return;
        }
        card.setTag(R.id.luxe_decorated, Boolean.TRUE);
        if (card.isClickable()) {
            card.setMinimumHeight(dimen(card.getContext(), R.dimen.luxe_card_min_height));
        }
        card.setRadius(dp(card.getContext(), 28));
        card.setStrokeWidth(dp(card.getContext(), 1));
        card.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(
                card.getContext(), R.color.luxe_border_end)));
        card.setCardElevation(dp(card.getContext(), 2));
    }

    private static void decorateField(TextInputLayout field) {
        if (field.getTag(R.id.luxe_decorated) != null) {
            return;
        }
        field.setTag(R.id.luxe_decorated, Boolean.TRUE);
        int fieldHeight = dimen(field.getContext(), R.dimen.luxe_field_height);
        field.setMinimumHeight(fieldHeight);
        ViewGroup.LayoutParams params = field.getLayoutParams();
        if (params != null && params.height != ViewGroup.LayoutParams.MATCH_PARENT) {
            params.height = fieldHeight;
            field.setLayoutParams(params);
        }
        int radius = dp(field.getContext(), 22);
        field.setBoxCornerRadii(radius, radius, radius, radius);
        field.setBoxStrokeWidth(dp(field.getContext(), 2));
        field.setBoxStrokeWidthFocused(dp(field.getContext(), 2));
        ColorStateList strokeColors = ContextCompat.getColorStateList(
                field.getContext(), R.color.luxe_field_stroke_state);
        if (strokeColors != null) {
            field.setBoxStrokeColorStateList(strokeColors);
        }
        field.setBoxBackgroundColor(ContextCompat.getColor(field.getContext(), R.color.chat_surface));
        field.setHintTextColor(ColorStateList.valueOf(ContextCompat.getColor(
                field.getContext(), R.color.luxe_text_secondary)));
    }

    private static void decorateChip(Chip chip) {
        if (chip.getTag(R.id.luxe_decorated) != null) {
            return;
        }
        chip.setTag(R.id.luxe_decorated, Boolean.TRUE);
        chip.setChipCornerRadius(dp(chip.getContext(), 100));
        chip.setChipStrokeWidth(dp(chip.getContext(), 1.5f));
        chip.setChipStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(
                chip.getContext(), R.color.luxe_border_end)));
        chip.setChipBackgroundColor(ContextCompat.getColorStateList(
                chip.getContext(), R.color.luxe_chip_bg));
        chip.setTextColor(ContextCompat.getColorStateList(
                chip.getContext(), R.color.luxe_chip_text));
    }

    private static void decorateSwitch(SwitchCompat switchView) {
        if (switchView.getTag(R.id.luxe_decorated) != null) {
            return;
        }
        switchView.setTag(R.id.luxe_decorated, Boolean.TRUE);
        ColorStateList track = switchView.getTrackTintList();
        if (track == null) {
            switchView.setTrackTintList(ColorStateList.valueOf(ContextCompat.getColor(
                    switchView.getContext(), R.color.luxe_accent_soft)));
        }
    }

    private static int buttonBackground(int kind, Context context) {
        if (kind == KIND_ICON) {
            return R.drawable.bg_btn_icon;
        }
        if (kind == KIND_SECONDARY) {
            return shapeVariant(context,
                    R.drawable.bg_btn_secondary,
                    R.drawable.bg_btn_secondary_rounded,
                    R.drawable.bg_btn_secondary_soft,
                    R.drawable.bg_btn_secondary_square);
        }
        if (kind == KIND_DANGER) {
            return shapeVariant(context,
                    R.drawable.bg_btn_danger,
                    R.drawable.bg_btn_danger_rounded,
                    R.drawable.bg_btn_danger_soft,
                    R.drawable.bg_btn_danger_square);
        }
        if (kind == KIND_SUCCESS) {
            return shapeVariant(context,
                    R.drawable.bg_btn_success,
                    R.drawable.bg_btn_success_rounded,
                    R.drawable.bg_btn_success_soft,
                    R.drawable.bg_btn_success_square);
        }
        return shapeVariant(context,
                R.drawable.bg_btn_primary,
                R.drawable.bg_btn_primary_rounded,
                R.drawable.bg_btn_primary_soft,
                R.drawable.bg_btn_primary_square);
    }

    private static int shapeVariant(Context context,
                                    @DrawableRes int pill,
                                    @DrawableRes int rounded,
                                    @DrawableRes int soft,
                                    @DrawableRes int square) {
        return switch (ButtonStyleManager.getShape(context)) {
            case ButtonStyleManager.SHAPE_ROUNDED -> rounded;
            case ButtonStyleManager.SHAPE_SOFT -> soft;
            case ButtonStyleManager.SHAPE_SQUARE -> square;
            default -> pill;
        };
    }

    private static int resolveKind(MaterialButton button) {
        Object explicit = button.getTag(R.id.luxe_button_kind);
        if (explicit instanceof Integer) {
            return (Integer) explicit;
        }
        CharSequence text = button.getText();
        boolean iconOnly = text == null || text.toString().trim().isEmpty();
        if (iconOnly) {
            return KIND_ICON;
        }

        String idName = "";
        if (button.getId() != View.NO_ID) {
            try {
                idName = button.getResources().getResourceEntryName(button.getId());
            } catch (RuntimeException ignored) {
            }
        }
        String lower = idName.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("delete") || lower.contains("remove") || lower.contains("clear")
                || lower.contains("logout") || lower.contains("exit")) {
            return KIND_DANGER;
        }
        if (lower.contains("save") || lower.contains("done") || lower.contains("apply")) {
            return KIND_SUCCESS;
        }
        if (lower.contains("cancel") || lower.contains("close") || lower.contains("back")) {
            return KIND_SECONDARY;
        }

        int textColor = button.getCurrentTextColor();
        boolean pureWhite = Color.alpha(textColor) == 255
                && Color.red(textColor) >= 250
                && Color.green(textColor) >= 250
                && Color.blue(textColor) >= 250;
        if (!pureWhite) {
            return KIND_SECONDARY;
        }
        return KIND_PRIMARY;
    }

    private static void applySize(View view, int sizePx) {
        int size = sizePx;
        view.setMinimumWidth(size);
        view.setMinimumHeight(size);
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params != null && params.height != ViewGroup.LayoutParams.MATCH_PARENT) {
            params.height = size;
            view.setLayoutParams(params);
        }
        if (view instanceof MaterialButton button && button.getText() != null
                && !button.getText().toString().trim().isEmpty()) {
            ViewGroup.LayoutParams widthParams = view.getLayoutParams();
            if (widthParams != null && widthParams.width > 0 && widthParams.width < size) {
                widthParams.width = ViewGroup.LayoutParams.WRAP_CONTENT;
                view.setLayoutParams(widthParams);
            }
        }
    }

    private static void applySquareSize(View view, int sizePx) {
        int size = sizePx;
        view.setMinimumWidth(size);
        view.setMinimumHeight(size);
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params != null) {
            params.height = size;
            if (params.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                params.width = size;
            }
            view.setLayoutParams(params);
        }
    }

    private static void applyElevation(View view, int elevationDp) {
        ViewCompat.setElevation(view, dp(view.getContext(), elevationDp));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            int shadow = ContextCompat.getColor(view.getContext(), R.color.luxe_shadow);
            view.setOutlineAmbientShadowColor(shadow);
            view.setOutlineSpotShadowColor(shadow);
        }
    }

    private static void installPressFeedback(View view) {
        view.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                long now = SystemClock.uptimeMillis();
                Object previous = v.getTag(R.id.luxe_last_down);
                if (previous instanceof Long && now - (Long) previous < TAP_GUARD_MS) {
                    return true;
                }
                v.setTag(R.id.luxe_last_down, now);
                v.animate().scaleX(0.93f).scaleY(0.93f)
                        .setDuration(90)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP,
                        HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(180)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(1.4f))
                        .start();
            }
            return false;
        });
    }

    /** Shows a spinner inside the button and blocks repeated presses. */
    public static void showLoading(@NonNull MaterialButton button) {
        if (button.getTag(R.id.luxe_loading) != null) {
            return;
        }
        LuxeLoadingDrawable loading = new LuxeLoadingDrawable(button.getContext());
        button.getOverlay().add(loading);
        button.setEnabled(false);
        button.setTag(R.id.luxe_loading, loading);
        loading.start();
    }

    /** Removes the in-button spinner and restores the button. */
    public static void hideLoading(@NonNull MaterialButton button) {
        Object tag = button.getTag(R.id.luxe_loading);
        if (tag instanceof LuxeLoadingDrawable loading) {
            loading.stop();
            button.getOverlay().remove(loading);
            button.setTag(R.id.luxe_loading, null);
            button.setEnabled(true);
        }
    }

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    /** Animated scrim + arc drawn in the button overlay. */
    private static final class LuxeLoadingDrawable extends Drawable {
        private final Paint scrim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint spinner = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private final float inset;
        private ValueAnimator animator;
        private float angle;

        LuxeLoadingDrawable(Context context) {
            int accent = ContextCompat.getColor(context, R.color.luxe_accent_end);
            scrim.setColor(Color.argb(235, Color.red(accent), Color.green(accent), Color.blue(accent)));
            spinner.setColor(Color.WHITE);
            spinner.setStyle(Paint.Style.STROKE);
            spinner.setStrokeWidth(LuxeUi.dp(context, 3));
            spinner.setStrokeCap(Paint.Cap.ROUND);
            inset = LuxeUi.dp(context, 9);
        }

        void start() {
            animator = ValueAnimator.ofFloat(0f, 360f);
            animator.setDuration(850);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new android.view.animation.LinearInterpolator());
            animator.addUpdateListener(a -> {
                angle = (float) a.getAnimatedValue();
                invalidateSelf();
            });
            animator.start();
        }

        void stop() {
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            float radius = b.height() / 2f;
            bounds.set(b);
            canvas.drawRoundRect(bounds, radius, radius, scrim);
            float diameter = Math.min(b.width(), b.height()) - inset * 2f;
            if (diameter <= 0) {
                return;
            }
            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            float r = diameter / 2f;
            RectF arc = new RectF(cx - r, cy - r, cx + r, cy + r);
            canvas.drawArc(arc, angle, 270f, false, spinner);
        }

        @Override
        public void setAlpha(int alpha) {
            scrim.setAlpha(alpha);
            spinner.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            spinner.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
