package vn.edu.course.studytalk.ui.contacts;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import java.util.List;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.contacts.Contact;
import vn.edu.course.studytalk.data.contacts.ContactRepository;
import vn.edu.course.studytalk.data.contacts.SampleContactRepository;
import vn.edu.course.studytalk.data.conversations.Conversation;
import vn.edu.course.studytalk.data.conversations.ConversationRepository;
import vn.edu.course.studytalk.data.conversations.SampleConversationRepository;
import vn.edu.course.studytalk.ui.account.AccountViewModel.Session;

/** ViewModel giữ danh bạ thử nghiệm khi chuyển tab hoặc xoay. */
public final class ContactsViewModel extends ViewModel {
    private ContactRepository repository;
    private ConversationRepository conversations = new SampleConversationRepository();
    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final MutableLiveData<Integer> resetVersion = new MutableLiveData<>(0);
    private Session previousSession;
    public ContactsViewModel() { this(new SampleContactRepository()); }
    ContactsViewModel(ContactRepository repository) {
        this.repository = repository;
        state.setValue(new State(null, false, R.string.contacts_search_hint, repository.getContacts()));
    }
    public LiveData<State> getState() { return state; }
    public LiveData<Integer> getResetVersion() { return resetVersion; }
    public void onSessionChanged(Session session) {
        if (session == null || session == previousSession) return;
        boolean enteringAccount = previousSession != null && !previousSession.allowsData()
                && session.allowsData();
        if (session == Session.SIGNED_OUT || session == Session.REJECTED || enteringAccount) {
            repository = new SampleContactRepository();
            conversations = new SampleConversationRepository();
            clearSearch();
            resetVersion.setValue(resetVersion.getValue() + 1);
        }
        previousSession = session;
    }
    public Conversation openDirectConversation(Contact contact) {
        return conversations.getOrCreateDirect(contact);
    }
    public List<Conversation> getConversations() {
        return conversations.getConversations();
    }
    public void clearSearch() {
        state.setValue(new State(null, false, R.string.contacts_search_hint, repository.getContacts()));
    }
    public void search(String input) {
        String phone = input.trim();
        if (!phone.matches("0[0-9]{9}")) {
            state.setValue(new State(null, false, R.string.contacts_invalid_phone, repository.getContacts()));
            return;
        }
        Contact found = repository.findByPhone(phone);
        boolean added = found != null && contains(found.id);
        int message = found == null ? R.string.contacts_not_found :
                added ? R.string.contacts_already_added : R.string.contacts_found;
        state.setValue(new State(found, added, message, repository.getContacts()));
    }
    public void add() {
        State current = state.getValue();
        if (current == null || current.found == null) return;
        boolean added = repository.addContact(current.found);
        state.setValue(new State(current.found, true,
                added ? R.string.contacts_added : R.string.contacts_already_added,
                repository.getContacts()));
    }
    private boolean contains(String id) {
        for (Contact contact : repository.getContacts()) if (contact.id.equals(id)) return true;
        return false;
    }
    public static final class State {
        public final Contact found;
        public final boolean alreadyAdded;
        public final int messageRes;
        public final List<Contact> contacts;
        State(Contact found, boolean alreadyAdded, int messageRes, List<Contact> contacts) {
            this.found = found; this.alreadyAdded = alreadyAdded;
            this.messageRes = messageRes; this.contacts = contacts;
        }
    }
}
