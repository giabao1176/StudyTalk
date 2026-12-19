package vn.edu.course.studytalk.ui.groups;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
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
import vn.edu.course.studytalk.data.groups.GroupCandidate;
import vn.edu.course.studytalk.data.groups.GroupConversation;
import vn.edu.course.studytalk.data.groups.GroupMembership;
import vn.edu.course.studytalk.data.groups.GroupRealtime;
import vn.edu.course.studytalk.data.groups.GroupsRepository;
import vn.edu.course.studytalk.data.groups.RoomGroupsRepository;
import vn.edu.course.studytalk.ui.account.AccountViewModel;

public final class GroupsViewModel extends ViewModel {
    enum Status {
        LOADING(R.string.groups_loading), READY(0), SIGN_IN(R.string.groups_login),
        EXPIRED(R.string.ac_expired), OFFLINE(R.string.groups_offline),
        REMOVED(R.string.groups_missing), FORBIDDEN(R.string.groups_forbidden),
        LIMITED(R.string.groups_lookup_limited),
        FAILED(R.string.groups_error), CONFLICT(R.string.groups_conflict);

        final int message;
        Status(int message) { this.message = message; }
    }

    private final GroupsRepository repository;
    private final Executor worker;
    private final Executor main;
    private final MutableLiveData<Status> state = new MutableLiveData<>(Status.LOADING);
    private final MediatorLiveData<List<GroupConversation>> groups = new MediatorLiveData<>();
    private final MediatorLiveData<List<GroupMembership>> members = new MediatorLiveData<>();
    private LiveData<List<GroupConversation>> groupSource;
    private LiveData<List<GroupMembership>> memberSource;
    private String owner;
    private String activeId;
    private volatile int generation;
    private int sessionGeneration;
    private String loadingId;
    private boolean reading;
    private boolean writing;
    private boolean locked = true;
    private boolean requested;
    private String requestedId;
    private Runnable rejected;
    private String draftPhone = "";
    private GroupCandidate candidate;
    private boolean searched;
    private boolean added;

    GroupsViewModel(GroupsRepository repository, Executor worker, Executor main) {
        this.repository = repository;
        this.worker = worker;
        this.main = main;
    }

    // List, detail and dialogs share the tab's scope. Replacing the tab drops its transient state.
    static GroupsViewModel from(Fragment screen) {
        return new ViewModelProvider(screen.requireParentFragment(), new ViewModelProvider.Factory() {
            @NonNull @Override public <T extends ViewModel> T create(@NonNull Class<T> type) {
                GroupsViewModel model = new GroupsViewModel(RoomGroupsRepository.create(screen.requireContext()),
                        RoomGroupsRepository.worker(), ContextCompat.getMainExecutor(screen.requireContext()));
                model.rejected = new ViewModelProvider(screen.requireActivity())
                        .get(AccountViewModel.class)::recheckSession;
                return type.cast(model);
            }
        }).get(GroupsViewModel.class);
    }

    LiveData<Status> state() { return state; }
    LiveData<List<GroupConversation>> groups() { return groups; }
    LiveData<List<GroupMembership>> members() { return members; }
    boolean signedIn() { return owner != null; }
    boolean busy() { return state.getValue() == Status.LOADING; }
    boolean isWriting() { return writing; }

    static boolean validName(String name) {
        return name != null && name.codePointCount(0, name.length()) <= 100
                && !name.matches("[\\s\\p{Z}\\uFEFF]*")
                && name.codePoints().noneMatch(Character::isISOControl);
    }

    GroupConversation find(String id) {
        List<GroupConversation> rows = groups.getValue();
        if (rows != null) {
            for (GroupConversation group : rows) if (group.id.equals(id)) return group;
        }
        return null;
    }

