package vn.edu.course.studytalk.ui.assistant;

import org.junit.Test;
import static org.junit.Assert.*;

import vn.edu.course.studytalk.data.assistant.AssistantRepository.Entry;

public class ReviewTest {
    @Test public void formatsTextWithoutInterpretingHtml() {
        AnswerFormat result = new AnswerFormat("# A\n- B\n<script>1</script>\n```java\n  int x;\n```");
        assertEquals(AnswerFormat.Type.HEADING, result.blocks.get(0).type);
        assertEquals(AnswerFormat.Type.BULLET, result.blocks.get(1).type);
        assertEquals("<script>1</script>", result.blocks.get(2).text);
        assertEquals("  int x;", result.code);
    }

    @Test public void extractsCodeWithoutLosingSpacesOrUnclosedFence() {
        assertEquals("a\n\n  b", new AnswerFormat("```\na\n```\nbody\n```\n  b").code);
        assertTrue(new AnswerFormat("~~not a fence").code.isEmpty());
        assertTrue(new AnswerFormat("```\n```").code.isEmpty());
    }

    @Test public void sampleOnlyForMockRoomLesson() {
        Entry row = new Entry();
        row.source = "mock";
        row.question = "Ôn ROOM trong Android";
        assertTrue(RoomPractice.available(row));
        row.source = "openai";
        assertFalse(RoomPractice.available(row));
        row.source = "mock";
        row.question = "classroom";
        assertFalse(RoomPractice.available(row));
    }

    @Test public void quizRejectsDuplicateOrInvalidAnswers() {
        RoomPractice quiz = new RoomPractice();
        quiz.next();
        quiz.answer(-1);
        quiz.answer(3);
        assertEquals(-1, quiz.choice());
        quiz.answer(0);
        quiz.answer(0);
        assertEquals(1, quiz.score());
        quiz.next();
        quiz.answer(0);
        quiz.answer(2);
        assertEquals(1, quiz.score());
        assertEquals(0, quiz.choice());
        RoomPractice restored = new RoomPractice();
        restored.restore(quiz.snapshot());
        restored.next();
        restored.answer(1);
        restored.next();
        assertTrue(restored.complete());
        restored.answer(1);
        assertEquals(2, restored.score());
        restored.next();
        assertTrue(restored.complete());
    }

    @Test public void invalidRestorationCannotForgeScore() {
        RoomPractice quiz = new RoomPractice();
        quiz.restore(new int[]{1, 3, -1});
        assertEquals(0, quiz.score());
        quiz.restore(new int[]{5, 5, 6});
        assertEquals(0, quiz.index());
    }

    @Test public void lessonMustBeCompleteValidText() throws Exception {
        assertEquals("question\n\nÔn tập", LessonText.combine("question",
                "\ufeffÔn tập".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        assertNull(LessonText.combine("", "%PDF-1.3".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        assertNull(LessonText.combine("", new byte[]{65, 0}));
        assertNull(LessonText.combine("x".repeat(3998), new byte[]{65}));
        String emoji = "😀".repeat(4000);
        assertEquals(emoji, LessonText.combine("", emoji.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test(expected = java.nio.charset.CharacterCodingException.class)
    public void malformedUtf8IsRefused() throws Exception {
        LessonText.combine("", new byte[]{(byte) 0xc3, 0x28});
    }
}
