package pro.sketchware.activities.game3d;

import androidx.annotation.DrawableRes;

import java.util.ArrayList;
import java.util.List;

import pro.sketchware.R;
import mod.hey.studios.util.Helper;
import pro.sketchware.activities.game.model.GameObjectBean;
import pro.sketchware.activities.game.ui.GamePaletteView;

/** Renderable primitives and scene organization. Uses existing 2D palette entries and installed icons as analogues. */
final class Game3DPaletteCatalog {
    private static final List<GamePaletteView.PaletteEntry> NATIVE_2D = GamePaletteView.getAllPaletteEntries();

    private static List<GamePaletteView.PaletteEntry> shapes() {
        return List.of(
            analogous("cube", Helper.getResString(R.string.game_3d_palette_cube), GameObjectBean.TYPE_PHYSICS_BOX),
            analogous("sphere", Helper.getResString(R.string.game_3d_palette_sphere), GameObjectBean.TYPE_PHYSICS_CIRCLE),
            analogous("cylinder", Helper.getResString(R.string.game_3d_palette_cylinder), GameObjectBean.TYPE_PHYSICS_BOX, R.drawable.ic_mtrl_firebase_storage),
            analogous("capsule", Helper.getResString(R.string.game_3d_palette_capsule), GameObjectBean.TYPE_HUD_TOGGLE),
            analogous("cone", Helper.getResString(R.string.game_3d_palette_cone), GameObjectBean.TYPE_PHYSICS_CIRCLE, R.drawable.ic_mtrl_category),
            analogous("pyramid", Helper.getResString(R.string.game_3d_palette_pyramid), GameObjectBean.TYPE_PHYSICS_BOX, R.drawable.ic_mtrl_category),
            analogous("torus", Helper.getResString(R.string.game_3d_palette_torus), GameObjectBean.TYPE_PHYSICS_CIRCLE, R.drawable.ic_mtrl_target),
            analogous("triangular_prism", Helper.getResString(R.string.game_3d_palette_prism), GameObjectBean.TYPE_PHYSICS_BOX, R.drawable.ic_mtrl_category),
            analogous("hemisphere", Helper.getResString(R.string.game_3d_palette_hemisphere), GameObjectBean.TYPE_PHYSICS_CIRCLE)
        );
    }

    private static List<GamePaletteView.PaletteEntry> surfaces() {
        return List.of(
            analogous("plane", Helper.getResString(R.string.game_3d_palette_plane), GameObjectBean.TYPE_HUD_PANEL),
            analogous("platform", Helper.getResString(R.string.game_3d_palette_platform), GameObjectBean.TYPE_PLATFORM),
            analogous("ramp", Helper.getResString(R.string.game_3d_palette_ramp), GameObjectBean.TYPE_PLATFORM, R.drawable.ic_mtrl_category)
        );
    }

