package vn.edu.course.studytalk.data.contacts;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Nguồn giả lập chỉ lưu trong bộ nhớ; không tạo tài khoản hay liên hệ thật. */
public final class SampleContactRepository implements ContactRepository {
    private final List<Contact> users = Arrays.asList(
            new Contact("sample-1", "Minh", "0900000001"),
            new Contact("sample-2", "An", "0900000002"),
            new Contact("sample-3", "Lan", "0900000003")
    );
    private final List<Contact> contacts = new ArrayList<>();

    @Override public Contact findByPhone(String phone) {
        for (Contact user : users) {
            if (user.phone.equals(phone)) return user;
        }
        return null;
    }

    @Override public List<Contact> getContacts() {
        return Collections.unmodifiableList(new ArrayList<>(contacts));
    }

    @Override public boolean addContact(Contact contact) {
        if (contact == null) return false;
        for (Contact existing : contacts) {
            if (existing.id.equals(contact.id)) return false;
        }
        contacts.add(contact);
        return true;
    }
}
