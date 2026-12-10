package pro.sketchware.ui;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StyleRes;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Material alert dialog builder that applies the Luxe skin when shown. */
public class LuxeDialogBuilder extends MaterialAlertDialogBuilder {

    public LuxeDialogBuilder(@NonNull Context context) {
        super(context);
    }

    public LuxeDialogBuilder(@NonNull Context context, @StyleRes int themeResId) {
        super(context, themeResId);
    }

    @Override
    public AlertDialog show() {
        AlertDialog dialog = super.show();
        LuxeUi.decorateDialog(dialog);
        return dialog;
    }

    @Override
    public AlertDialog create() {
        AlertDialog dialog = super.create();
        dialog.setOnShowListener(ignored -> LuxeUi.decorateDialog(dialog));
        return dialog;
    }
}
