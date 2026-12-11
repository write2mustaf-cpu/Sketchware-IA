package pro.sketchware.ui;

import android.content.Context;
import android.graphics.Outline;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewOutlineProvider;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageButton;

/** ImageButton with the same rounded clipping as {@link IosImageView}. */
public class IosImageButton extends AppCompatImageButton {

    private static final float RADIUS_DP = 16f;

    public IosImageButton(@NonNull Context context) {
        this(context, null);
    }

    public IosImageButton(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public IosImageButton(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setClipToOutline(true);
        setOutlineProvider(new RoundedOutline());
    }

    private final class RoundedOutline extends ViewOutlineProvider {
        @Override
        public void getOutline(View view, Outline outline) {
            int width = view.getWidth();
            int height = view.getHeight();
            if (width <= 0 || height <= 0) return;
            if (width < dp(32) || height < dp(32)) {
                outline.setRect(0, 0, width, height);
                return;
            }
            float radius = Math.min(dp(RADIUS_DP), Math.min(width, height) / 2f);
            outline.setRoundRect(0, 0, width, height, radius);
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
