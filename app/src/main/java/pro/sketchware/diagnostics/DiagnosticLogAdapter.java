package pro.sketchware.diagnostics;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import pro.sketchware.R;
import pro.sketchware.databinding.ItemDiagnosticEntryBinding;

/** Newest-first list of diagnostic entries. */
public final class DiagnosticLogAdapter extends ListAdapter<DiagnosticEntry, DiagnosticLogAdapter.ViewHolder> {
    public interface OnEntryClickListener {
        void onEntryClick(DiagnosticEntry entry);
    }

    private static final DiffUtil.ItemCallback<DiagnosticEntry> DIFF =
            new DiffUtil.ItemCallback<>() {
                @Override
                public boolean areItemsTheSame(@NonNull DiagnosticEntry oldItem,
                                               @NonNull DiagnosticEntry newItem) {
                    return oldItem.getId().equals(newItem.getId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull DiagnosticEntry oldItem,
                                                  @NonNull DiagnosticEntry newItem) {
                    return oldItem.getId().equals(newItem.getId())
                            && oldItem.getTimestamp() == newItem.getTimestamp()
                            && oldItem.getLevel().equals(newItem.getLevel())
                            && oldItem.getMessage().equals(newItem.getMessage());
                }
            };

    private final OnEntryClickListener listener;

    public DiagnosticLogAdapter(OnEntryClickListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemDiagnosticEntryBinding binding = ItemDiagnosticEntryBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DiagnosticEntry entry = getItem(position);
        Context context = holder.itemView.getContext();
        holder.binding.level.setText(DiagnosticFormatter.levelLabel(context, entry.getLevel()));
        int color = switch (entry.getLevel()) {
            case DiagnosticEntry.LEVEL_WARNING -> R.color.chat_warning;
            default -> R.color.chat_error;
        };
        holder.binding.level.setTextColor(ContextCompat.getColor(context, color));
        holder.binding.version.setText(entry.getDisplayVersion());
        holder.binding.time.setText(DiagnosticFormatter.formatTime(entry.getTimestamp()));
        holder.binding.category.setText(entry.getCategory() + " · " + entry.getScreen());
        holder.binding.summary.setText(entry.getSummary());
        holder.itemView.setOnClickListener(view -> listener.onEntryClick(entry));
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final ItemDiagnosticEntryBinding binding;

        ViewHolder(ItemDiagnosticEntryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
