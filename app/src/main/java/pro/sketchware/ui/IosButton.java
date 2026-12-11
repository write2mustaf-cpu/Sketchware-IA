package pro.sketchware.ui;

import android.animation.AnimatorInflater;
import android.animation.StateListAnimator;
import android.content.Context;
import android.text.TextUtils;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;

import pro.sketchware.R;

/** Single iOS-style button used by every XML button in the app. */
public class IosButton extends MaterialButton {

    public IosButton(@NonNull Context context) {
        this(context, null);
    }

    public IosButton(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.materialButtonStyle);
    }

    public IosButton(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setAllCaps(false);
        setLetterSpacing(0f);
        setElevation(0f);
        if (getCornerRadius() <= 0) {
            boolean iconOnly = getIcon() != null && TextUtils.isEmpty(getText());
            setCornerRadius(dp(iconOnly ? 24 : 18));
        }
        StateListAnimator animator = AnimatorInflater.loadStateListAnimator(
                context, R.animator.ios_button_press);
        setStateListAnimator(animator);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
