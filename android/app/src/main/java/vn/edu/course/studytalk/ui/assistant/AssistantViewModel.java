package vn.edu.course.studytalk.ui.assistant;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.assistant.AssistantRepository;
import vn.edu.course.studytalk.data.assistant.AssistantRepository.Entry;
import vn.edu.course.studytalk.data.assistant.AssistantRepository.Question;
import vn.edu.course.studytalk.data.assistant.AssistantRepository.Page;
import vn.edu.course.studytalk.data.assistant.RestAssistantRepository;
import vn.edu.course.studytalk.data.assistant.PracticePreferences;

public final class AssistantViewModel extends ViewModel {
    enum State {
        SIGNED_OUT(R.string.ai_sign_in), LOADING(R.string.ai_loading), READY(0),
        ASKING(R.string.ai_thinking), CLEARING(R.string.ai_clearing), INVALID(R.string.ai_invalid),
        OFFLINE(R.string.ai_offline), TIMEOUT(R.string.ai_timeout), LIMIT(R.string.ai_limit),
        ERROR(R.string.ai_error), EXPIRED(R.string.ac_expired), BUSY(R.string.ai_busy),
        SOURCE_CHANGED(R.string.ai_source_changed), READING(R.string.ai_reading_txt),
        INVALID_DOCUMENT(R.string.ai_invalid_txt);

        final int message;
        State(int message) { this.message = message; }
    }

    private static final Executor WORKER = Executors.newSingleThreadExecutor();
    private final Supplier<AssistantRepository> factory;
    private final Executor worker;
    private final Executor main;
    private final MutableLiveData<State> state = new MutableLiveData<>(State.SIGNED_OUT);
    private AssistantRepository repository;
    private List<Entry> rows = Collections.emptyList();
    private Long next;
    private boolean olderPage;
    private String draft = "";
    private String mode = "explain";
    private String source;
    private Question request;
    private Runnable retry;
    private Runnable rejected;
    private volatile int generation;
    private String owner;
    private boolean pickingText;
    private PracticePreferences marks;

    // Local preferences only. The server history remains the only source of questions and answers.
    void bindOwner(Context context, String accountId) {
        if (java.util.Objects.equals(owner, accountId)) return;
        if (owner != null && signedIn()) session(false);
        owner = accountId;
        marks = null;
        if (accountId == null) return;
        Context app = context.getApplicationContext();
        worker.execute(() -> {
            PracticePreferences loaded = new PracticePreferences(app, accountId);
            main.execute(() -> {
                if (accountId.equals(owner)) {
                    marks = loaded;
                    state.setValue(state.getValue());
                }
            });
        });
    }

    boolean hasMarks() { return marks != null && signedIn(); }

    int mark(Entry row, String field) {
        return hasMarks() ? marks.get(row, field) : -1;
    }

    void mark(Entry row, String field, int value) {
        if (!hasMarks() || !rows.contains(row)) return;
        marks.set(row, field, value);
    }


    AssistantViewModel(Supplier<AssistantRepository> factory, Executor worker, Executor main) {
        this.factory = factory;
        this.worker = worker;
        this.main = main;
    }

    static ViewModelProvider.Factory factory(Context context, Runnable rejected) {
        Context app = context.getApplicationContext();
        return new ViewModelProvider.Factory() {
            @Override @NonNull public <T extends ViewModel> T create(@NonNull Class<T> type) {
                AssistantViewModel model = new AssistantViewModel(() -> RestAssistantRepository.create(app),
                        WORKER, ContextCompat.getMainExecutor(app));
                model.rejected = rejected;
                return type.cast(model);
            }
        };
    }

    LiveData<State> state() { return state; }
    List<Entry> rows() { return rows; }
    String draft() { return draft; }
    String source() { return source; }
    String mode() { return mode; }
    boolean hasOlder() { return next != null; }
    boolean signedIn() { return repository != null; }
    boolean canRetry() { return retry != null && !busy(); }
    boolean busy() {
        State s = state.getValue();
        return s == State.LOADING || s == State.ASKING || s == State.CLEARING || s == State.READING;
    }

    void session(boolean available) {
        if (!available) {
            discard();
            state.setValue(State.SIGNED_OUT);
        } else if (repository == null) {
            repository = factory.get();
            refresh();
        }
    }

    void edit(String value, String task) {
        if (!signedIn() || busy() || (value.equals(draft) && task.equals(mode))) return;
        draft = value;
        mode = task;
        request = null;
        if (source != null) {
            retry = null;
            if (state.getValue() != State.READY) state.setValue(State.READY);
        }
    }

    // A tab can still be loading its history. Never replace a draft or an in-flight request.
    boolean reviewDraft(String text) {
        State current = state.getValue();
        if (!signedIn() || !draft.isEmpty() || request != null || current == State.READING || current == State.CLEARING
                || current == State.ASKING || text == null || text.trim().isEmpty()
                || text.codePointCount(0, text.length()) > 4000) return false;
        mode = "quiz";
        draft = text;
        return true;
    }

    boolean beginDocument() {
        pickingText = signedIn() && owner != null && !busy();
        return pickingText;
    }

