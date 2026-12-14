package vn.edu.course.studytalk.data.conversations;

/** Hội thoại cá nhân mẫu; ID hiện chỉ có ý nghĩa trong bản thử nghiệm. */
public final class Conversation {
    public final String id;
    public final String contactId;
    public final String contactName;

    public Conversation(String id, String contactId, String contactName) {
        this.id = id;
        this.contactId = contactId;
        this.contactName = contactName;
    }
}
