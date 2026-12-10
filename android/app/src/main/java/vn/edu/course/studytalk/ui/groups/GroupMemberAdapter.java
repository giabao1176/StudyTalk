package vn.edu.course.studytalk.ui.groups;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.databinding.ItemGroupMemberBinding;

final class GroupMemberAdapter extends RecyclerView.Adapter<GroupMemberAdapter.MemberHolder> {
    private final GroupsViewModel model;
    private final List<Integer> memberIds;
    private final Runnable onSelectionChanged;

    GroupMemberAdapter(GroupsViewModel model, Runnable onSelectionChanged) {
        this.model = model;
        this.memberIds = model.getAvailableMemberIds();
        this.onSelectionChanged = onSelectionChanged;
    }

    @NonNull
    @Override
    public MemberHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        return new MemberHolder(ItemGroupMemberBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull MemberHolder holder, int position) {
        int id = memberIds.get(position);
        holder.binding.getRoot().setText(holder.itemView.getResources()
                .getString(R.string.groups_sample_learner, id));
        holder.binding.getRoot().setOnCheckedChangeListener(null);
        holder.binding.getRoot().setChecked(model.isSelected(id));
        holder.binding.getRoot().setOnCheckedChangeListener((button, selected) -> {
            model.setSelected(id, selected);
            onSelectionChanged.run();
        });
    }

    @Override
    public int getItemCount() {
        return memberIds.size();
    }

    static final class MemberHolder extends RecyclerView.ViewHolder {
        final ItemGroupMemberBinding binding;

        MemberHolder(ItemGroupMemberBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
