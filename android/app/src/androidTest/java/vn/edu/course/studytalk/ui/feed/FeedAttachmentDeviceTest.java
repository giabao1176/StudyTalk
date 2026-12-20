package vn.edu.course.studytalk.ui.feed;

import android.app.Instrumentation;
import android.graphics.Bitmap;
import android.net.Uri;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.MainActivity;

/** Creates a disposable provider document and selects it without using personal files. */
public final class FeedAttachmentDeviceTest {
    private FeedAttachmentDeviceTest() { }
    public static void selectImage(Instrumentation instrumentation, MainActivity activity) throws IOException {
        File dir = new File(activity.getCacheDir(), "feed-files");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create test folder");
        File file = new File(dir, "test-image.png");
        Bitmap bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xff226644);
        try (FileOutputStream output = new FileOutputStream(file)) {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) throw new IOException("Cannot create test image");
        } finally { bitmap.recycle(); }
        Uri uri = FileProvider.getUriForFile(activity, activity.getPackageName() + ".feedfiles", file);
        instrumentation.runOnMainSync(() -> {
            FeedFragment fragment = (FeedFragment) activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
            FeedViewModel model = new ViewModelProvider(fragment).get(FeedViewModel.class);
            model.beginAttachmentSelection();
            model.selectAttachment(uri);
        });
    }
    public static String postId(MainActivity activity, String body) {
        FeedFragment fragment = (FeedFragment) activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        FeedViewModel model = new ViewModelProvider(fragment).get(FeedViewModel.class);
        for (vn.edu.course.studytalk.data.feed.FeedRepository.Post post : model.posts) {
            if (body.equals(post.body)) return post.id;
        }
        return null;
    }
}
