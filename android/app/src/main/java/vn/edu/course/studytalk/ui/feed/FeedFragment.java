package vn.edu.course.studytalk.ui.feed;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import vn.edu.course.studytalk.ui.common.GlassDialog;

import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.profile.ProfileModel;
import vn.edu.course.studytalk.data.feed.FeedRepository;
import vn.edu.course.studytalk.data.groups.GroupRealtime;
import vn.edu.course.studytalk.databinding.DialogFeedRepliesBinding;
import vn.edu.course.studytalk.databinding.FragmentFeedBinding;
import vn.edu.course.studytalk.databinding.ItemFeedBinding;
import vn.edu.course.studytalk.ui.account.AccountViewModel;
import vn.edu.course.studytalk.ui.common.CompactEditor;
import vn.edu.course.studytalk.ui.common.StudyAvatar;
import vn.edu.course.studytalk.ui.groups.GroupRealtimeViewModel;

public final class FeedFragment extends Fragment {
    private FragmentFeedBinding binding;
    private FeedViewModel model;
    private com.google.android.material.bottomsheet.BottomSheetDialog replyDialog;
    private vn.edu.course.studytalk.ui.common.ImagePreviews previews;
    private AlertDialog imageDialog;
    private AlertDialog reviewDialog;
    private com.google.android.material.bottomsheet.BottomSheetDialog composer;
    private vn.edu.course.studytalk.databinding.SheetPublishBinding form;
    private String draft = "";
    private boolean aiDraft;
    private final java.util.Set<String> expanded = new java.util.HashSet<>();

    public void composeAi(String text) {
        if (form == null) return;
        if (form.feedInput.length() > 0) text = form.feedInput.getText() + "\n\n" + text;
        form.feedInput.setText(text);
        form.feedAi.setChecked(true);
        compose(false);
    }

    public void createPost() {
        if (binding != null && model.active) compose(false);
    }

