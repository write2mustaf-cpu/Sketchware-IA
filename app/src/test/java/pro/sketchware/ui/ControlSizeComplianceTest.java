package pro.sketchware.ui;

import android.app.Application;
import android.content.Context;
import android.graphics.Rect;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import pro.sketchware.R;

import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w360dp-h800dp-xhdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
public class ControlSizeComplianceTest {

    private static final int TOUCH = 48;
    private static final int BUTTON = 48; // view height incl. 4dp insets; visual is 40dp
    private static final int ICON = 48;
    private static final int FIELD = 52;
    private static final int NAV = 72;
    private static final int CARD = 72;

    @Test
    public void allLayoutsUseCentralControlSizes() throws Exception {
        AppCompatActivity activity = Robolectric.buildActivity(AppCompatActivity.class).setup().get();
        activity.setTheme(R.style.Theme_SketchwarePro);
        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.list(Path.of("src/main/res/layout"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".xml")).sorted().toList()) {
                String name = file.getFileName().toString().replace(".xml", "");
                int id = activity.getResources().getIdentifier(name, "layout", activity.getPackageName());
                if (id == 0) continue;
                View root;
                try {
                    root = LayoutInflater.from(activity).inflate(id, null);
                    LuxeUi.decorateTree(root);
                    root.measure(View.MeasureSpec.makeMeasureSpec(dp(activity, 360), View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(dp(activity, 800),
                                    root instanceof androidx.drawerlayout.widget.DrawerLayout
                                            ? View.MeasureSpec.EXACTLY : View.MeasureSpec.AT_MOST));
                    root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
                } catch (Throwable ignored) {
                    continue;
                }
                List<View> controls = new ArrayList<>();
                walk(root, activity, name, controls, violations);
                for (int i = 0; i < controls.size(); i++) {
                    for (int j = i + 1; j < controls.size(); j++) {
                        View a = controls.get(i), b = controls.get(j);
                        if (a.getParent() == b || b.getParent() == a) continue;
                        Rect ra = bounds(a), rb = bounds(b);
                        if (ra.width() == 0 || rb.width() == 0) continue;
                        if (Rect.intersects(ra, rb)) {
                            violations.add(name + ": overlap " + describe(a, activity)
                                    + " and " + describe(b, activity));
                        }
                    }
                }
            }
        }
        Files.createDirectories(Path.of("build/screens"));
        Files.write(Path.of("build/screens/control-violations.txt"), violations);
        Files.writeString(Path.of("build/screens/control-summary.txt"),
                "violations=" + violations.size() + " viewport=360dp\n");
        assertTrue("Control size violations: " + violations, violations.isEmpty());
    }

    @Test
    public void layoutsDoNotHardcodeControlSizes() throws Exception {
        Pattern tag = Pattern.compile(
                "<(Button|com\\.google\\.android\\.material\\.button\\.MaterialButton|ImageButton|"
                        + "com\\.google\\.android\\.material\\.textfield\\.TextInputLayout)\\b[^>]*>",
                Pattern.DOTALL);
        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.list(Path.of("src/main/res/layout"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".xml")).toList()) {
                String xml = Files.readString(file);
                Matcher matcher = tag.matcher(xml);
                while (matcher.find()) {
                    String t = matcher.group(0);
                    String name = file.getFileName().toString();
                    for (String attr : List.of("android:textSize", "android:padding", "android:minHeight")) {
                        Matcher value = Pattern.compile(attr + "=\"([^\"]*)\"").matcher(t);
                        if (value.find() && !value.group(1).startsWith("@")) {
                            violations.add(name + ": " + attr + " on " + matcher.group(1));
                        }
                    }
                    Matcher height = Pattern.compile("android:layout_height=\"([^\"]*)\"").matcher(t);
                    if (height.find() && !height.group(1).startsWith("@")
                            && !height.group(1).equals("wrap_content")
                            && !height.group(1).equals("match_parent")
                            && !height.group(1).equals("0dp")) {
                        violations.add(name + ": numeric height on " + matcher.group(1));
                    }
                }
            }
        }
        assertTrue("Hardcoded control sizes: " + violations, violations.isEmpty());
    }

    private void walk(View v, AppCompatActivity a, String layout, List<View> controls, List<String> out) {
        if (v.getVisibility() != View.VISIBLE || v.getAlpha() == 0f
                || v.getMeasuredWidth() == 0 || v.getMeasuredHeight() == 0) return;
        String d = describe(v, a);
        if (v instanceof ExtendedFloatingActionButton || v instanceof FloatingActionButton) {
            controls.add(v);
            expect(out, layout, d, v.getMeasuredHeight(), BUTTON, a);
        } else if (v instanceof MaterialButton b) {
            controls.add(v);
            boolean icon = b.getText() == null || b.getText().toString().trim().isEmpty();
            expect(out, layout, d, v.getMeasuredHeight(), icon ? ICON : BUTTON, a);
            if (!icon) {
                int pad = dp(a, 20);
                if (Math.abs(v.getPaddingLeft() - pad) > dp(a, 2)
                        || Math.abs(v.getPaddingRight() - pad) > dp(a, 2)) {
                    out.add(layout + ": horizontal padding " + d + " pad=" + v.getPaddingLeft() + "," + v.getPaddingRight());
                }
                if (Math.abs(b.getTextSize() - dp(a, 14)) > dp(a, 1)) {
                    out.add(layout + ": text size " + d + " text=" + b.getTextSize());
                }
            }
        } else if (v instanceof ImageButton) {
            if (!isInsideTextInput(v)) {
                controls.add(v);
                expect(out, layout, d, v.getMeasuredHeight(), TOUCH, a);
            }
        } else if (v instanceof TextInputLayout) {
            if (v.getMeasuredHeight() < dp(a, FIELD)) {
                out.add(layout + ": field <52dp " + d + " h=" + v.getMeasuredHeight());
            }
        } else if (v instanceof BottomNavigationView nav) {
            expect(out, layout, d, v.getMeasuredHeight(), NAV, a);
            if (Math.abs(nav.getItemIconSize() - dp(a, 28)) > dp(a, 1)) {
                out.add(layout + ": nav icon size " + d + " size=" + nav.getItemIconSize());
            }
        } else if (v instanceof MaterialCardView card && card.isClickable()) {
            if (v.getMeasuredHeight() < dp(a, CARD)) {
                out.add(layout + ": clickable card <72dp " + d + " h=" + v.getMeasuredHeight());
            }
        }
        if (v instanceof ViewGroup g) for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), a, layout, controls, out);
    }

    private static boolean isInsideTextInput(View view) {
        android.view.ViewParent parent = view.getParent();
        while (parent instanceof View parentView) {
            if (parentView instanceof TextInputLayout) return true;
            parent = parentView.getParent();
        }
        return false;
    }

    private void expect(List<String> out, String layout, String d, int actual, int expectedDp, AppCompatActivity a) {
        int expected = dp(a, expectedDp);
        if (Math.abs(actual - expected) > dp(a, 1)) {
            out.add(layout + ": height " + d + " actual=" + actual + " expected=" + expected);
        }
    }

    private static Rect bounds(View v) {
        Rect visible = new Rect();
        if (v.getGlobalVisibleRect(visible)) return visible;
        int x = 0, y = 0;
        View cur = v;
        while (cur != null) {
            x += cur.getLeft();
            y += cur.getTop();
            if (!(cur.getParent() instanceof View parent)) break;
            cur = parent;
        }
        return new Rect(x, y, x + v.getWidth(), y + v.getHeight());
    }

    private static String describe(View v, AppCompatActivity a) {
        String id = "?";
        try { if (v.getId() != View.NO_ID) id = a.getResources().getResourceEntryName(v.getId()); } catch (Exception ignored) {}
        return v.getClass().getSimpleName() + "#" + id;
    }

    private static int dp(Context c, int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }
}
