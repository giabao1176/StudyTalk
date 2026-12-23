package vn.edu.course.studytalk.ui.call;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.google.android.material.button.MaterialButton;
import org.webrtc.SurfaceViewRenderer;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.common.LoopAppearance;

/** Foreground-only call; leaving this screen ends microphone capture. */
public final class CallActivity extends AppCompatActivity implements CallSession.Listener {
    public static final String CONVERSATION = "conversationId";
    private static final String CALL = "callId";
    private CallSession session;
    private String conversation;
    private TextView status, participants;
    private MaterialButton mute, speaker, camera;
    private boolean cameraEnabled;
    private AudioManager sound;
    private int previousMode;
    private boolean previousSpeaker, muted, speakerEnabled, audioChanged;
    private final ActivityResultLauncher<String> permission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) connect();
                else { Toast.makeText(this, R.string.call_permission, Toast.LENGTH_LONG).show(); finish(); }
            });

    private final ActivityResultLauncher<String> cameraPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted && session != null) session.camera(true);
                else if (!granted) Toast.makeText(this, R.string.call_camera_permission, Toast.LENGTH_LONG).show();
            });
    public static void open(Context context, String conversation) {
        context.startActivity(new Intent(context, CallActivity.class).putExtra(CONVERSATION, conversation));
    }
    public static void join(Context context, String conversation, String callId) {
        context.startActivity(new Intent(context, CallActivity.class).putExtra(CONVERSATION, conversation).putExtra(CALL, callId));
    }
    @Override protected void onCreate(Bundle state) {
        LoopAppearance.restore(this);
        super.onCreate(state);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_call);
        conversation = getIntent().getStringExtra(CONVERSATION);
        if (conversation == null || !conversation.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) { finish(); return; }
        status = findViewById(R.id.call_status);
        participants = findViewById(R.id.call_participants);
        mute = findViewById(R.id.call_mute);
        speaker = findViewById(R.id.call_speaker);
        sound = (AudioManager) getSystemService(AUDIO_SERVICE);
        camera = findViewById(R.id.call_camera);
        camera.setOnClickListener(v -> {
            if (session == null) return;
            if (cameraEnabled) session.camera(false);
            else if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) session.camera(true);
            else cameraPermission.launch(Manifest.permission.CAMERA);
        });
        mute.setOnClickListener(v -> {
            muted = !muted;
            if (session != null) session.mute(muted);
            mute.setText(muted ? R.string.call_unmute : R.string.call_mute);
            mute.setContentDescription(getString(muted ? R.string.call_unmute : R.string.call_mute));
            mute.setIconResource(muted ? R.drawable.ic_call_mic_off : R.drawable.ic_call_mic);
        });
        speaker.setOnClickListener(v -> {
            if (!audioChanged) return;
            speakerEnabled = !speakerEnabled;
            sound.setSpeakerphoneOn(speakerEnabled);
            speaker.setText(speakerEnabled ? R.string.call_speaker_off : R.string.call_speaker_on);
            speaker.setContentDescription(getString(speakerEnabled ? R.string.call_speaker_off : R.string.call_speaker_on));
            speaker.setIconResource(speakerEnabled ? R.drawable.ic_call_speaker : R.drawable.ic_call_speaker_off);
        });
        findViewById(R.id.call_end).setOnClickListener(v -> finish());
        mute.setIconResource(R.drawable.ic_call_mic);
        findViewById(R.id.call_progress).setVisibility(View.VISIBLE);
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) connect();
        else permission.launch(Manifest.permission.RECORD_AUDIO);
    }
    private void connect() {
        if (isFinishing() || session != null) return;
        previousMode = sound.getMode(); previousSpeaker = sound.isSpeakerphoneOn();
        sound.setMode(AudioManager.MODE_IN_COMMUNICATION);
        speakerEnabled = previousSpeaker; audioChanged = true;
        speaker.setText(speakerEnabled ? R.string.call_speaker_off : R.string.call_speaker_on);
        speaker.setContentDescription(getString(speakerEnabled ? R.string.call_speaker_off : R.string.call_speaker_on));
        speaker.setIconResource(speakerEnabled ? R.drawable.ic_call_speaker : R.drawable.ic_call_speaker_off);
        session = new CallSession(this, conversation, getIntent().getStringExtra(CALL), this);
        session.setVideoViews(findViewById(R.id.call_video_local), new SurfaceViewRenderer[]{
                findViewById(R.id.call_video_remote_1), findViewById(R.id.call_video_remote_2), findViewById(R.id.call_video_remote_3)});
        session.start();
    }
    @Override public void onCameraState(boolean enabled, boolean failed) {
        cameraEnabled = enabled;
        camera.setText(enabled ? R.string.call_camera_off : R.string.call_camera_on);
        if (enabled) findViewById(R.id.call_video_grid).setVisibility(View.VISIBLE);
        if (failed) Toast.makeText(this, R.string.call_camera_failed, Toast.LENGTH_LONG).show();
    }
    @Override public void onVideoAvailable() { findViewById(R.id.call_video_grid).setVisibility(View.VISIBLE); }
    @Override public void onCount(int count) {
        findViewById(R.id.call_progress).setVisibility(View.GONE);
        if (count <= 1 || !getString(R.string.call_connected).contentEquals(status.getText())) status.setText(R.string.call_active);
        participants.setText(getString(R.string.call_count, count));
    }
    @Override public void onConnected(boolean connected) { status.setText(connected ? R.string.call_connected : R.string.call_active); }
    @Override public void onError(String code) {
        if (isFinishing()) return;
        Toast.makeText(this, "CALL_FULL".equals(code) ? R.string.call_full : R.string.call_failed, Toast.LENGTH_LONG).show();
        finish();
    }
    @Override protected void onStop() {
        // Calls are deliberately foreground-only in this version, including rotation.
        if (session != null) { session.stop(); session = null; finish(); }
        if (audioChanged) {
            sound.setSpeakerphoneOn(previousSpeaker); sound.setMode(previousMode); audioChanged = false;
        }
        super.onStop();
    }
}
