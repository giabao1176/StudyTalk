package vn.edu.course.studytalk.ui.groups;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import vn.edu.course.studytalk.R;

import vn.edu.course.studytalk.databinding.ItemGroupsHeaderBinding;

final class GroupListHeaderAdapter extends RecyclerView.Adapter<GroupListHeaderAdapter.HeaderHolder> {
    private final Runnable openCreateGroup;
    private final Runnable retry;
    private final Runnable openAssistant;
    private final java.util.function.Consumer<String> search;
    private boolean empty;
    private String query = "";
    private boolean canCreate;
    private GroupsViewModel.Status status = GroupsViewModel.Status.LOADING;

    GroupListHeaderAdapter(Runnable openCreateGroup, Runnable retry, Runnable openAssistant,
                           java.util.function.Consumer<String> search) {
        this.openAssistant = openAssistant;
        this.search = search;
        this.openCreateGroup = openCreateGroup;
        this.retry = retry;
    }

    void filter(String value) { query = value; }

    void update(GroupsViewModel model, boolean empty) {
        this.empty = empty;
        status = model.state().getValue();
        canCreate = model.signedIn() && !model.busy() && status != GroupsViewModel.Status.OFFLINE;
        notifyItemChanged(0);
    }

    @NonNull
    @Override
    public HeaderHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemGroupsHeaderBinding binding = ItemGroupsHeaderBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        binding.openCreateGroup.setOnClickListener(view -> openCreateGroup.run());
        binding.openPersonalAi.setOnClickListener(view -> openAssistant.run());
        binding.retryGroups.setOnClickListener(view -> retry.run());
        binding.searchGroups.setText(query);
        binding.searchGroups.addTextChangedListener((GroupTextWatcher) text -> {
            query = text.toString();
            search.accept(query);
        });
        return new HeaderHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull HeaderHolder holder, int position) {
        boolean loading = status == GroupsViewModel.Status.LOADING;
        boolean ready = status == GroupsViewModel.Status.READY;
        holder.binding.openCreateGroup.setEnabled(canCreate);
        holder.binding.retryGroups.setVisibility(ready || loading ? View.GONE : View.VISIBLE);
        holder.binding.retryGroups.setEnabled(!loading && status != GroupsViewModel.Status.SIGN_IN
                && status != GroupsViewModel.Status.EXPIRED);
        holder.binding.groupsProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        holder.binding.groupsStatus.setVisibility(ready ? View.GONE : View.VISIBLE);
        if (!ready) holder.binding.groupsStatus.setText(status.message);
        holder.binding.emptyGroups.setVisibility(empty && ready ? View.VISIBLE : View.GONE);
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
