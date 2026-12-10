package vn.edu.course.studytalk.data.groups;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SampleGroup {
    private final int id;
    private final String name;
    private final List<Integer> memberIds;

    SampleGroup(int id, String name, List<Integer> memberIds) {
        this.id = id;
        this.name = name;
        this.memberIds = Collections.unmodifiableList(new ArrayList<>(memberIds));
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public List<Integer> getMemberIds() {
        return memberIds;
    }
}