    private static List<GamePaletteView.PaletteSection> sectionsList() {
        return List.of(
            new GamePaletteView.PaletteSection(Helper.getResString(R.string.game_3d_palette_gameplay), List.of(
                    analogous("character", Helper.getResString(R.string.game_3d_palette_character), GameObjectBean.TYPE_SPRITE, R.drawable.ic_person_grey600_24dp),
                    analogous("spawn_point", Helper.getResString(R.string.game_3d_palette_spawn), GameObjectBean.TYPE_SPRITE, R.drawable.ic_mtrl_target))),
            new GamePaletteView.PaletteSection(Helper.getResString(R.string.game_3d_palette_hud), List.of(
                    analogous("hud_button", Helper.getResString(R.string.game_3d_palette_button), GameObjectBean.TYPE_HUD_BUTTON),
                    analogous("hud_joystick", Helper.getResString(R.string.game_3d_palette_joystick), GameObjectBean.TYPE_HUD_JOYSTICK),
                    analogous("hud_text", Helper.getResString(R.string.game_3d_palette_hud_text), GameObjectBean.TYPE_HUD_TEXT),
                    analogous("hud_bar", Helper.getResString(R.string.game_3d_palette_hud_bar), GameObjectBean.TYPE_HUD_BAR),
                    analogous("hud_image", Helper.getResString(R.string.game_3d_palette_hud_image), GameObjectBean.TYPE_HUD_IMAGE))),
            new GamePaletteView.PaletteSection(Helper.getResString(R.string.game_3d_palette_camera), List.of(
                    analogous("camera", Helper.getResString(R.string.game_3d_palette_camera), GameObjectBean.TYPE_SPRITE, R.drawable.ic_mtrl_camera))),
            new GamePaletteView.PaletteSection(Helper.getResString(R.string.game_3d_palette_lighting), List.of(
                    analogous("point_light", Helper.getResString(R.string.game_3d_palette_point_light), GameObjectBean.TYPE_SPRITE, R.drawable.ic_mtrl_bulb))),
            new GamePaletteView.PaletteSection(Helper.getResString(R.string.game_3d_palette_physics), List.of(
                    analogous("collider_box", Helper.getResString(R.string.game_3d_palette_box_collider), GameObjectBean.TYPE_PHYSICS_BOX, R.drawable.ic_mtrl_box),
                    analogous("trigger_box", Helper.getResString(R.string.game_3d_palette_trigger), GameObjectBean.TYPE_PHYSICS_BOX, R.drawable.ic_mtrl_target),
                    analogous("physics_box", Helper.getResString(R.string.game_3d_palette_physics_body), GameObjectBean.TYPE_PHYSICS_BOX, R.drawable.ic_mtrl_box))),
            new GamePaletteView.PaletteSection(Helper.getResString(R.string.game_3d_palette_shapes), shapes()),
            new GamePaletteView.PaletteSection(Helper.getResString(R.string.game_3d_palette_scene_elements), List.of(
                    analogous("world_text", Helper.getResString(R.string.game_3d_palette_text), GameObjectBean.TYPE_HUD_TEXT, R.drawable.ic_mtrl_formattext),
                    analogous("particles_3d", Helper.getResString(R.string.game_3d_palette_particles), GameObjectBean.TYPE_PARTICLES))),
            new GamePaletteView.PaletteSection(Helper.getResString(R.string.game_3d_palette_surfaces), surfaces()),
            new GamePaletteView.PaletteSection(Helper.getResString(R.string.game_3d_palette_organization), List.of(
                    analogous("group", Helper.getResString(R.string.game_3d_palette_empty), GameObjectBean.TYPE_HUD_PANEL, R.drawable.ic_mtrl_category)))
        );
    }

    private Game3DPaletteCatalog() { }

    static List<GamePaletteView.PaletteSection> sections() { return sectionsList(); }

    static List<GamePaletteView.PaletteEntry> entries() { return flatten(sectionsList()); }

    private static List<GamePaletteView.PaletteEntry> flatten(List<GamePaletteView.PaletteSection> sections) {
        List<GamePaletteView.PaletteEntry> entries = new ArrayList<>();
        for (GamePaletteView.PaletteSection section : sections) entries.addAll(section.entries);
        return List.copyOf(entries);
    }

    private static GamePaletteView.PaletteEntry analogous(String type, String label, String analogousType) {
        return analogous(type, label, analogousType, 0);
    }

    private static GamePaletteView.PaletteEntry analogous(String type, String label, String analogousType,
                                                          @DrawableRes int optionalIcon) {
        for (GamePaletteView.PaletteEntry entry : NATIVE_2D) {
            if (entry.type.equals(analogousType)) {
                return new GamePaletteView.PaletteEntry(type, label,
                        optionalIcon == 0 ? entry.iconRes : optionalIcon, entry.accentColor);
            }
        }
        throw new IllegalStateException("Missing native 2D palette analogue: " + analogousType);
    }
}