    void document(Context context, android.net.Uri uri) {
        if (!pickingText) return;
        pickingText = false;
        if (uri == null || !signedIn() || busy()) return;
        android.content.ContentResolver resolver = context.getApplicationContext().getContentResolver();
        String original = draft;
        int ticket = ++generation;
        state.setValue(State.READING);
        worker.execute(() -> {
            if (ticket != generation) return;
            try {
                if (!"content".equals(uri.getScheme()) || !"text/plain".equals(resolver.getType(uri))) {
                    throw new IOException("TXT required");
                }
                vn.edu.course.studytalk.data.feed.FeedRepository.AttachmentPayload file =
                        vn.edu.course.studytalk.ui.feed.FeedAttachment.read(resolver, uri);
                if (!"text/plain".equals(file.mime)) throw new IOException("Document type changed");
                String result = LessonText.combine(original, android.util.Base64.decode(file.data, android.util.Base64.NO_WRAP));
                if (result == null) throw new IOException("Invalid text");
                main.execute(() -> {
                    if (ticket != generation) return;
                    draft = result;
                    request = null;
                    retry = null;
                    state.setValue(State.READY);
                });
            } catch (IOException | RuntimeException invalid) {
                fail(ticket, State.INVALID_DOCUMENT, null);
            }
        });
    }

    void refresh() { load(null); }
    void older() { if (next != null) load(next); }
    void retry() { if (canRetry()) retry.run(); }

    private void load(Long cursor) {
        submit(State.LOADING, () -> load(cursor), repo -> {
            Page page = repo.history(cursor);
            return () -> {
                rows = page.items;
                olderPage = cursor != null;
                next = page.nextCursor;
                source = page.source;
            };
        });
    }

    void send() {
        if (!signedIn() || busy() || source == null || source.equals("disabled")) return;
        if (draft.trim().isEmpty() || draft.codePointCount(0, draft.length()) > 4000) {
            state.setValue(State.INVALID);
            return;
        }
        if (request == null) request = new Question(mode, draft.trim(), UUID.randomUUID().toString());
        Question submitted = request;
        submit(State.ASKING, this::send, repo -> {
            Entry answer = repo.ask(submitted);
            return () -> {
                draft = "";
                request = null;
                // A retry can replay a committed answer after a refresh already loaded newer rows.
                if (!rows.isEmpty() && rows.get(0).id >= answer.id) return;
                // Show the new answer immediately. The cursor can reload older rows even after paging.
                List<Entry> updated = new ArrayList<>();
                updated.add(answer);
                if (!olderPage) {
                    for (Entry row : rows) if (row.id < answer.id && updated.size() < 20) updated.add(row);
                }
                if (olderPage || next != null || rows.size() >= 20) next = updated.get(updated.size() - 1).id;
                olderPage = false;
                rows = updated;
            };
        });
    }

    void cancelQuestion() {
        if (!signedIn() || state.getValue() != State.ASKING) return;
        generation++;
        repository.close();
        repository = factory.get();
        source = null;
        // Leave ASKING before refresh, otherwise the normal busy check rejects the new load.
        state.setValue(State.READY);
        // The server may have committed before cancellation. Reconcile and keep the request ID.
        refresh();
    }

    void clearConfirmed() {
        submit(State.CLEARING, null, repo -> {
            repo.clear();
            return () -> {
                if (marks != null) marks.clear();
                rows = Collections.emptyList();
                next = null;
                olderPage = false;
                request = null;
            };
        });
    }

    private interface Task { Runnable perform(AssistantRepository repo) throws IOException; }

    private void submit(State action, Runnable tryAgain, Task task) {
        if (!signedIn() || busy()) return;
        int ticket = ++generation;
        AssistantRepository active = repository;
        retry = null;
        state.setValue(action);
        worker.execute(() -> {
            if (ticket != generation) return;
            try {
                Runnable apply = task.perform(active);
                main.execute(() -> {
                    if (ticket != generation) return;
                    apply.run();
                    state.setValue(State.READY);
                });
            } catch (AssistantRepository.SourceChanged changed) {
                // Reconfirm the provider on screen. Retry must never send a draft to a new provider.
                fail(ticket, State.SOURCE_CHANGED, this::refresh);
            } catch (AssistantRepository.Failure failure) {
                fail(ticket, status(failure.code), tryAgain);
            } catch (SocketTimeoutException timeout) {
                fail(ticket, State.TIMEOUT, tryAgain);
            } catch (IOException offline) {
                fail(ticket, State.OFFLINE, tryAgain);
            } catch (RuntimeException failure) {
                fail(ticket, State.ERROR, tryAgain);
            }
        });
    }

    private static State status(int code) {
        switch (code) {
            case 400: case 413: return State.INVALID;
            case 401: return State.EXPIRED;
            case 409: return State.BUSY;
            case 429: return State.LIMIT;
            case 504: return State.TIMEOUT;
            default: return State.ERROR;
        }
    }

    private void fail(int ticket, State result, Runnable tryAgain) {
        main.execute(() -> {
            if (ticket != generation) return;
            if (result == State.SOURCE_CHANGED) source = null;
            if (result == State.EXPIRED) discard();
            else if (result != State.INVALID) retry = tryAgain;
            state.setValue(result);
            if (result == State.EXPIRED && rejected != null) rejected.run();
        });
    }

    private void discard() {
        generation++;
        pickingText = false;
        owner = null;
        marks = null;
        if (repository != null) repository.close();
        repository = null;
        source = null;
        rows = Collections.emptyList();
        draft = "";
        mode = "explain";
        next = null;
        olderPage = false;
        request = null;
        retry = null;
    }

    @Override protected void onCleared() { discard(); }
}
