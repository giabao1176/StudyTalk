package vn.edu.course.studytalk.ui.profile;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.SeekBar;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.databinding.FragmentCropBinding;

public final class CropFragment extends ProfileScreen {
    private FragmentCropBinding b;
    private boolean cover;
    private boolean loaded;
    private float[] state;

    public CropFragment() { super(R.layout.fragment_crop); }

    static CropFragment create(Uri uri, boolean cover) {
        CropFragment fragment = new CropFragment();
        Bundle args = new Bundle();
        args.putParcelable("photo", uri);
        args.putBoolean("wide", cover);
        fragment.setArguments(args);
        return fragment;
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        b = FragmentCropBinding.bind(view);
        cover = requireArguments().getBoolean("wide");
        state = saved == null ? null : saved.getFloatArray("position");
        b.cropPreview.onZoom = b.zoom::setProgress;
        b.zoom.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean user) {
                if (user) b.cropPreview.zoom(value);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        b.rotatePhoto.setOnClickListener(v -> b.cropPreview.rotate());
        b.savePhoto.setOnClickListener(v -> save());
        load();
    }

    private void enable(boolean yes) {
        b.savePhoto.setEnabled(yes);
        b.zoom.setEnabled(yes);
        b.rotatePhoto.setEnabled(yes);
        b.cropPreview.setEnabled(yes);
    }

    private void load() {
        loaded = false;
        enable(false);
        ContentResolver resolver = requireContext().getApplicationContext().getContentResolver();
        Uri uri = requireArguments().getParcelable("photo");
        perform(repo -> decode(resolver, uri), bitmap -> {
            b.cropPreview.setPhoto(bitmap, cover, state);
            if (state != null) b.zoom.setProgress(Math.round((state[0] - 1) * 100));
            loaded = true;
            enable(true);
        }, this::load);
    }

    private static Bitmap decode(ContentResolver resolver, Uri uri) throws IOException {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        try (InputStream in = resolver.openInputStream(uri)) { BitmapFactory.decodeStream(in, null, opts); }
        if (opts.outWidth < 1 || opts.outHeight < 1) throw new IOException();
        opts.inSampleSize = 1;
        while (Math.max(opts.outWidth, opts.outHeight) / opts.inSampleSize > 2048) opts.inSampleSize *= 2;
        opts.inJustDecodeBounds = false;
        int orientation;
        try (InputStream in = resolver.openInputStream(uri)) {
            orientation = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException unsupported) { orientation = ExifInterface.ORIENTATION_NORMAL; }
        Bitmap decoded;
        try (InputStream in = resolver.openInputStream(uri)) { decoded = BitmapFactory.decodeStream(in, null, opts); }
        if (decoded == null) throw new IOException();
        Matrix transform = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: transform.setScale(-1, 1); break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL: transform.setScale(1, -1); break;
            case ExifInterface.ORIENTATION_ROTATE_90: transform.setRotate(90); break;
            case ExifInterface.ORIENTATION_ROTATE_180: transform.setRotate(180); break;
            case ExifInterface.ORIENTATION_ROTATE_270: transform.setRotate(270); break;
            case ExifInterface.ORIENTATION_TRANSPOSE: transform.setRotate(90); transform.postScale(-1, 1); break;
            case ExifInterface.ORIENTATION_TRANSVERSE: transform.setRotate(270); transform.postScale(-1, 1); break;
            default: return decoded;
        }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), transform, true);
    }

    private void save() {
        if (!loaded || busy) return;
        enable(false);
        CropCanvas.Encoder encoder = b.cropPreview.snapshot();
        perform(repo -> repo.image(cover, encoder.encode()), this::changed, this::save);
    }

    @Override void failed(int status, Runnable again) {
        enable(loaded);
        error(loaded ? R.string.profile_retry_media : R.string.profile_bad_image, again);
    }

    @Override void display(ProfileRepository.Profile value) { close(); }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        if (loaded) out.putFloatArray("position", b.cropPreview.state());
    }

    @Override public void onDestroyView() { b = null; super.onDestroyView(); }
}
