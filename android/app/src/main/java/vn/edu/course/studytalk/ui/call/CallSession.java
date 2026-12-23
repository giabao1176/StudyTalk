package vn.edu.course.studytalk.ui.call;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.webrtc.EglBase;
import org.webrtc.DefaultVideoEncoderFactory;
import org.webrtc.DefaultVideoDecoderFactory;
import org.webrtc.Camera1Enumerator;
import org.webrtc.Camera2Enumerator;
import org.webrtc.CameraEnumerator;
import org.webrtc.CameraVideoCapturer;
import org.webrtc.SurfaceTextureHelper;
import org.webrtc.SurfaceViewRenderer;
import org.webrtc.VideoSource;
import org.webrtc.VideoTrack;
import org.webrtc.RtpReceiver;
import org.webrtc.RtpTransceiver;
import org.webrtc.AudioSource;
import org.webrtc.AudioTrack;
import org.webrtc.DataChannel;
import org.webrtc.IceCandidate;
import org.webrtc.MediaConstraints;
import org.webrtc.MediaStream;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.account.SessionStore;

/** One foreground call. Socket and WebRTC state are serialized on a dedicated worker. */
final class CallSession {
    interface Listener { void onCount(int count); void onConnected(boolean connected); void onError(String code); void onCameraState(boolean enabled, boolean failed); void onVideoAvailable(); }
    private final Context context;
    private final String conversation;
    private final String expectedCallId;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final OkHttpClient http = new OkHttpClient();
    private final Map<String, Peer> peers = new HashMap<>();
    private volatile boolean closed;
    private String token;
    private String callId;
    private String selfId;
    private WebSocket socket;
    private PeerConnectionFactory factory;
    private AudioSource source;
    private AudioTrack audio;
    private EglBase egl;
    private SurfaceViewRenderer localView;
    private SurfaceViewRenderer[] remoteViews;
    private final Map<String, Integer> videoSlots = new HashMap<>();
    private final Map<String, VideoTrack> remoteVideo = new HashMap<>();
    private VideoSource videoSource;
    private VideoTrack video;
    private CameraVideoCapturer capturer;
    private SurfaceTextureHelper textureHelper;
    private boolean cameraRunning;
    private List<PeerConnection.IceServer> iceServers;
    private static boolean initialized;

