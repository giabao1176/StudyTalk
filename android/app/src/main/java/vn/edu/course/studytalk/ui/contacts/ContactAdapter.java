package vn.edu.course.studytalk.ui.contacts;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.contacts.Contact;
import vn.edu.course.studytalk.databinding.ItemContactBinding;
import java.util.function.Consumer;

final class ContactAdapter extends ListAdapter<Contact, ContactAdapter.Holder> {
    private final Consumer<Contact> onContactClick;
    ContactAdapter(Consumer<Contact> onContactClick) {
        super(DIFF);
        this.onContactClick = onContactClick;
    }
    private static final DiffUtil.ItemCallback<Contact> DIFF = new DiffUtil.ItemCallback<Contact>() {
        @Override public boolean areItemsTheSame(@NonNull Contact a, @NonNull Contact b) { return a.id.equals(b.id); }
        @Override public boolean areContentsTheSame(@NonNull Contact a, @NonNull Contact b) {
            return a.name.equals(b.name) && a.phone.equals(b.phone);
        }
    };
    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(ItemContactBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }
    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        Contact contact = getItem(position);
        holder.binding.getRoot().setText(holder.itemView.getContext().getString(
                R.string.contact_item_format, contact.name, contact.phone));
        holder.binding.getRoot().setContentDescription(holder.itemView.getContext().getString(
                R.string.contact_open_conversation, contact.name, contact.phone));
        holder.itemView.setOnClickListener(v -> onContactClick.accept(contact));
    }
    static final class Holder extends RecyclerView.ViewHolder {
        final ItemContactBinding binding;
        Holder(ItemContactBinding binding) { super(binding.getRoot()); this.binding = binding; }
    }
}
