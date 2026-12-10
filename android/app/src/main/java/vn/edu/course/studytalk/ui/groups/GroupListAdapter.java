package vn.edu.course.studytalk.ui.groups;

import android.content.res.Resources;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.groups.SampleGroup;
import vn.edu.course.studytalk.databinding.ItemStudyGroupBinding;

final class GroupListAdapter extends ListAdapter<SampleGroup, GroupListAdapter.GroupHolder> {
    private final IntConsumer openGroup;

    GroupListAdapter(IntConsumer openGroup) {
        super(new DiffUtil.ItemCallback<SampleGroup>() {
            @Override
            public boolean areItemsTheSame(@NonNull SampleGroup oldGroup, @NonNull SampleGroup newGroup) {
                return oldGroup.getId() == newGroup.getId();
            }

            @Override
            public boolean areContentsTheSame(@NonNull SampleGroup oldGroup, @NonNull SampleGroup newGroup) {
                return oldGroup.getName().equals(newGroup.getName())
                        && oldGroup.getMemberIds().equals(newGroup.getMemberIds());
            }
        });
        this.openGroup = openGroup;
    }

    @NonNull
    @Override
    public GroupHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        return new GroupHolder(ItemStudyGroupBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull GroupHolder holder, int position) {
        SampleGroup group = getItem(position);
        Resources resources = holder.itemView.getResources();
        List<String> members = new ArrayList<>();
        for (int id : group.getMemberIds()) {
            members.add(resources.getString(R.string.groups_sample_learner, id));
        }
        holder.binding.groupName.setText(group.getName());
        holder.binding.groupMembers.setText(members.isEmpty()
                ? resources.getQuantityString(R.plurals.groups_member_count, 0, 0)
                : resources.getString(R.string.groups_member_summary, members.size(), TextUtils.join(", ", members)));
        holder.itemView.setOnClickListener(view -> openGroup.accept(group.getId()));
    }

    static final class GroupHolder extends RecyclerView.ViewHolder {
        final ItemStudyGroupBinding binding;

        GroupHolder(ItemStudyGroupBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
