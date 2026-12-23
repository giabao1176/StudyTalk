package vn.edu.course.studytalk.ui.assistant;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class AnswerPresentationTest {
    @Test public void simulationStripsOnlyExactLeadingMarker() {
        assertEquals("One [MOCK] two", AnswerAdapter.displayAnswer("mock", "[MOCK] One [MOCK] two"));
        assertEquals("[MOCK]x", AnswerAdapter.displayAnswer("mock", "[MOCK]x"));
        assertEquals("[MOCK] ", AnswerAdapter.displayAnswer("mock", "[MOCK] "));
    }

    @Test public void historicalProviderDeterminesWhatIsShown() {
        assertEquals("[MOCK] x", AnswerAdapter.displayAnswer("openai", "[MOCK] x"));
        assertEquals("[MOCK] x", AnswerAdapter.displayAnswer(null, "[MOCK] x"));
    }
}
