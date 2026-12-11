package vn.edu.course.studytalk.data.groups;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Dữ liệu mẫu trong bộ nhớ của phiên Activity. Các thao tác sửa phục vụ demo.
 * Nhóm có thể rỗng sau khi xóa thành viên cuối. Quyền quản trị và API chờ cả nhóm thống nhất.
 */
public final class SampleGroupRepository implements GroupRepository {
    private static final List<Integer> MEMBER_IDS =
            Collections.unmodifiableList(Arrays.asList(1, 2, 3, 4));
    private static final Pattern EDGE_SPACES = Pattern.compile("^[\\s\\p{Z}]+|[\\s\\p{Z}]+$");
    private final List<SampleGroup> groups = new ArrayList<>();

    @Override
    public List<Integer> getMemberIds() {
        return MEMBER_IDS;
    }

    @Override
    public List<SampleGroup> getGroups() {
        return Collections.unmodifiableList(new ArrayList<>(groups));
    }

    @Override
    public CreateResult createGroup(String rawName, Set<Integer> selectedIds) {
        String name = trimName(rawName);
        if (name.isEmpty()) {
            return CreateResult.EMPTY_NAME;
        }
        if (selectedIds == null || selectedIds.isEmpty()) {
            return CreateResult.EMPTY_SELECTION;
        }
        if (!MEMBER_IDS.containsAll(selectedIds)) {
            return CreateResult.UNKNOWN_MEMBER;
        }

        List<Integer> members = new ArrayList<>(MEMBER_IDS);
        members.retainAll(selectedIds);
        SampleGroup group = new SampleGroup(groups.size() + 1, name, members);
        groups.add(0, group);
        return CreateResult.CREATED;
    }

    @Override
    public SampleGroup getGroup(int groupId) {
        for (SampleGroup group : groups) {
            if (group.getId() == groupId) {
                return group;
            }
        }
        return null;
    }

    @Override
    public EditResult renameGroup(int groupId, String rawName) {
        SampleGroup group = getGroup(groupId);
        if (group == null) {
            return EditResult.GROUP_NOT_FOUND;
        }
        String name = trimName(rawName);
        if (name.isEmpty()) {
            return EditResult.EMPTY_NAME;
        }
        return replaceGroup(group, name, group.getMemberIds());
    }

    @Override
    public EditResult addMember(int groupId, int memberId) {
        SampleGroup group = getGroup(groupId);
        if (group == null) {
            return EditResult.GROUP_NOT_FOUND;
        }
        if (!MEMBER_IDS.contains(memberId)) {
            return EditResult.UNKNOWN_MEMBER;
        }
        if (group.getMemberIds().contains(memberId)) {
            return EditResult.ALREADY_MEMBER;
        }
        List<Integer> members = new ArrayList<>(group.getMemberIds());
        members.add(memberId);
        Collections.sort(members);
        return replaceGroup(group, group.getName(), members);
    }

    @Override
    public EditResult removeMember(int groupId, int memberId) {
        SampleGroup group = getGroup(groupId);
        if (group == null) {
            return EditResult.GROUP_NOT_FOUND;
        }
        List<Integer> members = new ArrayList<>(group.getMemberIds());
        if (!members.remove(Integer.valueOf(memberId))) {
            return EditResult.NOT_MEMBER;
        }
        return replaceGroup(group, group.getName(), members);
    }

    private EditResult replaceGroup(SampleGroup previous, String name, List<Integer> members) {
        groups.set(groups.indexOf(previous), new SampleGroup(previous.getId(), name, members));
        return EditResult.UPDATED;
    }

    private static String trimName(String rawName) {
        return rawName == null ? "" : EDGE_SPACES.matcher(rawName).replaceAll("");
    }
}
