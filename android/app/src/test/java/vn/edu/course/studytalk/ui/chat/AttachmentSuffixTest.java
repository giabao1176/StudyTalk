package vn.edu.course.studytalk.ui.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.io.IOException;
import org.junit.Test;

public class AttachmentSuffixTest {
    @Test public void supportedTypesKeepTheirFileExtensions() throws IOException {
        assertEquals(".png", ChatViewModel.attachmentSuffix("image/png"));
        assertEquals(".jpg", ChatViewModel.attachmentSuffix("image/jpeg"));
        assertEquals(".webp", ChatViewModel.attachmentSuffix("image/webp"));
        assertEquals(".pdf", ChatViewModel.attachmentSuffix("application/pdf"));
        assertEquals(".txt", ChatViewModel.attachmentSuffix("text/plain"));
    }

    @Test public void unsupportedTypesAreRejected() {
        assertThrows(IOException.class, () -> ChatViewModel.attachmentSuffix(null));
        assertThrows(IOException.class, () -> ChatViewModel.attachmentSuffix("application/octet-stream"));
    }
}
