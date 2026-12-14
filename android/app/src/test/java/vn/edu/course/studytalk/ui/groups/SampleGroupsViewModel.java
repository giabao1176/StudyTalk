package vn.edu.course.studytalk.ui.groups;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import vn.edu.course.studytalk.data.groups.GroupRepository;
import vn.edu.course.studytalk.data.groups.GroupRepository.CreateResult;
import vn.edu.course.studytalk.data.groups.GroupRepository.EditResult;
import vn.edu.course.studytalk.data.groups.SampleGroup;
import vn.edu.course.studytalk.data.groups.SampleGroupRepository;

public final class SampleGroupsViewModel extends ViewModel {
    private final GroupRepository repository;
    private final MutableLiveData<List<SampleGroup>> groups;
    private final Set<Integer> selectedIds = new HashSet<>();
    private String draftName = "";
    private CreateResult lastResult;

    public SampleGroupsViewModel() {
        this(new SampleGroupRepository());
    }

    public SampleGroupsViewModel(GroupRepository repository) {
        this.repository = Objects.requireNonNull(repository);
        groups = new MutableLiveData<>(repository.getGroups());
    }

    public LiveData<List<SampleGroup>> getGroups() {
        return groups;
    }

    public List<Integer> getAvailableMemberIds() {
        return repository.getMemberIds();
    }

    public SampleGroup getGroup(int groupId) {
        return repository.getGroup(groupId);
    }

    public EditResult renameGroup(int groupId, String name) {
        return publishEdit(repository.renameGroup(groupId, name));
    }

    public EditResult addMember(int groupId, int memberId) {
        return publishEdit(repository.addMember(groupId, memberId));
    }

    public EditResult removeMember(int groupId, int memberId) {
        return publishEdit(repository.removeMember(groupId, memberId));
    }

    private EditResult publishEdit(EditResult result) {
        if (result == EditResult.UPDATED) {
            groups.setValue(repository.getGroups());
        }
        return result;
    }

    public void startDraft() {
        draftName = "";
        selectedIds.clear();
        lastResult = null;
    }

    public String getDraftName() {
        return draftName;
    }

    public void setDraftName(String name) {
        draftName = name;
        if (lastResult == CreateResult.EMPTY_NAME) {
            lastResult = null;
        }
    }

    public boolean isSelected(int memberId) {
        return selectedIds.contains(memberId);
    }

    public void setSelected(int memberId, boolean selected) {
        if (selected) {
            selectedIds.add(memberId);
        } else {
            selectedIds.remove(memberId);
        }
        if (lastResult == CreateResult.EMPTY_SELECTION || lastResult == CreateResult.UNKNOWN_MEMBER) {
            lastResult = null;
        }
    }

    public int getSelectionCount() {
        return selectedIds.size();
    }

    public CreateResult getLastResult() {
        return lastResult;
    }

    public CreateResult createGroup() {
        lastResult = repository.createGroup(draftName, selectedIds);
        if (lastResult == CreateResult.CREATED) {
            groups.setValue(repository.getGroups());
        }
        return lastResult;
    }
}
