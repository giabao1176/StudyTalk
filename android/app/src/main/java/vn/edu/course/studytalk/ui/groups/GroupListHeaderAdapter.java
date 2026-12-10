package vn.edu.course.studytalk.ui.groups;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import vn.edu.course.studytalk.databinding.ItemGroupsHeaderBinding;

final class GroupListHeaderAdapter extends RecyclerView.Adapter<GroupListHeaderAdapter.HeaderHolder> {
    private final Runnable openCreateGroup;
    private boolean empty = true;

    GroupListHeaderAdapter(Runnable openCreateGroup) {
        this.openCreateGroup = openCreateGroup;
    }

    void setEmpty(boolean empty) {
        if (this.empty != empty) {
            this.empty = empty;
            notifyItemChanged(0);
        }
    }

    @NonNull
    @Override
    public HeaderHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemGroupsHeaderBinding binding = ItemGroupsHeaderBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        binding.openCreateGroup.setOnClickListener(view -> openCreateGroup.run());
        return new HeaderHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull HeaderHolder holder, int position) {
        holder.binding.emptyGroups.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    @Override
    public int getItemCount() {
        return 1;
    }

    static final class HeaderHolder extends RecyclerView.ViewHolder {
        final ItemGroupsHeaderBinding binding;

        HeaderHolder(ItemGroupsHeaderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
