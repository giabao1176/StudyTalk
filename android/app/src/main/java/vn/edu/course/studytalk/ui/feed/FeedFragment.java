package vn.edu.course.studytalk.ui.feed;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.List;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.feed.FeedRepository;
import vn.edu.course.studytalk.databinding.FragmentFeedBinding;
import vn.edu.course.studytalk.databinding.ItemFeedBinding;
import vn.edu.course.studytalk.ui.account.AccountViewModel;

public final class FeedFragment extends Fragment {
    private FragmentFeedBinding binding;
    private FeedViewModel model;
    private AlertDialog replyDialog;
    private TextView replyText;
    private EditText replyInput;
    private int lastPublished;
    private int lastReplied;
    public FeedFragment() { super(R.layout.fragment_feed); }
    public static FeedFragment withDraft(String draft) {
        FeedFragment fragment = new FeedFragment();
        if (draft != null) { Bundle args = new Bundle(); args.putString("ai_draft", draft); fragment.setArguments(args); }
        return fragment;
    }
    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        binding = FragmentFeedBinding.bind(view);
        model = new ViewModelProvider(this).get(FeedViewModel.class);
        AccountViewModel account = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        FeedAdapter adapter = new FeedAdapter();
        binding.feedList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.feedList.setAdapter(adapter);
        binding.feedRefresh.setOnClickListener(v -> model.load(false));
        binding.feedOlder.setOnClickListener(v -> model.load(true));
        binding.feedPublish.setOnClickListener(v -> {
            String body = binding.feedInput.getText().toString(); boolean ai = binding.feedAi.isChecked();
            new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.feed_confirm_title)
                    .setMessage(R.string.feed_confirm).setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.feed_publish, (d, w) -> model.post(body, ai)).show();
        });
        account.session().observe(getViewLifecycleOwner(), session -> {
            model.session(session.allowsData());
            if (session == AccountViewModel.Session.SIGNED_OUT || session == AccountViewModel.Session.REJECTED) {
                binding.feedInput.setText(""); binding.feedAi.setChecked(false);
                if (getArguments() != null) getArguments().remove("ai_draft");
            }
            if (session.allowsData() && getArguments() != null && getArguments().containsKey("ai_draft")) {
                binding.feedInput.setText(getArguments().getString("ai_draft")); binding.feedAi.setChecked(true);
                getArguments().remove("ai_draft");
            }
        });
        model.state.observe(getViewLifecycleOwner(), state -> {
            adapter.notifyDataSetChanged();
            binding.feedProgress.setVisibility(state.busy ? View.VISIBLE : View.GONE);
            binding.feedPublish.setEnabled(state.active && !state.busy);
            binding.feedRefresh.setEnabled(state.active && !state.busy);
            binding.feedInput.setEnabled(state.active && !state.busy);
            binding.feedAi.setEnabled(state.active && !state.busy);
            binding.feedOlder.setVisibility(state.cursor == null ? View.GONE : View.VISIBLE);
            binding.feedOlder.setEnabled(!state.busy);
            int message = state.notice != 0 ? state.notice : !state.busy && state.posts.isEmpty() ? R.string.feed_empty : 0;
            binding.feedNotice.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
            if (message != 0) binding.feedNotice.setText(message);
            if (state.rejected) { if (replyDialog != null) replyDialog.dismiss(); account.recheckSession(); }
            if (!state.active && replyDialog != null) replyDialog.dismiss();
            if (replyInput != null) replyInput.setEnabled(state.active && !state.busy);
            if (replyDialog != null && replyDialog.isShowing() && state.notice != 0 && replyText != null)
                replyText.setText(state.notice);
        });
        model.published.observe(getViewLifecycleOwner(), count -> {
            if (count > lastPublished) { binding.feedInput.setText(""); lastPublished = count; }
        });
        model.replied.observe(getViewLifecycleOwner(), count -> {
            if (count > lastReplied) { if (replyInput != null) replyInput.setText(""); lastReplied = count; }
        });
        model.replies.observe(getViewLifecycleOwner(), rows -> {
            if (replyDialog == null || !replyDialog.isShowing() || replyText == null) return;
            if (rows == null) { replyText.setText(R.string.feed_loading); return; }
            StringBuilder text = new StringBuilder();
            for (FeedRepository.Reply row : rows) text.append(row.authorName).append(": ").append(row.body).append("\n\n");
            replyText.setText(text.length() == 0 ? getString(R.string.feed_no_replies) : text.toString());
        });
    }
    private void showReplies(FeedRepository.Post post) {
        if (model.busy) return;
        LinearLayout content = new LinearLayout(requireContext()); content.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density); content.setPadding(pad, pad, pad, pad);
        replyText = new TextView(requireContext()); replyText.setText(R.string.feed_loading);
        replyInput = new EditText(requireContext()); replyInput.setHint(R.string.feed_reply_hint);
        replyInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        android.widget.ScrollView scroll = new android.widget.ScrollView(requireContext());
        scroll.addView(replyText);
        content.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (240 * getResources().getDisplayMetrics().density)));
        content.addView(replyInput);
        replyDialog = new MaterialAlertDialogBuilder(requireContext()).setTitle(post.authorName)
                .setView(content).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.feed_send, null).create();
        replyDialog.setOnShowListener(d -> replyDialog.getButton(Dialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!model.busy) model.reply(post.id, replyInput.getText().toString());
        }));
        replyDialog.setOnDismissListener(d -> { replyDialog = null; replyText = null; replyInput = null; });
        replyDialog.show(); model.loadReplies(post.id);
    }
    private final class FeedAdapter extends RecyclerView.Adapter<FeedAdapter.Holder> {
        final class Holder extends RecyclerView.ViewHolder {
            final ItemFeedBinding item;
            Holder(ItemFeedBinding item) { super(item.getRoot()); this.item = item; }
        }
        @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            return new Holder(ItemFeedBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }
        @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
            FeedRepository.Post post = model.posts.get(position);
            int kind = "AI_SHARE".equals(post.kind) ? R.string.feed_ai_share : R.string.feed_question;
            holder.item.feedAuthor.setText(getString(R.string.feed_author, post.authorName, getString(kind), post.createdAt));
            holder.item.feedBody.setText(post.body);
            holder.item.feedReplies.setText(getString(R.string.feed_reply_count, post.replyCount));
            holder.item.feedReplies.setEnabled(!model.busy);
            holder.item.feedReplies.setOnClickListener(v -> showReplies(post));
            holder.item.feedDelete.setVisibility(post.mine ? View.VISIBLE : View.GONE);
            holder.item.feedDelete.setEnabled(!model.busy);
            holder.item.feedDelete.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                    .setMessage(R.string.feed_delete_confirm).setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.feed_delete, (dialog, which) -> model.delete(post.id)).show());
        }
        @Override public int getItemCount() { return model.posts.size(); }
    }
    @Override public void onDestroyView() {
        if (replyDialog != null) replyDialog.dismiss();
        binding.feedList.setAdapter(null); binding = null; super.onDestroyView();
    }
}
