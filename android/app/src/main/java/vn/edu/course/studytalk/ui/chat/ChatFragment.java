package vn.edu.course.studytalk.ui.chat;

import android.os.Bundle;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LiveData;

import java.util.List;
import java.util.Collections;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.groups.GroupRealtime;
import vn.edu.course.studytalk.databinding.FragmentChatBinding;
import vn.edu.course.studytalk.ui.account.AccountViewModel;
import vn.edu.course.studytalk.ui.MainActivity;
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
    private boolean disconnected;
    private LiveData<List<OutboxItem>> outboxSource;
    private String observedAccount, observedRoom;
    private final ActivityResultLauncher<String[]> picker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> { if (uri != null && model != null) model.sendFile(uri); });

    public ChatFragment() { super(R.layout.fragment_chat); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding = FragmentChatBinding.bind(view);
        model = new ViewModelProvider(this).get(ChatViewModel.class);
        ViewModelProvider host = new ViewModelProvider(requireActivity());
        AccountViewModel account = host.get(AccountViewModel.class);
        GroupRealtimeViewModel realtime = host.get(GroupRealtimeViewModel.class);
        String argument = getArguments() == null ? null : getArguments().getString(GroupChatContract.CONVERSATION_ID);
        adapter = new ChatAdapter(model);
        binding.chatList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.chatList.setAdapter(adapter);
        binding.chatList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrollStateChanged(@NonNull RecyclerView view, int state) {
                if (state == RecyclerView.SCROLL_STATE_IDLE) markVisibleMessage();
            }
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
        ViewCompat.setOnApplyWindowInsetsListener(view, (root, insets) -> {
            root.post(() -> adjustKeyboard(root));
            return insets;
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
        realtime.removed().observe(getViewLifecycleOwner(), model::removed);
        realtime.state().observe(getViewLifecycleOwner(), status -> {
            disconnected = status == GroupRealtime.State.DISCONNECTED;
            if (status == GroupRealtime.State.SYNCED) model.load(false);
            render();
        });
    }

    private void adjustKeyboard(View root) {
        if (binding == null || !root.isAttachedToWindow()) return;
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(root);
        if (insets == null) return;
        int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
        int[] location = new int[2];
        root.getLocationInWindow(location);
        int overlap = location[1] + root.getHeight() + keyboard - root.getRootView().getHeight();
        root.setPadding(root.getPaddingLeft(), 0, root.getPaddingRight(), Math.max(0, overlap));
    }

    private void updateSend() {
        binding.chatSend.setEnabled(model.user != null && !model.loading &&
                model.timeline.sending == null && !model.draft.isEmpty());
    }

    private void render() {
        observeOutbox();
        boolean inRoom = model.id != null;
        binding.chatCall.setVisibility(inRoom ? View.VISIBLE : View.GONE);
        binding.chatCall.setEnabled(model.active && model.user != null);
        binding.chatHomeControls.setVisibility(inRoom ? View.GONE : View.VISIBLE);
        binding.chatNew.setEnabled(model.active);
        binding.chatSearch.setEnabled(model.active);
        if (!model.search.contentEquals(binding.chatSearch.getText())) binding.chatSearch.setText(model.search);
        binding.chatBack.setVisibility(back.isEnabled() ? View.VISIBLE : View.GONE);
        binding.chatTitle.setText(model.title != null ? model.title :
                getString(inRoom ? R.string.nav_chat : R.string.chat_title));
        binding.chatRefresh.setEnabled(model.active && !model.loading && model.notice != R.string.chat_removed);
        binding.chatProgress.setVisibility(model.loading ? View.VISIBLE : View.GONE);
        binding.chatOlder.setVisibility(model.before == null ? View.GONE : View.VISIBLE);
        binding.chatOlder.setEnabled(!model.loading && model.timeline.sending == null);
        binding.chatComposer.setVisibility(model.user == null ? View.GONE : View.VISIBLE);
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
        boolean bottom = !binding.chatList.canScrollVertically(1);
        boolean appended = adapter.getItemCount() == 0 || (!rows.isEmpty() &&
                !rows.get(rows.size() - 1).key.equals(adapter.getCurrentList().get(adapter.getItemCount() - 1).key));
        if (rows.isEmpty()) adapter.submitList(null);
        else adapter.submitList(rows, () -> {
            if (binding != null && inRoom && appended && (bottom || model.timeline.sending != null)) binding.chatList.scrollToPosition(rows.size() - 1);
            if (binding != null) binding.chatList.post(this::markVisibleMessage);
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
        if (layout == null) return;
        int first = layout.findFirstVisibleItemPosition();
        int last = layout.findLastVisibleItemPosition();
        if (first == RecyclerView.NO_POSITION || last == RecyclerView.NO_POSITION) return;
        for (int position = last; position >= first; position--) {
            String id = adapter.messageIdAt(position);
            if (id != null) { model.markVisible(id); return; }
        }
    }

    @Override public void onResume() {
        super.onResume();
        if (binding != null) binding.chatList.post(this::markVisibleMessage);
    }

    @Override public void onDestroyView() {
        binding.chatList.setAdapter(null);
        if (outboxSource != null) outboxSource.removeObservers(getViewLifecycleOwner());
        outboxSource = null;
        observedAccount = observedRoom = null;
        adapter = null;
        binding = null;
        super.onDestroyView();
    }
}
