package vn.edu.course.studytalk.data.contacts;

/** Thông tin người dùng giả lập, không phải tài khoản thật. */
public final class Contact {
    public final String id;
    public final String name;
    public final String phone;

    public Contact(String id, String name, String phone) {
        this.id = id;
        this.name = name;
        this.phone = phone;
    }
}
