package pro.sketchware.diagnostics;

import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import pro.sketchware.R;

public class DiagnosticsAdapter extends RecyclerView.Adapter<DiagnosticsAdapter.Holder> {

    public interface OnEntryClick {
        void onClick(DiagnosticEntry entry);
    }

    private final List<DiagnosticEntry> items = new ArrayList<>();
    private final OnEntryClick clickListener;

    public DiagnosticsAdapter(OnEntryClick clickListener) {
        this.clickListener = clickListener;
    }

    public void setItems(List<DiagnosticEntry> entries) {
        items.clear();
        items.addAll(entries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_diagnostic, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        DiagnosticEntry entry = items.get(position);
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(Diagnostics.levelColor(entry.level));
        holder.level.setBackground(background);
        holder.level.setText(levelGlyph(entry.level));
        holder.title.setText(Diagnostics.levelName(entry.level) + " · "
                + (entry.section == null ? "" : entry.section));
        holder.message.setText(entry.message);
        holder.meta.setText(Diagnostics.formatTime(entry.timestamp)
                + " · " + entry.versionName + " (" + entry.versionCode + ")"
                + (entry.screen == null || entry.screen.isEmpty() ? "" : " · " + entry.screen));
        if (entry.count > 1) {
            holder.count.setVisibility(View.VISIBLE);
            holder.count.setText("×" + entry.count);
        } else {
            holder.count.setVisibility(View.GONE);
        }
        holder.itemView.setOnClickListener(v -> {
            if (clickListener != null) {
                clickListener.onClick(entry);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static String levelGlyph(int level) {
        switch (level) {
            case Diagnostics.CRASH:
                return "!";
            case Diagnostics.ERROR:
                return "×";
            case Diagnostics.WARNING:
                return "!";
            default:
                return "i";
        }
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView level;
        final TextView title;
        final TextView message;
        final TextView meta;
        final TextView count;

        Holder(@NonNull View itemView) {
            super(itemView);
            level = itemView.findViewById(R.id.item_level);
            title = itemView.findViewById(R.id.item_title);
            message = itemView.findViewById(R.id.item_message);
            meta = itemView.findViewById(R.id.item_meta);
            count = itemView.findViewById(R.id.item_count);
        }
    }
}
