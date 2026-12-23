package vn.edu.course.studytalk.ui.assistant;

import androidx.arch.core.executor.ArchTaskExecutor;
import androidx.arch.core.executor.TaskExecutor;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Collections;

import vn.edu.course.studytalk.data.assistant.AssistantRepository;
import vn.edu.course.studytalk.ui.assistant.AssistantViewModel.State;

import static org.junit.Assert.*;

public class AssistantViewModelTest {
    private final ArrayDeque<Runnable> tasks = new ArrayDeque<>();
    private Fake fake = new Fake();
    private AssistantViewModel model;

    @Before public void setup() {
        ArchTaskExecutor.getInstance().setDelegate(new TaskExecutor() {
            @Override public void executeOnDiskIO(Runnable task) { task.run(); }
            @Override public void postToMainThread(Runnable task) { task.run(); }
            @Override public boolean isMainThread() { return true; }
        });
        model = new AssistantViewModel(() -> fake, tasks::add, Runnable::run);
        model.session(true);
        tasks.remove().run();
    }

    @After public void tearDown() { ArchTaskExecutor.getInstance().setDelegate(null); }

    @Test public void validatesBeforeSendingAndPreventsDuplicateTap() {
        model.send();
        assertEquals(State.INVALID, model.state().getValue());
        model.edit(String.join("", Collections.nCopies(4001, "a")), "quiz");
        model.send();
        assertTrue(tasks.isEmpty());
        model.edit("Tạo câu hỏi về XML", "quiz");
        model.send();
        model.send();
        assertEquals(State.ASKING, model.state().getValue());
        assertEquals(1, tasks.size());
        tasks.remove().run();
        assertEquals("quiz", fake.last.mode);
        assertEquals("", model.draft());
        assertEquals(1, model.rows().size());
        model.clearConfirmed();
        tasks.remove().run();
        assertTrue(model.rows().isEmpty());
        assertTrue(fake.deleted);
    }

    @Test public void retryKeepsDraftAndRequestIdUntilSuccess() {
        fake.error = new IOException();
        model.edit("My notes", "summarize");
        model.send();
        tasks.remove().run();
        assertEquals(State.OFFLINE, model.state().getValue());
        assertEquals("My notes", model.draft());
        String key = fake.last.requestId;
        fake.error = null;
        model.retry();
        tasks.remove().run();
        assertEquals(key, fake.last.requestId);
        assertEquals(State.READY, model.state().getValue());
        assertFalse(model.canRetry());
    }

    @Test public void replayAfterRefreshCannotHideANewerAnswerFromAnotherDevice() {
        fake.error = new IOException();
        model.edit("My notes", "summarize");
        model.send();
        tasks.remove().run();
        String key = fake.last.requestId;
        AssistantRepository.Entry newer = new AssistantRepository.Entry();
        newer.id = 2;
        AssistantRepository.Entry original = new AssistantRepository.Entry();
        original.id = 1;
        fake.history = java.util.Arrays.asList(newer, original);
        fake.error = null;
        model.refresh();
        tasks.remove().run();
        model.send();
        tasks.remove().run();
        assertEquals(key, fake.last.requestId);
        assertEquals(2, model.rows().size());
        assertEquals(2, model.rows().get(0).id);
        assertEquals(1, model.rows().get(1).id);
        assertFalse(model.hasOlder());
    }

    @Test public void oldSessionAndClearedScreenCannotPublish() {
        model.edit("A private draft", "explain");
        model.send();
        Fake old = fake;
        model.session(false);
        assertTrue(old.closed);
        fake = new Fake();
        model.session(true);
        tasks.remove().run();
        assertNull(old.last);
        assertEquals(State.LOADING, model.state().getValue());
        tasks.remove().run();
        assertEquals("", model.draft());
        assertTrue(model.rows().isEmpty());
        model.edit("B", "quiz");
        model.send();
        model.onCleared();
        tasks.remove().run();
        assertTrue(model.rows().isEmpty());
    }

    @Test public void delayedMainCallbackCannotOverwriteTheNewSession() {
        ArrayDeque<Runnable> callbacks = new ArrayDeque<>();
        model = new AssistantViewModel(() -> fake, tasks::add, callbacks::add);
        model.session(true);
        tasks.remove().run();
        callbacks.remove().run();
        model.edit("Account A", "quiz");
        model.send();
        tasks.remove().run();
        model.session(false);
        fake = new Fake();
        model.session(true);
        tasks.remove().run();
        callbacks.removeLast().run();
        model.edit("Account B", "summarize");
        callbacks.remove().run();
        assertEquals("Account B", model.draft());
        assertEquals("summarize", model.mode());
        assertTrue(model.rows().isEmpty());
    }

