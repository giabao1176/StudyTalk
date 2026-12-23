package vn.edu.course.studytalk.ui.assistant;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.PersistableBundle;
import android.view.LayoutInflater;
import android.view.View;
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
    private final java.util.function.Consumer<Entry> review;
    private static final java.util.regex.Pattern KEYWORDS = java.util.regex.Pattern.compile(
            "\\b(?:class|public|private|static|final|return|void|new|if|else|for|while|true|false|null|"
                    + "import|def|function|const|let|SELECT|FROM|WHERE|INSERT|UPDATE|ORDER|BY)\\b");
    AnswerAdapter(java.util.function.Consumer<Entry> share, java.util.function.Consumer<Entry> review) {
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
        this.review = review;
    }

    private boolean mockHeader;

    void setMockHeader(boolean visible) {
        if (mockHeader == visible) return;
        mockHeader = visible;
        for (int i = 0; i < getItemCount(); i++) {
            if ("mock".equals(getItem(i).source)) notifyItemChanged(i);
        }
    }

    static String displayAnswer(String source, String original) {
        // Preserve the stored answer and copied/shared text, including the provider label.
        String marker = "[MOCK] ";
        return "mock".equals(source) && original.startsWith(marker) && original.length() > marker.length()
                ? original.substring(marker.length()) : original;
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
        item.aiLabel.setVisibility(mockHeader && "mock".equals(row.source) ? View.GONE : View.VISIBLE);
        item.aiQuestion.setTooltipText(item.aiLabel.getText());
        item.aiQuestion.setText(row.question);
        AnswerFormat format = new AnswerFormat(displayAnswer(row.source, row.answer));
        item.aiAnswer.setText(styled(context, format));
        item.aiCodeCopy.setVisibility(format.code.isEmpty() ? View.GONE : View.VISIBLE);
        item.aiCodeCopy.setOnClickListener(v -> copy(context, format.code));
        item.aiPractice.setOnClickListener(v -> review.accept(row));
        item.aiShareFeed.setOnClickListener(v -> share.accept(row));
        item.aiCopy.setOnClickListener(v -> copy(context, row.answer));
    }

    private static CharSequence styled(Context context, AnswerFormat format) {
        android.text.SpannableStringBuilder text = new android.text.SpannableStringBuilder();
        int flags = android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;
        int color = context.getColor(R.color.study_primary_dark);
        boolean first = true;
        for (AnswerFormat.Block block : format.blocks) {
            if (!first) text.append('\n');
            first = false;
            int start = text.length();
            if (block.type == AnswerFormat.Type.BULLET) text.append("• ");
            text.append(block.text);
            if (start == text.length()) continue;
            if (block.type == AnswerFormat.Type.HEADING) {
                text.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start, text.length(), flags);
                text.setSpan(new android.text.style.RelativeSizeSpan(1.12f), start, text.length(), flags);
            } else if (block.type == AnswerFormat.Type.CODE) {
                text.setSpan(new android.text.style.TypefaceSpan("monospace"), start, text.length(), flags);
                java.util.regex.Matcher tokens = KEYWORDS.matcher(block.text);
                while (tokens.find()) {
                    text.setSpan(new android.text.style.ForegroundColorSpan(color),
                            start + tokens.start(), start + tokens.end(), flags);
                }
            }
        }
        return text;
    }

    private static void copy(Context context, String value) {
        ClipboardManager clipboard = context.getSystemService(ClipboardManager.class);
        ClipData clip = ClipData.newPlainText(context.getString(R.string.ai_title), value);
        PersistableBundle extras = new PersistableBundle();
        extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
        clip.getDescription().setExtras(extras);
        clipboard.setPrimaryClip(clip);
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, R.string.ai_copied, Toast.LENGTH_SHORT).show();
    }
}
