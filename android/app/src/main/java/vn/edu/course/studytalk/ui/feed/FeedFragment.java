package vn.edu.course.studytalk.ui.feed;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.time.ZoneId;
import java.util.List;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.feed.FeedRepository;
import vn.edu.course.studytalk.databinding.FragmentFeedBinding;
import vn.edu.course.studytalk.databinding.ItemFeedBinding;
import vn.edu.course.studytalk.ui.account.AccountViewModel;
import vn.edu.course.studytalk.ui.groups.GroupRealtimeViewModel;
import vn.edu.course.studytalk.data.groups.GroupRealtime;

public final class FeedFragment extends Fragment {
    private FragmentFeedBinding binding;
    private FeedViewModel model;
    private AlertDialog replyDialog;
    private AlertDialog imageDialog;
    private TextView replyText;
    private EditText replyInput;
    private int lastPublished;
    private int lastReplied;
    private boolean disconnected;
    private final ActivityResultLauncher<String[]> filePicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> { if (uri != null && model != null) model.selectAttachment(uri); });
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
        GroupRealtimeViewModel realtime = new ViewModelProvider(requireActivity()).get(GroupRealtimeViewModel.class);
        FeedAdapter adapter = new FeedAdapter();
        binding.feedList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.feedList.setAdapter(adapter);
        binding.feedRefresh.setOnClickListener(v -> model.load(false));
        binding.feedAttach.setOnClickListener(v -> {
            model.beginAttachmentSelection();
            filePicker.launch(new String[]{"image/png", "image/jpeg", "image/webp", "application/pdf", "text/plain"});
        });
        binding.feedRemoveAttachment.setOnClickListener(v -> model.clearAttachment());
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
        realtime.feed().observe(getViewLifecycleOwner(), model::feedChanged);
        realtime.state().observe(getViewLifecycleOwner(), status -> {
            disconnected = status == GroupRealtime.State.DISCONNECTED;
            if (status == GroupRealtime.State.SYNCED) model.requestRefresh();
            model.notifyView();
        });
        model.state.observe(getViewLifecycleOwner(), state -> {
            adapter.notifyDataSetChanged();
            binding.feedProgress.setVisibility(state.busy ? View.VISIBLE : View.GONE);
            binding.feedPublish.setEnabled(state.active && !state.busy);
            binding.feedRefresh.setEnabled(state.active && !state.busy);
            binding.feedInput.setEnabled(state.active && !state.busy);
            binding.feedAi.setEnabled(state.active && !state.busy);
            binding.feedAttach.setEnabled(state.active && !state.busy);
            binding.feedRemoveAttachment.setEnabled(!state.busy);
            binding.feedRemoveAttachment.setVisibility(state.attachmentUri == null ? View.GONE : View.VISIBLE);
            binding.feedAttachmentStatus.setText(state.attachmentUri == null ? R.string.feed_file_none : R.string.feed_file_selected);
            binding.feedOlder.setVisibility(state.cursor == null ? View.GONE : View.VISIBLE);
            binding.feedOlder.setEnabled(!state.busy);
            int message = state.notice != 0 ? state.notice : disconnected && state.active ? R.string.feed_realtime_offline
                    : !state.busy && state.posts.isEmpty() ? R.string.feed_empty : 0;
            binding.feedNotice.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
            if (message != 0) binding.feedNotice.setText(message);
            if (state.rejected) { if (replyDialog != null) replyDialog.dismiss(); account.recheckSession(); }
            if (!state.active && replyDialog != null) replyDialog.dismiss();
            if (!state.active && imageDialog != null) imageDialog.dismiss();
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
        model.postUnavailable.observe(getViewLifecycleOwner(), missing -> {
            if (!Boolean.TRUE.equals(missing)) return;
            model.postUnavailable.setValue(null);
            if (replyDialog != null) replyDialog.dismiss();
            Toast.makeText(requireContext(), R.string.feed_post_unavailable, Toast.LENGTH_SHORT).show();
        });
        model.openedFile.observe(getViewLifecycleOwner(), opened -> {
            if (opened == null) return;
            model.openedFile.setValue(null);
            if (opened.image != null) {
                ImageView image = new ImageView(requireContext()); image.setImageBitmap(opened.image);
                image.setAdjustViewBounds(true); image.setContentDescription(opened.name);
                imageDialog = new MaterialAlertDialogBuilder(requireContext()).setTitle(opened.name).setView(image)
                        .setPositiveButton(android.R.string.ok, null).create();
                imageDialog.setOnDismissListener(d -> imageDialog = null);
                imageDialog.show();
            } else {
                Intent intent = new Intent(Intent.ACTION_VIEW).setDataAndType(opened.uri, opened.mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                intent.setClipData(ClipData.newRawUri(opened.name, opened.uri));
                Intent chooser = Intent.createChooser(intent, getString(R.string.feed_open_with));
                chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                chooser.setClipData(ClipData.newRawUri(opened.name, opened.uri));
                try { startActivity(chooser); }
                catch (ActivityNotFoundException missing) { Toast.makeText(requireContext(), R.string.feed_no_viewer, Toast.LENGTH_SHORT).show(); }
            }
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
        replyDialog.setOnDismissListener(d -> { replyDialog = null; replyText = null; replyInput = null; model.closeReplies(); });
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
            String time = FeedTime.format(post.createdAt,
                    getResources().getConfiguration().getLocales().get(0), ZoneId.systemDefault());
            holder.item.feedAuthor.setText(getString(R.string.feed_author, post.authorName, getString(kind),
                    time == null ? getString(R.string.feed_time_unknown) : time));
            holder.item.feedBody.setText(post.body);
            holder.item.feedOpenAttachment.setVisibility(post.attachment == null ? View.GONE : View.VISIBLE);
            holder.item.feedOpenAttachment.setEnabled(!model.busy);
            if (post.attachment != null) {
                holder.item.feedOpenAttachment.setText(getString(R.string.feed_open_attachment, post.attachment.filename,
                        android.text.format.Formatter.formatShortFileSize(requireContext(), post.attachment.size)));
                holder.item.feedOpenAttachment.setOnClickListener(v -> model.openAttachment(post));
            } else holder.item.feedOpenAttachment.setOnClickListener(null);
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
        if (imageDialog != null) imageDialog.dismiss();
        binding.feedList.setAdapter(null); binding = null; super.onDestroyView();
    }
}
