package vn.edu.course.studytalk.data.contacts;

import java.util.List;

/** Hợp đồng cho nguồn dữ liệu danh bạ; hiện chỉ có bản thử nghiệm. */
public interface ContactRepository {
    Contact findByPhone(String phone);
    List<Contact> getContacts();
    boolean addContact(Contact contact);
}
