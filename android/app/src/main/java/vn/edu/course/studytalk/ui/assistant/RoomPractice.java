package vn.edu.course.studytalk.ui.assistant;

import java.util.regex.Pattern;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.assistant.AssistantRepository.Entry;

/** A fixed, labelled mock exercise. Never interpret provider text as an answer key. */
final class RoomPractice {
    private static final Pattern TOPIC = Pattern.compile("(?i)\\broom\\b");

    static final class Question {
        final int prompt, explanation, correct;
        final int[] options;
        Question(int prompt, int explanation, int correct, int... options) {
            this.prompt = prompt;
            this.explanation = explanation;
            this.correct = correct;
            this.options = options;
        }
    }

    private static final Question[] QUESTIONS = {
        new Question(R.string.ai_room_q1, R.string.ai_room_e1, 0,
                R.string.ai_room_a1, R.string.ai_room_b1, R.string.ai_room_c1),
        new Question(R.string.ai_room_q2, R.string.ai_room_e2, 2,
                R.string.ai_room_a2, R.string.ai_room_b2, R.string.ai_room_c2),
        new Question(R.string.ai_room_q3, R.string.ai_room_e3, 1,
                R.string.ai_room_a3, R.string.ai_room_b3, R.string.ai_room_c3)
    };

    static boolean available(Entry row) {
        return "mock".equals(row.source) && TOPIC.matcher(row.question).find();
    }

    private int index;
    private int score;
    private int choice = -1;

    static int count() { return QUESTIONS.length; }
    int index() { return index; }
    int score() { return score; }
    int choice() { return choice; }
    boolean complete() { return index == count(); }
    Question current() { return QUESTIONS[index]; }

    void answer(int option) {
        if (complete() || choice >= 0 || option < 0 || option >= current().options.length) return;
        choice = option;
        if (option == current().correct) score++;
    }

    void next() {
        if (complete() || choice < 0) return;
        index++;
        choice = -1;
    }

    int[] snapshot() { return new int[]{index, score, choice}; }

    void restore(int[] saved) {
        if (saved == null || saved.length != 3 || saved[0] < 0 || saved[0] > count()
                || saved[1] < 0 || saved[1] > count() || saved[2] < -1 || saved[2] >= 3
                || (saved[0] == count() && saved[2] != -1)
                || saved[1] > saved[0] + (saved[2] >= 0 ? 1 : 0)) return;
        index = saved[0];
        score = saved[1];
        choice = saved[2];
    }
}
