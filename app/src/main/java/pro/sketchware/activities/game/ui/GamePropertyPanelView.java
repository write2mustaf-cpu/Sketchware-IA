package pro.sketchware.activities.game.ui;

import mod.hey.studios.util.Helper;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.ImageViewCompat;

import com.besome.sketch.lib.ui.CustomHorizontalScrollView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import pro.sketchware.R;
import pro.sketchware.activities.game.model.GameBitmapUtils;
import pro.sketchware.activities.game.model.GameObjectBean;
import pro.sketchware.activities.game.model.GameProject;
import pro.sketchware.activities.game.model.GameProjectRepository;
import pro.sketchware.activities.game.model.GameScene;
import pro.sketchware.activities.game.model.GameScriptNode;
import pro.sketchware.utility.SketchwareUtil;

/**
 * Bottom inspector panel with 1:1 parity to Sketchware's native ViewProperty layout:
 * 40dp top selector bar (spn_widget, img_delete, img_save), rounded selector tabs (Basic, Física, Event),
 * and 80x80dp MaterialCardView items inside hcv_property / property_contents.
 */
public class GamePropertyPanelView extends LinearLayout {

    public interface PropertyActionListener {
        void onPropertyChanged();

        void onRequestOpenImageManager();

        void onRequestOpenSoundManager();

        void onRequestOpenFontManager();

        void onOpenEventBlocks(GameObjectBean target, String eventType, String eventParam);
    }

    private static final int TAB_BASIC = 0;
    private static final int TAB_PHYSICS = 1;
    private static final int TAB_EVENT = 2;

    private static final int[] PRESET_COLORS = new int[]{
            0xFF0F172A, 0xFF1E293B, 0xFF334155, 0xFF64748B, 0xFFE2E8F0, 0xFFFFFFFF,
            0xFFEF4444, 0xFFF97316, 0xFFF59E0B, 0xFFEAB308, 0xFF84CC16, 0xFF22C55E,
            0xFF10B981, 0xFF14B8A6, 0xFF06B6D4, 0xFF0EA5E9, 0xFF3B82F6, 0xFF6366F1,
            0xFF8B5CF6, 0xFFA855F7, 0xFFD946EF, 0xFFEC4899, 0xFFF43F5E, 0xFF78350F
    };

    private static class SpinnerEntry {
        @Nullable final GameObjectBean object;
        final String label;

        SpinnerEntry(@Nullable GameObjectBean object, String label) {
            this.object = object;
            this.label = label;
        }
    }

    private String scId;
    private GameProject project;
    private GameScene scene;
    private GameStageEditorView stageView;
    private PropertyActionListener listener;
    private GameObjectBean selected;

    private int activeTab = TAB_BASIC;
    private boolean suppressSpinnerCallback = false;

    private Spinner spnWidget;
    private ImageButton imgDelete;
    private ImageButton imgSave;
    private LinearLayout layoutPropertyGroup;
    private CustomHorizontalScrollView hcvProperty;
    private LinearLayout cardsStrip;
    private final List<View> groupTabViews = new ArrayList<>();
    private final List<SpinnerEntry> spinnerEntries = new ArrayList<>();
    private WidgetSpinnerAdapter spinnerAdapter;

    private int colorSurfaceContainer;
    private int colorSurfaceContainerHigh;
    private int colorSurfaceContainerHighest;
    private int colorPrimary;
    private int colorOnPrimary;
    private int colorPrimaryContainer;
    private int colorOnPrimaryContainer;
    private int colorError;
    private int colorErrorContainer;
    private int colorOnErrorContainer;
    private int colorOnSurface;
    private int colorOnSurfaceVariant;
    private int colorOutlineVariant;

    public GamePropertyPanelView(Context context) {
        this(context, null);
    }

    public GamePropertyPanelView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        setOrientation(VERTICAL);

        colorSurfaceContainer = MaterialColors.getColor(context, R.attr.colorSurfaceContainer, 0xFF1E2430);
        colorSurfaceContainerHigh = MaterialColors.getColor(context, R.attr.colorSurfaceContainerHigh, 0xFF283040);
        colorSurfaceContainerHighest = MaterialColors.getColor(context, R.attr.colorSurfaceContainerHighest, 0xFF323B4E);
        colorPrimary = MaterialColors.getColor(context, R.attr.colorPrimary, 0xFF3B82F6);
        colorOnPrimary = MaterialColors.getColor(context, R.attr.colorOnPrimary, 0xFFFFFFFF);
        colorPrimaryContainer = MaterialColors.getColor(context, R.attr.colorPrimaryContainer, 0xFF1D4ED8);
        colorOnPrimaryContainer = MaterialColors.getColor(context, R.attr.colorOnPrimaryContainer, 0xFFDBEAFE);
        colorError = MaterialColors.getColor(context, R.attr.colorError, 0xFFEF4444);
        colorErrorContainer = MaterialColors.getColor(context, R.attr.colorErrorContainer, 0xFF7F1D1D);
        colorOnErrorContainer = MaterialColors.getColor(context, R.attr.colorOnErrorContainer, 0xFFFEE2E2);
        colorOnSurface = MaterialColors.getColor(context, R.attr.colorOnSurface, 0xFFE5E7EB);
        colorOnSurfaceVariant = MaterialColors.getColor(context, R.attr.colorOnSurfaceVariant, 0xFF94A3B8);
        colorOutlineVariant = MaterialColors.getColor(context, R.attr.colorOutlineVariant, 0x3394A3B8);

        setBackgroundColor(colorSurfaceContainer);
        setClickable(true);
        setFocusable(true);

        LayoutInflater.from(context).inflate(R.layout.view_property, this, true);

        spnWidget = findViewById(R.id.spn_widget);
        imgDelete = findViewById(R.id.img_delete);
        imgSave = findViewById(R.id.img_save);
        layoutPropertyGroup = findViewById(R.id.layout_property_group);
        hcvProperty = findViewById(R.id.hcv_property);
        cardsStrip = findViewById(R.id.property_contents);

        View legacyViewEvent = findViewById(R.id.view_event);
        if (legacyViewEvent != null) {
            legacyViewEvent.setVisibility(GONE);
        }
        View legacySeeAll = findViewById(R.id.layout_property_see_all);
        if (legacySeeAll != null) {
            legacySeeAll.setVisibility(GONE);
        }

        hcvProperty.setHorizontalScrollBarEnabled(false);
        hcvProperty.setClickable(true);
        cardsStrip.setGravity(Gravity.CENTER_VERTICAL);

        imgDelete.setImageResource(R.drawable.ic_game_trash);
        imgDelete.setContentDescription(Helper.getResString(R.string.ui_delete_object_2));
        imgDelete.setOnClickListener(v -> deleteSelectedObject());

        imgSave.setImageResource(R.drawable.ic_mtrl_package);
        imgSave.setContentDescription(Helper.getResString(R.string.ui_save_as_prefab));
        imgSave.setOnClickListener(v -> promptSavePrefab());

        spinnerAdapter = new WidgetSpinnerAdapter(context);
        spnWidget.setAdapter(spinnerAdapter);
        spnWidget.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (suppressSpinnerCallback || position < 0 || position >= spinnerEntries.size()) {
                    return;
                }
                GameObjectBean target = spinnerEntries.get(position).object;
                if (isSameObject(target, selected)) {
                    spinnerAdapter.setSelectedPosition(position);
                    return;
                }
                spinnerAdapter.setSelectedPosition(position);
                selected = target;
                updateActionButtonsVisibility();
                if (stageView != null) {
                    stageView.selectObject(target);
                } else {
                    rebuildCardsOnly();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        initializeGroupTabs(context);
        updateTabStyles();
        rebuildContent();
    }

    private void initializeGroupTabs(Context context) {
        layoutPropertyGroup.removeAllViews();
        groupTabViews.clear();
        addGroupTab(context, TAB_BASIC, Helper.getResString(R.string.game_tab_basic));
        addGroupTab(context, TAB_PHYSICS, Helper.getResString(R.string.game_tab_physics));
        addGroupTab(context, TAB_EVENT, Helper.getResString(R.string.game_tab_event));
    }

    private void addGroupTab(Context context, int tabIndex, String label) {
        View tabView = LayoutInflater.from(context).inflate(R.layout.property_group_item, layoutPropertyGroup, false);
        TextView tvTitle = tabView.findViewById(R.id.tv_title);
        tvTitle.setText(label);
        tabView.setTag(tabIndex);
        tabView.setOnClickListener(v -> {
            if (activeTab != tabIndex) {
                activeTab = tabIndex;
                updateTabStyles();
                rebuildCardsOnly();
            }
        });
        layoutPropertyGroup.addView(tabView);
        groupTabViews.add(tabView);
    }

    private void updateTabStyles() {
        for (View item : groupTabViews) {
            int idx = item.getTag() instanceof Integer ? (Integer) item.getTag() : 0;
            boolean active = idx == activeTab;
            item.setSelected(active);
            item.animate()
                    .scaleX(active ? 0.9f : 0.8f)
                    .scaleY(active ? 0.9f : 0.8f)
                    .setDuration(120L)
                    .start();
        }
    }

    public void bind(String scId, GameProject project, GameScene scene, GameStageEditorView stageView, PropertyActionListener listener) {
        this.scId = scId;
        this.project = project;
        this.scene = scene;
        this.stageView = stageView;
        this.listener = listener;
        rebuildContent();
    }

    public void updateSelection(@Nullable GameObjectBean selected) {
        this.selected = selected;
        rebuildContent();
    }

    private void updateActionButtonsVisibility() {
        int vis = selected != null ? VISIBLE : GONE;
        imgDelete.setVisibility(vis);
        imgSave.setVisibility(vis);
    }

    private void syncSpinnerEntries() {
        spinnerEntries.clear();
        if (scene != null) {
            String sceneName = nonEmpty(scene.name, Helper.getResString(R.string.game_scene_default));
            spinnerEntries.add(new SpinnerEntry(null, Helper.getResString(R.string.ui_scene_prefix) + sceneName));
            if (scene.objects != null) {
                for (GameObjectBean obj : scene.objects) {
                    if (obj == null) continue;
                    String objName = nonEmpty(obj.name, obj.id);
                    spinnerEntries.add(new SpinnerEntry(obj, objName + " (" + formatTypeName(obj.type) + ")"));
                }
            }
        } else {
            spinnerEntries.add(new SpinnerEntry(null, Helper.getResString(R.string.game_no_scene)));
        }

        int targetPos = 0;
        if (selected != null) {
            for (int i = 1; i < spinnerEntries.size(); i++) {
                if (isSameObject(spinnerEntries.get(i).object, selected)) {
                    targetPos = i;
                    break;
                }
            }
        }

        suppressSpinnerCallback = true;
        spinnerAdapter.setSelectedPosition(targetPos);
        spinnerAdapter.notifyDataSetChanged();
        if (spnWidget.getSelectedItemPosition() != targetPos) {
            spnWidget.setSelection(targetPos, false);
        }
        spnWidget.post(() -> suppressSpinnerCallback = false);
    }

    public static boolean supportsPhysics(@Nullable GameObjectBean obj) {
        if (obj == null) return false;
        if (obj.isHud || obj.isHudType()) return false;
        String t = obj.type != null ? obj.type : GameObjectBean.TYPE_SPRITE;
        return !GameObjectBean.TYPE_CAMERA.equals(t)
                && !GameObjectBean.TYPE_LIGHT_2D.equals(t)
                && !GameObjectBean.TYPE_PARALLAX_BG.equals(t)
                && !GameObjectBean.TYPE_PARTICLES.equals(t)
                && !GameObjectBean.TYPE_WORLD_TEXT.equals(t)
                && !GameObjectBean.TYPE_SPAWNER.equals(t);
    }

    private void updateTabVisibility() {
        boolean showPhysics = selected == null || supportsPhysics(selected);
        for (View item : groupTabViews) {
            int idx = item.getTag() instanceof Integer ? (Integer) item.getTag() : 0;
            if (idx == TAB_PHYSICS) {
                item.setVisibility(showPhysics ? VISIBLE : GONE);
            }
        }
        if (!showPhysics && activeTab == TAB_PHYSICS) {
            activeTab = TAB_BASIC;
            updateTabStyles();
        }
    }

    private void rebuildContent() {
        updateActionButtonsVisibility();
        updateTabVisibility();
        syncSpinnerEntries();
        rebuildCardsOnly();
    }

