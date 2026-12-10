package pro.sketchware.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StyleRes;

import com.google.android.material.bottomsheet.BottomSheetDialog;

/** Bottom sheet dialog that applies the Luxe skin to its content. */
public class LuxeBottomSheetDialog extends BottomSheetDialog {

    public LuxeBottomSheetDialog(@NonNull Context context) {
        super(context);
    }

    public LuxeBottomSheetDialog(@NonNull Context context, @StyleRes int theme) {
        super(context, theme);
    }

    @Override
    public void setContentView(@NonNull View view) {
        super.setContentView(view);
        LuxeUi.decorateTree(view);
    }

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        LuxeUi.decorateTree(getWindow() == null ? null : getWindow().getDecorView());
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LuxeUi.decorateDialog(this);
    }

    @Override
    public void show() {
        super.show();
        LuxeUi.decorateDialog(this);
    }
}