    @Test public void revokedSessionDropsVisibleHistoryDraftAndPendingAnswer() {
        model.edit("First", "quiz");
        model.send();
        tasks.remove().run();
        assertEquals(1, model.rows().size());
        model.edit("Next", "explain");
        model.send();
        model.session(false);
        tasks.remove().run();
        model.refresh();
        model.send();
        model.retry();
        model.older();
        model.clearConfirmed();
        assertTrue(tasks.isEmpty());
        assertTrue(fake.closed);
        assertTrue(model.rows().isEmpty());
        assertEquals("", model.draft());
        assertNull(model.source());
        assertFalse(model.signedIn());
        assertFalse(model.canRetry());
    }

    @Test public void disabledProviderStillAllowsHistoryButNeverSendsTheDraft() {
        fake.source = "disabled";
        model.refresh();
        tasks.remove().run();
        model.edit("Notes", "quiz");
        model.send();
        assertTrue(tasks.isEmpty());
        assertTrue(model.signedIn());
        assertEquals(State.READY, model.state().getValue());
        assertNull(fake.last);
    }

    @Test public void retryOnProviderChangeOnlyRefreshesUntilExplicitSend() {
        fake.error = new AssistantRepository.SourceChanged(409);
        model.edit("Notes", "quiz");
        model.send();
        tasks.remove().run();
        assertEquals(State.SOURCE_CHANGED, model.state().getValue());
        assertNull(model.source());
        assertEquals("Notes", model.draft());
        model.send();
        assertTrue(tasks.isEmpty());
        fake.error = null;
        fake.last = null;
        fake.source = "openai";
        model.retry();
        tasks.remove().run();
        assertEquals("openai", model.source());
        assertNull(fake.last);
        assertEquals("Notes", model.draft());
        model.send();
        tasks.remove().run();
        assertEquals("Notes", fake.last.question);
    }

    @Test public void timeoutLimitAndExpiredSession() {
        model.edit("Question", "explain");
        fake.error = new AssistantRepository.Failure(504);
        model.send();
        tasks.remove().run();
        assertEquals(State.TIMEOUT, model.state().getValue());
        fake.error = new AssistantRepository.Failure(429);
        model.retry();
        tasks.remove().run();
        assertEquals(State.LIMIT, model.state().getValue());
        fake.error = new AssistantRepository.Failure(401);
        model.retry();
        tasks.remove().run();
        assertEquals(State.EXPIRED, model.state().getValue());
        assertFalse(model.signedIn());
        assertEquals("", model.draft());
    }

    private static class Fake implements AssistantRepository {
        IOException error;
        Question last;
        java.util.List<Entry> history = Collections.emptyList();
        boolean closed;
        boolean deleted;
        String source = "mock";

        @Override public Page history(Long before) {
            Page page = new Page();
            page.items = history;
            page.source = source;
            return page;
        }
        @Override public Entry ask(Question question) throws IOException {
            last = question;
            if (error != null) throw error;
            Entry entry = new Entry();
            entry.id = 1;
            entry.answer = "test";
            return entry;
        }
        @Override public void clear() { deleted = true; }
        @Override public void close() { closed = true; }
    }

    @Test public void reviewIsOnlyADraftAndNeverOverwritesAnotherQuestion() {
        org.junit.Assert.assertFalse(model.reviewDraft("  "));
        org.junit.Assert.assertFalse(model.reviewDraft("x".repeat(4001)));
        org.junit.Assert.assertTrue(model.reviewDraft("Room"));
        org.junit.Assert.assertEquals("quiz", model.mode());
        org.junit.Assert.assertEquals("Room", model.draft());
        org.junit.Assert.assertTrue(tasks.isEmpty());
        org.junit.Assert.assertFalse(model.reviewDraft("Other"));
        org.junit.Assert.assertEquals("Room", model.draft());
        model.session(false);
        org.junit.Assert.assertTrue(model.draft().isEmpty());
        org.junit.Assert.assertFalse(model.reviewDraft("Room"));
    }

    @Test public void cancelledRequestCannotOverwriteTheDraft() {
        model.edit("Local question", "quiz");
        model.send();
        model.cancelQuestion();
        org.junit.Assert.assertEquals(2, tasks.size());
        tasks.remove().run();
        tasks.remove().run();
        org.junit.Assert.assertEquals("Local question", model.draft());
        org.junit.Assert.assertTrue(model.rows().isEmpty());
        org.junit.Assert.assertFalse(model.busy());
    }
}
