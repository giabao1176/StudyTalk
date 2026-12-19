package vn.edu.course.studytalk.data.assistant;

import java.io.IOException;
import java.util.List;

/** One repository belongs to one assistant screen and a single Account session. */
public interface AssistantRepository {
    final class Question {
        public final String mode;
        public final String question;
        public final String requestId;

        public Question(String mode, String question, String requestId) {
            this.mode = mode;
            this.question = question;
            this.requestId = requestId;
        }
    }

    final class Entry {
        public long id;
        public long createdAt;
        public String mode;
        public String question;
        public String answer;
        public String source;
    }

    final class Page {
        public String source;
        public List<Entry> items;
        public Long nextCursor;
    }

    class Failure extends IOException {
        public final int code;
        public Failure(int code) { this.code = code; }
    }

    final class SourceChanged extends Failure {
        public SourceChanged(int code) { super(code); }
    }

    Page history(Long before) throws IOException;
    Entry ask(Question question) throws IOException;
    void clear() throws IOException;
    void close();
}
