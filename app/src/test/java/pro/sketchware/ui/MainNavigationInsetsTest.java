package pro.sketchware.ui;

import android.app.Application;
import android.content.Context;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationBarView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import pro.sketchware.R;
import pro.sketchware.utility.UI;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
public class MainNavigationInsetsTest {

    @Test
    public void bottomNavigationKeepsLabelsAboveSystemBar() {
        AppCompatActivity activity = Robolectric.buildActivity(AppCompatActivity.class).setup().get();
        activity.setTheme(R.style.Theme_SketchwarePro);

        View root = LayoutInflater.from(activity).inflate(R.layout.main, null);
        LuxeUi.decorateTree(root);
        ViewGroup container = root.findViewById(R.id.bottom_nav_container);
        BottomNavigationView navigation = root.findViewById(R.id.bottom_nav);
        assertNotNull(container);
        assertNotNull(navigation);

        UI.addNavigationBarInsetToPadding(container);
        WindowInsetsCompat insets = new WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(),
                        Insets.of(0, 0, 0, dp(activity, 48)))
                .build();
        ViewCompat.dispatchApplyWindowInsets(container, insets);

        assertEquals(dp(activity, 48), container.getPaddingBottom());

        int width = dp(activity, 360);
        int height = dp(activity, 800);
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);

        assertEquals(dp(activity, 64), navigation.getMeasuredHeight());
        assertTrue(container.getMeasuredHeight() >= dp(activity, 112));
        assertEquals(0, navigation.getPaddingBottom());
        assertEquals(0, ((ViewGroup) navigation).getChildAt(0).getTop());
        assertEquals(NavigationBarView.LABEL_VISIBILITY_LABELED, navigation.getLabelVisibilityMode());
        assertEquals(4, navigation.getMenu().size());
        for (int i = 0; i < navigation.getMenu().size(); i++) {
            assertTrue(navigation.getMenu().getItem(i).getTitle().length() > 0);
        }
    }

    private static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }
}
