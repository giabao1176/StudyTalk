package vn.edu.course.studytalk.data.contacts;

/** Transient phone-lookup match held only in ViewModel memory while adding a contact. */
public final class ContactCandidate {
    public final String userId;
    public final String displayName;
    public final String phone;
    public final boolean isContact;

    public ContactCandidate(String userId, String displayName, String phone, boolean isContact) {
        this.userId = userId;
        this.displayName = displayName;
        this.phone = phone;
        this.isContact = isContact;
    }
}
