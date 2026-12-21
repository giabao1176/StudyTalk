package vn.edu.course.studytalk.data.chat;

import org.junit.Test;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import okhttp3.Request;
import okhttp3.Response;
import static org.junit.Assert.assertEquals;

public class ChatReadRetryTest {
    @Test public void retriesReadAfterConnectionDrops() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            server.setSoTimeout(5000);
            var worker = Executors.newSingleThreadExecutor();
            try {
                var response = worker.submit(() -> {
                    try (Socket first = server.accept()) {
                        first.getInputStream().read();
                    }
                    try (Socket second = server.accept()) {
                        BufferedReader reader = new BufferedReader(new InputStreamReader(second.getInputStream(), StandardCharsets.US_ASCII));
                        while (!reader.readLine().isEmpty()) { }
                        second.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nOK".getBytes(StandardCharsets.US_ASCII));
                    }
                    return true;
                });
                Request request = new Request.Builder().url("http://127.0.0.1:" + server.getLocalPort() + "/history").build();
                try (Response result = ChatRepository.CLIENT.newCall(request).execute()) {
                    assertEquals(200, result.code());
                    assertEquals("OK", result.body().string());
                }
                response.get(5, TimeUnit.SECONDS);
            } finally {
                worker.shutdownNow();
            }
        }
    }
}
