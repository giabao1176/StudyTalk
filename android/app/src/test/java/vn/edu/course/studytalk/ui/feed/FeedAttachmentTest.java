package vn.edu.course.studytalk.ui.feed;

import org.junit.Test;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import vn.edu.course.studytalk.data.feed.FeedRepository;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.fail;

public class FeedAttachmentTest {
    @Test public void inputIsBoundedAndPreserved() throws Exception {
        byte[] small = { 1, 2, 3 };
        assertArrayEquals(small, FeedAttachment.readLimited(new ByteArrayInputStream(small)));
        try {
            FeedAttachment.readLimited(new ByteArrayInputStream(new byte[FeedRepository.MAX_FILE_BYTES + 1]));
            fail("Oversized file must be rejected");
        } catch (IOException expected) { /* bounded */ }
    }
}
