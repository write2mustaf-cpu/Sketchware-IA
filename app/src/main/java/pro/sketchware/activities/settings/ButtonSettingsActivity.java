package pro.sketchware.activities.settings;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.lib.base.BaseAppCompatActivity;

import pro.sketchware.R;
import pro.sketchware.databinding.ActivityButtonSettingsBinding;
import pro.sketchware.fragments.settings.buttons.ButtonSettingsFragment;

public class ButtonSettingsActivity extends BaseAppCompatActivity {

    private ActivityButtonSettingsBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        binding = ActivityButtonSettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.toolbar.setTitle(R.string.settings_buttons);
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(binding.fragmentContainer.getId(), new ButtonSettingsFragment())
                    .commit();
        }

        applyInsets(binding.appBarLayout);
        applyInsets(binding.fragmentContainer);
    }

    private void applyInsets(View view) {
        int left = view.getPaddingLeft();
        int top = view.getPaddingTop();
        int right = view.getPaddingRight();
        int bottom = view.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(left + bars.left, top + (v == binding.appBarLayout ? bars.top : 0),
                    right + bars.right, bottom + (v == binding.appBarLayout ? 0 : bars.bottom));
            return insets;
        });
    }
}
