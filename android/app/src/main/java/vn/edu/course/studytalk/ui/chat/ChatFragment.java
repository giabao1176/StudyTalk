package vn.edu.course.studytalk.ui.chat;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LiveData;

import java.util.List;
import java.util.Collections;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.profile.ProfileModel;
import vn.edu.course.studytalk.data.groups.GroupRealtime;
import vn.edu.course.studytalk.databinding.FragmentChatBinding;
import vn.edu.course.studytalk.ui.MainActivity;
import vn.edu.course.studytalk.ui.account.AccountViewModel;
import vn.edu.course.studytalk.ui.common.CompactEditor;
import vn.edu.course.studytalk.ui.common.StudyAvatar;
import vn.edu.course.studytalk.ui.common.StudyMotion;
import vn.edu.course.studytalk.ui.groups.GroupChatContract;
import vn.edu.course.studytalk.ui.groups.GroupRealtimeViewModel;
import vn.edu.course.studytalk.ui.call.CallActivity;
import vn.edu.course.studytalk.data.chat.OutboxDatabase;
import vn.edu.course.studytalk.data.chat.OutboxItem;
import vn.edu.course.studytalk.data.chat.OutboxScheduler;

public final class ChatFragment extends Fragment {
    private FragmentChatBinding binding;
    private ChatViewModel model;
    private ChatAdapter adapter;
    private OnBackPressedCallback back;
    private boolean lowRam;
    private boolean disconnected;
    private String renderedRoom;
    private android.graphics.drawable.Drawable paper;
    private boolean followLatest = true;
    private Boolean roomChrome;
    private static final int DEFAULT_CACHED_ROWS = 8;
    private static final int TEXT_CACHED_ROWS = 16;
    private static final String FOLLOW_LATEST = "chat.followLatest";
    private final android.view.ViewTreeObserver.OnWindowFocusChangeListener readFocus = focused -> {
        if (focused) markVisibleMessage();
    };
    private LiveData<List<OutboxItem>> outboxSource;
    private String observedAccount, observedRoom;
    private final ActivityResultLauncher<String[]> picker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> { if (uri != null && model != null) model.sendFile(uri); });

    public ChatFragment() { super(R.layout.fragment_chat); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding = FragmentChatBinding.bind(view);
        CompactEditor.attach(view, binding.chatInput, binding.chatHeader, binding.chatFeedback);
        view.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> fitComposer());
        model = new ViewModelProvider(this).get(ChatViewModel.class);
        ViewModelProvider host = new ViewModelProvider(requireActivity());
        AccountViewModel account = host.get(AccountViewModel.class);
        GroupRealtimeViewModel realtime = host.get(GroupRealtimeViewModel.class);
        String argument = getArguments() == null ? null : getArguments().getString(GroupChatContract.CONVERSATION_ID);
        adapter = new ChatAdapter(model);
        adapter.photoReady = () -> {
            if (binding != null) binding.chatList.post(() -> {
                if (binding != null) followEnd(binding.chatList);
            });
        };
        binding.chatFilters.check(model.roomFilter == 0 ? R.id.filter_all : model.roomFilter);
        binding.chatFilters.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                model.roomFilter = ids.get(0);
                render();
            }
        });
        StudyMotion.focus(binding.chatSearch);
        StudyMotion.roundGlass(binding.chatPill);
        StudyMotion.roundGlass(binding.chatSearch);
        binding.chatMenu.setOnClickListener(this::showRoomMenu);
        binding.chatList.setLayoutManager(new LinearLayoutManager(requireContext()));
        // The viewport is constrained by the screen and composer, independent of row heights.
        binding.chatList.setHasFixedSize(true);
        binding.chatList.setAdapter(adapter);
        binding.chatList.getViewTreeObserver().addOnWindowFocusChangeListener(readFocus);
        binding.chatList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView list, int dx, int dy) {
                // scrollBy and the jump-to-latest action can move rows without changing scroll state.
                if (model.id != null && list.getScrollState() == RecyclerView.SCROLL_STATE_IDLE) {
                    androidx.core.view.OneShotPreDrawListener.add(list, ChatFragment.this::markVisibleMessage);
                }
            }

            @Override public void onScrollStateChanged(@NonNull RecyclerView view, int state) {
                if (state == RecyclerView.SCROLL_STATE_IDLE) markVisibleMessage();
            }
        });
        binding.chatList.setItemAnimator(null);
        lowRam = requireContext().getSystemService(android.app.ActivityManager.class).isLowRamDevice();
        binding.chatList.setItemViewCacheSize(DEFAULT_CACHED_ROWS);
        followLatest = savedInstanceState == null || savedInstanceState.getBoolean(FOLLOW_LATEST, true);
        // Track the reader's intent before the keyboard, banner or progress bar resizes the list.
        // Sampling the last child after a resize is too late: it may already have been recycled.
        binding.chatList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView list, int dx, int dy) {
                if (model.id == null || dy == 0) return;
                LinearLayoutManager layout = (LinearLayoutManager) list.getLayoutManager();
                View last = layout.findViewByPosition(adapter.getItemCount() - 1);
                followLatest = last != null
                        && layout.getDecoratedBottom(last) <= list.getHeight() - list.getPaddingBottom();
            }
        });
        binding.chatList.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            if (model.id != null && b - t != oldB - oldT) followEnd((RecyclerView) v);
        });
        back = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() {
                if (argument != null) getParentFragmentManager().popBackStack();
                else model.open(null);
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), back);
        binding.chatBack.setOnClickListener(v -> back.handleOnBackPressed());
        binding.chatRefresh.setOnClickListener(v -> model.load(false));
        binding.chatCall.setOnClickListener(v -> { if (model.id != null) CallActivity.open(requireContext(), model.id); });
        binding.chatSwipe.setColorSchemeResources(R.color.study_primary);
        binding.chatSwipe.setProgressBackgroundColorSchemeResource(R.color.study_card);
        binding.chatSwipe.setOnRefreshListener(() -> model.load(false));
        androidx.core.view.ViewCompat.addAccessibilityAction(binding.chatList, getString(R.string.chat_refresh),
                (target, args) -> binding.chatRefresh.isEnabled() && binding.chatRefresh.performClick());
        androidx.core.view.ViewCompat.addAccessibilityAction(binding.chatList, getString(R.string.chat_refresh),
                (list, args) -> { model.load(false); return true; });
        binding.chatOlder.setOnClickListener(v -> model.load(true));
        binding.chatNew.setOnClickListener(v -> ((MainActivity) requireActivity()).openContacts());
        binding.chatSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable text) {
                model.search = text.toString();
                render();
            }
        });
        binding.chatInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable text) {
                model.draft = text.toString();
                updateSend();
            }
        });
        binding.chatSend.setOnClickListener(v -> model.send(null));
        binding.chatRetryFile.setOnClickListener(v -> model.retryFile());
        binding.chatDiscardFile.setOnClickListener(v -> model.discardFile());
        binding.chatAttach.setOnClickListener(v -> {
            model.pickerRoom = model.id;
            picker.launch(new String[]{"image/png", "image/jpeg", "image/webp", "application/pdf", "text/plain"});
        });
        model.openedFile.observe(getViewLifecycleOwner(), file -> {
            if (file == null) return;
            model.openedFile.setValue(null);
            Intent intent = new Intent(Intent.ACTION_VIEW).setDataAndType(file.uri, file.mime)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try { startActivity(intent); }
            catch (ActivityNotFoundException failure) { Toast.makeText(requireContext(), R.string.chat_file_no_app, Toast.LENGTH_LONG).show(); }
        });
        account.session().observe(getViewLifecycleOwner(), s -> model.session(s.allowsData(), argument));
        model.state.observe(getViewLifecycleOwner(), state -> {
            back.setEnabled(argument != null || model.id != null);
            render();
            if (state.rejected) account.recheckSession();
        });
        realtime.chat().observe(getViewLifecycleOwner(), id -> {
            if (ChatViewModel.shouldRefreshForMessage(model.id, id)) model.load(false);
        });
        // Receipts affect the conversation list, never the open timeline or its composer.
        realtime.read().observe(getViewLifecycleOwner(), id -> {
            if (id != null && model.id == null) model.load(false);
        });
        realtime.removed().observe(getViewLifecycleOwner(), model::removed);
        realtime.state().observe(getViewLifecycleOwner(), status -> {
            disconnected = status == GroupRealtime.State.DISCONNECTED;
            if (status == GroupRealtime.State.SYNCED) model.load(false);
            render();
        });
    }

    @Override public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(FOLLOW_LATEST, followLatest);
    }

    private void followEnd(RecyclerView list) {
        if (!followLatest) return;
        list.post(() -> {
            if (binding == null || binding.chatList != list || model.id == null || !followLatest
                    || list.getScrollState() != RecyclerView.SCROLL_STATE_IDLE) return;
            int end = adapter.getItemCount() - 1;
            if (end < 0) return;
            LinearLayoutManager layout = (LinearLayoutManager) list.getLayoutManager();
            View last = layout.findViewByPosition(end);
            if (last == null || list.isLayoutRequested()) {
                list.scrollToPosition(end);
            } else {
                int overflow = layout.getDecoratedBottom(last) - list.getHeight() + list.getPaddingBottom();
                if (overflow > 0) list.scrollBy(0, overflow);
            }
        });
    }

    // A tall landscape keyboard can leave less than one row above the composer.
    private void fitComposer() {
        if (binding == null) return;
        LinearLayout root = binding.getRoot();
        boolean split = binding.chatComposer.getVisibility() == View.VISIBLE
                && binding.chatHeader.getVisibility() == View.GONE
                && root.getWidth() >= getResources().getDimensionPixelSize(R.dimen.emerald_split_width)
                && root.getHeight() < getResources().getDimensionPixelSize(R.dimen.emerald_split_height);
        int orientation = split ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL;
        if (root.getOrientation() == orientation) return;

        root.setOrientation(orientation);
        int fill = LinearLayout.LayoutParams.MATCH_PARENT;
        binding.chatViewport.setLayoutParams(new LinearLayout.LayoutParams(
                split ? 0 : fill, split ? fill : 0, 1f));
        LinearLayout.LayoutParams composer = new LinearLayout.LayoutParams(
                split ? 0 : fill, LinearLayout.LayoutParams.WRAP_CONTENT, split ? 1f : 0f);
        composer.gravity = android.view.Gravity.CENTER_VERTICAL;
        binding.chatComposer.setLayoutParams(composer);
    }

    private void showRoomMenu(View anchor) {
        androidx.appcompat.widget.PopupMenu popup = new androidx.appcompat.widget.PopupMenu(requireContext(), anchor);
        popup.getMenu().add(R.string.emerald_latest).setOnMenuItemClickListener(item -> {
            if (binding != null && adapter.getItemCount() > 0) {
                followLatest = true;
                binding.chatList.scrollToPosition(adapter.getItemCount() - 1);
            }
            return true;
        });
        popup.getMenu().add(R.string.chat_refresh).setOnMenuItemClickListener(item -> {
            model.load(false);
            return true;
        });
        if (model.before != null) popup.getMenu().add(R.string.chat_older).setOnMenuItemClickListener(item -> {
            model.load(true);
            return true;
        });
        popup.show();
    }

    private void updateSend() {
        boolean wasEnabled = binding.chatSend.isEnabled();
        binding.chatSend.setEnabled(model.user != null && !model.loading &&
                model.timeline.sending == null && !model.draft.isEmpty());
        if (!wasEnabled && binding.chatSend.isEnabled()) StudyMotion.appear(binding.chatSend);
    }

    // Only text timelines can keep a second swipe of bound rows. Never grow the photo cache.
    static int cachedRows(List<ChatAdapter.Row> rows, boolean lowRam) {
        if (lowRam || rows.size() <= DEFAULT_CACHED_ROWS) return DEFAULT_CACHED_ROWS;
        for (ChatAdapter.Row row : rows) {
            if (row.room != null || row.attachment != null) return DEFAULT_CACHED_ROWS;
        }
        return TEXT_CACHED_ROWS;
    }

    private void styleRoom(boolean inRoom) {
        // Only the conversation list participates in pull-to-refresh.
        binding.chatList.setNestedScrollingEnabled(!inRoom);
        binding.chatTitle.setTypeface(android.graphics.Typeface.create(
                inRoom ? "sans-serif-medium" : "sans-serif", inRoom ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD));
        binding.chatTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(inRoom ? R.dimen.emerald_chat_title : R.dimen.emerald_title));
        if (inRoom && paper == null) paper = ChatPaper.create(requireContext());
        binding.getRoot().setBackground(inRoom ? paper : null);
        binding.chatHeader.setBackgroundResource(inRoom ? R.drawable.glass_toolbar : android.R.color.transparent);
        int unit = getResources().getDimensionPixelSize(R.dimen.study_space_xs);
        binding.chatHeader.setPadding(inRoom ? unit : 4 * unit, unit, unit, unit);
        int edge = inRoom ? 2 * unit : 0;
        binding.chatList.setPadding(edge, unit, edge, inRoom ? unit : 20 * unit);
    }

    private void render() {
        observeOutbox();
        boolean inRoom = model.id != null;
        binding.chatCall.setVisibility(inRoom ? View.VISIBLE : View.GONE);
        binding.chatCall.setEnabled(model.active && model.user != null);
        ((MainActivity) requireActivity()).showChatRoom(inRoom);
        binding.chatAvatar.setVisibility(inRoom && model.title != null ? View.VISIBLE : View.GONE);
        if (inRoom && model.title != null && !(model.title + model.peer).equals(binding.chatAvatar.getTag())) {
            ProfileModel.avatar(binding.chatAvatar, model.peer, model.title);
            binding.chatAvatar.setTag(model.title + model.peer);
        }
        ProfileModel.link(binding.chatTitle, inRoom ? model.peer : null);
        binding.chatHomeControls.setVisibility(inRoom ? View.GONE : View.VISIBLE);
        binding.chatNew.setVisibility(inRoom ? View.GONE : View.VISIBLE);
        binding.chatNew.setEnabled(model.active);
        binding.chatMenu.setVisibility(inRoom ? View.VISIBLE : View.GONE);
        binding.chatMenu.setEnabled(model.user != null);
        binding.chatKind.setVisibility(inRoom && model.user != null ? View.VISIBLE : View.GONE);
        binding.chatKind.setText(model.groupRoom ? R.string.chat_group : R.string.chat_direct);
        binding.chatRefresh.setVisibility(model.notice == R.string.chat_error ? View.VISIBLE : View.GONE);
        if (!model.loading || inRoom) binding.chatSwipe.setRefreshing(false);
        binding.chatSwipe.setEnabled(!inRoom && model.active && (!model.loading || binding.chatSwipe.isRefreshing()));
        if (!java.util.Objects.equals(renderedRoom, model.id) || !model.active || model.user == null && inRoom) {
            adapter.previews.reset();
            renderedRoom = model.id;
        }
        if (roomChrome == null || roomChrome != inRoom) {
            roomChrome = inRoom;
            styleRoom(inRoom);
        }
        binding.chatTitle.setContentDescription(model.title);
        binding.chatSearch.setEnabled(model.active);
        if (!model.search.contentEquals(binding.chatSearch.getText())) binding.chatSearch.setText(model.search);
        binding.chatBack.setVisibility(back.isEnabled() ? View.VISIBLE : View.GONE);
        String title = model.title != null ? model.title :
                getString(inRoom ? R.string.nav_chat : R.string.chat_title);
        if (!title.contentEquals(binding.chatTitle.getText())) binding.chatTitle.setText(title);
        binding.chatRefresh.setEnabled(model.active && !model.loading && model.notice != R.string.chat_removed);
        binding.chatProgress.setVisibility(model.loading ? View.VISIBLE : View.GONE);
        binding.chatOlder.setVisibility(model.before == null ? View.GONE : View.VISIBLE);
        binding.chatOlder.setEnabled(!model.loading && model.timeline.sending == null);
        binding.chatComposer.setVisibility(model.user == null ? View.GONE : View.VISIBLE);
        fitComposer();
        binding.chatAttach.setEnabled(model.user != null && !model.loading && model.timeline.sending == null && model.retryFile == null);
        binding.chatFileRetryControls.setVisibility(model.retryFile == null ? View.GONE : View.VISIBLE);
        binding.chatRetryFile.setEnabled(!model.loading && model.timeline.sending == null);
        binding.chatDiscardFile.setEnabled(!model.loading);
        if (!model.draft.contentEquals(binding.chatInput.getText())) {
            binding.chatInput.setText(model.draft);
            binding.chatInput.setSelection(model.draft.length());
        }
        updateSend();
        List<ChatAdapter.Row> rows = adapter.rows(requireContext());
        int notice = model.notice;
        if (notice == 0 && disconnected && model.active) notice = R.string.chat_offline;
        if (notice == 0 && !model.loading && rows.isEmpty()) {
            notice = inRoom ? R.string.chat_empty : model.rooms.isEmpty()
                    ? R.string.chat_no_rooms : R.string.chat_no_matches;
        }
        binding.chatNotice.setVisibility(notice == 0 ? View.GONE : View.VISIBLE);
        if (notice != 0) binding.chatNotice.setText(notice);
        RecyclerView list = binding.chatList;
        LinearLayoutManager layout = (LinearLayoutManager) list.getLayoutManager();
        int position = layout.findFirstVisibleItemPosition();
        List<ChatAdapter.Row> old = adapter.getCurrentList();
        View anchor = position >= 0 && position < old.size() ? layout.findViewByPosition(position) : null;
        int offset = anchor == null ? 0 : anchor.getTop() - list.getPaddingTop();
        String key = anchor == null ? null : old.get(position).key;
        if (!inRoom) followLatest = true;
        boolean appended = adapter.getItemCount() == 0 || (!rows.isEmpty() &&
                !rows.get(rows.size() - 1).key.equals(adapter.getCurrentList().get(adapter.getItemCount() - 1).key));
        boolean newMessage = inRoom && appended && !old.isEmpty() && rows.size() == old.size() + 1;
        if (rows.isEmpty()) {
            list.setItemViewCacheSize(DEFAULT_CACHED_ROWS);
            adapter.submitList(null);
        } else adapter.submitList(rows, () -> {
            if (binding == null || binding.chatList != list) return;
            list.setItemViewCacheSize(cachedRows(rows, lowRam));
            if (!inRoom) return;
            if (!appended && key != null && rows.size() > old.size()) {
                // A history page was inserted above the viewport. Keep the same message at the same offset.
                for (int i = 0; i < rows.size(); i++) {
                    if (key.equals(rows.get(i).key)) {
                        followLatest = false;
                        layout.scrollToPositionWithOffset(i, offset);
                        break;
                    }
                }
            } else {
                // A failed send can grow the final row without changing its clientMessageId.
                if (followLatest) list.scrollToPosition(rows.size() - 1);
                followEnd(list);
                if (newMessage && followLatest) list.post(() -> {
                    if (binding != null && binding.chatList == list && followLatest) {
                        StudyMotion.appear(layout.findViewByPosition(rows.size() - 1));
                    }
                });
            }
            androidx.core.view.OneShotPreDrawListener.add(list, this::markVisibleMessage);
        });
    }

    private void observeOutbox() {
        String account = model.user, room = model.id;
        if (java.util.Objects.equals(account, observedAccount) && java.util.Objects.equals(room, observedRoom)) return;
        if (outboxSource != null) outboxSource.removeObservers(getViewLifecycleOwner());
        outboxSource = null;
        observedAccount = account;
        observedRoom = room;
        model.outboxItems = Collections.emptyList();
        if (account == null || room == null) return;
        outboxSource = OutboxDatabase.get(requireContext()).outbox().observe(account, room);
        outboxSource.observe(getViewLifecycleOwner(), items -> {
            if (!account.equals(model.user) || !room.equals(model.id)) return;
            boolean removed = model.outboxItems.stream().anyMatch(previous -> items.stream().noneMatch(
                    current -> current.clientMessageId.equals(previous.clientMessageId)));
            model.outboxItems = items;
            render();
            if (removed) model.load(false);
        });
        try { OutboxScheduler.schedule(requireContext(), account); }
        catch (RuntimeException ignored) { /* queued entries remain on disk */ }
    }

    private void markVisibleMessage() {
        if (binding == null || adapter == null || model.id == null ||
                !getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) return;
        LinearLayoutManager layout = (LinearLayoutManager) binding.chatList.getLayoutManager();
        RecyclerView list = binding.chatList;
        if (layout == null || !list.isShown() || !list.hasWindowFocus() || list.hasPendingAdapterUpdates()
                || list.getScrollState() != RecyclerView.SCROLL_STATE_IDLE) return;
        int first = layout.findFirstVisibleItemPosition();
        int last = layout.findLastVisibleItemPosition();
        if (first == RecyclerView.NO_POSITION || last == RecyclerView.NO_POSITION) return;
        for (int position = last; position >= first; position--) {
            View row = layout.findViewByPosition(position);
            if (row == null || !row.getGlobalVisibleRect(new android.graphics.Rect())) continue;
            String id = adapter.messageIdAt(position);
            if (id != null) { model.markVisible(id); return; }
        }
    }

    @Override public void onResume() {
        super.onResume();
        if (binding != null) binding.chatList.post(this::markVisibleMessage);
    }

    @Override public void onDestroyView() {
        ((MainActivity) requireActivity()).showChatRoom(false);
        adapter.previews.close();
        paper = null;
        roomChrome = null;
        renderedRoom = null;
        binding.chatList.getViewTreeObserver().removeOnWindowFocusChangeListener(readFocus);
        binding.chatList.setAdapter(null);
        if (outboxSource != null) outboxSource.removeObservers(getViewLifecycleOwner());
        outboxSource = null;
        observedAccount = observedRoom = null;
        adapter = null;
        binding = null;
        super.onDestroyView();
    }
}
