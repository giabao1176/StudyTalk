package vn.edu.course.studytalk.ui.contacts;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import vn.edu.course.studytalk.ui.common.GlassDialog;

import java.util.Collections;
import java.util.List;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.contacts.DirectConversation;
import vn.edu.course.studytalk.data.contacts.SavedContact;
import vn.edu.course.studytalk.databinding.FragmentContactsBinding;
import vn.edu.course.studytalk.ui.chat.ChatFragment;
import vn.edu.course.studytalk.ui.contacts.ContactsViewModel.Status;
import vn.edu.course.studytalk.ui.groups.GroupChatContract;
import vn.edu.course.studytalk.ui.groups.GroupsInsets;

public final class ContactsFragment extends Fragment {
    private FragmentContactsBinding binding;
    private AlertDialog activeDialog;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentContactsBinding.inflate(inflater, container, false);
        binding.contactsBack.setOnClickListener(v -> getParentFragmentManager().popBackStack());
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        GroupsInsets.apply(view);
        ContactsViewModel model = ContactsViewModel.from(requireActivity());
        ContactAdapter adapter = new ContactAdapter(
                contact -> model.openDirectConversation(contact.userId),
                contact -> confirmRemove(model, contact));
        binding.contactList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.contactList.setAdapter(adapter);

        if (!model.getDraftPhone().contentEquals(binding.phoneInput.getText())) {
            binding.phoneInput.setText(model.getDraftPhone());
        }
        if (!model.getFilterQuery().contentEquals(binding.contactQuery.getText())) {
            binding.contactQuery.setText(model.getFilterQuery());
        }
        binding.phoneInput.addTextChangedListener(watcher(text -> model.editPhone(text)));
        binding.contactQuery.addTextChangedListener(watcher(text -> {
            model.editFilter(text);
            renderContactList(model, adapter);
        }));
        binding.buttonSearch.setOnClickListener(v -> model.search());
        binding.phoneInput.setOnEditorActionListener((field, action, event) ->
                action == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH && binding.buttonSearch.performClick());
        binding.buttonAdd.setOnClickListener(v -> {
            ContactsViewModel.State stateNow = model.getState().getValue();
            if (stateNow == null || stateNow.found == null || stateNow.alreadyAdded) return;
            if (getChildFragmentManager().findFragmentByTag("save_contact") == null) {
                ConfirmContact dialog = new ConfirmContact();
                Bundle args = new Bundle();
                args.putString("candidate", stateNow.found.userId);
                dialog.setArguments(args);
                dialog.showNow(getChildFragmentManager(), "save_contact");
            }
        });
        binding.buttonRetry.setOnClickListener(v -> model.refresh());
        binding.buttonConversations.setOnClickListener(v -> {
            if (getChildFragmentManager().findFragmentByTag("conversations") != null) return;
            // Another participant may have created a DIRECT since the last refresh.
            model.refresh();
            new ConversationListDialogFragment().show(getChildFragmentManager(), "conversations");
        });

        int initialVersion = model.getResetVersion().getValue();
        model.getResetVersion().observe(getViewLifecycleOwner(), version -> {
            if (version != initialVersion) {
                binding.phoneInput.getText().clear();
                binding.contactQuery.getText().clear();
                dismissActiveDialog();
            }
        });

        model.getContacts().observe(getViewLifecycleOwner(), contacts -> renderContactList(model, adapter));

        model.getOpenedConversation().observe(getViewLifecycleOwner(), conversation -> {
            if (conversation == null) return;
            model.consumeOpenedConversation();
            showConversation(conversation);
        });

