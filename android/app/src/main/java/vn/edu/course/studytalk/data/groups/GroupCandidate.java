package vn.edu.course.studytalk.data.groups;

/** A single eligible account returned for an exact phone lookup. Never persisted. */
public final class GroupCandidate {
    public final String userId;
    public final String displayName;

    public GroupCandidate(String userId, String displayName) {
        this.userId = userId;
        this.displayName = displayName;
    }
}
