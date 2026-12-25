package com.checkmemo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Runs the client against a small stand-in for Drive that holds one file. */
public class DriveClientTest {
    private ServerSocket server;
    private DriveClient drive;
    private volatile String file, auth, query;
    private volatile int fail;

    @Before
    public void start() throws Exception {
        server = new ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"));
        Thread t = new Thread(() -> {
            while (true) {
                try (Socket c = server.accept()) {
                    answer(c);
                } catch (IOException closed) {
                    if (server.isClosed()) return;
                }
            }
        });
        t.setDaemon(true);
        t.start();
        drive = new DriveClient("http://127.0.0.1:" + server.getLocalPort(), "tok");
    }

    private static String line(Socket c) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int ch; (ch = c.getInputStream().read()) >= 0 && ch != '\n'; ) if (ch != '\r') b.append((char) ch);
        return b.toString();
    }

    private void answer(Socket c) throws IOException {
        String[] first = line(c).split(" ");
        Map<String, String> head = new HashMap<>();
        for (String l; !(l = line(c)).isEmpty(); ) head.put(l.substring(0, l.indexOf(':')).toLowerCase(), l.substring(l.indexOf(':') + 1).trim());
        String body = new String(c.getInputStream().readNBytes(Integer.parseInt(head.getOrDefault("content-length", "0"))), StandardCharsets.UTF_8);
        String method = first[0], path = first[1].split("\\?")[0], out = "{}";
        auth = head.get("authorization");
        int code = 200;
        if (fail != 0) code = fail;
        else if (method.equals("GET") && path.equals("/drive/v3/files")) {
            query = first[1];
            out = file == null ? "{\"files\":[]}" : "{\"files\":[{\"id\":\"f1\"}]}";
        } else if (method.equals("GET") && path.equals("/drive/v3/files/f1") && first[1].endsWith("alt=media")) out = file;
        else if (method.equals("POST") && path.equals("/drive/v3/files") && body.contains("appDataFolder")) {
            file = "";
            out = "{\"id\":\"f1\"}";
        } else if ("PATCH".equals(head.get("x-http-method-override")) && path.equals("/upload/drive/v3/files/f1")) file = body;
        else code = 404;
        byte[] b = out.getBytes(StandardCharsets.UTF_8);
        c.getOutputStream().write(("HTTP/1.1 " + code + " x\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        c.getOutputStream().write(b);
        c.getOutputStream().flush();
    }

    @After
    public void stop() throws Exception {
        server.close();
    }

    @Test
    public void firstUseFindsNothingThenWritesAndReads() throws Exception {
        assertNull(drive.read());
        drive.write("{\"메모\":1}");
        DriveClient next = new DriveClient(drive.base, "tok");
        assertEquals("{\"메모\":1}", next.read());
        next.write("{}");
        assertEquals("{}", file);
        assertEquals("Bearer tok", auth);
        assertTrue(query.contains("spaces=appDataFolder"));
    }

    @Test
    public void fileLeftEmptyByABrokenFirstUploadCountsAsNothing() throws Exception {
        file = "";
        assertNull(drive.read());
    }

    @Test
    public void errorsAreThrown() {
        fail = 500;
        assertThrows(IOException.class, () -> drive.read());
        assertThrows(IOException.class, () -> drive.write("{}"));
    }
}