    private void rebuildCardsOnly() {
        cardsStrip.removeAllViews();

        if (scene == null) {
            return;
        }

        if (selected == null) {
            switch (activeTab) {
                case TAB_BASIC -> buildSceneBasicCards();
                case TAB_PHYSICS -> buildScenePhysicsCards();
                case TAB_EVENT -> buildSceneEventCards();
            }
        } else {
            switch (activeTab) {
                case TAB_BASIC -> buildObjectBasicCards();
                case TAB_PHYSICS -> buildObjectPhysicsCards();
                case TAB_EVENT -> buildObjectEventCards();
            }
        }
    }

    private void buildSceneBasicCards() {
        addPropertyCard(R.drawable.ic_mtrl_edit, Helper.getResString(R.string.game_scene_name), nonEmpty(scene.name, Helper.getResString(R.string.game_scene_default)), 0,
                v -> showTextInputDialog(Helper.getResString(R.string.game_scene_name), nonEmpty(scene.name, ""), Helper.getResString(R.string.game_scene_name_hint), value -> {
                    String trimmed = value == null ? "" : value.trim();
                    if (trimmed.isEmpty()) {
                        Toast.makeText(getContext(), R.string.ui_scene_name_cannot_be_empty, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (project != null) {
                        if (!project.renameScene(scene, trimmed)) {
                            Toast.makeText(getContext(), R.string.ui_a_scene_with_that_name_already_exists, Toast.LENGTH_SHORT).show();
                            return;
                        }
                    } else {
                        scene.name = trimmed;
                    }
                    if (stageView != null) {
                        // Renaming rewrites scene references across every scene and prefab, so
                        // snapshots taken before it can no longer be restored safely.
                        stageView.clearUndoHistory();
                    }
                    notifySceneChanged(false);
                }));

        int bgColor = scene.backgroundColor != 0 ? scene.backgroundColor : 0xFF1A2232;
        addPropertyCard(R.drawable.ic_mtrl_palette, Helper.getResString(R.string.game_bg_color), String.format(Locale.US, "#%06X", bgColor & 0xFFFFFF), bgColor,
                v -> showColorPickerDialog(Helper.getResString(R.string.game_scene_bg_color), bgColor, false, chosen -> {
                    pushUndo();
                    scene.backgroundColor = chosen;
                    notifySceneChanged(false);
                }));

        addPropertyCard(R.drawable.ic_mtrl_image, Helper.getResString(R.string.game_bg_image), nonEmpty(scene.backgroundSprite, Helper.getResString(R.string.game_none)), 0,
                v -> showImagePickerDialog(Helper.getResString(R.string.game_scene_bg_image), scene.backgroundSprite, chosen -> {
                    pushUndo();
                    scene.backgroundSprite = chosen;
                    notifySceneChanged(true);
                }));

        addPropertyCard(R.drawable.ic_mtrl_music, Helper.getResString(R.string.game_bgm_sound), nonEmpty(scene.bgmSound, Helper.getResString(R.string.game_none)), 0,
                v -> showSoundPickerDialog(Helper.getResString(R.string.game_scene_bgm), scene.bgmSound, chosen -> {
                    pushUndo();
                    scene.bgmSound = chosen;
                    notifySceneChanged(false);
                }));

        int worldW = Math.round(scene.getEffectiveWorldWidth(project));
        int worldH = Math.round(scene.getEffectiveWorldHeight(project));
        addPropertyCard(R.drawable.ic_mtrl_devices, Helper.getResString(R.string.game_world_size), worldW + "x" + worldH, 0,
                v -> showSceneWorldSizeDialog());

        int darkPct = Math.round(Math.max(0f, Math.min(1f, scene.ambientDarkness)) * 100f);
        addPropertyCard(R.drawable.ic_mtrl_bulb, Helper.getResString(R.string.game_ambient_dark), darkPct + "%", 0,
                v -> showSceneAmbientDarknessDialog());
    }

    private void buildScenePhysicsCards() {
        addPropertyCard(R.drawable.ic_mtrl_tune, Helper.getResString(R.string.game_gravity_y), formatFloat(scene.gravityY), 0,
                v -> showSceneGravityDialog());

        addPropertyCard(R.drawable.ic_mtrl_sensor, Helper.getResString(R.string.game_fall_bounds), formatBoundsMode(scene.worldBoundsMode), 0,
                v -> showSceneBoundsDialog());

        if (project != null) {
            addToggleCard(R.drawable.ic_mtrl_grid, Helper.getResString(R.string.game_hitboxes), project.showDebugHitboxes ? Helper.getResString(R.string.game_visible) : Helper.getResString(R.string.game_hidden), project.showDebugHitboxes,
                    v -> {
                        pushUndo();
                        project.showDebugHitboxes = !project.showDebugHitboxes;
                        notifySceneChanged(false);
                    });
        }
    }

    private void buildSceneEventCards() {
        addEventCard(GameScriptNode.SCENE_TARGET_ID, GameScriptNode.EVENT_SCENE_START, "",
                R.drawable.ic_mtrl_code, Helper.getResString(R.string.game_on_start),
                v -> openBlocks(null, GameScriptNode.EVENT_SCENE_START, ""));

        addEventCard(GameScriptNode.SCENE_TARGET_ID, GameScriptNode.EVENT_UPDATE, "",
                R.drawable.ic_mtrl_run, Helper.getResString(R.string.game_on_update),
                v -> openBlocks(null, GameScriptNode.EVENT_UPDATE, ""));

        addEventCard(GameScriptNode.SCENE_TARGET_ID, GameScriptNode.EVENT_MESSAGE, null,
                R.drawable.ic_mtrl_chat, Helper.getResString(R.string.game_message), Helper.getResString(R.string.game_new_key),
                v -> promptMessageEvent(null));

        for (ScriptInfo info : findParameterizedScripts(GameScriptNode.SCENE_TARGET_ID, GameScriptNode.EVENT_MESSAGE)) {
            if (!info.param.isEmpty()) {
                addEventCard(GameScriptNode.SCENE_TARGET_ID, GameScriptNode.EVENT_MESSAGE, info.param,
                        R.drawable.ic_mtrl_chat, Helper.getResString(R.string.game_msg_prefix, info.param),
                        v -> openBlocks(null, GameScriptNode.EVENT_MESSAGE, info.param));
            }
        }
    }

    private void buildObjectBasicCards() {
        String type = selected.type != null ? selected.type : GameObjectBean.TYPE_SPRITE;
        boolean isHud = selected.isHud || selected.isHudType();
        boolean isLight = GameObjectBean.TYPE_LIGHT_2D.equals(type);
        boolean isParallax = GameObjectBean.TYPE_PARALLAX_BG.equals(type);
        boolean isLogicalMarker = GameObjectBean.TYPE_CAMERA.equals(type) || GameObjectBean.TYPE_SPAWNER.equals(type);
        boolean isParticles = GameObjectBean.TYPE_PARTICLES.equals(type);
        boolean supportsTextOrAction = GameObjectBean.TYPE_WORLD_TEXT.equals(type)
                || GameObjectBean.TYPE_HUD_TEXT.equals(type)
                || GameObjectBean.TYPE_HUD_BUTTON.equals(type)
                || GameObjectBean.TYPE_HUD_DPAD.equals(type)
                || GameObjectBean.TYPE_HUD_JOYSTICK.equals(type)
                || GameObjectBean.TYPE_HUD_TOUCH_AREA.equals(type)
                || GameObjectBean.TYPE_HUD_DIALOG.equals(type)
                || GameObjectBean.TYPE_HUD_TOGGLE.equals(type);
        boolean supportsFont = GameObjectBean.TYPE_WORLD_TEXT.equals(type)
                || GameObjectBean.TYPE_HUD_TEXT.equals(type)
                || GameObjectBean.TYPE_HUD_BUTTON.equals(type)
                || GameObjectBean.TYPE_HUD_DIALOG.equals(type)
                || GameObjectBean.TYPE_HUD_TOGGLE.equals(type);
        boolean supportsSprite = !isLight
                && !isLogicalMarker
                && !isParticles
                && !GameObjectBean.TYPE_DEATH_ZONE.equals(type)
                && !GameObjectBean.TYPE_WORLD_TEXT.equals(type)
                && !GameObjectBean.TYPE_HUD_TEXT.equals(type)
                && !GameObjectBean.TYPE_HUD_BAR.equals(type)
                && !GameObjectBean.TYPE_HUD_TOGGLE.equals(type)
                && !GameObjectBean.TYPE_HUD_DIALOG.equals(type)
                && !GameObjectBean.TYPE_HUD_BUTTON.equals(type)
                && !GameObjectBean.TYPE_HUD_DPAD.equals(type)
                && !GameObjectBean.TYPE_HUD_JOYSTICK.equals(type)
                && !GameObjectBean.TYPE_HUD_TOUCH_AREA.equals(type);
        boolean supportsAutoSound = GameObjectBean.TYPE_COLLECTIBLE.equals(type)
                || GameObjectBean.TYPE_CHECKPOINT.equals(type)
                || GameObjectBean.TYPE_BOUNCE_PAD.equals(type)
                || GameObjectBean.TYPE_GOAL.equals(type)
                || GameObjectBean.TYPE_HAZARD.equals(type)
                || GameObjectBean.TYPE_DEATH_ZONE.equals(type);

        addPropertyCard(R.drawable.ic_mtrl_edit, Helper.getResString(R.string.game_name), nonEmpty(selected.name, selected.id), 0,
                v -> showTextInputDialog(Helper.getResString(R.string.game_object_name), nonEmpty(selected.name, ""), Helper.getResString(R.string.game_object_name_hint), value -> {
                    String trimmed = value.trim();
                    if (trimmed.isEmpty()) {
                        return;
                    }
                    if (scene != null && !scene.isObjectNameAvailable(trimmed, selected.id)) {
                        Toast.makeText(getContext(), R.string.game_object_name_in_use, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    pushUndo();
                    selected.name = trimmed;
                    notifySceneChanged(false);
                }));

        if (supportsPhysics(selected)) {
            addPropertyCard(R.drawable.ic_mtrl_label, Helper.getResString(R.string.game_tag), nonEmpty(selected.tag, Helper.getResString(R.string.game_no_tag)), 0,
                    v -> showTagDialog());
        }

        String posSummary = String.format(Locale.US, "%d,%d\n%d×%d",
                Math.round(selected.x), Math.round(selected.y),
                Math.round(selected.width), Math.round(selected.height));
        addPropertyCard(R.drawable.ic_mtrl_devices, Helper.getResString(R.string.ui_position_size), posSummary, 0,
                v -> showBoundsDialog());

        if (!isLogicalMarker && !isParticles) {
            addPropertyCard(R.drawable.ic_mtrl_rotate, Helper.getResString(R.string.game_transform),
                    String.format(Locale.US, "%.0f° • %d%%", selected.rotation, Math.round(clamp(selected.alpha, 0f, 1f) * 100f)),
                    0,
                    v -> showRotationAndScaleDialog());
        }

        if (!isLogicalMarker) {
            addPropertyCard(R.drawable.ic_mtrl_sort, Helper.getResString(R.string.game_z_index), String.valueOf(selected.zIndex), 0,
                    v -> showZIndexDialog());

            int objColor = selected.color;
            addPropertyCard(R.drawable.ic_mtrl_palette, Helper.getResString(R.string.game_color),
                    objColor == 0 ? Helper.getResString(R.string.game_default) : String.format(Locale.US, "#%06X", objColor & 0xFFFFFF),
                    objColor != 0 ? objColor : 0xFF3B82F6,
                    v -> showColorPickerDialog(Helper.getResString(R.string.game_object_color), selected.color, true, chosen -> {
                        pushUndo();
                        selected.color = chosen;
                        notifySceneChanged(false);
                    }));
        }

        if (supportsSprite) {
            addPropertyCard(R.drawable.ic_mtrl_image, Helper.getResString(R.string.game_sprite), nonEmpty(selected.spriteResName, Helper.getResString(R.string.game_none)), 0,
                    v -> showImagePickerDialog(Helper.getResString(R.string.game_object_sprite), selected.spriteResName, chosen -> {
                        pushUndo();
                        selected.spriteResName = chosen;
                        notifySceneChanged(true);
                    }));
        }

        if (supportsAutoSound) {
            addPropertyCard(R.drawable.ic_mtrl_music, Helper.getResString(R.string.game_sound), nonEmpty(selected.soundResName, Helper.getResString(R.string.game_none)), 0,
                    v -> showSoundPickerDialog(Helper.getResString(R.string.game_object_sound), selected.soundResName, chosen -> {
                        pushUndo();
                        selected.soundResName = chosen;
                        notifySceneChanged(false);
                    }));
        }

        if (supportsFont) {
            addPropertyCard(R.drawable.ic_mtrl_font, Helper.getResString(R.string.game_font), nonEmpty(selected.fontResName, Helper.getResString(R.string.game_default)), 0,
                    v -> showFontPickerDialog(Helper.getResString(R.string.game_object_font), selected.fontResName, chosen -> {
                        pushUndo();
                        selected.fontResName = chosen;
                        notifySceneChanged(false);
                    }));
        }

        buildTypeSpecificCards();

        if (supportsTextOrAction) {
            String cardTitle = GameObjectBean.TYPE_HUD_DIALOG.equals(type) ? Helper.getResString(R.string.game_dialog_speaker) : Helper.getResString(R.string.game_text_action);
            String textPreview = nonEmpty(selected.text, nonEmpty(selected.actionKey, Helper.getResString(R.string.game_empty)));
            addPropertyCard(R.drawable.ic_mtrl_formattext, cardTitle, textPreview, 0,
                    v -> showTextAndActionDialog());
        }

        if (!isLogicalMarker) {
            addToggleCard(R.drawable.ic_mtrl_visibility, Helper.getResString(R.string.game_visible), selected.visible ? Helper.getResString(R.string.game_visible) : Helper.getResString(R.string.game_hidden), selected.visible,
                    v -> {
                        pushUndo();
                        selected.visible = !selected.visible;
                        notifySceneChanged(false);
                    });
        }

        addToggleCard(R.drawable.ic_game_lock, Helper.getResString(R.string.game_locked), selected.locked ? Helper.getResString(R.string.game_locked) : Helper.getResString(R.string.game_unlocked), selected.locked,
                v -> {
                    pushUndo();
                    selected.locked = !selected.locked;
                    notifySceneChanged(false);
                });

        addActionCard(R.drawable.ic_mtrl_content_copy, Helper.getResString(R.string.game_duplicate), false, v -> duplicateSelectedObject());
    }

    private void buildObjectPhysicsCards() {
        String type = selected.type != null ? selected.type : GameObjectBean.TYPE_SPRITE;
        boolean fixedRoleTrigger = GameObjectBean.TYPE_GOAL.equals(type)
                || GameObjectBean.TYPE_CHECKPOINT.equals(type)
                || GameObjectBean.TYPE_TRIGGER.equals(type)
                || GameObjectBean.TYPE_DEATH_ZONE.equals(type)
                || GameObjectBean.TYPE_COLLECTIBLE.equals(type)
                || GameObjectBean.TYPE_BOUNCE_PAD.equals(type);

        String physicsSummary = selected.physicsEnabled
                ? (selected.isSensor ? Helper.getResString(R.string.game_sensor) : (selected.oneWay ? Helper.getResString(R.string.game_one_way) : (selected.isStatic ? Helper.getResString(R.string.game_static) : (selected.circleCollider ? Helper.getResString(R.string.game_circle) : Helper.getResString(R.string.game_dynamic)))))
                : Helper.getResString(R.string.game_disabled);
        addPropertyCard(R.drawable.ic_mtrl_tune, Helper.getResString(R.string.game_body_setup), physicsSummary, 0,
                v -> showPhysicsDialog());

        if (!fixedRoleTrigger) {
            addToggleCard(R.drawable.ic_mtrl_view_horizontal, Helper.getResString(R.string.game_static), selected.isStatic ? Helper.getResString(R.string.game_yes) : Helper.getResString(R.string.game_no), selected.isStatic,
                    v -> {
                        pushUndo();
                        selected.isStatic = !selected.isStatic;
                        if (selected.isStatic) {
                            selected.physicsEnabled = true;
                        }
                        notifySceneChanged(false);
                    });

            addToggleCard(R.drawable.ic_mtrl_sensor, Helper.getResString(R.string.game_sensor), selected.isSensor ? Helper.getResString(R.string.game_active) : Helper.getResString(R.string.game_no), selected.isSensor,
                    v -> {
                        pushUndo();
                        selected.isSensor = !selected.isSensor;
                        if (selected.isSensor) {
                            selected.physicsEnabled = true;
                        }
                        notifySceneChanged(false);
                    });
        }

        if (!selected.isStatic || GameObjectBean.TYPE_PROJECTILE.equals(type)) {
            String velLabel = "vx=" + formatFloat(selected.velocityX) + "\nvy=" + formatFloat(selected.velocityY);
            addPropertyCard(R.drawable.ic_mtrl_swipe_horizontal, Helper.getResString(R.string.game_velocity), velLabel, 0,
                    v -> showVelocityDialog());
        }
    }

    private void buildObjectEventCards() {
        String targetId = selected.id != null ? selected.id : "";
        String type = selected.type != null ? selected.type : GameObjectBean.TYPE_SPRITE;
        boolean canCollide = supportsPhysics(selected);

        addEventCard(targetId, GameScriptNode.EVENT_SCENE_START, "",
                R.drawable.ic_mtrl_code, Helper.getResString(R.string.game_on_start),
                v -> openBlocks(selected, GameScriptNode.EVENT_SCENE_START, ""));

        addEventCard(targetId, GameScriptNode.EVENT_UPDATE, "",
                R.drawable.ic_mtrl_run, Helper.getResString(R.string.game_on_update),
                v -> openBlocks(selected, GameScriptNode.EVENT_UPDATE, ""));

        if (!GameObjectBean.TYPE_CAMERA.equals(type) && !GameObjectBean.TYPE_SPAWNER.equals(type)) {
            addEventCard(targetId, GameScriptNode.EVENT_TOUCH, "",
                    R.drawable.ic_mtrl_touch, Helper.getResString(R.string.game_on_touch),
                    v -> openBlocks(selected, GameScriptNode.EVENT_TOUCH, ""));
        }

        if (canCollide) {
            addEventCard(targetId, GameScriptNode.EVENT_COLLISION, null,
                    R.drawable.ic_mtrl_sensor, Helper.getResString(R.string.game_collision), Helper.getResString(R.string.game_target_tag),
                    v -> promptCollisionTag(selected));

            for (ScriptInfo info : findParameterizedScripts(targetId, GameScriptNode.EVENT_COLLISION)) {
                String label = info.param.isEmpty() ? Helper.getResString(R.string.game_collision_any) : Helper.getResString(R.string.game_collide_prefix, info.param);
                addEventCard(targetId, GameScriptNode.EVENT_COLLISION, info.param,
                        R.drawable.ic_mtrl_sensor, label,
                        v -> openBlocks(selected, GameScriptNode.EVENT_COLLISION, info.param));
            }
        }

        boolean isActionHud = GameObjectBean.TYPE_HUD_BUTTON.equals(type)
                || GameObjectBean.TYPE_HUD_TOGGLE.equals(type)
                || GameObjectBean.TYPE_HUD_TOUCH_AREA.equals(type);
        if (isActionHud) {
            String clickLabel = GameObjectBean.TYPE_HUD_TOGGLE.equals(type) ? Helper.getResString(R.string.game_on_toggle) : Helper.getResString(R.string.game_on_click);
            addEventCard(targetId, GameScriptNode.EVENT_BUTTON, "",
                    R.drawable.ic_mtrl_button_click, clickLabel,
                    v -> openBlocks(selected, GameScriptNode.EVENT_BUTTON, ""));
        }
        for (ScriptInfo info : findParameterizedScripts(targetId, GameScriptNode.EVENT_BUTTON)) {
            if (!info.param.isEmpty()) {
                addEventCard(targetId, GameScriptNode.EVENT_BUTTON, info.param,
                        R.drawable.ic_mtrl_button_click, Helper.getResString(R.string.game_button_prefix, info.param),
                        v -> openBlocks(selected, GameScriptNode.EVENT_BUTTON, info.param));
            }
        }

        addEventCard(targetId, GameScriptNode.EVENT_MESSAGE, null,
                R.drawable.ic_mtrl_chat, Helper.getResString(R.string.game_message), Helper.getResString(R.string.game_by_key),
                v -> promptMessageEvent(selected));

        for (ScriptInfo info : findParameterizedScripts(targetId, GameScriptNode.EVENT_MESSAGE)) {
            if (!info.param.isEmpty()) {
                addEventCard(targetId, GameScriptNode.EVENT_MESSAGE, info.param,
                        R.drawable.ic_mtrl_chat, Helper.getResString(R.string.game_msg_prefix, info.param),
                        v -> openBlocks(selected, GameScriptNode.EVENT_MESSAGE, info.param));
            }
        }
    }

    private MaterialCardView inflateGridCard(Context context, OnClickListener click) {
        View view = LayoutInflater.from(context).inflate(R.layout.property_grid_item, cardsStrip, false);
        MaterialCardView card = view instanceof MaterialCardView ? (MaterialCardView) view : view.findViewById(R.id.property_menu_item);
        card.setCardBackgroundColor(colorSurfaceContainerHighest);
        card.setStrokeWidth(0);
        card.setOnClickListener(click);
        cardsStrip.addView(view);
        return card;
    }

    private void addPropertyCard(@DrawableRes int iconRes, String title, String value, int swatchColor, OnClickListener click) {
        Context context = getContext();
        MaterialCardView card = inflateGridCard(context, click);
        ImageView icon = card.findViewById(R.id.img_icon);
        TextView tvTitle = card.findViewById(R.id.tv_title);
        TextView tvSub = card.findViewById(R.id.tv_sub_title);

        icon.setImageResource(iconRes);
        int iconTint = swatchColor != 0 ? swatchColor : colorOnSurfaceVariant;
        ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(iconTint));
        if (icon.getLayoutParams() instanceof MarginLayoutParams mlp) {
            mlp.bottomMargin = dp(4);
            icon.setLayoutParams(mlp);
        }

        tvTitle.setText(title);
        tvTitle.setTextSize(11f);

        tvSub.setVisibility(VISIBLE);
        if (value != null && value.contains("\n")) {
            tvSub.setSingleLine(false);
            tvSub.setMaxLines(2);
            tvSub.setGravity(Gravity.CENTER_HORIZONTAL);
            tvSub.setTextSize(9.5f);
        } else {
            tvSub.setSingleLine(true);
            tvSub.setTextSize(10f);
        }
        tvSub.setText(value);
    }

    private void addToggleCard(@DrawableRes int iconRes, String title, String value, boolean active, OnClickListener click) {
        Context context = getContext();
        MaterialCardView card = inflateGridCard(context, click);
        ImageView icon = card.findViewById(R.id.img_icon);
        TextView tvTitle = card.findViewById(R.id.tv_title);
        TextView tvSub = card.findViewById(R.id.tv_sub_title);

        if (active) {
            card.setStrokeColor(colorPrimary);
            card.setStrokeWidth(dp(1));
        }

        icon.setImageResource(iconRes);
        ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(active ? colorPrimary : colorOnSurfaceVariant));
        if (icon.getLayoutParams() instanceof MarginLayoutParams mlp) {
            mlp.bottomMargin = dp(4);
            icon.setLayoutParams(mlp);
        }

        tvTitle.setText(title);
        tvTitle.setTextSize(11f);
        tvTitle.setTextColor(active ? colorPrimary : colorOnSurface);

        tvSub.setVisibility(VISIBLE);
        if (value != null && value.contains("\n")) {
            tvSub.setSingleLine(false);
            tvSub.setMaxLines(2);
            tvSub.setGravity(Gravity.CENTER_HORIZONTAL);
            tvSub.setTextSize(9.5f);
        } else {
            tvSub.setSingleLine(true);
            tvSub.setTextSize(10f);
        }
        tvSub.setText(value);
        tvSub.setTextColor(active ? colorPrimary : colorOnSurfaceVariant);
    }

    private void addActionCard(@DrawableRes int iconRes, String title, boolean danger, OnClickListener click) {
        Context context = getContext();
        MaterialCardView card = inflateGridCard(context, click);
        ImageView icon = card.findViewById(R.id.img_icon);
        TextView tvTitle = card.findViewById(R.id.tv_title);
        TextView tvSub = card.findViewById(R.id.tv_sub_title);

        int fg = danger ? colorError : colorOnSurfaceVariant;
        icon.setImageResource(iconRes);
        ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(fg));
        if (icon.getLayoutParams() instanceof MarginLayoutParams mlp) {
            mlp.bottomMargin = dp(4);
            icon.setLayoutParams(mlp);
        }

        tvTitle.setText(title);
        tvTitle.setTextSize(11f);
        tvTitle.setTextColor(danger ? colorError : colorOnSurface);

        tvSub.setVisibility(VISIBLE);
        tvSub.setText(R.string.ui_action);
        tvSub.setTextSize(10f);
    }

    private void addEventCard(String targetId, String eventType, @Nullable String eventParam,
                              @DrawableRes int iconRes, String title, OnClickListener click) {
        int blockCount = countScriptBlocks(targetId, eventType, eventParam);
        String sub = Helper.getQuantityString(R.plurals.game_block_count, blockCount, blockCount);
        addEventCard(targetId, eventType, eventParam, iconRes, title, sub, click);
    }

    private void addEventCard(String targetId, String eventType, @Nullable String eventParam,
                              @DrawableRes int iconRes, String title, String fallbackSub, OnClickListener click) {
        Context context = getContext();
        int blockCount = countScriptBlocks(targetId, eventType, eventParam);
        boolean hasBlocks = blockCount > 0;

        MaterialCardView card = inflateGridCard(context, click);
        ImageView icon = card.findViewById(R.id.img_icon);
        TextView tvTitle = card.findViewById(R.id.tv_title);
        TextView tvSub = card.findViewById(R.id.tv_sub_title);

        if (hasBlocks) {
            card.setStrokeColor(colorPrimary);
            card.setStrokeWidth(dp(1));
        }

        icon.setImageResource(iconRes);
        ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(hasBlocks ? colorPrimary : colorOnSurfaceVariant));
        if (icon.getLayoutParams() instanceof MarginLayoutParams mlp) {
            mlp.bottomMargin = dp(4);
            icon.setLayoutParams(mlp);
        }

        tvTitle.setText(title);
        tvTitle.setTextSize(11f);
        tvTitle.setTextColor(hasBlocks ? colorPrimary : colorOnSurface);

        tvSub.setVisibility(VISIBLE);
        tvSub.setText(hasBlocks ? Helper.getQuantityString(R.plurals.game_block_count, blockCount, blockCount) : fallbackSub);
        tvSub.setTextSize(10f);
        tvSub.setTextColor(hasBlocks ? colorPrimary : colorOnSurfaceVariant);
    }