    private void compose(boolean picker) {
        composer.show();
        View panel = composer.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (panel != null) panel.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        composer.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
        if (picker) form.feedAttach.performClick();
        else form.feedInput.requestFocus();
    }
    private TextView replyText;
    private LinearLayout replyRows;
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
        previews = new vn.edu.course.studytalk.ui.common.ImagePreviews();
        form = vn.edu.course.studytalk.databinding.SheetPublishBinding.inflate(getLayoutInflater());
        composer = new com.google.android.material.bottomsheet.BottomSheetDialog(requireContext());
        composer.setContentView(form.getRoot());
        form.composeClose.setOnClickListener(v -> composer.dismiss());
        binding.composePost.setOnClickListener(v -> compose(false));
        binding.composeImage.setOnClickListener(v -> compose(true));
        binding.myProfile.setOnClickListener(v -> ((vn.edu.course.studytalk.ui.MainActivity) requireActivity()).go(R.id.nav_account));
        form.feedInput.setText(saved == null ? draft : saved.getString("draft", draft));
        form.feedAi.setChecked(saved == null ? aiDraft : saved.getBoolean("ai", aiDraft));
        if (saved != null && saved.getBoolean("writing")) view.post(() -> {
            if (binding != null && model.active) compose(false);
        });
        model = new ViewModelProvider(this).get(FeedViewModel.class);
        AccountViewModel account = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        GroupRealtimeViewModel realtime = new ViewModelProvider(requireActivity()).get(GroupRealtimeViewModel.class);
        FeedAdapter adapter = new FeedAdapter();
        binding.feedList.setLayoutManager(new LinearLayoutManager(requireContext()));
        androidx.core.view.ViewCompat.setAccessibilityPaneTitle(binding.getRoot(), getString(R.string.feed_title));
        binding.feedList.setAdapter(adapter);
        form.feedInput.setOnFocusChangeListener((field, focused) -> {
            if (focused) binding.feedBar.setExpanded(true, true);
        });
        binding.feedRefresh.setColorSchemeResources(R.color.study_primary);
        binding.feedRefresh.setProgressBackgroundColorSchemeResource(R.color.study_card);
        binding.feedRefresh.setOnRefreshListener(() -> model.load(false));
        binding.feedRefresh.setOnChildScrollUpCallback((parent, child) ->
                binding.feedBar.getTop() < 0 || binding.feedList.canScrollVertically(-1));
        androidx.core.view.ViewCompat.addAccessibilityAction(binding.feedList, getString(R.string.feed_refresh),
                (list, args) -> { model.load(false); return true; });
        form.feedAttach.setOnClickListener(v -> {
            model.beginAttachmentSelection();
            filePicker.launch(new String[]{"image/png", "image/jpeg", "image/webp", "application/pdf", "text/plain"});
        });
        form.feedRemoveAttachment.setOnClickListener(v -> model.clearAttachment());
        binding.feedOlder.setOnClickListener(v -> model.load(true));
        form.feedPublish.setOnClickListener(v -> {
            String body = form.feedInput.getText().toString(); boolean ai = form.feedAi.isChecked();
            new GlassDialog(requireContext()).setTitle(R.string.feed_confirm_title)
                    .setMessage(R.string.feed_confirm).setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.feed_publish, (d, w) -> model.post(body, ai)).show();
        });
        account.session().observe(getViewLifecycleOwner(), session -> {
            previews.reset();
            String name = account.displayName();
            ProfileModel.avatar(binding.feedMe, account.accountId(), name);
            binding.feedMe.setOnClickListener(null);
            binding.feedMe.setClickable(false);
            model.session(session.allowsData());
            if (session == AccountViewModel.Session.SIGNED_OUT || session == AccountViewModel.Session.REJECTED) {
                form.feedInput.setText(""); form.feedAi.setChecked(false);
                if (getArguments() != null) getArguments().remove("ai_draft");
            }
            if (session.allowsData() && getArguments() != null && getArguments().containsKey("ai_draft")) {
                form.feedInput.setText(getArguments().getString("ai_draft")); form.feedAi.setChecked(true);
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
            if (!state.active) { previews.reset(); composer.dismiss(); }
            if (state.notice != 0 && composer.isShowing()) Toast.makeText(requireContext(), state.notice, Toast.LENGTH_SHORT).show();
            adapter.display(model.posts, state.busy);
            binding.feedProgress.setVisibility(state.busy && !binding.feedRefresh.isRefreshing() ? View.VISIBLE : View.GONE);
            form.feedPublish.setEnabled(state.active && !state.busy);
            if (!state.busy) binding.feedRefresh.setRefreshing(false);
            binding.feedRefresh.setEnabled(state.active && (!state.busy || binding.feedRefresh.isRefreshing()));
            form.feedInput.setEnabled(state.active && !state.busy);
            form.selectedFile.setVisibility(state.attachmentUri == null ? View.GONE : View.VISIBLE);
            form.feedAi.setEnabled(state.active && !state.busy);
            form.feedAttach.setEnabled(state.active && !state.busy);
            form.feedRemoveAttachment.setEnabled(!state.busy);
            form.feedRemoveAttachment.setVisibility(state.attachmentUri == null ? View.GONE : View.VISIBLE);
            form.feedAttachmentStatus.setText(state.attachmentUri == null ? R.string.feed_file_none : R.string.feed_file_selected);
            binding.feedOlder.setVisibility(state.cursor == null ? View.GONE : View.VISIBLE);
            binding.feedOlder.setEnabled(!state.busy);
            int message = state.notice != 0 ? state.notice : disconnected && state.active ? R.string.feed_realtime_offline
                    : !state.busy && state.posts.isEmpty() ? R.string.feed_empty : 0;
            binding.feedNotice.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
            if (message != 0) binding.feedNotice.setText(message);
            if (state.rejected) { if (replyDialog != null) replyDialog.dismiss(); account.recheckSession(); }
            if (!state.active && replyDialog != null) replyDialog.dismiss();
            if (!state.active && imageDialog != null) imageDialog.dismiss();
            if (!state.active && reviewDialog != null) reviewDialog.dismiss();
            if (replyInput != null) replyInput.setEnabled(state.active && !state.busy);
            if (replyDialog != null && replyDialog.isShowing() && state.notice != 0 && replyText != null)
                replyText.setText(state.notice);
        });
        model.published.observe(getViewLifecycleOwner(), count -> {
            if (count > lastPublished) { form.feedInput.setText(""); form.feedAi.setChecked(false); lastPublished = count; composer.dismiss();
                binding.feedList.scrollToPosition(0); }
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
                imageDialog = new GlassDialog(requireContext()).setTitle(opened.name).setView(image)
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
            LinearLayout list = replyRows;
            list.removeAllViews();
            replyText.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
            if (rows.isEmpty()) replyText.setText(R.string.feed_no_replies);
            for (FeedRepository.Reply row : rows) {
                View entry = getLayoutInflater().inflate(R.layout.item_loop_reply, list, false);
                TextView avatar = entry.findViewById(R.id.reply_avatar);
                TextView name = entry.findViewById(R.id.reply_name);
                name.setText(row.authorName);
                ((TextView) entry.findViewById(R.id.reply_body)).setText(row.body);
                ProfileModel.avatar(avatar, row.authorId, row.authorName);
                View.OnClickListener open = v -> {
                    replyDialog.dismiss();
                    ((vn.edu.course.studytalk.ui.MainActivity) requireActivity()).openProfile(row.authorId);
                };
                avatar.setOnClickListener(open);
                name.setOnClickListener(open);
                list.addView(entry);
            }
        });
    }
    private void previewReview(FeedRepository.Post post) {
        if (binding == null || !model.active) return;
        reviewDialog = new GlassDialog(requireContext())
                .setTitle(R.string.ai_quick_review)
                .setMessage(getString(R.string.ai_review_scope, post.body))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.ai_review_open, (dialog, which) -> {
                    if (binding == null || !model.active) return;
                    for (FeedRepository.Post current : model.posts) {
                        if (post.id.equals(current.id) && post.body.equals(current.body)) {
                            vn.edu.course.studytalk.ui.MainActivity host =
                                    (vn.edu.course.studytalk.ui.MainActivity) requireActivity();
                            host.go(R.id.nav_ai);
                            Fragment target = host.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
                            if (target instanceof vn.edu.course.studytalk.ui.assistant.AssistantFragment) {
                                ((vn.edu.course.studytalk.ui.assistant.AssistantFragment) target).reviewDraft(post.body);
                            }
                            return;
                        }
                    }
                    Toast.makeText(requireContext(), R.string.ai_post_gone, Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void showReplies(FeedRepository.Post post) {
        if (model.busy) return;
        DialogFeedRepliesBinding form = DialogFeedRepliesBinding.inflate(getLayoutInflater());
        replyRows = form.replyRows;
        replyText = form.replyList;
        replyText.setText(R.string.feed_loading);
        replyInput = form.replyInput;
        form.replyTitle.setText(post.authorName);
        replyDialog = new com.google.android.material.bottomsheet.BottomSheetDialog(requireContext());
        replyDialog.setContentView(form.getRoot());
        replyDialog.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
        form.replySend.setOnClickListener(v -> {
            if (!model.busy) model.reply(post.id, replyInput.getText().toString());
        });
        replyDialog.setOnDismissListener(d -> { replyDialog = null; replyText = null; replyRows = null; replyInput = null; model.closeReplies(); });
        replyDialog.show(); model.loadReplies(post.id);
    }
    private final class FeedAdapter extends ListAdapter<FeedRepository.Post, FeedAdapter.Holder> {
        private boolean busy;

        FeedAdapter() {
            super(new DiffUtil.ItemCallback<FeedRepository.Post>() {
                @Override public boolean areItemsTheSame(@NonNull FeedRepository.Post a,
                                                         @NonNull FeedRepository.Post b) {
                    return a.id.equals(b.id);
                }

                @Override public boolean areContentsTheSame(@NonNull FeedRepository.Post a,
                                                            @NonNull FeedRepository.Post b) {
                    return a.replyCount == b.replyCount && a.mine == b.mine
                            && Objects.equals(a.authorId, b.authorId)
                            && Objects.equals(a.authorName, b.authorName)
                            && Objects.equals(a.body, b.body)
                            && Objects.equals(a.kind, b.kind)
                            && Objects.equals(a.createdAt, b.createdAt)
                            && sameAttachment(a.attachment, b.attachment);
                }

                private boolean sameAttachment(FeedRepository.AttachmentInfo a,
                                               FeedRepository.AttachmentInfo b) {
                    if (a == null || b == null) return a == null && b == null;
                    return a.size == b.size && Objects.equals(a.filename, b.filename)
                            && Objects.equals(a.mime, b.mime);
                }
            });
        }

        void display(List<FeedRepository.Post> posts, boolean loading) {
            if (busy != loading) {
                busy = loading;
                notifyItemRangeChanged(0, getItemCount(), Boolean.valueOf(loading));
            }
            submitList(posts.isEmpty() ? null : posts);
        }

        @Override public void onBindViewHolder(@NonNull Holder holder, int position,
                                               @NonNull List<Object> payloads) {
            if (payloads.isEmpty()) onBindViewHolder(holder, position);
            else enableActions(holder.item);
        }

        private void enableActions(ItemFeedBinding item) {
            item.feedOpenAttachment.setEnabled(!busy);
            item.feedReplies.setEnabled(!busy);
            item.feedDelete.setEnabled(!busy);
        }

        final class Holder extends RecyclerView.ViewHolder {
            final ItemFeedBinding item;
            int icon = R.drawable.ic_study_file;
            Holder(ItemFeedBinding item) { super(item.getRoot()); this.item = item; }
        }
        @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            return new Holder(ItemFeedBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }
        @Override public void onViewRecycled(@NonNull Holder holder) {
            previews.cancel(holder.item.feedPhoto);
            super.onViewRecycled(holder);
        }

        @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
            FeedRepository.Post post = getItem(position);
            enableActions(holder.item);
            int kind = "AI_SHARE".equals(post.kind) ? R.string.feed_ai_share : R.string.feed_question;
            String time = FeedTime.relative(requireContext(), post.createdAt);
            ProfileModel.avatar(holder.item.feedAvatar, post.authorId, post.authorName);
            ProfileModel.link(holder.item.feedAuthor, post.authorId);
            holder.item.feedAuthor.setText(post.authorName);
            holder.item.feedMeta.setText(getString(R.string.study_feed_meta, getString(kind),
                    time == null ? getString(R.string.feed_time_unknown) : time));
            TextView body = holder.item.feedBody;
            boolean full = expanded.contains(post.id);
            body.setMaxLines(full ? Integer.MAX_VALUE : 5);
            body.setEllipsize(full ? null : android.text.TextUtils.TruncateAt.END);
            body.setText(post.body);
            body.setTag(post.id);
            holder.item.feedExpand.setText(full ? R.string.loop_less : R.string.loop_more);
            holder.item.feedExpand.setVisibility(full ? View.VISIBLE : View.GONE);
            if (!full && post.body.length() > 4) body.post(() -> {
                android.text.Layout layout = body.getLayout();
                if (post.id.equals(body.getTag()) && layout != null && layout.getLineCount() > 0
                        && layout.getEllipsisCount(layout.getLineCount() - 1) > 0)
                    holder.item.feedExpand.setVisibility(View.VISIBLE);
            });
            holder.item.feedExpand.setOnClickListener(v -> {
                if (!expanded.add(post.id)) expanded.remove(post.id);
                int index = holder.getBindingAdapterPosition();
                if (index != RecyclerView.NO_POSITION) notifyItemChanged(index);
            });
            boolean photo = post.attachment != null && post.attachment.mime.startsWith("image/");
            FeedViewModel source = model;
            previews.bind(holder.item.feedPhoto, holder.item.previewStatus, photo ? post.id : null,
                    () -> source.repo.attachment(post.id, post.attachment), error -> {
                        if (error instanceof FeedRepository.Failure && ((FeedRepository.Failure) error).status == 401) {
                            new ViewModelProvider(requireActivity()).get(AccountViewModel.class).recheckSession();
                        }
                    }, () -> {});
            holder.item.feedPhoto.setOnClickListener(photo ? v -> model.openAttachment(post) : null);
            holder.item.feedOpenAttachment.setVisibility(post.attachment == null ? View.GONE : View.VISIBLE);
            if (post.attachment != null) {
                int icon = post.attachment.mime.startsWith("image/")
                        ? R.drawable.ic_study_image : R.drawable.ic_study_file;
                if (holder.icon != icon) {
                    holder.icon = icon;
                    holder.item.feedOpenAttachment.setIconResource(icon);
                }
                holder.item.feedOpenAttachment.setContentDescription(
                        getString(R.string.loop_open_file, post.attachment.filename));
                holder.item.feedOpenAttachment.setText(getString(R.string.feed_open_attachment, post.attachment.filename,
                        android.text.format.Formatter.formatShortFileSize(requireContext(), post.attachment.size)));
                holder.item.feedOpenAttachment.setOnClickListener(v -> model.openAttachment(post));
            } else holder.item.feedOpenAttachment.setOnClickListener(null);
            holder.item.feedReplies.setText(post.replyCount == 0 ? "" : String.valueOf(post.replyCount));
            holder.item.feedReplies.setContentDescription(getString(R.string.feed_reply_count, post.replyCount));
            holder.item.feedReplies.setTooltipText(getString(R.string.loop_reply));
            holder.item.feedReplies.setOnClickListener(v -> showReplies(post));
            holder.item.feedDelete.setOnClickListener(v -> {
                androidx.appcompat.widget.PopupMenu menu = new androidx.appcompat.widget.PopupMenu(requireContext(), v);
                menu.getMenu().add(R.string.loop_copy).setOnMenuItemClickListener(it -> {
                    requireContext().getSystemService(android.content.ClipboardManager.class)
                            .setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), post.body));
                    return true;
                });
                menu.getMenu().add(R.string.ai_quick_review).setOnMenuItemClickListener(it -> {
                    previewReview(post);
                    return true;
                });
                if (post.mine) menu.getMenu().add(R.string.feed_delete).setOnMenuItemClickListener(it -> {
                    new GlassDialog(requireContext()).setMessage(R.string.feed_delete_confirm)
                            .setNegativeButton(android.R.string.cancel, null)
                            .setPositiveButton(R.string.feed_delete, (dialog, which) -> model.delete(post.id)).show();
                    return true;
                });
                menu.show();
            });
        }
    }
    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        if (form != null) {
            out.putString("draft", form.feedInput.getText().toString());
            out.putBoolean("ai", form.feedAi.isChecked());
            out.putBoolean("writing", composer.isShowing());
        }
    }

    @Override public void onDestroyView() {
        if (reviewDialog != null) reviewDialog.dismiss();
        reviewDialog = null;
        draft = form.feedInput.getText().toString();
        aiDraft = form.feedAi.isChecked();
        composer.dismiss();
        composer = null;
        form = null;
        if (replyDialog != null) replyDialog.dismiss();
        if (imageDialog != null) imageDialog.dismiss();
        previews.close();
        binding.feedList.setAdapter(null); binding = null; super.onDestroyView();
    }
}
