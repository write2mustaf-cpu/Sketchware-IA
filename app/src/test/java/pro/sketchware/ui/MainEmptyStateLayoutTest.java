package pro.sketchware.ui;

import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.app.AppCompatActivity;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

import pro.sketchware.R;
import pro.sketchware.utility.UI;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class MainEmptyStateLayoutTest {

    @Test
    public void emptyStateCreateButtonStaysAboveBottomNavigation() throws Exception {
        AppCompatActivity activity = Robolectric.buildActivity(AppCompatActivity.class).setup().get();
        activity.setTheme(R.style.Theme_SketchwarePro);

        View main = LayoutInflater.from(activity).inflate(R.layout.main, null);
        LuxeUi.decorateTree(main);

        ViewGroup bottomNav = main.findViewById(R.id.bottom_nav_container);
        UI.addNavigationBarInsetToPadding(bottomNav);
        ViewCompat.dispatchApplyWindowInsets(bottomNav, new WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(),
                        Insets.of(0, 0, 0, dp(activity, 48)))
                .build());

        // The fragment hides the FAB while the empty state is shown, so only one create button remains.
        main.findViewById(R.id.create_new_project).setVisibility(View.GONE);

        View projects = LayoutInflater.from(activity).inflate(R.layout.myprojects, null);
        LuxeUi.decorateTree(projects);
        projects.findViewById(R.id.loading_progress).setVisibility(View.GONE);
        projects.findViewById(R.id.loading_container).setVisibility(View.VISIBLE);
        projects.findViewById(R.id.empty_state).setVisibility(View.VISIBLE);
        projects.findViewById(R.id.error_state).setVisibility(View.GONE);
        projects.findViewById(R.id.myprojects).setVisibility(View.GONE);

        CoordinatorLayout coordinator = main.findViewById(R.id.layout_coordinator);
        coordinator.addView(projects, 1, new CoordinatorLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        int width = dp(activity, 360);
        int height = dp(activity, 800);
        main.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        main.layout(0, 0, width, height);

        BottomNavigationView navigation = main.findViewById(R.id.bottom_nav);
        assertEquals(0, navigation.getPaddingBottom());
        View navMenu = ((ViewGroup) navigation).getChildAt(0);
        assertEquals(0, navMenu.getTop());
        assertEquals(4, navigation.getMenu().size());

        View emptyCreate = projects.findViewById(R.id.empty_create);
        Rect emptyBounds = bounds(emptyCreate);
        Rect navBounds = bounds(bottomNav);
        assertFalse("empty create button overlaps bottom navigation",
                Rect.intersects(emptyBounds, navBounds));
        assertTrue("empty create button is too short",
                emptyCreate.getMeasuredHeight() >= dp(activity, 48));
        assertTrue("empty create button is too tall",
                emptyCreate.getMeasuredHeight() <= dp(activity, 56));

        File output = new File("build/screens");
        if (!output.exists() && !output.mkdirs()) {
            throw new IllegalStateException("Cannot create " + output);
        }
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.WHITE);
        main.draw(canvas);
        try (FileOutputStream stream = new FileOutputStream(
                new File(output, "main-empty-nav.png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        }
        bitmap.recycle();
    }

    private static Rect bounds(View view) {
        Rect visible = new Rect();
        if (view.getGlobalVisibleRect(visible)) {
            return visible;
        }
        int x = 0;
        int y = 0;
        View current = view;
        while (current != null) {
            x += current.getLeft();
            y += current.getTop();
            if (!(current.getParent() instanceof View parent)) {
                break;
            }
            current = parent;
        }
        return new Rect(x, y, x + view.getWidth(), y + view.getHeight());
    }

    private static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }
}
