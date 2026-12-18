package vn.edu.course.studytalk.ui.contacts;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.contacts.ContactCandidate;
import vn.edu.course.studytalk.data.contacts.ContactsDataRepository;
import vn.edu.course.studytalk.data.contacts.DirectConversation;
import vn.edu.course.studytalk.data.contacts.RoomContactsRepository;
import vn.edu.course.studytalk.data.contacts.SavedContact;
import vn.edu.course.studytalk.ui.account.AccountViewModel;
import vn.edu.course.studytalk.ui.account.AccountViewModel.Session;

/** Activity-scoped ViewModel managing real contacts, lookup, and 1-to-1 DIRECT conversations. */
public final class ContactsViewModel extends ViewModel {
    public enum Status {
        SIGN_IN(R.string.contacts_sign_in),
        LOADING(R.string.contacts_loading),
        READY(0),
        OFFLINE(R.string.contacts_offline),
        EXPIRED(R.string.ac_expired),
        LIMITED(R.string.contacts_lookup_limited),
        ERROR(R.string.contacts_error);

        public final int messageRes;
        Status(int messageRes) { this.messageRes = messageRes; }
    }

    public static final class State {
        public final Status status;
        public final boolean busy;
        public final boolean signedIn;
        public final ContactCandidate found;
        public final boolean alreadyAdded;
        public final int searchMessageRes;

        State(Status status, boolean busy, boolean signedIn, ContactCandidate found,
              boolean alreadyAdded, int searchMessageRes) {
            this.status = status;
            this.busy = busy;
            this.signedIn = signedIn;
            this.found = found;
            this.alreadyAdded = alreadyAdded;
            this.searchMessageRes = searchMessageRes;
        }
    }

    private final ContactsDataRepository repository;
    private final Executor worker;
    private final Executor main;
    private final MediatorLiveData<List<SavedContact>> contacts = new MediatorLiveData<>(Collections.emptyList());
    private final MediatorLiveData<List<DirectConversation>> conversations = new MediatorLiveData<>(Collections.emptyList());
    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final MutableLiveData<Integer> resetVersion = new MutableLiveData<>(0);
    private final MutableLiveData<DirectConversation> openedConversation = new MutableLiveData<>();

    private LiveData<List<SavedContact>> contactSource;
    private LiveData<List<DirectConversation>> directSource;
    private String owner;
    private Session previousSession;
    private boolean locked = true;
    private boolean reading;
    private boolean writing;
    private boolean refreshRequested;
    private volatile int generation;
    private Status currentStatus = Status.SIGN_IN;
    private String draftPhone = "";
    private String filterQuery = "";
    private ContactCandidate found;
    private int searchMessageRes = R.string.contacts_search_hint;
    private Runnable rejected;

    public static ContactsViewModel from(FragmentActivity activity) {
        return new ViewModelProvider(activity, new ViewModelProvider.Factory() {
            @NonNull @Override public <T extends ViewModel> T create(@NonNull Class<T> type) {
                Context app = activity.getApplicationContext();
                ContactsViewModel model = new ContactsViewModel(
                        RoomContactsRepository.create(app),
                        RoomContactsRepository.worker(),
                        ContextCompat.getMainExecutor(app));
                model.rejected = new ViewModelProvider(activity)
                        .get(AccountViewModel.class)::recheckSession;
                return type.cast(model);
            }
        }).get(ContactsViewModel.class);
    }

    ContactsViewModel(ContactsDataRepository repository, Executor worker, Executor main) {
        this.repository = repository;
        this.worker = worker;
        this.main = main;
        publishState();
    }

    ContactsViewModel(ContactsDataRepository repository, Executor worker, Executor main, Runnable rejected) {
        this(repository, worker, main);
        this.rejected = rejected;
    }

    public LiveData<State> getState() { return state; }
    public LiveData<List<SavedContact>> getContacts() { return contacts; }
    public LiveData<List<DirectConversation>> getConversations() { return conversations; }
    public LiveData<Integer> getResetVersion() { return resetVersion; }
    public LiveData<DirectConversation> getOpenedConversation() { return openedConversation; }
    public String getDraftPhone() { return draftPhone; }
    public String getFilterQuery() { return filterQuery; }

    public void editFilter(String query) {
        String normalized = query == null ? "" : query;
        if (!normalized.equals(filterQuery)) filterQuery = normalized;
    }

    public void consumeOpenedConversation() {
        openedConversation.setValue(null);
    }

    public void onSessionChanged(Session session) {
        if (session == null || session == previousSession) return;
        Session prev = previousSession;
        previousSession = session;
        if (session == Session.CHECKING) return;
        if (session.allowsData()) {
            boolean wasOffline = prev == Session.OFFLINE;
            if (locked) {
                locked = false;
                refresh();
            } else if (wasOffline && session == Session.VALID) {
                refresh();
            }
        } else {
            sessionEnded(session == Session.REJECTED ? Status.EXPIRED : Status.SIGN_IN, true);
        }
    }

    public void editPhone(String input) {
        String normalized = input == null ? "" : input;
        if (normalized.equals(draftPhone)) return;
        draftPhone = normalized;
        found = null;
        searchMessageRes = R.string.contacts_search_hint;
        publishState();
    }

    public void refresh() {
        if (locked) return;
        if (writing || reading) {
            refreshRequested = true;
            return;
        }
        refreshRequested = false;
        submit(false, account -> {
            repository.refreshAll(account);
            return null;
        });
    }

