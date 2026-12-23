package vn.edu.course.studytalk.ui.groups;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.function.Consumer;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.profile.ProfileModel;
import vn.edu.course.studytalk.data.groups.GroupMembership;
import vn.edu.course.studytalk.databinding.ItemGroupRosterMemberBinding;
import vn.edu.course.studytalk.ui.common.StudyAvatar;

final class GroupRosterAdapter extends ListAdapter<GroupMembership, GroupRosterAdapter.Holder> {
    private final Consumer<GroupMembership> remove;
    private boolean canManage;

    GroupRosterAdapter(Consumer<GroupMembership> remove) {
        super(new DiffUtil.ItemCallback<GroupMembership>() {
            @Override public boolean areItemsTheSame(@NonNull GroupMembership a, @NonNull GroupMembership b) {
                return a.userId.equals(b.userId) && a.conversationId.equals(b.conversationId)
                        && a.accountId.equals(b.accountId);
            }

            @Override public boolean areContentsTheSame(@NonNull GroupMembership a, @NonNull GroupMembership b) {
                return a.displayName.equals(b.displayName) && a.role.equals(b.role);
            }
        });
        this.remove = remove;
    }

    void setCanManage(boolean allowed) {
        if (canManage != allowed) {
            canManage = allowed;
            notifyItemRangeChanged(0, getItemCount());
        }
    }

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemGroupRosterMemberBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        GroupMembership member = getItem(position);
        boolean admin = "ADMIN".equals(member.role);
        holder.binding.memberName.setText(member.displayName);
        holder.binding.memberRole.setVisibility(admin ? View.VISIBLE : View.GONE);
        holder.binding.memberRole.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        holder.binding.memberName.setContentDescription(admin ? holder.itemView.getResources()
                .getString(R.string.groups_admin_name, member.displayName) : null);
        holder.binding.memberAction.setVisibility(canManage && !admin ? View.VISIBLE : View.GONE);
        ProfileModel.avatar(holder.binding.memberInitial, member.userId, member.displayName);
        ProfileModel.link(holder.binding.memberName, member.userId);
        holder.binding.memberAction.setContentDescription(holder.itemView.getResources()
                .getString(R.string.groups_remove_named, member.displayName));
        holder.binding.memberAction.setOnClickListener(view -> remove.accept(member));
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemGroupRosterMemberBinding binding;

        Holder(ItemGroupRosterMemberBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
