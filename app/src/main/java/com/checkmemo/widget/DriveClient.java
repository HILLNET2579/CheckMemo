package com.checkmemo.widget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** One file in the app's own hidden folder of Google Drive. Nothing else in the Drive can be reached. */
final class DriveClient {
    static final String GOOGLE = "https://www.googleapis.com";
    private static final String NAME = "state.json";

    final String base;
    private final String token;
    private String fileId;

    DriveClient(String base, String token) {
        this.base = base;
        this.token = token;
    }

    /** The file's text, or null when there is none yet. */
    String read() throws IOException, JSONException {
        // With two files, made by two devices at the same moment, every device takes the older one
        JSONArray files = new JSONObject(call("GET", "/drive/v3/files?spaces=appDataFolder&orderBy=createdTime&fields=files(id)&q=name%3D%27" + NAME + "%27", null))
                .getJSONArray("files");
        if (files.length() == 0) return null;
        fileId = files.getJSONObject(0).getString("id");
        String text = call("GET", "/drive/v3/files/" + fileId + "?alt=media", null);
        return text.isEmpty() ? null : text;
    }

    /** Replaces the file, after read() has looked for it. */
    void write(String text) throws IOException, JSONException {
        if (fileId == null) {
            JSONObject meta = new JSONObject().put("name", NAME).put("parents", new JSONArray().put("appDataFolder"));
            fileId = new JSONObject(call("POST", "/drive/v3/files?fields=id", meta.toString())).getString("id");
        }
        call("PATCH", "/upload/drive/v3/files/" + fileId + "?uploadType=media", text);
    }

    private String call(String method, String path, String body) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(base + path).openConnection();
        try {
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setRequestProperty("Authorization", "Bearer " + token);
            if (method.equals("PATCH")) c.setRequestProperty("X-HTTP-Method-Override", "PATCH");
            c.setRequestMethod(method.equals("PATCH") ? "POST" : method);
            if (body != null) {
                byte[] b = body.getBytes(StandardCharsets.UTF_8);
                c.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(b.length);
                c.getOutputStream().write(b);
            }
            int code = c.getResponseCode();
            if (code / 100 != 2) throw new IOException("HTTP " + code);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            c.disconnect();
        }
    }
}