    private void bind(String accountId, String id) {
        boolean changed = !Objects.equals(owner, accountId);
        if (changed || !Objects.equals(activeId, id)) {
            resetInvitation();
            if (memberSource != null) members.removeSource(memberSource);
            memberSource = null;
            members.setValue(Collections.emptyList());
            activeId = id;
        }
        if (changed) {
            if (groupSource != null) groups.removeSource(groupSource);
            groupSource = null;
            owner = accountId;
            groups.setValue(Collections.emptyList());
        }
        if (owner != null && groupSource == null) {
            groupSource = repository.groups(owner);
            groups.addSource(groupSource, rows -> {
                boolean wasVisible = activeId != null && find(activeId) != null;
                groups.setValue(rows);
                if (activeId == null || busy()) return;
                if (wasVisible && find(activeId) == null) {
                    resetInvitation();
                    state.setValue(Status.REMOVED);
                } else if (state.getValue() == Status.REMOVED && find(activeId) != null) {
                    state.setValue(Status.READY);
                }
            });
        }
        if (owner != null && id != null && memberSource == null) {
            memberSource = repository.members(owner, id);
            members.addSource(memberSource, members::setValue);
        }
    }

    void refresh(String id) {
        requested = true;
        requestedId = id;
        if (locked || writing || (reading && Objects.equals(loadingId, id))) return;
        submit(id, false, account -> repository.refresh(account, id));
    }

    void session(AccountViewModel.Session session) {
        if (session.allowsData()) {
            if (!locked) return;
            locked = false;
            if (requested) refresh(requestedId);
        } else if (session != AccountViewModel.Session.CHECKING) {
            sessionEnded();
            state.setValue(session == AccountViewModel.Session.REJECTED ? Status.EXPIRED : Status.SIGN_IN);
        }
    }

    void sessionEnded() {
        locked = true;
        sessionGeneration++;
        generation++;
        writing = false;
        reading = false;
        bind(null, null);
    }

    void realtime(GroupRealtime.State update) {
        if (update == GroupRealtime.State.REJECTED) {
            sessionEnded();
            state.setValue(Status.EXPIRED);
        } else if (signedIn() && !busy()) {
            if (update == GroupRealtime.State.DISCONNECTED && state.getValue() == Status.READY) {
                state.setValue(Status.OFFLINE);
            } else if (update == GroupRealtime.State.SYNCED && state.getValue() == Status.OFFLINE) {
                // An offline first visit has no cached roster for the reconnect sweep to discover.
                if (activeId != null && (members.getValue() == null || members.getValue().isEmpty())) {
                    refresh(activeId);
                } else {
                    state.setValue(Status.READY);
                }
            }
        }
    }

    void create(String name, String key) {
        if (signedIn() && !busy() && state.getValue() != Status.OFFLINE && validName(name)) {
            submit(null, true, account -> repository.create(account, name, key));
        }
    }

    void rename(String id, String name) {
        if (canManage(id)) submit(id, true, account -> repository.rename(account, id, name));
    }

    void remove(String id, String userId) {
        if (canManage(id) && !owner.equals(userId)) {
            submit(id, true, account -> repository.remove(account, id, userId));
        }
    }

    // Only the current tab retains the draft across configuration changes. Never put a phone in Room.
    void resetInvitation() {
        draftPhone = "";
        candidate = null;
        searched = false;
        added = false;
    }

    String phone() { return draftPhone; }
    boolean searched() { return searched; }
    boolean added() { return added; }

    void editPhone(String phone) {
        if (busy() || draftPhone.equals(phone)) return;
        resetInvitation();
        draftPhone = phone;
    }

    static boolean validPhone(String value) {
        return value != null && value.matches("0[0-9]{9}");
    }

    GroupCandidate candidate(String id) {
        if (!Objects.equals(activeId, id) || candidate == null || candidate.userId.equals(owner)) return null;
        List<GroupMembership> roster = members.getValue();
        if (roster != null) {
            for (GroupMembership member : roster) if (candidate.userId.equals(member.userId)) return null;
        }
        return candidate;
    }

