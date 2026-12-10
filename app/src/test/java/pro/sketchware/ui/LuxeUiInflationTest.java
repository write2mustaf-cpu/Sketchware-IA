package pro.sketchware.ui;

import android.app.Application;
import android.view.LayoutInflater;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import pro.sketchware.R;

import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class LuxeUiInflationTest {
    @Test
    public void inflatesCoreLayoutsAndDecoratesThem() {
        AppCompatActivity activity = Robolectric.buildActivity(AppCompatActivity.class).setup().get();
        activity.setTheme(R.style.Theme_SketchwarePro);
        int[] layouts = {
                R.layout.activity_splash,
                R.layout.main,
                R.layout.myprojects,
                R.layout.myprojects_item,
                R.layout.activity_icon_creator,
                R.layout.android_manifest_injection,
                R.layout.dialog_ai_layout_generation,
                R.layout.file_selector_popup_select_xml,
                R.layout.manage_library_material3,
                R.layout.manage_screen_activity_add_temp
        };
        for (int layout : layouts) {
            View root = LayoutInflater.from(activity).inflate(layout, null);
            assertNotNull(root);
            LuxeUi.decorateTree(root);
        }
    }
}
