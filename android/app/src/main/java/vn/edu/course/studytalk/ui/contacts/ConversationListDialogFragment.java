package vn.edu.course.studytalk.ui.contacts;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import vn.edu.course.studytalk.ui.common.GlassDialog;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.contacts.DirectConversation;
import vn.edu.course.studytalk.databinding.DialogConversationsBinding;
import vn.edu.course.studytalk.databinding.ItemDirectConversationBinding;
import vn.edu.course.studytalk.ui.common.StudyAvatar;

/** Lists real Room-cached 1-to-1 DIRECT conversations. */
public final class ConversationListDialogFragment extends DialogFragment {

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle state) {
        DialogConversationsBinding binding = DialogConversationsBinding.inflate(getLayoutInflater());
        ContactsViewModel model = ContactsViewModel.from(requireActivity());
        int initialVersion = model.getResetVersion().getValue();
        model.getResetVersion().observe(this, version -> {
            if (version != initialVersion) dismissAllowingStateLoss();
        });

        Adapter adapter = new Adapter();
        binding.conversationList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.conversationList.setAdapter(adapter);

        model.getConversations().observe(this, conversations -> {
            adapter.submitList(conversations);
            renderEmpty(binding, model);
        });
        model.getState().observe(this, current -> renderEmpty(binding, model));

        return new GlassDialog(requireContext())
                .setIcon(R.drawable.ic_study_people)
                .setTitle(R.string.conversations_title)
                .setView(binding.getRoot())
                .setPositiveButton(android.R.string.ok, null)
                .create();
    }

    private void renderEmpty(DialogConversationsBinding binding, ContactsViewModel model) {
        java.util.List<DirectConversation> rows = model.getConversations().getValue();
        ContactsViewModel.State state = model.getState().getValue();
        boolean empty = rows == null || rows.isEmpty();
        binding.conversationsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (!empty) return;
        int message = state != null && state.status != ContactsViewModel.Status.READY
                && state.status.messageRes != 0 ? state.status.messageRes : R.string.conversations_empty;
        binding.conversationsEmpty.setText(message);
    }

    private final class Adapter extends ListAdapter<DirectConversation, Adapter.Holder> {
        Adapter() {
            super(new DiffUtil.ItemCallback<DirectConversation>() {
                @Override public boolean areItemsTheSame(@NonNull DirectConversation a, @NonNull DirectConversation b) {
                    return a.accountId.equals(b.accountId) && a.id.equals(b.id);
                }

                @Override public boolean areContentsTheSame(@NonNull DirectConversation a, @NonNull DirectConversation b) {
                    return a.peerDisplayName.equals(b.peerDisplayName) && a.peerPhone.equals(b.peerPhone);
                }
            });
        }

        @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemDirectConversationBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
            DirectConversation conversation = getItem(position);
            StudyAvatar.bind(holder.binding.directInitial, conversation.peerDisplayName);
            holder.binding.directPeer.setText(conversation.peerDisplayName);
            holder.binding.directPeer.setContentDescription(holder.itemView.getResources()
                    .getString(R.string.conversation_with, conversation.peerDisplayName));
            holder.binding.directPhone.setText(conversation.peerPhone);
            holder.itemView.setOnClickListener(view -> {
                androidx.fragment.app.Fragment parent = getParentFragment();
                if (parent instanceof ContactsFragment) {
                    dismiss();
                    ((ContactsFragment) parent).openChat(conversation.id);
                }
            });
        }

        final class Holder extends RecyclerView.ViewHolder {
            final ItemDirectConversationBinding binding;
            Holder(ItemDirectConversationBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
