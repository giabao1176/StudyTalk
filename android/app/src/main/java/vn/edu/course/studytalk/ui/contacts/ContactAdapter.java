package vn.edu.course.studytalk.ui.contacts;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.function.Consumer;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.profile.ProfileModel;
import vn.edu.course.studytalk.data.contacts.SavedContact;
import vn.edu.course.studytalk.databinding.ItemContactBinding;
import vn.edu.course.studytalk.ui.common.StudyAvatar;

final class ContactAdapter extends ListAdapter<SavedContact, ContactAdapter.Holder> {
    private final Consumer<SavedContact> onContactClick;
    private final Consumer<SavedContact> onRemoveClick;
    private boolean actionsEnabled = true;

    ContactAdapter(Consumer<SavedContact> onContactClick, Consumer<SavedContact> onRemoveClick) {
        super(DIFF);
        this.onContactClick = onContactClick;
        this.onRemoveClick = onRemoveClick;
    }

    void setActionsEnabled(boolean enabled) {
        if (actionsEnabled == enabled) return;
        actionsEnabled = enabled;
        notifyItemRangeChanged(0, getItemCount());
    }

    private static final DiffUtil.ItemCallback<SavedContact> DIFF = new DiffUtil.ItemCallback<SavedContact>() {
        @Override public boolean areItemsTheSame(@NonNull SavedContact a, @NonNull SavedContact b) {
            return a.accountId.equals(b.accountId) && a.userId.equals(b.userId);
        }

        @Override public boolean areContentsTheSame(@NonNull SavedContact a, @NonNull SavedContact b) {
            return a.displayName.equals(b.displayName) && a.phone.equals(b.phone);
        }
    };

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(ItemContactBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        SavedContact contact = getItem(position);
        ProfileModel.avatar(holder.binding.contactInitial, contact.userId, contact.displayName);
        ProfileModel.link(holder.binding.contactName, contact.userId);
        holder.binding.contactName.setText(contact.displayName);
        holder.binding.contactPhone.setText(contact.phone);
        holder.binding.contactOpen.setContentDescription(holder.itemView.getContext().getString(
                R.string.contact_open_conversation, contact.displayName, contact.phone));
        holder.binding.contactRemove.setContentDescription(holder.itemView.getContext().getString(
                R.string.contacts_remove_desc, contact.displayName));
        holder.binding.contactRemove.setEnabled(actionsEnabled);
        holder.binding.contactOpen.setEnabled(actionsEnabled);
        holder.binding.contactOpen.setOnClickListener(v -> onContactClick.accept(contact));
        holder.binding.contactRemove.setOnClickListener(v -> onRemoveClick.accept(contact));
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemContactBinding binding;
        Holder(ItemContactBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
