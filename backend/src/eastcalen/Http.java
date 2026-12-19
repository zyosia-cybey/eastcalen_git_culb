package eastcalen;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** HttpExchange まわりの小さなヘルパー群。 */
final class Http {

    /** リクエストボディの上限（予定30文字には十分な大きさ）。 */
    private static final int MAX_BODY_BYTES = 4096;

    private Http() {
    }

    /** ハンドラーから投げると、そのステータスとメッセージで JSON エラーを返す。 */
    static final class StatusException extends RuntimeException {
        final int status;

        StatusException(int status, String message) {
            super(message);
            this.status = status;
        }
    }

    static Map<String, String> query(HttpExchange ex) {
        Map<String, String> m = new HashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null) {
            return m;
        }
        for (String kv : raw.split("&")) {
            int i = kv.indexOf('=');
            if (i > 0) {
                m.put(decode(kv.substring(0, i)), decode(kv.substring(i + 1)));
            }
        }
        return m;
    }

    static String decode(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }

    static String readBody(HttpExchange ex) throws IOException {
        InputStream in = ex.getRequestBody();
        byte[] b = in.readNBytes(MAX_BODY_BYTES);
        if (in.read() != -1) {
            throw new StatusException(400, "入力が長すぎます");
        }
        return new String(b, StandardCharsets.UTF_8);
    }

    static void json(HttpExchange ex, int status, String body) throws IOException {
        send(ex, status, body.getBytes(StandardCharsets.UTF_8), "application/json; charset=UTF-8");
    }

    static void error(HttpExchange ex, int status, String message) throws IOException {
        json(ex, status, "{\"error\":" + Json.str(message) + "}");
    }

    static void send(HttpExchange ex, int status, byte[] body, String contentType) throws IOException {
        ex.getResponseHeaders().set("Content-Type", contentType);
        // 個別に指定がなければキャッシュさせない
        if (!ex.getResponseHeaders().containsKey("Cache-Control")) {
            ex.getResponseHeaders().set("Cache-Control", "no-store");
        }
        ex.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        if (body.length > 0) {
            try (OutputStream os = ex.getResponseBody()) {
                os.write(body);
            }
        }
    }
}