    void lookup(String id) {
        if (!canManage(id) || !id.equals(activeId) || !validPhone(draftPhone)) return;
        final String phone = draftPhone;
        candidate = null;
        searched = false;
        submitResult(id, true, account -> {
            GroupCandidate match = repository.lookup(account, id, phone);
            return () -> {
                if (phone.equals(draftPhone)) {
                    candidate = match;
                    searched = true;
                }
            };
        });
    }

    void addCandidate(String id) {
        GroupCandidate selected = candidate(id);
        if (!canManage(id) || selected == null) return;
        submitResult(id, true, account -> {
            repository.add(account, id, selected.userId);
            return () -> {
                resetInvitation();
                added = true;
            };
        });
    }

    boolean canManage(String id) {
        GroupConversation group = find(id);
        return group != null && group.canManage() && !busy() && state.getValue() != Status.REMOVED
                && state.getValue() != Status.FORBIDDEN && state.getValue() != Status.OFFLINE
                && state.getValue() != Status.FAILED;
    }

    private interface Operation {
        void run(String account) throws IOException;
    }

    private void submit(String id, boolean write, Operation operation) {
        submitResult(id, write, account -> {
            operation.run(account);
            return null;
        });
    }

    private interface ResultOperation {
        Runnable run(String account) throws IOException;
    }

    private void submitResult(String id, boolean write, ResultOperation operation) {
        final int ticket = ++generation;
        final int login = sessionGeneration;
        final String expected = owner;
        writing = write;
        reading = !write;
        loadingId = id;
        state.setValue(Status.LOADING);
        worker.execute(() -> {
            // A tab change or logout can supersede a queued request before the serial worker starts.
            if (ticket != generation) return;
            try {
                String account = repository.currentAccount();
                if (account == null || (write && !account.equals(expected))) {
                    finish(ticket, Status.SIGN_IN);
                    return;
                }
                // Start observing the account's Room rows before waiting for the HTTP response.
                main.execute(() -> {
                    if (ticket == generation) bind(account, id);
                });
                if (ticket != generation) return;
                Runnable apply = operation.run(account);
                finish(ticket, account.equals(repository.currentAccount()) ? Status.READY : Status.SIGN_IN, apply);
            } catch (GroupsRepository.Failure error) {
                if (error.status == 401) {
                    // Navigation supersedes a roster, but only a session change can supersede its 401.
                    main.execute(() -> {
                        if (login != sessionGeneration) return;
                        sessionEnded();
                        state.setValue(Status.EXPIRED);
                        if (rejected != null) rejected.run();
                    });
                } else {
                    finish(ticket, failure(error.status));
                }
            } catch (IOException offline) {
                finish(ticket, Status.OFFLINE);
            } catch (RuntimeException storageOrResponseError) {
                finish(ticket, Status.FAILED);
            }
        });
    }

    private static Status failure(int code) {
        switch (code) {
            case 403: return Status.FORBIDDEN;
            case 404: return Status.REMOVED;
            case 409: return Status.CONFLICT;
            case 429: return Status.LIMITED;
            default: return Status.FAILED;
        }
    }

    private void finish(int ticket, Status result) {
        finish(ticket, result, null);
    }

    private void finish(int ticket, Status result, Runnable apply) {
        main.execute(() -> {
            if (ticket != generation) return;
            boolean moved = writing && requested && !Objects.equals(loadingId, requestedId);
            writing = false;
            reading = false;
            if (result == Status.SIGN_IN) sessionEnded();
            // Navigation can request a different roster while a write is finishing.
            if (moved && !locked) {
                refresh(requestedId);
                return;
            }
            if (result == Status.REMOVED || result == Status.FORBIDDEN) resetInvitation();
            if (result == Status.READY && apply != null) apply.run();
            state.setValue(result);
        });
    }

    @Override protected void onCleared() {
        sessionGeneration++;
        generation++;
        resetInvitation();
    }
}
