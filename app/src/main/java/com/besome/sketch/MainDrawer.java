package com.besome.sketch;

import static com.google.android.material.theme.overlay.MaterialThemeOverlay.wrap;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.help.ProgramInfoActivity;
import com.besome.sketch.tools.NewKeyStoreActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationView;

import pro.sketchware.editor.EditorViewUtils;
import dev.chrisbanes.insetter.Insetter;
import dev.chrisbanes.insetter.Side;
import mod.hilal.saif.activities.tools.AppSettings;
import pro.sketchware.R;
import pro.sketchware.activities.about.AboutActivity;
import pro.sketchware.utility.UI;
import pro.sketchware.utility.TranslationFunction;

public class MainDrawer extends NavigationView {
    private static final int DEF_STYLE_RES = R.style.Widget_SketchwarePro_NavigationView_Main;
    private static final String SHAM_CASH_ID = "963793dbb5e910b81683981b2c8fd9f6";
    private static final String SHAM_CASH_PACKAGE = "com.shmacash.shamcash";

    public MainDrawer(@NonNull Context context) {
        this(context, null);
    }

    public MainDrawer(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, R.attr.navigationViewStyle);
    }

    public MainDrawer(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(wrap(context, attrs, defStyleAttr, DEF_STYLE_RES), attrs, defStyleAttr);
        context = getContext();
        setBackgroundColor(ContextCompat.getColor(context, R.color.chat_surface));
        setItemTextColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.chat_text_primary)));
        setItemIconTintList(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.chat_text_secondary)));
        setItemBackgroundResource(R.drawable.bg_main_drawer_menu_item);

        var layoutDirection = context.getResources().getConfiguration().getLayoutDirection();
        Insetter.builder()
                .margin(WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.navigationBars(),
                        Side.create(layoutDirection == LAYOUT_DIRECTION_LTR,
                                false, layoutDirection == LAYOUT_DIRECTION_RTL, false))
                .applyToView(this);

        ViewGroup headerView = (ViewGroup) LayoutInflater.from(context).inflate(R.layout.main_drawer_header, this, false);
        headerView.findViewById(R.id.status_bar_overlapper).setMinimumHeight(UI.getStatusBarHeight(context));

        addHeaderView(headerView);
        inflateMenu(R.menu.main_drawer_menu);
        setNavigationItemSelectedListener(item -> {
            initializeSocialLinks(item.getItemId());
            initializeDrawerItems(item.getItemId());

            // Return false to prevent selection

            return false;
        });
    }

    private void initializeSocialLinks(@IdRes int id) {
        if (EditorViewUtils.a()) return;
        if (id == R.id.social_telegram) {
            openTelegram(getContext().getString(R.string.link_telegram_invite));
        } else if (id == R.id.social_github) {
            openUrl(getContext().getString(R.string.link_github_url));
        }
    }

    private void initializeDrawerItems(@IdRes int id) {
        Activity activity = unwrap(getContext());
        if (id == R.id.about_team) {
            Intent intent = new Intent(activity, AboutActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
        } else if (id == R.id.changelog) {
            Intent intent = new Intent(activity, AboutActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            intent.putExtra("select", "changelog");
            activity.startActivity(intent);
        } else if (id == R.id.program_info) {
            Intent intent = new Intent(activity, ProgramInfoActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivityForResult(intent, 105);
        } else if (id == R.id.app_settings) {
            Intent intent = new Intent(activity, AppSettings.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
        } else if (id == R.id.create_release_keystore) {
            Intent intent = new Intent(activity, NewKeyStoreActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
        } else if (id == R.id.sham_cash) {
            showShamCashDialog();
        }
    }

    private void showShamCashDialog() {
        Activity activity = unwrap(getContext());
        MaterialAlertDialogBuilder builder = new pro.sketchware.ui.LuxeDialogBuilder(activity)
                .setTitle(R.string.sham_cash_dialog_title)
                .setMessage(activity.getString(R.string.sham_cash_dialog_message, SHAM_CASH_ID))
                .setNegativeButton(R.string.common_word_close, null)
                .setPositiveButton(R.string.sham_cash_copy_id, (dialog, which) -> copyShamCashId(activity));
        Intent launch = activity.getPackageManager().getLaunchIntentForPackage(SHAM_CASH_PACKAGE);
        if (launch != null) {
            builder.setNeutralButton(R.string.sham_cash_open_app, (dialog, which) -> {
                try {
                    activity.startActivity(launch);
                } catch (ActivityNotFoundException e) {
                    copyShamCashId(activity);
                }
            });
        }
        builder.show();
    }

    private void copyShamCashId(Context context) {
        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) return;
        clipboard.setPrimaryClip(ClipData.newPlainText(
                context.getString(R.string.sham_cash_clip_label), SHAM_CASH_ID));
        Toast.makeText(context, R.string.sham_cash_copied, Toast.LENGTH_SHORT).show();
    }

    private void openTelegram(String url) {
        Activity activity = unwrap(getContext());
        if (startInPackage(activity, url, "org.telegram.messenger")) return;
        if (startInPackage(activity, url, "org.thunderdog.challegram")) return;
        openUrl(url);
    }

    private boolean startInPackage(Activity activity, String url, String packageName) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        intent.setPackage(packageName);
        try {
            activity.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        }
    }

    private void openUrl(String url) {
        Activity activity = unwrap(getContext());
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(activity, R.string.ui_no_app_to_open_link, Toast.LENGTH_SHORT).show();
        }
    }

    private Activity unwrap(Context context) {
        while (!(context instanceof Activity) && context instanceof ContextWrapper) {
            context = ((ContextWrapper) context).getBaseContext();
        }

        return (Activity) context;
    }
}
