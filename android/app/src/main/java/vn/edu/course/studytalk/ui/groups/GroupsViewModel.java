package vn.edu.course.studytalk.ui.groups;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import vn.edu.course.studytalk.data.groups.SampleGroup;
import vn.edu.course.studytalk.data.groups.SampleGroupRepository;
import vn.edu.course.studytalk.data.groups.SampleGroupRepository.CreateResult;
import vn.edu.course.studytalk.data.groups.SampleGroupRepository.EditResult;

public final class GroupsViewModel extends ViewModel {
    private final SampleGroupRepository repository = new SampleGroupRepository();
    private final MutableLiveData<List<SampleGroup>> groups =
            new MutableLiveData<>(repository.getGroups());
    private final Set<Integer> selectedIds = new HashSet<>();
    private String draftName = "";
    private CreateResult lastResult;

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