    CallSession(Context context, String conversation, String expectedCallId, Listener listener) {
        this.context = context.getApplicationContext(); this.conversation = conversation; this.expectedCallId = expectedCallId; this.listener = listener;
    }
    void setVideoViews(SurfaceViewRenderer local, SurfaceViewRenderer[] remote) {
        localView = local; remoteViews = remote;
        synchronized (CallSession.class) {
            if (!initialized) {
                PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions());
                initialized = true;
            }
        }
        egl = EglBase.create();
        local.init(egl.getEglBaseContext(), null); local.setMirror(true);
        for (SurfaceViewRenderer view : remote) view.init(egl.getEglBaseContext(), null);
    }
    private void post(Runnable action) {
        if (closed) return;
        try { worker.execute(() -> { if (!closed) action.run(); }); }
        catch (RejectedExecutionException ignored) { /* session already closed */ }
    }
    void start() { post(() -> {
        try {
            token = new SessionStore(context).read();
            if (token == null) { fail("SESSION"); return; }
            iceServers = loadIceServers();
            synchronized (CallSession.class) {
                if (!initialized) {
                    PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions());
                    initialized = true;
                }
            }
            factory = PeerConnectionFactory.builder()
                    .setVideoEncoderFactory(new DefaultVideoEncoderFactory(egl.getEglBaseContext(), true, true))
                    .setVideoDecoderFactory(new DefaultVideoDecoderFactory(egl.getEglBaseContext()))
                    .createPeerConnectionFactory();
            source = factory.createAudioSource(new MediaConstraints());
            audio = factory.createAudioTrack("studytalk-audio", source);
            videoSource = factory.createVideoSource(false);
            video = factory.createVideoTrack("studytalk-video", videoSource);
            video.setEnabled(false);
            if (localView != null) video.addSink(localView);
            HttpUrl base = HttpUrl.get(context.getString(R.string.account_url));
            HttpUrl url = base.resolve("api/call-signal");
            if (url == null) { fail("NETWORK"); return; }
            Request request = new Request.Builder().url(url).header("Authorization", "Bearer " + token).build();
            socket = http.newWebSocket(request, new WebSocketListener() {
                @Override public void onOpen(@NonNull WebSocket ws, @NonNull Response response) {
                    post(() -> {
                        try {
                            JSONObject join = new JSONObject().put("type", "join").put("conversationId", conversation);
                            if (expectedCallId != null) join.put("callId", expectedCallId);
                            send(join);
                        }
                        catch (JSONException error) { fail("SIGNAL"); }
                    });
                }
                @Override public void onMessage(@NonNull WebSocket ws, @NonNull String text) { post(() -> receive(text)); }
                @Override public void onFailure(@NonNull WebSocket ws, @NonNull Throwable error, Response response) { post(() -> fail("NETWORK")); }
                @Override public void onClosing(@NonNull WebSocket ws, int code, @NonNull String reason) {
                    ws.close(1000, null);
                    post(() -> fail("NETWORK"));
                }
                @Override public void onClosed(@NonNull WebSocket ws, int code, @NonNull String reason) { post(() -> fail("NETWORK")); }
            });
        } catch (Exception | LinkageError error) { android.util.Log.e("StudyTalkCall", "Call initialization failed", error); fail("INIT"); }
    }); }

    private List<PeerConnection.IceServer> loadIceServers() throws Exception {
        HttpUrl url = HttpUrl.get(context.getString(R.string.account_url)).resolve("api/calls/ice");
        if (url == null) throw new java.io.IOException("Missing call configuration");
        Request request = new Request.Builder().url(url).header("Authorization", "Bearer " + token).build();
        okhttp3.Call call = http.newCall(request);
        call.timeout().timeout(15, TimeUnit.SECONDS);
        try (Response response = call.execute()) {
            if (!response.isSuccessful() || response.body() == null) throw new java.io.IOException("Call configuration unavailable");
            java.io.Reader input = response.body().charStream();
            StringBuilder body = new StringBuilder();
            char[] buffer = new char[1024];
            for (int n; (n = input.read(buffer)) != -1;) {
                body.append(buffer, 0, n);
                if (body.length() > 8192) throw new java.io.IOException("Call configuration too large");
            }
            JSONArray entries = new JSONObject(body.toString()).getJSONArray("iceServers");
            if (entries.length() < 1 || entries.length() > 4) throw new java.io.IOException("Invalid ICE configuration");
            ArrayList<PeerConnection.IceServer> servers = new ArrayList<>();
            for (int i = 0; i < entries.length(); i++) {
                JSONObject item = entries.getJSONObject(i);
                JSONArray urls = item.getJSONArray("urls");
                if (urls.length() < 1 || urls.length() > 4) throw new java.io.IOException("Invalid ICE URLs");
                ArrayList<String> address = new ArrayList<>();
                for (int j = 0; j < urls.length(); j++) {
                    String value = urls.getString(j);
                    if (!value.matches("(?i)(stun|stuns|turn|turns):[^\\s]{1,500}")) throw new java.io.IOException("Invalid ICE URL");
                    address.add(value);
                }
                PeerConnection.IceServer.Builder builder = PeerConnection.IceServer.builder(address);
                if (item.has("username") && item.has("credential")) builder.setUsername(item.getString("username")).setPassword(item.getString("credential"));
                servers.add(builder.createIceServer());
            }
            return servers;
        }
    }

    private void send(JSONObject message) {
        try {
            if (token == null || !token.equals(new SessionStore(context).read()) || socket == null || !socket.send(message.toString())) fail("SESSION");
        } catch (Exception error) { fail("SESSION"); }
    }
    private void signal(String to, String kind, String payload) {
        try { send(new JSONObject().put("type", "signal").put("to", to).put("kind", kind).put("payload", payload)); }
        catch (JSONException error) { fail("SIGNAL"); }
    }
    private void receive(String text) {
        try {
            if (!token.equals(new SessionStore(context).read())) { fail("SESSION"); return; }
            JSONObject event = new JSONObject(text);
            switch (event.getString("type")) {
                case "joined":
                    callId = event.getString("id"); selfId = event.getString("selfId");
                    JSONArray ids = event.getJSONArray("participantIds");
                    for (int i = 0; i < ids.length(); i++) {
                        String peer = ids.getString(i);
                        if (!peer.equals(selfId)) createOffer(peer);
                    }
                    count(ids.length());
                    break;
                case "peer.joined":
                    if (event.getString("callId").equals(callId)) count(peers.size() + 2);
                    break;
                case "peer.left":
                    if (event.getString("callId").equals(callId)) {
                        Peer gone = peers.remove(event.getString("userId"));
                        if (gone != null) { removeRemoteVideo(gone.id); gone.close(); }
                        count(peers.size() + 1);
                        reportConnection();
                    }
                    break;
                case "signal":
                    if (!event.getString("callId").equals(callId)) return;
                    String id = event.getString("from"), kind = event.getString("kind"), payload = event.getString("payload");
                    Peer peer = getPeer(id);
                    if (peer == null) return;
                    if (kind.equals("candidate")) {
                        JSONObject data = new JSONObject(payload);
                        IceCandidate candidate = new IceCandidate(data.isNull("mid") ? null : data.getString("mid"), data.getInt("line"), data.getString("sdp"));
                        if (peer.remoteReady) peer.connection.addIceCandidate(candidate); else peer.pending.add(candidate);
                    } else if (kind.equals("offer") || kind.equals("answer")) {
                        SessionDescription.Type type = kind.equals("offer") ? SessionDescription.Type.OFFER : SessionDescription.Type.ANSWER;
                        peer.connection.setRemoteDescription(new Description() {
                            @Override public void onSetSuccess() { post(() -> {
                                if (peers.get(id) != peer) return;
                                peer.remoteReady = true;
                                for (IceCandidate c : peer.pending) peer.connection.addIceCandidate(c);
                                peer.pending.clear();
                                if (type == SessionDescription.Type.OFFER) peer.connection.createAnswer(localDescription(id, peer), new MediaConstraints());
                            }); }
                        }, new SessionDescription(type, payload));
                    }
                    break;
                case "error":
                    String code = event.optString("code", "SIGNAL");
                    if (!"PEER_UNAVAILABLE".equals(code)) fail(code);
                    break;
                default: break;
            }
        } catch (Exception error) { fail("SIGNAL"); }
    }
    private void createOffer(String id) {
        Peer peer = getPeer(id);
        if (peer != null) peer.connection.createOffer(localDescription(id, peer), new MediaConstraints());
    }
    private SdpObserver localDescription(String id, Peer peer) {
        return new Description() {
            @Override public void onCreateSuccess(SessionDescription description) { post(() -> {
                if (peers.get(id) != peer) return;
                peer.connection.setLocalDescription(new Description() {
                    @Override public void onSetSuccess() { post(() -> {
                        if (peers.get(id) == peer) signal(id, description.type == SessionDescription.Type.OFFER ? "offer" : "answer", description.description);
                    }); }
                }, description);
            }); }
        };
    }
    private class Description implements SdpObserver {
        @Override public void onCreateSuccess(SessionDescription value) {}
        @Override public void onSetSuccess() {}
        @Override public void onCreateFailure(String error) { post(() -> fail("MEDIA")); }
        @Override public void onSetFailure(String error) { post(() -> fail("MEDIA")); }
    }
    private Peer getPeer(String id) {
        if (id.equals(selfId)) return null;
        Peer old = peers.get(id);
        if (old != null) return old;
        if (peers.size() >= 3) { fail("FULL"); return null; }
        Peer next = new Peer(id);
        if (next.connection == null) { fail("MEDIA"); return null; }
        peers.put(id, next);
        next.connection.addTrack(audio, Collections.singletonList("studytalk"));
        next.connection.addTrack(video, Collections.singletonList("studytalk"));
        count(peers.size() + 1);
        return next;
    }
    private final class Peer implements PeerConnection.Observer {
        final String id;
        final PeerConnection connection;
        final ArrayList<IceCandidate> pending = new ArrayList<>();
        boolean remoteReady;
        boolean connected;
        Peer(String id) {
            this.id = id;
            connection = factory.createPeerConnection(iceServers, this);
        }
        void close() { connection.close(); connection.dispose(); }
        @Override public void onIceCandidate(IceCandidate ice) { post(() -> {
            if (peers.get(id) != this) return;
            try { signal(id, "candidate", new JSONObject().put("mid", ice.sdpMid).put("line", ice.sdpMLineIndex).put("sdp", ice.sdp).toString()); }
            catch (JSONException error) { fail("SIGNAL"); }
        }); }
        @Override public void onSignalingChange(PeerConnection.SignalingState state) {}
        @Override public void onIceConnectionChange(PeerConnection.IceConnectionState state) { if (state == PeerConnection.IceConnectionState.FAILED) post(() -> fail("MEDIA")); }
        @Override public void onConnectionChange(PeerConnection.PeerConnectionState state) {
            post(() -> {
                if (peers.get(id) != this) return;
                connected = state == PeerConnection.PeerConnectionState.CONNECTED;
                reportConnection();
            });
        }
        @Override public void onIceConnectionReceivingChange(boolean receiving) {}
        @Override public void onIceGatheringChange(PeerConnection.IceGatheringState state) {}
        @Override public void onIceCandidatesRemoved(IceCandidate[] values) {}
        @Override public void onAddTrack(RtpReceiver receiver, MediaStream[] streams) {
            if (receiver.track() instanceof VideoTrack) {
                VideoTrack track = (VideoTrack) receiver.track();
                post(() -> attachRemoteVideo(id, track));
            }
        }
        @Override public void onTrack(RtpTransceiver transceiver) {
            if (transceiver.getReceiver().track() instanceof VideoTrack) {
                VideoTrack track = (VideoTrack) transceiver.getReceiver().track();
                post(() -> attachRemoteVideo(id, track));
            }
        }
        @Override public void onAddStream(MediaStream stream) {}
        @Override public void onRemoveStream(MediaStream stream) {}
        @Override public void onDataChannel(DataChannel channel) {}
        @Override public void onRenegotiationNeeded() {}
    }
    private void attachRemoteVideo(String id, VideoTrack track) {
        if (!peers.containsKey(id) || remoteVideo.containsKey(id) || remoteViews == null) return;
        for (int i = 0; i < remoteViews.length; i++) {
            if (!videoSlots.containsValue(i)) {
                videoSlots.put(id, i); remoteVideo.put(id, track);
                track.addSink(remoteViews[i]);
                main.post(() -> { if (!closed) listener.onVideoAvailable(); });
                break;
            }
        }
    }
    private void removeRemoteVideo(String id) {
        VideoTrack track = remoteVideo.remove(id);
        Integer slot = videoSlots.remove(id);
        if (track != null && slot != null) track.removeSink(remoteViews[slot]);
    }
    void camera(boolean enable) { post(() -> {
        try {
            if (video == null) { main.post(() -> listener.onCameraState(false, true)); return; }
            if (enable && !cameraRunning) {
                if (capturer == null) {
                    CameraEnumerator cameras = Camera2Enumerator.isSupported(context) ? new Camera2Enumerator(context) : new Camera1Enumerator(false);
                    String chosen = null;
                    for (String name : cameras.getDeviceNames()) if (cameras.isFrontFacing(name)) { chosen = name; break; }
                    if (chosen == null && cameras.getDeviceNames().length > 0) chosen = cameras.getDeviceNames()[0];
                    if (chosen == null || (capturer = cameras.createCapturer(chosen, null)) == null) throw new IllegalStateException("No camera");
                    textureHelper = SurfaceTextureHelper.create("StudyTalkCamera", egl.getEglBaseContext());
                    capturer.initialize(textureHelper, context, videoSource.getCapturerObserver());
                }
                capturer.startCapture(640, 480, 15); cameraRunning = true; video.setEnabled(true);
            } else if (!enable && cameraRunning) {
                video.setEnabled(false); capturer.stopCapture(); cameraRunning = false;
                if (localView != null) localView.clearImage();
            }
            boolean running = cameraRunning;
            main.post(() -> { if (!closed) listener.onCameraState(running, false); });
        } catch (Exception error) {
            if (video != null) video.setEnabled(false); cameraRunning = false;
            main.post(() -> { if (!closed) listener.onCameraState(false, true); });
        }
    }); }
    void mute(boolean muted) { post(() -> { if (audio != null) audio.setEnabled(!muted); }); }
    private void reportConnection() {
        boolean connected = false;
        for (Peer peer : peers.values()) connected |= peer.connected;
        boolean value = connected;
        main.post(() -> { if (!closed) listener.onConnected(value); });
    }
    private void count(int count) { main.post(() -> { if (!closed) listener.onCount(Math.min(count, 4)); }); }
    private void fail(String code) { main.post(() -> { if (!closed) listener.onError(code); }); }
    void stop() {
        if (closed) return;
        closed = true;
        worker.execute(() -> {
            if (socket != null) { socket.close(1000, "Leaving"); socket = null; }
            for (String id : new ArrayList<>(remoteVideo.keySet())) removeRemoteVideo(id);
            for (Peer peer : peers.values()) peer.close();
            peers.clear();
            if (cameraRunning && capturer != null) { try { capturer.stopCapture(); } catch (InterruptedException error) { Thread.currentThread().interrupt(); } }
            if (capturer != null) capturer.dispose();
            if (textureHelper != null) textureHelper.dispose();
            if (video != null) { if (localView != null) video.removeSink(localView); video.dispose(); }
            if (videoSource != null) videoSource.dispose();
            if (localView != null) localView.release();
            if (remoteViews != null) for (SurfaceViewRenderer view : remoteViews) view.release();
            if (audio != null) audio.dispose();
            if (source != null) source.dispose();
            if (factory != null) factory.dispose();
            if (egl != null) egl.release();
            http.dispatcher().executorService().shutdown();
            http.connectionPool().evictAll();
        });
        worker.shutdown();
    }
}
