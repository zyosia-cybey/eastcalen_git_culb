package eastcalen;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

/** React のビルド結果（backend/web）を配信する。見つからないパスは index.html を返す。 */
final class StaticFiles implements HttpHandler {

    private static final Map<String, String> TYPES = Map.of(
            "html", "text/html; charset=UTF-8",
            "js", "text/javascript; charset=UTF-8",
            "css", "text/css; charset=UTF-8",
            "svg", "image/svg+xml",
            "png", "image/png",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "ico", "image/x-icon",
            "json", "application/json");

    private final Path webDir;

    StaticFiles(Path webDir) {
        this.webDir = webDir;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        try (ex) {
            String path = Http.decode(ex.getRequestURI().getPath());
            Path file = webDir.resolve(path.substring(1)).normalize();
            if (!file.startsWith(webDir) || !Files.isRegularFile(file)) {
                file = webDir.resolve("index.html");
            }
            if (!Files.isRegularFile(file)) {
                Http.send(ex, 503, "フロントエンドが未ビルドです。build.ps1 を実行してください。"
                        .getBytes(StandardCharsets.UTF_8), "text/plain; charset=UTF-8");
                return;
            }
            Http.send(ex, 200, Files.readAllBytes(file), contentType(file.getFileName().toString()));
        }
    }

    private static String contentType(String name) {
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        return TYPES.getOrDefault(ext, "application/octet-stream");
    }
}