    public void search() {
        if (locked || reading || writing) return;
        String phone = draftPhone.trim();
        if (!phone.matches("0[0-9]{9}")) {
            found = null;
            searchMessageRes = R.string.contacts_invalid_phone;
            publishState();
            return;
        }
        found = null;
        submit(true, account -> {
            ContactCandidate match = repository.lookup(account, phone);
            return () -> {
                if (!phone.equals(draftPhone.trim())) return;
                found = match;
                if (match == null) {
                    searchMessageRes = R.string.contacts_not_found;
                } else if (isSavedContact(match.userId) || match.isContact) {
                    searchMessageRes = R.string.contacts_already_added;
                } else {
                    searchMessageRes = R.string.contacts_found;
                }
            };
        });
    }

    public void addCandidate() {
        if (locked || reading || writing || found == null || isSavedContact(found.userId)) return;
        final ContactCandidate target = found;
        submit(true, account -> {
            repository.addContact(account, target.userId);
            return () -> {
                if (found != null && found.userId.equals(target.userId)) {
                    found = new ContactCandidate(target.userId, target.displayName, target.phone, true);
                    searchMessageRes = R.string.contacts_added;
                }
            };
        });
    }

    public void removeContact(String userId) {
        if (locked || reading || writing || userId == null) return;
        submit(true, account -> {
            repository.removeContact(account, userId);
            return () -> {
                if (found != null && found.userId.equals(userId)) {
                    found = new ContactCandidate(found.userId, found.displayName, found.phone, false);
                }
                searchMessageRes = R.string.contacts_removed;
            };
        });
    }

    public void openDirectConversation(String peerUserId) {
        if (locked || reading || writing || peerUserId == null) return;
        submit(true, account -> {
            DirectConversation direct = repository.openDirect(account, peerUserId);
            return () -> openedConversation.setValue(direct);
        });
    }

    private boolean isSavedContact(String userId) {
        if (userId == null) return false;
        List<SavedContact> list = contacts.getValue();
        if (list != null) {
            for (SavedContact contact : list) {
                if (userId.equals(contact.userId)) return true;
            }
        }
        return false;
    }

    private void bind(String accountId) {
        if (Objects.equals(owner, accountId)) return;
        if (contactSource != null) contacts.removeSource(contactSource);
        if (directSource != null) conversations.removeSource(directSource);
        contactSource = null;
        directSource = null;
        owner = accountId;
        contacts.setValue(Collections.emptyList());
        conversations.setValue(Collections.emptyList());
        if (owner != null) {
            contactSource = repository.contacts(owner);
            contacts.addSource(contactSource, rows -> {
                contacts.setValue(rows != null ? rows : Collections.emptyList());
                if (found != null) publishState();
            });
            directSource = repository.directConversations(owner);
            conversations.addSource(directSource, rows ->
                    conversations.setValue(rows != null ? rows : Collections.emptyList()));
        }
    }

    private void sessionEnded(Status nextStatus, boolean bumpReset) {
        locked = true;
        generation++;
        reading = false;
        writing = false;
        refreshRequested = false;
        bind(null);
        draftPhone = "";
        filterQuery = "";
        found = null;
        searchMessageRes = R.string.contacts_search_hint;
        openedConversation.setValue(null);
        currentStatus = nextStatus;
        if (bumpReset) resetVersion.setValue(resetVersion.getValue() + 1);
        publishState();
    }

    private interface Operation {
        Runnable run(String account) throws IOException;
    }

    private void submit(boolean write, Operation operation) {
        final int ticket = ++generation;
        final String expected = owner;
        writing = write;
        reading = !write;
        currentStatus = Status.LOADING;
        publishState();
        worker.execute(() -> {
            if (ticket != generation) return;
            try {
                String account = repository.currentAccount();
                if (account == null || (write && expected != null && !account.equals(expected))) {
                    finish(ticket, Status.SIGN_IN, null);
                    return;
                }
                main.execute(() -> {
                    if (ticket == generation) {
                        if (owner != null && !owner.equals(account)) {
                            draftPhone = "";
                            filterQuery = "";
                            found = null;
                            searchMessageRes = R.string.contacts_search_hint;
                        }
                        bind(account);
                    }
                });
                if (ticket != generation) return;
                Runnable apply = operation.run(account);
                Status outcome = account.equals(repository.currentAccount()) ? Status.READY : Status.SIGN_IN;
                finish(ticket, outcome, apply);
            } catch (ContactsDataRepository.Failure failure) {
                finish(ticket, mapFailure(failure.status), null);
            } catch (IOException offline) {
                finish(ticket, Status.OFFLINE, null);
            } catch (RuntimeException storageOrJson) {
                finish(ticket, Status.ERROR, null);
            }
        });
    }

    private static Status mapFailure(int code) {
        switch (code) {
            case 401: return Status.EXPIRED;
            case 429: return Status.LIMITED;
            default: return Status.ERROR;
        }
    }

    private void finish(int ticket, Status result, Runnable apply) {
        main.execute(() -> {
            if (ticket != generation) return;
            reading = false;
            writing = false;
            if (result == Status.SIGN_IN || result == Status.EXPIRED) {
                sessionEnded(result, true);
                if (result == Status.EXPIRED && rejected != null) rejected.run();
                return;
            }
            if (result == Status.READY && apply != null) apply.run();
            currentStatus = result;
            publishState();
            if (refreshRequested && !locked) refresh();
        });
    }

    private void publishState() {
        boolean busy = reading || writing;
        boolean signedIn = !locked && owner != null;
        boolean alreadyAdded = found != null && (isSavedContact(found.userId) || found.isContact);
        state.setValue(new State(currentStatus, busy, signedIn, found, alreadyAdded, searchMessageRes));
    }

    @Override protected void onCleared() {
        generation++;
        bind(null);
    }
}