    private static boolean isSameObject(@Nullable GameObjectBean a, @Nullable GameObjectBean b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        return Objects.equals(a.id, b.id);
    }

    private class WidgetSpinnerAdapter extends BaseAdapter {
        private final LayoutInflater inflater;
        private int selectedPosition = 0;

        WidgetSpinnerAdapter(Context context) {
            this.inflater = LayoutInflater.from(context);
        }

        void setSelectedPosition(int selectedPosition) {
            this.selectedPosition = selectedPosition;
        }

        @Override
        public int getCount() {
            return spinnerEntries.size();
        }

        @Override
        public SpinnerEntry getItem(int position) {
            return spinnerEntries.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView tv;
            if (convertView instanceof TextView) {
                tv = (TextView) convertView;
            } else {
                tv = (TextView) inflater.inflate(android.R.layout.simple_spinner_item, parent, false);
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setTextSize(12.5f);
                tv.setTextColor(colorOnSurface);
                tv.setPadding(dp(4), dp(2), dp(4), dp(2));
            }
            tv.setText(getItem(position).label);
            return tv;
        }

        @Override
        public View getDropDownView(int position, View convertView, ViewGroup parent) {
            TextView tv;
            if (convertView instanceof TextView) {
                tv = (TextView) convertView;
            } else {
                tv = (TextView) inflater.inflate(android.R.layout.simple_spinner_dropdown_item, parent, false);
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setTextSize(13f);
                tv.setPadding(dp(16), dp(12), dp(16), dp(12));
                tv.setBackgroundColor(colorSurfaceContainerHigh);
            }
            tv.setText(getItem(position).label);
            tv.setTextColor(position == selectedPosition ? colorPrimary : colorOnSurface);
            tv.setTypeface(null, position == selectedPosition ? Typeface.BOLD : Typeface.NORMAL);
            return tv;
        }
    }

