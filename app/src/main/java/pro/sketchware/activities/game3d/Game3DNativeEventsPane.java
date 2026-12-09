package pro.sketchware.activities.game3d;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.color.MaterialColors;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.function.Consumer;

import pro.sketchware.R;
import mod.hey.studios.util.Helper;

/** Only executable 3D events; identical card resource used by the 2D Eventos list. */
final class Game3DNativeEventsPane {
    private Game3DNativeEventsPane() { }

    static void render(LinearLayout parent, String sceneTitle, JsonObject program, Consumer<String> open) {
        render(parent, sceneTitle, program, null, open);
    }

    static void render(LinearLayout parent, String sceneTitle, JsonObject program,
                       String buttonName, Consumer<String> open) {
        render(parent, sceneTitle, program, buttonName, null, open);
    }

    static void render(LinearLayout parent, String sceneTitle, JsonObject program,
                       String buttonName, String triggerName, Consumer<String> open) {
        parent.removeAllViews();
        row(parent, Helper.getResString(R.string.game_3d_scene_title), sceneTitle, program, "start", Helper.getResString(R.string.game_3d_source_start), R.drawable.ic_mtrl_code, open);
        row(parent, Helper.getResString(R.string.game_3d_scene_title), sceneTitle, program, "update", Helper.getResString(R.string.game_3d_source_update), R.drawable.ic_mtrl_run, open);
        if (buttonName != null || program.has("button_press")) {
            row(parent, Helper.getResString(R.string.game_3d_palette_hud), buttonName == null ? Helper.getResString(R.string.game_3d_button_not_found) : buttonName,
                    program, "button_press", Helper.getResString(R.string.game_3d_event_button_press), R.drawable.ic_mtrl_code, open);
        }
        String triggerTarget = triggerName == null ? Helper.getResString(R.string.game_3d_trigger_not_found) : triggerName;
        if (triggerName != null || hasBlocks(program, "trigger_enter"))
            row(parent, Helper.getResString(R.string.game_3d_palette_physics), triggerTarget, program, "trigger_enter", Helper.getResString(R.string.game_3d_event_trigger_enter), R.drawable.ic_mtrl_target, open);
        if (triggerName != null || hasBlocks(program, "trigger_exit"))
            row(parent, Helper.getResString(R.string.game_3d_palette_physics), triggerTarget, program, "trigger_exit", Helper.getResString(R.string.game_3d_event_trigger_exit), R.drawable.ic_mtrl_target, open);
    }

    private static boolean hasBlocks(JsonObject program, String event) {
        JsonElement value = program.get(event);
        return value != null && value.isJsonArray() && !value.getAsJsonArray().isEmpty();
    }

    private static void row(LinearLayout parent, String targetType, String targetName, JsonObject program,
                            String event, String title, int icon, Consumer<String> open) {
        View card = LayoutInflater.from(parent.getContext()).inflate(R.layout.fr_logic_list_item, parent, false);
        ((ImageView) card.findViewById(R.id.img_icon)).setImageResource(icon);
        ((TextView) card.findViewById(R.id.tv_target_type)).setText(targetType);
        ((TextView) card.findViewById(R.id.tv_target_id)).setText(targetName);
        TextView name = card.findViewById(R.id.tv_event_name);
        name.setVisibility(View.VISIBLE);
        name.setText(title);
        name.setTextSize(12.5f);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(MaterialColors.getColor(card, R.attr.colorOnSurfaceVariant));
        JsonElement sequence = program.get(event);
        int count = sequence != null && sequence.isJsonArray() ? sequence.getAsJsonArray().size() : 0;
        ((TextView) card.findViewById(R.id.tv_event_text)).setText(
                count == 0 ? Helper.getResString(R.string.game_3d_no_blocks) : Helper.getResString(R.string.game_3d_block_count, count));
        card.findViewById(R.id.img_preview).setVisibility(View.GONE);
        card.findViewById(R.id.img_menu).setVisibility(View.GONE);
        if (open != null) {
            card.setContentDescription(Helper.getResString(R.string.game_3d_edit_blocks_prefix, title));
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(view -> open.accept(event));
        }
        parent.addView(card);
    }
}