        model.getState().observe(getViewLifecycleOwner(), current -> {
            binding.contactsProgress.setVisibility(current.busy ? View.VISIBLE : View.GONE);
            boolean showBanner = current.status.messageRes != 0;
            binding.contactsBanner.setVisibility(showBanner ? View.VISIBLE : View.GONE);
            if (showBanner) {
                binding.contactsBanner.setText(current.status.messageRes);
                boolean errorTone = current.status == Status.EXPIRED
                        || current.status == Status.LIMITED
                        || current.status == Status.ERROR;
                binding.contactsBanner.setTextColor(requireContext().getColor(
                        errorTone ? R.color.study_error : R.color.study_secondary));
            }
            boolean interactive = current.signedIn && !current.busy;
            binding.buttonRetry.setEnabled(interactive);
            binding.phoneInput.setEnabled(interactive);
            binding.contactQuery.setEnabled(current.signedIn);
            binding.buttonSearch.setEnabled(interactive);
            binding.buttonConversations.setEnabled(current.signedIn);
            adapter.setActionsEnabled(interactive);

            binding.searchStatus.setText(current.searchMessageRes);
            if (current.found == null) {
                binding.searchResult.setVisibility(View.GONE);
                binding.searchResult.setText("");
            } else {
                binding.searchResult.setVisibility(View.VISIBLE);
                binding.searchResult.setText(getString(
                        R.string.contact_item_format, current.found.displayName, current.found.phone));
            }
            binding.buttonAdd.setVisibility(current.found != null && !current.alreadyAdded ? View.VISIBLE : View.GONE);
            binding.buttonAdd.setEnabled(interactive && current.found != null && !current.alreadyAdded);
            renderContactList(model, adapter);
        });
    }

    private void renderContactList(ContactsViewModel model, ContactAdapter adapter) {
        List<SavedContact> all = model.getContacts().getValue();
        if (all == null) all = Collections.emptyList();
        List<SavedContact> filtered = ContactFilter.matching(all, model.getFilterQuery());
        adapter.submitList(filtered);
        binding.contactFilterBox.setVisibility(all.isEmpty() ? View.GONE : View.VISIBLE);
        ContactsViewModel.State current = model.getState().getValue();
        boolean busy = current != null && current.busy;
        if (all.isEmpty()) {
            binding.emptyContacts.setText(R.string.contacts_empty);
            boolean confirmedEmpty = current != null && current.signedIn
                    && !busy && current.status == Status.READY;
            binding.emptyContacts.setVisibility(confirmedEmpty ? View.VISIBLE : View.GONE);
        } else if (filtered.isEmpty()) {
            binding.emptyContacts.setText(R.string.contacts_no_matches);
            binding.emptyContacts.setVisibility(View.VISIBLE);
        } else {
            binding.emptyContacts.setVisibility(View.GONE);
        }
    }

    private static TextWatcher watcher(java.util.function.Consumer<String> onChanged) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                onChanged.accept(s == null ? "" : s.toString());
            }
        };
    }

    public static final class ConfirmContact extends androidx.fragment.app.DialogFragment {
        @NonNull @Override public android.app.Dialog onCreateDialog(@Nullable Bundle saved) {
            ContactsViewModel model = ContactsViewModel.from(requireActivity());
            String id = requireArguments().getString("candidate");
            ContactsViewModel.State current = model.getState().getValue();
            MaterialAlertDialogBuilder builder = new GlassDialog(requireContext())
                    .setNegativeButton(android.R.string.cancel, null);
            if (current == null || current.found == null || !current.found.userId.equals(id))
                return builder.setMessage(R.string.contacts_error).create();
            model.getState().observe(this, state -> {
                if (!state.signedIn || state.found == null || !state.found.userId.equals(id))
                    dismissAllowingStateLoss();
            });
            return builder.setTitle(R.string.study_add_confirm)
                    .setMessage(getString(R.string.contact_item_format, current.found.displayName, current.found.phone))
                    .setPositiveButton(R.string.contacts_add, (dialog, which) -> {
                        ContactsViewModel.State latest = model.getState().getValue();
                        if (latest != null && latest.found != null && latest.found.userId.equals(id))
                            model.addCandidate();
                    }).create();
        }
    }

    private void confirmRemove(ContactsViewModel model, SavedContact contact) {
        dismissActiveDialog();
        activeDialog = new GlassDialog(requireContext())
                .setTitle(R.string.contacts_remove_title)
                .setMessage(getString(R.string.contacts_remove_confirm, contact.displayName))
                .setNegativeButton(R.string.contacts_cancel, null)
                .setPositiveButton(R.string.contacts_remove_action, (d, w) -> model.removeContact(contact.userId))
                .create();
        activeDialog.show();
    }

    private void showConversation(DirectConversation conversation) {
        dismissActiveDialog();
        openChat(conversation.id);
    }

    void openChat(String conversationId) {
        ChatFragment chat = new ChatFragment();
        chat.setArguments(GroupChatContract.arguments(conversationId));
        getParentFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, chat)
                .addToBackStack(null)
                .commit();
    }

    private void dismissActiveDialog() {
        if (activeDialog != null) {
            activeDialog.dismiss();
            activeDialog = null;
        }
    }

    @Override public void onResume() {
        super.onResume();
        // A contact or conversation may have changed while another screen was open.
        ContactsViewModel.from(requireActivity()).refresh();
    }

    @Override public void onDestroyView() {
        dismissActiveDialog();
        binding.contactList.setAdapter(null);
        binding = null;
        super.onDestroyView();
    }
}
