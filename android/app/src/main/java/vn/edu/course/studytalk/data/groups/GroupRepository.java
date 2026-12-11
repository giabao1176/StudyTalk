package vn.edu.course.studytalk.data.groups;

import java.util.List;
import java.util.Set;

/** Hợp đồng đồng bộ trong bộ nhớ cho màn hình Groups ở giai đoạn prototype. */
public interface GroupRepository {
    enum CreateResult {
        CREATED, EMPTY_NAME, EMPTY_SELECTION, UNKNOWN_MEMBER
    }

    enum EditResult {
        UPDATED, GROUP_NOT_FOUND, EMPTY_NAME, UNKNOWN_MEMBER, ALREADY_MEMBER, NOT_MEMBER
    }

    List<Integer> getMemberIds();

    /** Danh sách tại thời điểm đọc, không bị thay đổi bởi lần sửa nhóm tiếp theo. */
    List<SampleGroup> getGroups();

    /** Trả về null khi không tìm thấy nhóm trong phiên hiện tại. */
    SampleGroup getGroup(int groupId);

    CreateResult createGroup(String rawName, Set<Integer> selectedIds);

    EditResult renameGroup(int groupId, String rawName);

    EditResult addMember(int groupId, int memberId);

    EditResult removeMember(int groupId, int memberId);
}
