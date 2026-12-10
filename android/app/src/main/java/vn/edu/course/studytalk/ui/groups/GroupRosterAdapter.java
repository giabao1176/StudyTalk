package vn.edu.course.studytalk.ui.groups;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.function.IntConsumer;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.databinding.ItemGroupRosterMemberBinding;

final class GroupRosterAdapter extends ListAdapter<Integer, GroupRosterAdapter.Holder> {
    private static final DiffUtil.ItemCallback<Integer> DIFF = new DiffUtil.ItemCallback<Integer>() {
        @Override
        public boolean areItemsTheSame(@NonNull Integer oldId, @NonNull Integer newId) {
            return oldId.equals(newId);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Integer oldId, @NonNull Integer newId) {
            return oldId.equals(newId);
        }
    };

    @StringRes private final int actionLabel;
    @StringRes private final int actionDescription;
    private final IntConsumer action;

    GroupRosterAdapter(@StringRes int actionLabel, @StringRes int actionDescription, IntConsumer action) {
        super(DIFF);
        this.actionLabel = actionLabel;
        this.actionDescription = actionDescription;
        this.action = action;
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        return getItem(position);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemGroupRosterMemberBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        int memberId = getItem(position);
        String name = holder.itemView.getResources().getString(R.string.groups_sample_learner, memberId);
        holder.binding.memberName.setText(name);
        holder.binding.memberAction.setText(actionLabel);
        holder.binding.memberAction.setContentDescription(
                holder.itemView.getResources().getString(actionDescription, name));
        holder.binding.memberAction.setOnClickListener(view -> action.accept(memberId));
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemGroupRosterMemberBinding binding;

        Holder(ItemGroupRosterMemberBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