    // --- Inspector Dialogs ---

    private interface StringConsumer {
        void accept(String value);
    }

    private interface IntConsumer {
        void accept(int value);
    }

    private void showTextInputDialog(String title, String initial, String hint, StringConsumer onConfirm) {
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);
        EditText et = createStyledEditText(context, initial, hint, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        box.addView(et);

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setView(box)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> onConfirm.accept(et.getText().toString()))
                .setNegativeButton(R.string.common_word_cancel, null)
                .create();
        et.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                dialog.dismiss();
                onConfirm.accept(et.getText().toString());
                return true;
            }
            return false;
        });
        dialog.show();
    }

    private void showTagDialog() {
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);
        EditText et = createStyledEditText(context, nonEmpty(selected.tag, ""), "e.g., player, enemy, ground", InputType.TYPE_CLASS_TEXT);
        box.addView(et);

        TextView quickLabel = new TextView(context);
        quickLabel.setText(R.string.ui_quick_suggestions);
        quickLabel.setTextSize(12f);
        quickLabel.setTextColor(colorOnSurfaceVariant);
        quickLabel.setPadding(0, dp(10), 0, dp(6));
        box.addView(quickLabel);

        HorizontalScrollView hsv = new HorizontalScrollView(context);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipToPadding(false);
        hsv.setPadding(0, dp(2), 0, dp(2));
        LinearLayout chips = new LinearLayout(context);
        chips.setOrientation(HORIZONTAL);
        String[] suggestions = new String[]{"player", "enemy", "ground", "wall", "coin", "goal", "bullet"};
        for (String tag : suggestions) {
            MaterialButton chip = createCompactOutlinedButton(context, tag, 11.5f);
            chip.setOnClickListener(v -> et.setText(tag));
            LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(6));
            chips.addView(chip, lp);
        }
        hsv.addView(chips);
        box.addView(hsv);

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_collision_tag_group))
                .setView(box)
                .setPositiveButton(R.string.common_word_save, (d, w) -> {
                    pushUndo();
                    selected.tag = et.getText().toString().trim();
                    notifySceneChanged(false);
                })
                .setNeutralButton(R.string.ui_clear, (d, w) -> {
                    pushUndo();
                    selected.tag = "";
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showBoundsDialog() {
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);

        EditText etX = createStyledEditText(context, formatFloat(selected.x), Helper.getResString(R.string.game_position_x), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText etY = createStyledEditText(context, formatFloat(selected.y), Helper.getResString(R.string.game_position_y), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText etW = createStyledEditText(context, formatFloat(selected.width), Helper.getResString(R.string.game_width), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etH = createStyledEditText(context, formatFloat(selected.height), Helper.getResString(R.string.game_height), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        box.addView(labeledField(context, Helper.getResString(R.string.game_position_x), etX));
        box.addView(labeledField(context, Helper.getResString(R.string.game_position_y), etY));
        box.addView(labeledField(context, Helper.getResString(R.string.game_width), etW));
        box.addView(labeledField(context, Helper.getResString(R.string.game_height), etH));

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_position_size))
                .setView(box)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    pushUndo();
                    selected.x = clamp(parseFloatOr(etX.getText().toString(), selected.x), -1_000_000f, 1_000_000f);
                    selected.y = clamp(parseFloatOr(etY.getText().toString(), selected.y), -1_000_000f, 1_000_000f);
                    selected.width = clamp(Math.max(16f, parseFloatOr(etW.getText().toString(), selected.width)), 16f, 100_000f);
                    selected.height = clamp(Math.max(16f, parseFloatOr(etH.getText().toString(), selected.height)), 16f, 100_000f);
                    notifySceneChanged(false);
                })
                .setNeutralButton(R.string.ui_center, (d, w) -> {
                    pushUndo();
                    int vw = project != null && project.virtualWidth > 0 ? project.virtualWidth : 1280;
                    int vh = project != null && project.virtualHeight > 0 ? project.virtualHeight : 720;
                    selected.x = (vw - selected.width) * 0.5f;
                    selected.y = (vh - selected.height) * 0.5f;
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showRotationAndScaleDialog() {
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);

        TextView tvAngle = new TextView(context);
        tvAngle.setText(String.format(Locale.US, Helper.getResString(R.string.game_rotation_format), selected.rotation));
        tvAngle.setTextColor(colorOnSurface);
        tvAngle.setTypeface(null, Typeface.BOLD);
        box.addView(tvAngle);

        SeekBar seekBar = new SeekBar(context);
        seekBar.setMax(360);
        int initAngle = Math.round(((selected.rotation % 360f) + 360f) % 360f);
        seekBar.setProgress(initAngle);
        box.addView(seekBar);

        EditText etRot = createStyledEditText(context, formatFloat(selected.rotation), Helper.getResString(R.string.game_angle_degrees),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText etScaleX = createStyledEditText(context, formatFloat(selected.scaleX == 0f ? 1f : selected.scaleX), Helper.getResString(R.string.game_scale_x),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText etScaleY = createStyledEditText(context, formatFloat(selected.scaleY == 0f ? 1f : selected.scaleY), Helper.getResString(R.string.game_scale_y),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText etAlpha = createStyledEditText(context, formatFloat(selected.alpha <= 0f ? 1f : selected.alpha), Helper.getResString(R.string.game_opacity_hint),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                tvAngle.setText(Helper.getResString(R.string.ui_rotation) + progress + "°");
                if (fromUser) {
                    etRot.setText(String.valueOf(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });

        box.addView(labeledField(context, Helper.getResString(R.string.game_angle), etRot));
        box.addView(labeledField(context, Helper.getResString(R.string.game_scale_x), etScaleX));
        box.addView(labeledField(context, Helper.getResString(R.string.game_scale_y), etScaleY));
        box.addView(labeledField(context, Helper.getResString(R.string.game_opacity), etAlpha));

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_rotation_scale_opacity))
                .setView(box)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    pushUndo();
                    selected.rotation = clamp(parseFloatOr(etRot.getText().toString(), selected.rotation), -36000f, 36000f);
                    selected.scaleX = clamp(parseFloatOr(etScaleX.getText().toString(), 1f), -100f, 100f);
                    selected.scaleY = clamp(parseFloatOr(etScaleY.getText().toString(), 1f), -100f, 100f);
                    selected.alpha = Math.max(0.05f, Math.min(1f, parseFloatOr(etAlpha.getText().toString(), 1f)));
                    notifySceneChanged(false);
                })
                .setNeutralButton(R.string.ui_reset_0, (d, w) -> {
                    pushUndo();
                    selected.rotation = 0f;
                    selected.scaleX = 1f;
                    selected.scaleY = 1f;
                    selected.alpha = 1f;
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showZIndexDialog() {
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);
        EditText etZ = createStyledEditText(context, String.valueOf(selected.zIndex), Helper.getResString(R.string.game_z_layer),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        box.addView(etZ);

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_layer_order_z_index))
                .setView(box)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    int parsed;
                    try {
                        parsed = Integer.parseInt(etZ.getText().toString().trim());
                    } catch (NumberFormatException ignored) {
                        return;
                    }
                    int clamped = GameObjectBean.clampZIndex(parsed);
                    if (clamped == selected.zIndex) {
                        return;
                    }
                    pushUndo();
                    selected.zIndex = clamped;
                    notifySceneChanged(false);
                })
                .setNeutralButton(R.string.ui_bring_to_front, (d, w) -> {
                    boolean forHud = selected.isHud || selected.isHudType();
                    int next = scene.nextTopZIndex(forHud);
                    if (next == selected.zIndex) {
                        return;
                    }
                    pushUndo();
                    selected.zIndex = next;
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showTextAndActionDialog() {
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);
        boolean isDialogBox = GameObjectBean.TYPE_HUD_DIALOG.equals(selected.type);
        EditText etText = createStyledEditText(context, nonEmpty(selected.text, ""),
                isDialogBox ? Helper.getResString(R.string.game_dialogue_message_hint) : Helper.getResString(R.string.game_visible_text_hint), InputType.TYPE_CLASS_TEXT);
        EditText etAction = createStyledEditText(context, nonEmpty(selected.actionKey, ""),
                isDialogBox ? Helper.getResString(R.string.game_speaker_hint) : Helper.getResString(R.string.game_action_key_hint), InputType.TYPE_CLASS_TEXT);
        box.addView(labeledField(context, isDialogBox ? Helper.getResString(R.string.game_dialogue_text) : Helper.getResString(R.string.game_text), etText));
        box.addView(labeledField(context, isDialogBox ? Helper.getResString(R.string.game_speaker_name) : Helper.getResString(R.string.game_action_key), etAction));

        new MaterialAlertDialogBuilder(context)
                .setTitle(isDialogBox ? Helper.getResString(R.string.game_dialog_text_speaker) : Helper.getResString(R.string.game_text_action_title))
                .setView(box)
                .setPositiveButton(R.string.common_word_save, (d, w) -> {
                    pushUndo();
                    selected.text = etText.getText().toString();
                    selected.actionKey = etAction.getText().toString().trim();
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showVelocityDialog() {
        if (selected == null) return;
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);
        EditText etVx = createStyledEditText(context, formatFloat(selected.velocityX), "0",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText etVy = createStyledEditText(context, formatFloat(selected.velocityY), "0",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        box.addView(labeledField(context, Helper.getResString(R.string.game_initial_velocity_x), etVx));
        box.addView(labeledField(context, Helper.getResString(R.string.game_initial_velocity_y), etVy));

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_initial_velocity))
                .setView(box)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    pushUndo();
                    selected.velocityX = parseFloatOr(etVx.getText().toString(), selected.velocityX);
                    selected.velocityY = parseFloatOr(etVy.getText().toString(), selected.velocityY);
                    notifySceneChanged(false);
                })
                .setNeutralButton(R.string.ui_reset_0_0, (d, w) -> {
                    pushUndo();
                    selected.velocityX = 0f;
                    selected.velocityY = 0f;
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showHudBarValueDialog() {
        if (selected == null) return;
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);
        float curVal = 100f;
        float maxVal = 100f;
        String raw = nonEmpty(selected.text, "100/100").trim();
        int slash = raw.indexOf('/');
        if (slash > 0) {
            curVal = parseFloatOr(raw.substring(0, slash), 100f);
            maxVal = Math.max(1f, parseFloatOr(raw.substring(slash + 1), 100f));
        } else {
            curVal = parseFloatOr(raw, 100f);
        }
        EditText etCur = createStyledEditText(context, formatFloat(curVal), "100",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etMax = createStyledEditText(context, formatFloat(maxVal), "100",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        box.addView(labeledField(context, Helper.getResString(R.string.game_current_value), etCur));
        box.addView(labeledField(context, Helper.getResString(R.string.game_max_value), etMax));

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_hud_bar_value))
                .setView(box)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    pushUndo();
                    float c = Math.max(0f, parseFloatOr(etCur.getText().toString(), 100f));
                    float m = Math.max(1f, parseFloatOr(etMax.getText().toString(), 100f));
                    selected.text = formatFloat(c) + "/" + formatFloat(m);
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showPhysicsDialog() {
        Context context = getContext();
        ScrollView sv = new ScrollView(context);
        LinearLayout box = createDialogContainer(context);
        sv.addView(box);

        MaterialSwitch swEnabled = new MaterialSwitch(context);
        swEnabled.setText(R.string.ui_physics_enabled);
        swEnabled.setChecked(selected.physicsEnabled);
        box.addView(swEnabled);

        MaterialSwitch swStatic = new MaterialSwitch(context);
        swStatic.setText(R.string.ui_static_body_does_not_fall);
        swStatic.setChecked(selected.isStatic);
        box.addView(swStatic);

        MaterialSwitch swSensor = new MaterialSwitch(context);
        swSensor.setText(R.string.ui_sensor_detects_collision_only);
        swSensor.setChecked(selected.isSensor);
        box.addView(swSensor);

        MaterialSwitch swCircle = new MaterialSwitch(context);
        swCircle.setText(R.string.ui_circle_collider);
        swCircle.setChecked(selected.circleCollider);
        box.addView(swCircle);

        MaterialSwitch swOneWay = new MaterialSwitch(context);
        swOneWay.setText(R.string.ui_one_way_platform_jump_through_bottom);
        swOneWay.setChecked(selected.oneWay);
        box.addView(swOneWay);

        MaterialSwitch swDestroyOff = new MaterialSwitch(context);
        swDestroyOff.setText(R.string.ui_destroy_offscreen);
        swDestroyOff.setChecked(selected.destroyOffscreen);
        box.addView(swDestroyOff);

        MaterialSwitch swNearCam = new MaterialSwitch(context);
        swNearCam.setText(R.string.ui_active_only_near_camera);
        swNearCam.setChecked(selected.activeOnlyNearCamera);
        box.addView(swNearCam);

        EditText etGrav = createStyledEditText(context, formatFloat(selected.gravityScale), "1.0",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText etBounce = createStyledEditText(context, formatFloat(selected.bounce), "0.0 - 1.5",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etFriction = createStyledEditText(context, formatFloat(selected.friction), "0.0 - 1.0",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        box.addView(labeledField(context, Helper.getResString(R.string.game_gravity_scale), etGrav));
        box.addView(labeledField(context, Helper.getResString(R.string.game_bounce), etBounce));
        box.addView(labeledField(context, Helper.getResString(R.string.game_friction), etFriction));

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_object_2d_physics))
                .setView(sv)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    pushUndo();
                    selected.isStatic = swStatic.isChecked();
                    selected.isSensor = swSensor.isChecked();
                    selected.circleCollider = swCircle.isChecked();
                    selected.oneWay = swOneWay.isChecked();
                    selected.physicsEnabled = swEnabled.isChecked()
                            || selected.isStatic || selected.isSensor
                            || selected.circleCollider || selected.oneWay;
                    selected.destroyOffscreen = swDestroyOff.isChecked();
                    selected.activeOnlyNearCamera = swNearCam.isChecked();
                    selected.gravityScale = parseFloatOr(etGrav.getText().toString(), selected.gravityScale);
                    selected.bounce = clamp(parseFloatOr(etBounce.getText().toString(), selected.bounce), 0f, 1.5f);
                    selected.friction = clamp(parseFloatOr(etFriction.getText().toString(), selected.friction), 0f, 1f);
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void buildTypeSpecificCards() {
        if (selected == null || selected.type == null) {
            return;
        }
        switch (selected.type) {
            case GameObjectBean.TYPE_GOAL -> {
                String targetLabel = resolveSceneTargetLabel(selected.targetScene);
                addPropertyCard(R.drawable.ic_mtrl_next, Helper.getResString(R.string.game_target_scene), targetLabel, 0,
                        v -> showGoalTargetDialog());
            }
            case GameObjectBean.TYPE_SPAWNER -> {
                String spLabel = nonEmpty(selected.prefabName, Helper.getResString(R.string.game_choose_prefab)) + " (" + formatFloat(selected.cooldownSec) + "s)";
                addPropertyCard(R.drawable.ic_mtrl_add_circle, Helper.getResString(R.string.game_spawner), spLabel, 0,
                        v -> showSpawnerConfigDialog());
            }
            case GameObjectBean.TYPE_PARALLAX_BG -> {
                String pLabel = formatFloat(selected.parallaxX) + "x, scroll " + formatFloat(selected.moveX);
                addPropertyCard(R.drawable.ic_mtrl_pattern, Helper.getResString(R.string.game_parallax_scroll), pLabel, 0,
                        v -> showMotionConfigDialog(true));
            }
            case GameObjectBean.TYPE_MOVING_PLATFORM -> {
                String mLabel = "spd=" + formatFloat(selected.speed) + "\n(" + formatFloat(selected.moveX) + "," + formatFloat(selected.moveY) + ")";
                addPropertyCard(R.drawable.ic_mtrl_swipe_horizontal, Helper.getResString(R.string.game_motion_speed), mLabel, 0,
                        v -> showMotionConfigDialog(false));
            }
            case GameObjectBean.TYPE_BOUNCE_PAD -> {
                addPropertyCard(R.drawable.ic_mtrl_arrow_up, Helper.getResString(R.string.game_bounce_power), formatFloat(selected.speed), 0,
                        v -> showBouncePowerDialog());
            }
            case GameObjectBean.TYPE_PROJECTILE -> {
                String mLabel = "spd=" + formatFloat(selected.speed) + " (" + formatFloat(selected.moveX) + "," + formatFloat(selected.moveY) + ")";
                addPropertyCard(R.drawable.ic_mtrl_swipe_horizontal, Helper.getResString(R.string.game_motion_speed), mLabel, 0,
                        v -> showMotionConfigDialog(false));
                addPropertyCard(R.drawable.ic_mtrl_star, Helper.getResString(R.string.game_damage), formatFloat(selected.damage), 0,
                        v -> showDamageOrValueDialog(Helper.getResString(R.string.game_damage)));
            }
            case GameObjectBean.TYPE_HUD_BAR -> {
                addPropertyCard(R.drawable.ic_mtrl_progress_bar, Helper.getResString(R.string.game_bar_value), nonEmpty(selected.text, "100/100"), 0,
                        v -> showHudBarValueDialog());
            }
            case GameObjectBean.TYPE_ANIMATED_SPRITE -> {
                String fLabel = nonEmpty(selected.spriteFrames, Helper.getResString(R.string.game_no_frames)) + " @ " + formatFloat(selected.animFps) + "fps";
                addPropertyCard(R.drawable.ic_mtrl_animation, Helper.getResString(R.string.game_anim_frames), fLabel, 0,
                        v -> showAnimFramesDialog());
            }
            case GameObjectBean.TYPE_HAZARD, GameObjectBean.TYPE_COLLECTIBLE, GameObjectBean.TYPE_DEATH_ZONE -> {
                String lbl = GameObjectBean.TYPE_COLLECTIBLE.equals(selected.type) ? Helper.getResString(R.string.game_points) : Helper.getResString(R.string.game_damage);
                addPropertyCard(R.drawable.ic_mtrl_star, lbl, formatFloat(selected.damage), 0,
                        v -> showDamageOrValueDialog(lbl));
            }
            case GameObjectBean.TYPE_HUD_TOGGLE -> {
                addToggleCard(R.drawable.ic_mtrl_switch, Helper.getResString(R.string.game_state), selected.toggled ? Helper.getResString(R.string.game_on) : Helper.getResString(R.string.game_off), selected.toggled,
                        v -> {
                            pushUndo();
                            selected.toggled = !selected.toggled;
                            notifySceneChanged(false);
                        });
            }
            default -> {
            }
        }
    }

    private String resolveSceneTargetLabel(@Nullable String targetScene) {
        if (targetScene == null || targetScene.trim().isEmpty() || "__next__".equals(targetScene)) {
            return Helper.getResString(R.string.game_next_scene);
        }
        if ("__prev__".equals(targetScene)) {
            return Helper.getResString(R.string.game_previous_scene);
        }
        if (project != null && project.scenes != null) {
            for (GameScene s : project.scenes) {
                if (s != null && (targetScene.equals(s.id) || targetScene.equalsIgnoreCase(s.name))) {
                    return nonEmpty(s.name, s.id);
                }
            }
        }
        return targetScene;
    }

    private static String formatBoundsMode(@Nullable String mode) {
        if (mode == null) return Helper.getResString(R.string.game_bounds_free);
        return switch (mode) {
            case GameScene.WORLD_BOUNDS_SOLID -> Helper.getResString(R.string.game_bounds_solid);
            case GameScene.WORLD_BOUNDS_RESPAWN_BOTTOM -> Helper.getResString(R.string.game_bounds_respawn);
            case GameScene.WORLD_BOUNDS_RESTART_BOTTOM -> Helper.getResString(R.string.game_bounds_restart);
            default -> Helper.getResString(R.string.game_bounds_free);
        };
    }

    private void showSceneWorldSizeDialog() {
        if (scene == null) return;
        Context context = getContext();
        ScrollView sv = new ScrollView(context);
        LinearLayout box = createDialogContainer(context);
        sv.addView(box);

        EditText etW = createStyledEditText(context, formatFloat(scene.getEffectiveWorldWidth(project)), "1280",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etH = createStyledEditText(context, formatFloat(scene.getEffectiveWorldHeight(project)), "720",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        box.addView(labeledField(context, Helper.getResString(R.string.game_world_width), etW));
        box.addView(labeledField(context, Helper.getResString(R.string.game_world_height), etH));

        LinearLayout presets = new LinearLayout(context);
        presets.setOrientation(HORIZONTAL);
        presets.setPadding(0, dp(8), 0, 0);
        String[] pLabels = new String[]{Helper.getResString(R.string.game_camera), Helper.getResString(R.string.game_wide), Helper.getResString(R.string.game_tall), Helper.getResString(R.string.game_big)};
        float[] pWidths = new float[]{0f, 3840f, 720f, 2560f};
        float[] pHeights = new float[]{0f, 720f, 2560f, 1920f};
        presets.setPadding(0, dp(8), 0, dp(2));
        for (int i = 0; i < pLabels.length; i++) {
            float pw = pWidths[i];
            float ph = pHeights[i];
            MaterialButton btn = createCompactOutlinedButton(context, pLabels[i], 11.5f);
            btn.setOnClickListener(v -> {
                etW.setText(formatFloat(pw));
                etH.setText(formatFloat(ph));
            });
            LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(6));
            presets.addView(btn, lp);
        }
        HorizontalScrollView hsv = new HorizontalScrollView(context);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipToPadding(false);
        hsv.addView(presets);
        box.addView(hsv);

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_scene_world_size))
                .setView(sv)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    float wVal = parseFloatOr(etW.getText().toString(), 0f);
                    float hVal = parseFloatOr(etH.getText().toString(), 0f);
                    pushUndo();
                    scene.worldWidth = wVal <= 0f ? 0 : Math.round(Math.max(240f, Math.min(20000f, wVal)));
                    scene.worldHeight = hVal <= 0f ? 0 : Math.round(Math.max(240f, Math.min(20000f, hVal)));
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showSceneAmbientDarknessDialog() {
        if (scene == null) return;
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);
        int currentPct = Math.round(Math.max(0f, Math.min(1f, scene.ambientDarkness)) * 100f);
        EditText etPct = createStyledEditText(context, String.valueOf(currentPct), "0 - 100",
                InputType.TYPE_CLASS_NUMBER);
        box.addView(labeledField(context, Helper.getResString(R.string.game_ambient_darkness), etPct));

        HorizontalScrollView hsv = new HorizontalScrollView(context);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipToPadding(false);
        LinearLayout presets = new LinearLayout(context);
        presets.setOrientation(HORIZONTAL);
        presets.setPadding(0, dp(8), 0, dp(2));
        int[] pcts = new int[]{0, 45, 85};
        String[] labels = new String[]{Helper.getResString(R.string.game_light_day), Helper.getResString(R.string.game_light_dusk), Helper.getResString(R.string.game_light_night)};
        for (int i = 0; i < pcts.length; i++) {
            int val = pcts[i];
            MaterialButton btn = createCompactOutlinedButton(context, labels[i], 11.5f);
            btn.setOnClickListener(v -> etPct.setText(String.valueOf(val)));
            LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(6));
            presets.addView(btn, lp);
        }
        hsv.addView(presets);
        box.addView(hsv);

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_ambient_darkness_2d_lights))
                .setView(box)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    float pct = Math.max(0f, Math.min(95f, parseFloatOr(etPct.getText().toString(), currentPct)));
                    pushUndo();
                    scene.ambientDarkness = pct / 100f;
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showSceneBoundsDialog() {
        if (scene == null) return;
        final String[] modes = new String[]{
                GameScene.WORLD_BOUNDS_FREE,
                GameScene.WORLD_BOUNDS_SOLID,
                GameScene.WORLD_BOUNDS_RESPAWN_BOTTOM,
                GameScene.WORLD_BOUNDS_RESTART_BOTTOM
        };
        final String[] labels = new String[]{
                Helper.getResString(R.string.game_bounds_free_desc),
                Helper.getResString(R.string.game_bounds_solid_desc),
                Helper.getResString(R.string.game_bounds_respawn_desc),
                Helper.getResString(R.string.game_bounds_restart_desc)
        };
        int checked = 0;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i].equals(scene.worldBoundsMode)) {
                checked = i;
                break;
            }
        }
        final int[] chosen = new int[]{checked};
        new MaterialAlertDialogBuilder(getContext())
                .setTitle(Helper.getResString(R.string.ui_world_bounds_fall_behavior))
                .setSingleChoiceItems(labels, checked, (d, which) -> chosen[0] = which)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    pushUndo();
                    scene.worldBoundsMode = modes[chosen[0]];
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showGoalTargetDialog() {
        if (selected == null) return;
        List<String> keys = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        keys.add("__next__");
        labels.add(Helper.getResString(R.string.ui_next_scene_auto_order));
        keys.add("__prev__");
        labels.add(Helper.getResString(R.string.ui_previous_scene_auto_order));
        if (project != null && project.scenes != null) {
            for (GameScene s : project.scenes) {
                if (s != null) {
                    keys.add(s.id);
                    labels.add(nonEmpty(s.name, s.id) + " (" + s.id + ")");
                }
            }
        }
        int currentIdx = 0;
        String currentTarget = selected.targetScene == null ? "" : selected.targetScene.trim();
        for (int i = 0; i < keys.size(); i++) {
            if (keys.get(i).equals(currentTarget)) {
                currentIdx = i;
                break;
            }
        }
        // Legacy projects may store the scene display name instead of its ID
        if (currentIdx == 0 && !currentTarget.isEmpty() && project != null && project.scenes != null) {
            for (int i = 0; i < project.scenes.size(); i++) {
                GameScene s = project.scenes.get(i);
                if (s != null && s.name != null && currentTarget.equalsIgnoreCase(s.name.trim())) {
                    currentIdx = i + 2;
                    break;
                }
            }
        }
        final int[] chosen = new int[]{currentIdx};
        new MaterialAlertDialogBuilder(getContext())
                .setTitle(Helper.getResString(R.string.ui_goal_portal_destination))
                .setSingleChoiceItems(labels.toArray(new String[0]), currentIdx, (d, which) -> chosen[0] = which)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    pushUndo();
                    selected.targetScene = keys.get(chosen[0]);
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showSpawnerConfigDialog() {
        if (selected == null) return;
        Context context = getContext();
        ScrollView sv = new ScrollView(context);
        LinearLayout box = createDialogContainer(context);
        sv.addView(box);

        List<String> candidateValues = new ArrayList<>();
        List<String> candidateLabels = new ArrayList<>();
        candidateValues.add("");
        candidateLabels.add(Helper.getResString(R.string.ui_none));
        if (project != null && project.prefabs != null) {
            for (GameObjectBean pf : project.prefabs) {
                if (pf != null && pf.name != null && !pf.name.trim().isEmpty()) {
                    candidateValues.add(pf.name);
                    candidateLabels.add(Helper.getResString(R.string.ui_prefab_prefix) + pf.name);
                }
            }
        }
        if (scene != null && scene.objects != null) {
            for (GameObjectBean obj : scene.objects) {
                if (obj != null && !obj.id.equals(selected.id) && obj.name != null && !obj.name.trim().isEmpty()) {
                    if (!candidateValues.contains(obj.name)) {
                        candidateValues.add(obj.name);
                        candidateLabels.add(Helper.getResString(R.string.ui_scene_prefix) + obj.name);
                    }
                }
            }
        }

        Spinner spPrefab = new Spinner(context);
        spPrefab.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item, candidateLabels));
        int selIdx = Math.max(0, candidateValues.indexOf(nonEmpty(selected.prefabName, "")));
        spPrefab.setSelection(selIdx);
        box.addView(labeledField(context, Helper.getResString(R.string.game_prefab_spawn), spPrefab));

        EditText etInterval = createStyledEditText(context, formatFloat(selected.cooldownSec), "1.5",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etMoveX = createStyledEditText(context, formatFloat(selected.moveX), "0",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText etMoveY = createStyledEditText(context, formatFloat(selected.moveY), "180",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);

        box.addView(labeledField(context, Helper.getResString(R.string.game_spawn_interval), etInterval));
        box.addView(labeledField(context, Helper.getResString(R.string.game_velocity_x), etMoveX));
        box.addView(labeledField(context, Helper.getResString(R.string.game_velocity_y), etMoveY));

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_spawner_emitter_config))
                .setView(sv)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    pushUndo();
                    int pos = spPrefab.getSelectedItemPosition();
                    selected.prefabName = (pos >= 0 && pos < candidateValues.size()) ? candidateValues.get(pos) : "";
                    selected.cooldownSec = Math.max(0f, parseFloatOr(etInterval.getText().toString(), selected.cooldownSec));
                    selected.moveX = parseFloatOr(etMoveX.getText().toString(), selected.moveX);
                    selected.moveY = parseFloatOr(etMoveY.getText().toString(), selected.moveY);
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showMotionConfigDialog(boolean isParallax) {
        if (selected == null) return;
        Context context = getContext();
        ScrollView sv = new ScrollView(context);
        LinearLayout box = createDialogContainer(context);
        sv.addView(box);

        EditText etSpeed = createStyledEditText(context, formatFloat(selected.speed), "120",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText etMoveX = createStyledEditText(context, formatFloat(selected.moveX), "0",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText etMoveY = createStyledEditText(context, formatFloat(selected.moveY), "0",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText etParX = createStyledEditText(context, formatFloat(selected.parallaxX), "0.4",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etParY = createStyledEditText(context, formatFloat(selected.parallaxY), "0.4",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        if (isParallax) {
            box.addView(labeledField(context, Helper.getResString(R.string.game_parallax_x), etParX));
            box.addView(labeledField(context, Helper.getResString(R.string.game_parallax_y), etParY));
            box.addView(labeledField(context, Helper.getResString(R.string.game_autoscroll_x), etMoveX));
            box.addView(labeledField(context, Helper.getResString(R.string.game_autoscroll_y), etMoveY));
        } else {
            box.addView(labeledField(context, GameObjectBean.TYPE_BOUNCE_PAD.equals(selected.type) ? Helper.getResString(R.string.game_bounce_speed_percent) : Helper.getResString(R.string.game_speed), etSpeed));
            box.addView(labeledField(context, Helper.getResString(R.string.game_move_x), etMoveX));
            box.addView(labeledField(context, Helper.getResString(R.string.game_move_y), etMoveY));
        }

        new MaterialAlertDialogBuilder(context)
                .setTitle(isParallax ? Helper.getResString(R.string.game_parallax_title) : Helper.getResString(R.string.game_motion_title))
                .setView(sv)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    pushUndo();
                    selected.moveX = parseFloatOr(etMoveX.getText().toString(), selected.moveX);
                    selected.moveY = parseFloatOr(etMoveY.getText().toString(), selected.moveY);
                    if (isParallax) {
                        selected.parallaxX = clamp(parseFloatOr(etParX.getText().toString(), selected.parallaxX), 0f, 3f);
                        selected.parallaxY = clamp(parseFloatOr(etParY.getText().toString(), selected.parallaxY), 0f, 3f);
                    } else {
                        selected.speed = parseFloatOr(etSpeed.getText().toString(), selected.speed);
                    }
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showAnimFramesDialog() {
        if (selected == null) return;
        Context context = getContext();
        ScrollView sv = new ScrollView(context);
        LinearLayout box = createDialogContainer(context);
        sv.addView(box);

        EditText etFrames = createStyledEditText(context, nonEmpty(selected.spriteFrames, ""), "walk_1,walk_2,walk_3",
                InputType.TYPE_CLASS_TEXT);
        EditText etFps = createStyledEditText(context, formatFloat(selected.animFps), "8",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        box.addView(labeledField(context, Helper.getResString(R.string.game_sprite_frames), etFrames));
        box.addView(labeledField(context, Helper.getResString(R.string.game_animation_fps), etFps));

        MaterialButton btnAddFrame = createCompactOutlinedButton(context, Helper.getResString(R.string.game_append_frame), 12f);
        btnAddFrame.setOnClickListener(v -> showImagePickerDialog(Helper.getResString(R.string.game_add_animation_frame), "", img -> {
            if (img != null && !img.isEmpty()) {
                String cur = etFrames.getText().toString().trim();
                etFrames.setText(cur.isEmpty() ? img : cur + "," + img);
            }
        }));
        LayoutParams addFrameLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        addFrameLp.topMargin = dp(4);
        box.addView(btnAddFrame, addFrameLp);

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_sprite_animation))
                .setView(sv)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    pushUndo();
                    selected.spriteFrames = etFrames.getText().toString().trim();
                    selected.animFps = Math.max(0.5f, Math.min(60f, parseFloatOr(etFps.getText().toString(), selected.animFps)));
                    notifySceneChanged(true);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showBouncePowerDialog() {
        if (selected == null) return;
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);
        EditText etPower = createStyledEditText(context, formatFloat(selected.speed), "680",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        box.addView(labeledField(context, Helper.getResString(R.string.game_jump_impulse), etPower));
        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_bounce_pad_power))
                .setView(box)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    pushUndo();
                    selected.speed = Math.max(50f, parseFloatOr(etPower.getText().toString(), selected.speed));
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showDamageOrValueDialog(String label) {
        if (selected == null) return;
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);
        EditText etVal = createStyledEditText(context, formatFloat(selected.damage), "1",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        box.addView(labeledField(context, Helper.getResString(R.string.game_value_suffix, label), etVal));
        new MaterialAlertDialogBuilder(context)
                .setTitle(label)
                .setView(box)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> {
                    pushUndo();
                    selected.damage = Math.max(0f, parseFloatOr(etVal.getText().toString(), selected.damage));
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private static float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }

    private void showSceneGravityDialog() {
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);
        EditText etGrav = createStyledEditText(context, formatFloat(scene.gravityY), Helper.getResString(R.string.game_gravity_hint),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        box.addView(etGrav);

        HorizontalScrollView hsv = new HorizontalScrollView(context);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipToPadding(false);
        LinearLayout presets = new LinearLayout(context);
        presets.setOrientation(HORIZONTAL);
        presets.setPadding(0, dp(8), 0, dp(2));
        String[] labels = new String[]{Helper.getResString(R.string.game_gravity_topdown), Helper.getResString(R.string.game_gravity_moon), Helper.getResString(R.string.game_gravity_normal)};
        float[] values = new float[]{0f, 600f, 980f};
        for (int i = 0; i < labels.length; i++) {
            float val = values[i];
            MaterialButton btn = createCompactOutlinedButton(context, labels[i], 11.5f);
            btn.setOnClickListener(v -> etGrav.setText(formatFloat(val)));
            LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            if (i < labels.length - 1) {
                lp.setMarginEnd(dp(6));
            }
            presets.addView(btn, lp);
        }
        hsv.addView(presets);
        box.addView(hsv);

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_scene_gravity_y))
                .setView(box)
                .setPositiveButton(R.string.common_word_save, (d, w) -> {
                    pushUndo();
                    scene.gravityY = parseFloatOr(etGrav.getText().toString(), scene.gravityY);
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showColorPickerDialog(String title, int initialColor, boolean allowReset, IntConsumer onPicked) {
        Context context = getContext();
        ScrollView sv = new ScrollView(context);
        LinearLayout box = createDialogContainer(context);
        sv.addView(box);

        final int[] chosen = new int[]{initialColor != 0 ? initialColor : 0xFF3B82F6};

        LinearLayout previewRow = new LinearLayout(context);
        previewRow.setOrientation(HORIZONTAL);
        previewRow.setGravity(Gravity.CENTER_VERTICAL);
        previewRow.setPadding(0, 0, 0, dp(10));

        View previewSwatch = new View(context);
        GradientDrawable previewBg = new GradientDrawable();
        previewBg.setCornerRadius(dp(10));
        previewBg.setStroke(dp(1), colorOutlineVariant);
        previewBg.setColor(chosen[0]);
        previewSwatch.setBackground(previewBg);
        previewRow.addView(previewSwatch, new LayoutParams(dp(44), dp(44)));

        EditText etHex = createStyledEditText(context, String.format(Locale.US, "#%08X", chosen[0]), "#AARRGGBB", InputType.TYPE_CLASS_TEXT);
        LayoutParams hexLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        hexLp.setMarginStart(dp(10));
        previewRow.addView(etHex, hexLp);
        box.addView(previewRow);

        etHex.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                try {
                    String txt = s.toString().trim();
                    if (!txt.startsWith("#")) {
                        txt = "#" + txt;
                    }
                    if (txt.length() == 7 || txt.length() == 9) {
                        int parsed = Color.parseColor(txt);
                        chosen[0] = parsed;
                        previewBg.setColor(parsed);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        // Grid of preset colors (6 columns x 4 rows)
        int cols = 6;
        for (int row = 0; row < PRESET_COLORS.length; row += cols) {
            LinearLayout rowLayout = new LinearLayout(context);
            rowLayout.setOrientation(HORIZONTAL);
            rowLayout.setPadding(0, dp(4), 0, dp(4));
            for (int c = 0; c < cols && (row + c) < PRESET_COLORS.length; c++) {
                int color = PRESET_COLORS[row + c];
                View item = new View(context);
                GradientDrawable gd = new GradientDrawable();
                gd.setShape(GradientDrawable.OVAL);
                gd.setColor(color);
                gd.setStroke(dp(1), colorOutlineVariant);
                item.setBackground(gd);
                LayoutParams itemLp = new LayoutParams(0, dp(34), 1f);
                itemLp.setMarginEnd(c < cols - 1 ? dp(6) : 0);
                item.setOnClickListener(v -> {
                    chosen[0] = color;
                    previewBg.setColor(color);
                    etHex.setText(String.format(Locale.US, "#%08X", color));
                });
                rowLayout.addView(item, itemLp);
            }
            box.addView(rowLayout);
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setView(sv)
                .setPositiveButton(R.string.common_word_apply, (d, w) -> onPicked.accept(chosen[0]))
                .setNegativeButton(R.string.common_word_cancel, null);
        if (allowReset) {
            builder.setNeutralButton(R.string.ui_default, (d, w) -> onPicked.accept(0));
        }
        builder.show();
    }

    private void showImagePickerDialog(String title, @Nullable String currentValue, StringConsumer onPicked) {
        Context context = getContext();
        List<String> images = (scId != null && !scId.isEmpty())
                ? GameProjectRepository.getProjectImageNames(scId) : new ArrayList<>();

        ScrollView sv = new ScrollView(context);
        LinearLayout list = createDialogContainer(context);
        sv.addView(list);

        final androidx.appcompat.app.AlertDialog[] dialogRef = new androidx.appcompat.app.AlertDialog[1];

        list.addView(createResourceRow(context, Helper.getResString(R.string.game_none_use_color), null, TextUtils.isEmpty(currentValue), v -> {
            onPicked.accept("");
            if (dialogRef[0] != null) dialogRef[0].dismiss();
        }));

        if (images != null) {
            for (String imgName : images) {
                File imgFile = GameProjectRepository.getImageFile(scId, imgName);
                Bitmap thumb = (imgFile != null && imgFile.exists()) ? decodeThumb(imgFile.getAbsolutePath()) : null;
                boolean isSelected = imgName.equals(currentValue);
                list.addView(createResourceRow(context, imgName, thumb, isSelected, v -> {
                    onPicked.accept(imgName);
                    if (dialogRef[0] != null) dialogRef[0].dismiss();
                }));
            }
        }

        if (images == null || images.isEmpty()) {
            TextView empty = new TextView(context);
            empty.setText(R.string.ui_no_images_imported_in_this_project_yet);
            empty.setTextColor(colorOnSurfaceVariant);
            empty.setPadding(dp(8), dp(12), dp(8), dp(4));
            list.addView(empty);
        }

        dialogRef[0] = new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setView(sv)
                .setNeutralButton(R.string.ui_manage_images, (d, w) -> {
                    if (listener != null) {
                        listener.onRequestOpenImageManager();
                    }
                })
                .setNegativeButton(R.string.common_word_close, null)
                .show();
    }

    private void showSoundPickerDialog(String title, @Nullable String currentValue, StringConsumer onPicked) {
        Context context = getContext();
        List<String> sounds = (scId != null && !scId.isEmpty())
                ? GameProjectRepository.getProjectSoundNames(scId) : new ArrayList<>();

        ScrollView sv = new ScrollView(context);
        LinearLayout list = createDialogContainer(context);
        sv.addView(list);

        final androidx.appcompat.app.AlertDialog[] dialogRef = new androidx.appcompat.app.AlertDialog[1];

        list.addView(createSimpleResourceRow(context, R.drawable.ic_mtrl_music, Helper.getResString(R.string.game_none), TextUtils.isEmpty(currentValue), v -> {
            onPicked.accept("");
            if (dialogRef[0] != null) dialogRef[0].dismiss();
        }));

        if (sounds != null) {
            for (String sound : sounds) {
                list.addView(createSimpleResourceRow(context, R.drawable.ic_mtrl_music, sound, sound.equals(currentValue), v -> {
                    onPicked.accept(sound);
                    if (dialogRef[0] != null) dialogRef[0].dismiss();
                }));
            }
        }

        if (sounds == null || sounds.isEmpty()) {
            TextView empty = new TextView(context);
            empty.setText(R.string.ui_no_sounds_imported_in_this_project_yet);
            empty.setTextColor(colorOnSurfaceVariant);
            empty.setPadding(dp(8), dp(12), dp(8), dp(4));
            list.addView(empty);
        }

        dialogRef[0] = new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setView(sv)
                .setNeutralButton(R.string.ui_manage_sounds, (d, w) -> {
                    if (listener != null) {
                        listener.onRequestOpenSoundManager();
                    }
                })
                .setNegativeButton(R.string.common_word_close, null)
                .show();
    }

    private void showFontPickerDialog(String title, @Nullable String currentValue, StringConsumer onPicked) {
        Context context = getContext();
        List<String> fonts = (scId != null && !scId.isEmpty())
                ? GameProjectRepository.getProjectFontNames(scId) : new ArrayList<>();

        ScrollView sv = new ScrollView(context);
        LinearLayout list = createDialogContainer(context);
        sv.addView(list);

        final androidx.appcompat.app.AlertDialog[] dialogRef = new androidx.appcompat.app.AlertDialog[1];

        list.addView(createSimpleResourceRow(context, R.drawable.ic_mtrl_font, Helper.getResString(R.string.game_default_font), TextUtils.isEmpty(currentValue), v -> {
            onPicked.accept("");
            if (dialogRef[0] != null) dialogRef[0].dismiss();
        }));

        if (fonts != null) {
            for (String font : fonts) {
                list.addView(createSimpleResourceRow(context, R.drawable.ic_mtrl_font, font, font.equals(currentValue), v -> {
                    onPicked.accept(font);
                    if (dialogRef[0] != null) dialogRef[0].dismiss();
                }));
            }
        }

        if (fonts == null || fonts.isEmpty()) {
            TextView empty = new TextView(context);
            empty.setText(R.string.ui_no_fonts_imported_in_this_project_yet);
            empty.setTextColor(colorOnSurfaceVariant);
            empty.setPadding(dp(8), dp(12), dp(8), dp(4));
            list.addView(empty);
        }

        dialogRef[0] = new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setView(sv)
                .setNeutralButton(R.string.ui_manage_fonts, (d, w) -> {
                    if (listener != null) {
                        listener.onRequestOpenFontManager();
                    }
                })
                .setNegativeButton(R.string.common_word_close, null)
                .show();
    }

    private View createResourceRow(Context context, String name, @Nullable Bitmap thumb, boolean isSelected, OnClickListener click) {
        MaterialCardView card = new MaterialCardView(context);
        card.setRadius(dp(10));
        card.setCardBackgroundColor(isSelected ? colorPrimaryContainer : colorSurfaceContainerHigh);
        card.setStrokeColor(isSelected ? colorPrimary : colorOutlineVariant);
        card.setStrokeWidth(dp(1));
        card.setCardElevation(0f);
        card.setOnClickListener(click);

        LayoutParams cardLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(6);
        card.setLayoutParams(cardLp);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(8), dp(10), dp(8));

        ImageView iv = new ImageView(context);
        iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        if (thumb != null) {
            iv.setImageBitmap(thumb);
        } else {
            iv.setImageResource(R.drawable.ic_mtrl_image);
            iv.setImageTintList(ColorStateList.valueOf(colorOnSurfaceVariant));
        }
        row.addView(iv, new LayoutParams(dp(40), dp(40)));

        TextView tv = new TextView(context);
        tv.setText(name);
        tv.setTextColor(isSelected ? colorOnPrimaryContainer : colorOnSurface);
        tv.setTextSize(13f);
        tv.setTypeface(null, isSelected ? Typeface.BOLD : Typeface.NORMAL);
        LayoutParams tvLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        tvLp.setMarginStart(dp(12));
        row.addView(tv, tvLp);

        if (isSelected) {
            ImageView check = new ImageView(context);
            check.setImageResource(R.drawable.ic_mtrl_check);
            check.setImageTintList(ColorStateList.valueOf(colorOnPrimaryContainer));
            row.addView(check, new LayoutParams(dp(20), dp(20)));
        }

        card.addView(row);
        return card;
    }

    private View createSimpleResourceRow(Context context, @DrawableRes int iconRes, String name, boolean isSelected, OnClickListener click) {
        MaterialCardView card = new MaterialCardView(context);
        card.setRadius(dp(10));
        card.setCardBackgroundColor(isSelected ? colorPrimaryContainer : colorSurfaceContainerHigh);
        card.setStrokeColor(isSelected ? colorPrimary : colorOutlineVariant);
        card.setStrokeWidth(dp(1));
        card.setCardElevation(0f);
        card.setOnClickListener(click);

        LayoutParams cardLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(6);
        card.setLayoutParams(cardLp);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));

        ImageView iv = new ImageView(context);
        iv.setImageResource(iconRes);
        iv.setImageTintList(ColorStateList.valueOf(isSelected ? colorOnPrimaryContainer : colorPrimary));
        row.addView(iv, new LayoutParams(dp(22), dp(22)));

        TextView tv = new TextView(context);
        tv.setText(name);
        tv.setTextColor(isSelected ? colorOnPrimaryContainer : colorOnSurface);
        tv.setTextSize(13f);
        tv.setTypeface(null, isSelected ? Typeface.BOLD : Typeface.NORMAL);
        LayoutParams tvLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        tvLp.setMarginStart(dp(12));
        row.addView(tv, tvLp);

        if (isSelected) {
            ImageView check = new ImageView(context);
            check.setImageResource(R.drawable.ic_mtrl_check);
            check.setImageTintList(ColorStateList.valueOf(colorOnPrimaryContainer));
            row.addView(check, new LayoutParams(dp(20), dp(20)));
        }

        card.addView(row);
        return card;
    }

    private void duplicateSelectedObject() {
        if (selected == null || scene == null) {
            return;
        }
        if (scene.objects == null) {
            scene.objects = new ArrayList<>();
        }
        pushUndo();
        GameObjectBean copy = scene.cloneObjectWithUniqueIdentity(selected, 24f, 24f, false);
        scene.objects.add(copy);
        selected = copy;
        if (stageView != null) {
            stageView.selectObject(copy);
        }
        notifySceneChanged(false);
    }

    private void promptSavePrefab() {
        if (selected == null || project == null) {
            return;
        }
        String defaultName = nonEmpty(selected.name, selected.id);
        showTextInputDialog(Helper.getResString(R.string.game_save_prefab), defaultName, Helper.getResString(R.string.game_prefab_name), name -> {
            String trimmed = name.trim();
            if (trimmed.isEmpty()) {
                return;
            }
            if (project.prefabs == null) {
                project.prefabs = new ArrayList<>();
            }
            // Replace existing prefab with same name (case-insensitive) instead of duplicating.
            // Reuse its ID so placed instances keep their runtime template link.
            String replacedPrefabId = null;
            for (int i = project.prefabs.size() - 1; i >= 0; i--) {
                GameObjectBean existing = project.prefabs.get(i);
                if (existing != null && existing.name != null && trimmed.equalsIgnoreCase(existing.name.trim())) {
                    if (replacedPrefabId == null && existing.id != null && !existing.id.isEmpty()) {
                        replacedPrefabId = existing.id;
                    }
                    project.removePrefab(existing.id, false);
                }
            }
            GameObjectBean prefab = selected.copy();
            prefab.name = trimmed;
            prefab.prefabId = "";
            prefab.id = replacedPrefabId != null
                    ? replacedPrefabId
                    : "prefab_" + UUID.randomUUID().toString().substring(0, 8);
            project.prefabs.add(prefab);
            if (scene != null && scene.scripts != null && selected.id != null) {
                if (project.prefabScripts == null) {
                    project.prefabScripts = new ArrayList<>();
                }
                int sIdx = 1;
                for (GameScriptNode script : scene.scripts) {
                    if (script != null && selected.id.equals(script.targetObjectId)) {
                        GameScriptNode copiedScript = script.copy();
                        copiedScript.id = "pfscript_" + System.currentTimeMillis() + "_" + (sIdx++);
                        copiedScript.targetObjectId = prefab.id;
                        project.prefabScripts.add(copiedScript);
                    }
                }
            }
            Toast.makeText(getContext(), String.format(java.util.Locale.ROOT, getContext().getString(R.string.ui_prefab_saved), trimmed), Toast.LENGTH_SHORT).show();
            if (listener != null) {
                listener.onPropertyChanged();
            }
        });
    }

    private void deleteSelectedObject() {
        if (selected == null || scene == null || scene.objects == null) {
            return;
        }
        String name = nonEmpty(selected.name, selected.id);
        new MaterialAlertDialogBuilder(getContext())
                .setTitle(Helper.getResString(R.string.ui_delete_object))
                .setMessage(Helper.getResString(R.string.game_delete_object_message, name))
                .setPositiveButton(R.string.common_word_delete, (d, w) -> {
                    pushUndo();
                    scene.removeObjectCascade(selected.id);
                    selected = null;
                    if (stageView != null) {
                        stageView.selectObject(null);
                    }
                    notifySceneChanged(false);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void promptCollisionTag(GameObjectBean target) {
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);
        EditText etTag = createStyledEditText(context, "", "Other object's tag (blank = any)", InputType.TYPE_CLASS_TEXT);
        box.addView(etTag);

        // Collect existing tags from scene objects for quick picking
        Set<String> tags = new LinkedHashSet<>();
        if (scene != null && scene.objects != null) {
            for (GameObjectBean obj : scene.objects) {
                if (obj.tag != null && !obj.tag.trim().isEmpty()) {
                    tags.add(obj.tag.trim());
                }
            }
        }
        if (!tags.isEmpty()) {
            TextView lbl = new TextView(context);
            lbl.setText(R.string.ui_tags_in_scene);
            lbl.setTextSize(12f);
            lbl.setTextColor(colorOnSurfaceVariant);
            lbl.setPadding(0, dp(8), 0, dp(4));
            box.addView(lbl);

            HorizontalScrollView hsv = new HorizontalScrollView(context);
            hsv.setHorizontalScrollBarEnabled(false);
            hsv.setClipToPadding(false);
            hsv.setPadding(0, dp(2), 0, dp(2));
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(HORIZONTAL);
            for (String tag : tags) {
                MaterialButton btn = createCompactOutlinedButton(context, tag, 11.5f);
                btn.setOnClickListener(v -> etTag.setText(tag));
                LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                lp.setMarginEnd(dp(6));
                row.addView(btn, lp);
            }
            hsv.addView(row);
            box.addView(hsv);
        }

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_event_on_collision))
                .setView(box)
                .setPositiveButton(R.string.ui_open_blocks, (d, w) ->
                        openBlocks(target, GameScriptNode.EVENT_COLLISION, etTag.getText().toString().trim()))
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void promptMessageEvent(@Nullable GameObjectBean target) {
        Context context = getContext();
        LinearLayout box = createDialogContainer(context);
        EditText etMsg = createStyledEditText(context, "", "Message key (e.g., game_over)", InputType.TYPE_CLASS_TEXT);
        box.addView(etMsg);

        new MaterialAlertDialogBuilder(context)
                .setTitle(Helper.getResString(R.string.ui_event_on_message))
                .setView(box)
                .setPositiveButton(R.string.ui_open_blocks, (d, w) ->
                        openBlocks(target, GameScriptNode.EVENT_MESSAGE, etMsg.getText().toString().trim()))
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void openBlocks(@Nullable GameObjectBean target, String eventType, String eventParam) {
        if (listener != null) {
            listener.onOpenEventBlocks(target, eventType, eventParam != null ? eventParam : "");
        }
    }

    private void pushUndo() {
        if (stageView != null) {
            stageView.pushUndoState();
        }
    }

    private void notifySceneChanged(boolean refreshImages) {
        if (stageView != null) {
            if (refreshImages) {
                stageView.invalidateResourceCache();
            } else {
                stageView.invalidate();
            }
        }
        rebuildContent();
        if (listener != null) {
            listener.onPropertyChanged();
        }
    }

    // --- Script Inspection ---

    private static class ScriptInfo {
        final String param;

        ScriptInfo(String param) {
            this.param = param;
        }
    }

    private int countScriptBlocks(String targetId, String eventType, @Nullable String eventParam) {
        if (scene == null || scene.scripts == null || scene.scripts.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (GameScriptNode node : scene.scripts) {
            if (node == null) continue;
            String nodeParam = node.eventParam == null ? "" : node.eventParam;
            if (Objects.equals(targetId, node.targetObjectId) && Objects.equals(eventType, node.eventType)) {
                if (eventParam == null || Objects.equals(eventParam, nodeParam)) {
                    total += node.blocks != null ? node.blocks.size() : 0;
                }
            }
        }
        return total;
    }

    private List<ScriptInfo> findParameterizedScripts(String targetId, String eventType) {
        List<ScriptInfo> out = new ArrayList<>();
        if (scene == null || scene.scripts == null || scene.scripts.isEmpty()) {
            return out;
        }
        for (GameScriptNode node : scene.scripts) {
            if (node == null) continue;
            if (Objects.equals(targetId, node.targetObjectId) && Objects.equals(eventType, node.eventType)) {
                out.add(new ScriptInfo(node.eventParam == null ? "" : node.eventParam));
            }
        }
        return out;
    }

    // --- UI Helpers ---

    private LinearLayout createDialogContainer(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(VERTICAL);
        layout.setPadding(dp(20), dp(12), dp(20), dp(8));
        return layout;
    }

    private EditText createStyledEditText(Context context, String text, String hint, int inputType) {
        EditText et = new EditText(context);
        et.setText(text);
        et.setHint(hint);
        et.setInputType(inputType);
        et.setSingleLine(true);
        et.setImeOptions(EditorInfo.IME_ACTION_DONE);
        et.setTextColor(colorOnSurface);
        et.setHintTextColor(colorOnSurfaceVariant);
        et.setSelection(et.getText().length());
        return et;
    }

    private View labeledField(Context context, String label, View fieldView) {
        LinearLayout col = new LinearLayout(context);
        col.setOrientation(VERTICAL);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        col.setLayoutParams(lp);

        TextView tv = new TextView(context);
        tv.setText(label);
        tv.setTextSize(11.5f);
        tv.setTextColor(colorOnSurfaceVariant);
        col.addView(tv);
        col.addView(fieldView);
        return col;
    }

    @Nullable
    private static Bitmap decodeThumb(String path) {
        return GameBitmapUtils.decodeSampledPath(path, 128);
    }

    private static float parseFloatOr(String s, float fallback) {
        try {
            float value = Float.parseFloat(s.trim().replace(',', '.'));
            return (Float.isNaN(value) || Float.isInfinite(value)) ? fallback : value;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static String formatFloat(float f) {
        if (Math.abs(f - Math.round(f)) < 0.001f) {
            return String.valueOf(Math.round(f));
        }
        return String.format(Locale.US, "%.2f", f);
    }

    private static String nonEmpty(@Nullable String s, String fallback) {
        return (s != null && !s.trim().isEmpty()) ? s : fallback;
    }

    private static String formatTypeName(@Nullable String type) {
        return GameObjectBean.getTypeDisplayName(type);
    }

    static MaterialButton createCompactOutlinedButton(Context context, String text, float textSizeSp) {
        MaterialButton btn = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        btn.setText(text);
        btn.setTextSize(textSizeSp);
        btn.setSingleLine(true);
        btn.setInsetTop(0);
        btn.setInsetBottom(0);
        int minH = SketchwareUtil.dpToPx(38);
        int hPad = SketchwareUtil.dpToPx(12);
        int vPad = SketchwareUtil.dpToPx(6);
        btn.setMinHeight(minH);
        btn.setMinimumHeight(minH);
        btn.setMinWidth(0);
        btn.setMinimumWidth(0);
        btn.setPaddingRelative(hPad, vPad, hPad, vPad);
        return btn;
    }

    private int dp(float val) {
        return SketchwareUtil.dpToPx(val);
    }
}
