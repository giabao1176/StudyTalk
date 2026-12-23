package vn.edu.course.studytalk.ui.groups;

import android.content.res.Resources;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.function.Consumer;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.groups.GroupConversation;
import vn.edu.course.studytalk.databinding.ItemStudyGroupBinding;

final class GroupListAdapter extends ListAdapter<GroupConversation, GroupListAdapter.GroupHolder> {
    private final Consumer<String> openGroup;

    GroupListAdapter(Consumer<String> openGroup) {
        super(new DiffUtil.ItemCallback<GroupConversation>() {
            @Override
            public boolean areItemsTheSame(@NonNull GroupConversation oldGroup, @NonNull GroupConversation newGroup) {
                return oldGroup.accountId.equals(newGroup.accountId) && oldGroup.id.equals(newGroup.id);
            }

            @Override
            public boolean areContentsTheSame(@NonNull GroupConversation oldGroup, @NonNull GroupConversation newGroup) {
                return oldGroup.name.equals(newGroup.name) && oldGroup.memberCount == newGroup.memberCount
                        && oldGroup.myRole.equals(newGroup.myRole);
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
        GroupConversation group = getItem(position);
        Resources resources = holder.itemView.getResources();
        holder.binding.groupName.setText(group.name);
        vn.edu.course.studytalk.ui.profile.ProfileModel.membership(holder.binding.groupSelf, group.accountId);
        String count = resources.getQuantityString(R.plurals.groups_member_count, group.memberCount, group.memberCount);
        holder.binding.groupMembers.setText(count);
        holder.binding.groupRole.setText(group.canManage() ? R.string.study_role_admin : R.string.study_role_member);
        holder.itemView.setOnClickListener(view -> openGroup.accept(group.id));
    }

    static final class GroupHolder extends RecyclerView.ViewHolder {
        final ItemStudyGroupBinding binding;

        GroupHolder(ItemStudyGroupBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
