package pro.sketchware.ui;

import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.app.AppCompatActivity;
import androidx.drawerlayout.widget.DrawerLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import pro.sketchware.R;

/**
 * Renders every application layout at a 360dp-wide viewport and writes PNGs plus a
 * machine-readable failure list. This is a layout-review aid, not a pixel-perfect device
 * screenshot replacement: dynamic data and activity-only state are intentionally absent.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class ScreenRenderTest {

    @Test
    public void rendersAllApplicationLayoutsAt360dp() throws Exception {
        AppCompatActivity activity = Robolectric.buildActivity(AppCompatActivity.class).setup().get();
        activity.setTheme(R.style.Theme_SketchwarePro);

        File output = new File("build/screens");
        if (!output.exists() && !output.mkdirs()) {
            throw new IllegalStateException("Cannot create " + output);
        }
        List<String> failures = new ArrayList<>();
        int rendered = 0;
        try (Stream<Path> files = Files.list(Path.of("src/main/res/layout"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".xml")).sorted().toList()) {
                String name = file.getFileName().toString().replace(".xml", "");
                int id = activity.getResources().getIdentifier(name, "layout", activity.getPackageName());
                if (id == 0) {
                    failures.add(name + ": no R.layout id");
                    continue;
                }
                try {
                    View root = LayoutInflater.from(activity).inflate(id, null);
                    LuxeUi.decorateTree(root);
                    int width = dp(activity, 360);
                    int height = dp(activity, 800);
                    int heightMode = root instanceof DrawerLayout
                            ? View.MeasureSpec.EXACTLY : View.MeasureSpec.AT_MOST;
                    root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(height, heightMode));
                    root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
                    int bitmapHeight = Math.max(1, root.getMeasuredHeight());
                    Bitmap bitmap = Bitmap.createBitmap(width, bitmapHeight, Bitmap.Config.ARGB_8888);
                    Canvas canvas = new Canvas(bitmap);
                    canvas.drawColor(backgroundColor(activity));
                    root.draw(canvas);
                    try (FileOutputStream out = new FileOutputStream(new File(output, name + ".png"))) {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                    }
                    bitmap.recycle();
                    rendered++;
                } catch (Throwable error) {
                    failures.add(name + ": " + error.getClass().getSimpleName() + ": " + error.getMessage());
                }
            }
        }
        Files.write(Path.of("build/screens/render-failures.txt"), failures);
        Files.writeString(Path.of("build/screens/render-summary.txt"),
                "rendered=" + rendered + " failures=" + failures.size() + " viewport=360dp\n");
        if (rendered < 300) {
            throw new AssertionError("Only " + rendered + " layouts rendered; failures=" + failures);
        }
    }

    private static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }

    private static int backgroundColor(Context context) {
        TypedValue value = new TypedValue();
        if (context.getTheme().resolveAttribute(android.R.attr.colorBackground, value, true)
                && value.type >= TypedValue.TYPE_FIRST_COLOR_INT
                && value.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            return value.data;
        }
        return Color.WHITE;
    }
}
