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
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.conversations.Conversation;
import vn.edu.course.studytalk.databinding.DialogConversationsBinding;
import vn.edu.course.studytalk.databinding.ItemContactBinding;

/** Danh sách hội thoại mẫu; chuyển sang Chat thật sau khi nhóm thống nhất điều hướng. */
public final class ConversationListDialogFragment extends DialogFragment {
    private AlertDialog detailDialog;
    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle state) {
        DialogConversationsBinding binding = DialogConversationsBinding.inflate(getLayoutInflater());
        ContactsViewModel model = new ViewModelProvider(requireActivity()).get(ContactsViewModel.class);
        int initialVersion = model.getResetVersion().getValue();
        model.getResetVersion().observe(this, version -> {
            if (version != initialVersion) dismissAllowingStateLoss();
        });
        List<Conversation> conversations = model.getConversations();
        binding.conversationsEmpty.setVisibility(conversations.isEmpty() ? View.VISIBLE : View.GONE);
        binding.conversationList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.conversationList.setAdapter(new Adapter(conversations));
        return new AlertDialog.Builder(requireContext()).setTitle(R.string.conversations_title)
                .setView(binding.getRoot()).setPositiveButton(android.R.string.ok, null).create();
    }

    @Override public void onDismiss(@NonNull DialogInterface dialog) {
        if (detailDialog != null) detailDialog.dismiss();
        detailDialog = null;
        super.onDismiss(dialog);
    }

    private final class Adapter extends RecyclerView.Adapter<Adapter.Holder> {
        private final List<Conversation> conversations;
        Adapter(List<Conversation> conversations) { this.conversations = conversations; }
        @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemContactBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }
        @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
            Conversation conversation = conversations.get(position);
            holder.binding.getRoot().setText(getString(R.string.conversation_with, conversation.contactName));
            holder.itemView.setOnClickListener(view -> {
                detailDialog = new AlertDialog.Builder(requireContext())
                        .setTitle(getString(R.string.conversation_with, conversation.contactName))
                        .setMessage(R.string.conversation_demo_notice)
                        .setPositiveButton(android.R.string.ok, null).create();
                detailDialog.show();
            });
        }
        @Override public int getItemCount() { return conversations.size(); }
        final class Holder extends RecyclerView.ViewHolder {
            final ItemContactBinding binding;
            Holder(ItemContactBinding binding) { super(binding.getRoot()); this.binding = binding; }
        }
    }
}
