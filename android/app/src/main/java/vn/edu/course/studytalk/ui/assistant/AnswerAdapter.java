package vn.edu.course.studytalk.ui.assistant;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.PersistableBundle;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.assistant.AssistantRepository.Entry;
import vn.edu.course.studytalk.databinding.ItemAiAnswerBinding;

final class AnswerAdapter extends ListAdapter<Entry, AnswerAdapter.Holder> {
    private final java.util.function.Consumer<Entry> share;
    AnswerAdapter(java.util.function.Consumer<Entry> share) {
        super(new DiffUtil.ItemCallback<Entry>() {
            @Override public boolean areItemsTheSame(@NonNull Entry old, @NonNull Entry next) {
                return old.id == next.id;
            }
            @Override public boolean areContentsTheSame(@NonNull Entry old, @NonNull Entry next) {
                return old.question.equals(next.question) && old.answer.equals(next.answer)
                        && old.source.equals(next.source) && old.mode.equals(next.mode);
            }
        });
        this.share = share;
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemAiAnswerBinding item;
        Holder(ItemAiAnswerBinding item) {
            super(item.getRoot());
            this.item = item;
        }
    }

    @Override @NonNull public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(ItemAiAnswerBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        Entry row = getItem(position);
        ItemAiAnswerBinding item = holder.item;
        Context context = item.getRoot().getContext();
        int task = "quiz".equals(row.mode) ? R.string.ai_quiz :
                "summarize".equals(row.mode) ? R.string.ai_summarize : R.string.ai_explain;
        int source = "mock".equals(row.source) ? R.string.ai_mock : R.string.ai_real;
        item.aiLabel.setText(context.getString(R.string.ai_tag, context.getString(task), context.getString(source)));
        item.aiQuestion.setText(row.question);
        item.aiAnswer.setText(row.answer);
        item.aiShareFeed.setOnClickListener(v -> share.accept(row));
        item.aiCopy.setOnClickListener(v -> {
            ClipboardManager clipboard = context.getSystemService(ClipboardManager.class);
            ClipData clip = ClipData.newPlainText(context.getString(R.string.ai_title), row.answer);
            // The platform and keyboards can hide previews, even after switching accounts.
            PersistableBundle extras = new PersistableBundle();
            extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
            clip.getDescription().setExtras(extras);
            clipboard.setPrimaryClip(clip);
            if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, R.string.ai_copied, Toast.LENGTH_SHORT).show();
        });
    }
}
