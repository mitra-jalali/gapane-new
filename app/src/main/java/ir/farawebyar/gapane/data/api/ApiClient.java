
package ir.farawebyar.gapane.data.api;

import android.util.Base64;

import org.json.JSONObject;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class ApiClient {

    public JSONObject request(
            String base,
            String user,
            String pass,
            String method,
            String path,
            JSONObject data
    ) throws Exception {

        HttpURLConnection c =
                (HttpURLConnection) new URL(base + path).openConnection();

        try {
            c.setRequestMethod(method);
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);

            c.setRequestProperty("Authorization",
                    "Basic " + Base64.encodeToString(
                            (user + ":" + pass).getBytes(StandardCharsets.UTF_8),
                            Base64.NO_WRAP
                    ));

            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("Cache-Control", "no-cache");

            if (data != null) {
                c.setDoOutput(true);
                c.setRequestProperty(
                        "Content-Type",
                        "application/json; charset=utf-8"
                );

                try (OutputStream out = c.getOutputStream()) {
                    out.write(data.toString().getBytes(StandardCharsets.UTF_8));
                }
            }

            return readResponse(c);

        } finally {
            c.disconnect();
        }
    }

    // ارسال فایل به وردپرس
    public JSONObject uploadFile(
            String base,
            String user,
            String pass,
            String path,
            File file,
            String mimeType,
            String message
    ) throws Exception {

        if (file == null || !file.exists() || !file.isFile()) {
            throw new Exception("فایل انتخاب‌شده معتبر نیست.");
        }

        if (file.length() > 10L * 1024 * 1024) {
            throw new Exception("حجم فایل نباید بیشتر از ۱۰ مگابایت باشد.");
        }

        String boundary = "GapaneBoundary" + System.currentTimeMillis();

        HttpURLConnection c =
                (HttpURLConnection) new URL(base + path).openConnection();

        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(20000);
            c.setReadTimeout(60000);
            c.setDoOutput(true);

            c.setRequestProperty("Authorization",
                    "Basic " + Base64.encodeToString(
                            (user + ":" + pass).getBytes(StandardCharsets.UTF_8),
                            Base64.NO_WRAP
                    ));

            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty(
                    "Content-Type",
                    "multipart/form-data; boundary=" + boundary
            );

            try (OutputStream out = c.getOutputStream()) {

                // فیلد پیام اختیاری
                if (message != null && !message.trim().isEmpty()) {
                    writeTextField(out, boundary, "message", message);
                }

                // فیلد فایل با نام attachment
                String fileName = file.getName()
                        .replace("\"", "_")
                        .replace("\r", "_")
                        .replace("\n", "_");

                String mime = (mimeType == null || mimeType.isEmpty())
                        ? "application/octet-stream"
                        : mimeType;

                write(out, "--" + boundary + "\r\n");
                write(out,
                        "Content-Disposition: form-data; name=\"attachment\"; filename=\""
                                + fileName + "\"\r\n");
                write(out, "Content-Type: " + mime + "\r\n\r\n");

                try (FileInputStream input = new FileInputStream(file)) {
                    byte[] buffer = new byte[8192];
                    int count;

                    while ((count = input.read(buffer)) != -1) {
                        out.write(buffer, 0, count);
                    }
                }

                write(out, "\r\n");
                write(out, "--" + boundary + "--\r\n");
                out.flush();
            }

            return readResponse(c);

        } finally {
            c.disconnect();
        }
    }

    private void writeTextField(
            OutputStream out,
            String boundary,
            String name,
            String value
    ) throws IOException {

        write(out, "--" + boundary + "\r\n");
        write(out,
                "Content-Disposition: form-data; name=\"" + name + "\"\r\n");
        write(out, "Content-Type: text/plain; charset=UTF-8\r\n\r\n");
        write(out, value);
        write(out, "\r\n");
    }

    private void write(OutputStream out, String value) throws IOException {
        out.write(value.getBytes(StandardCharsets.UTF_8));
    }

    private JSONObject readResponse(HttpURLConnection c) throws Exception {

        int code = c.getResponseCode();

        InputStream stream = code < 400
                ? c.getInputStream()
                : c.getErrorStream();

        String body = "";

        if (stream != null) {
            try (InputStream input = stream;
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {

                byte[] buffer = new byte[4096];
                int n;

                while ((n = input.read(buffer)) != -1) {
                    out.write(buffer, 0, n);
                }

                body = out.toString("UTF-8");
            }
        }

        JSONObject json;

        try {
            json = new JSONObject(body);
        } catch (Exception ex) {
            throw new Exception(
                    "پاسخ سرور JSON معتبر نیست (HTTP " + code + ")."
            );
        }

        if (code >= 400) {
            String message = json.optString("message", "HTTP " + code);
            String apiCode = json.optString("code", "");

            throw new Exception(
                    message + (apiCode.isEmpty() ? "" : " [" + apiCode + "]")
            );
        }

        return json;
    }
}
