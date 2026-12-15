package vn.edu.course.studytalk.ui.contacts;

import android.app.Dialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.contacts.DirectConversation;
import vn.edu.course.studytalk.databinding.DialogConversationsBinding;
import vn.edu.course.studytalk.databinding.ItemDirectConversationBinding;

/** Lists real Room-cached 1-to-1 DIRECT conversations; will navigate to ChatFragment once Chat is connected. */
public final class ConversationListDialogFragment extends DialogFragment {
    private AlertDialog detailDialog;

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
            binding.conversationsEmpty.setVisibility(conversations.isEmpty() ? View.VISIBLE : View.GONE);
        });

        return new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.conversations_title)
                .setView(binding.getRoot())
                .setPositiveButton(android.R.string.ok, null)
                .create();
    }

    @Override public void onDismiss(@NonNull DialogInterface dialog) {
        if (detailDialog != null) detailDialog.dismiss();
        detailDialog = null;
        super.onDismiss(dialog);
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
            holder.binding.directInitial.setText(ContactFilter.initialOf(conversation.peerDisplayName));
            holder.binding.directPeer.setText(conversation.peerDisplayName);
            holder.binding.directPhone.setText(conversation.peerPhone);
            holder.binding.directId.setText(conversation.id);
            holder.itemView.setOnClickListener(view -> {
                if (detailDialog != null) detailDialog.dismiss();
                detailDialog = new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(getString(R.string.conversation_with, conversation.peerDisplayName))
                        .setMessage(getString(R.string.conversation_direct_detail,
                                conversation.peerDisplayName, conversation.peerPhone, conversation.id))
                        .setPositiveButton(android.R.string.ok, null)
                        .create();
                detailDialog.show();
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
