package eastcalen;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 旧東ドイツ観光名所カレンダーのバックエンド（JDK標準のHTTPサーバー、外部ライブラリなし）。
 *
 * <p>システムプロパティ:
 * app.port（既定 8080）, app.closeTime（自動終了時刻、既定 05:50）,
 * app.firstMonth / app.lastMonth（表示期間、既定 2026-12〜2027-11）
 */
public final class App {

    private static final ZoneId LOCAL = ZoneId.systemDefault();

    private final Path webDir;
    private final ScheduleStore schedules;
    private final Landmarks landmarks;
    private final WeatherService weather = new WeatherService();
    private final YearMonth firstMonth;
    private final YearMonth lastMonth;
    private final ZonedDateTime closeAt;
    private HttpServer server;

    App(Path root) throws IOException {
        this.webDir = root.resolve("backend").resolve("web");
        this.schedules = new ScheduleStore(root.resolve("data").resolve("schedules.tsv"));
        this.landmarks = new Landmarks(root.resolve("data").resolve("photos"));
        this.firstMonth = YearMonth.parse(System.getProperty("app.firstMonth", "2026-12"));
        this.lastMonth = YearMonth.parse(System.getProperty("app.lastMonth", "2027-11"));
        LocalTime closeTime = LocalTime.parse(System.getProperty("app.closeTime", "05:50"));
        ZonedDateTime now = ZonedDateTime.now(LOCAL);
        ZonedDateTime target = now.with(closeTime).withSecond(0).withNano(0);
        if (!target.isAfter(now)) {
            target = target.plusDays(1);
        }
        this.closeAt = target;
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(System.getProperty("app.home", ".")).toAbsolutePath().normalize();
        int port = Integer.getInteger("app.port", 8080);
        App app = new App(root);
        app.start(port);
    }

    void start(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/api/", this::handleApi);
        server.createContext("/", this::handleStatic);
        server.start();

        long delayMs = Duration.between(ZonedDateTime.now(LOCAL), closeAt).toMillis();
        Executors.newSingleThreadScheduledExecutor(r -> Thread.ofPlatform().daemon().unstarted(r))
                .schedule(() -> shutdown("自動終了時刻"), delayMs, TimeUnit.MILLISECONDS);

        landmarks.prefetchInBackground();
        System.out.println("起動しました: http://localhost:" + port + "/  （自動終了: " + closeAt.toLocalDateTime() + "）");
    }

    private void shutdown(String reason) {
        System.out.println("終了します: " + reason);
        Thread.ofPlatform().start(() -> {
            try {
                Thread.sleep(800); // レスポンス送信を待つ
            } catch (InterruptedException ignored) {
                // 続行
            }
            server.stop(0);
            System.exit(0);
        });
    }

    // ---------------------------------------------------------------- API

    private void handleApi(HttpExchange ex) throws IOException {
        try (ex) {
            String path = ex.getRequestURI().getPath();
            String method = ex.getRequestMethod();
            Map<String, String> q = query(ex);

            if (path.equals("/api/config") && method.equals("GET")) {
                json(ex, 200, "{\"firstMonth\":" + Json.str(firstMonth.toString())
                        + ",\"lastMonth\":" + Json.str(lastMonth.toString())
                        + ",\"closeAt\":" + closeAt.toInstant().toEpochMilli()
                        + ",\"maxLength\":" + ScheduleStore.MAX_LENGTH + "}");
            } else if (path.equals("/api/holidays") && method.equals("GET")) {
                int year = Integer.parseInt(q.getOrDefault("year", String.valueOf(LocalDate.now().getYear())));
                StringBuilder sb = new StringBuilder("{");
                JapaneseHolidays.of(year).forEach((d, name) -> {
                    if (sb.length() > 1) {
                        sb.append(',');
                    }
                    sb.append(Json.str(d.toString())).append(':').append(Json.str(name));
                });
                json(ex, 200, sb.append('}').toString());
            } else if (path.equals("/api/schedules") && method.equals("GET")) {
                YearMonth ym = YearMonth.parse(q.getOrDefault("month", YearMonth.now().toString()));
                StringBuilder sb = new StringBuilder("{");
                schedules.between(ym.atDay(1), ym.atEndOfMonth()).forEach((d, t) -> {
                    if (sb.length() > 1) {
                        sb.append(',');
                    }
                    sb.append(Json.str(d.toString())).append(':').append(Json.str(t));
                });
                json(ex, 200, sb.append('}').toString());
            } else if (path.startsWith("/api/schedules/") && method.equals("PUT")) {
                LocalDate date = LocalDate.parse(path.substring("/api/schedules/".length()));
                try {
                    String text = new String(readBody(ex.getRequestBody()), StandardCharsets.UTF_8);
                    schedules.put(date, text);
                    String saved = ScheduleStore.normalize(text);
                    json(ex, 200, "{\"date\":" + Json.str(date.toString()) + ",\"text\":" + Json.str(saved) + "}");
                } catch (IllegalArgumentException e) {
                    json(ex, 400, "{\"error\":" + Json.str(e.getMessage()) + "}");
                }
            } else if (path.equals("/api/schedules.csv") && method.equals("GET")) {
                csv(ex, q.get("month"));
            } else if (path.equals("/api/landmarks") && method.equals("GET")) {
                json(ex, 200, landmarks.toJson());
            } else if (path.startsWith("/api/photos/") && method.equals("GET")) {
                Landmarks.Landmark l = Landmarks.find(path.substring("/api/photos/".length()));
                if (l == null) {
                    json(ex, 404, "{\"error\":\"not found\"}");
                    return;
                }
                try {
                    byte[] img = landmarks.photo(l);
                    ex.getResponseHeaders().set("Content-Type", "image/jpeg");
                    ex.getResponseHeaders().set("Cache-Control", "max-age=86400");
                    send(ex, 200, img);
                } catch (IOException e) {
                    json(ex, 502, "{\"error\":" + Json.str(e.getMessage()) + "}");
                }
            } else if (path.equals("/api/weather") && method.equals("GET")) {
                try {
                    json(ex, 200, weather.get());
                } catch (IOException e) {
                    json(ex, 502, "{\"error\":" + Json.str(e.getMessage()) + "}");
                }
            } else if (path.equals("/api/shutdown") && method.equals("POST")) {
                json(ex, 200, "{\"ok\":true}");
                shutdown("終了ボタン");
            } else {
                json(ex, 404, "{\"error\":\"not found\"}");
            }
        } catch (DateTimeParseException | NumberFormatException e) {
            json(ex, 400, "{\"error\":\"パラメータが不正です\"}");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            json(ex, 500, "{\"error\":\"interrupted\"}");
        } catch (RuntimeException e) {
            e.printStackTrace();
            json(ex, 500, "{\"error\":" + Json.str(String.valueOf(e.getMessage())) + "}");
        }
    }

    /** 予定をCSV（Excelで開けるようBOM付きUTF-8）で出力する。month未指定なら全件。 */
    private void csv(HttpExchange ex, String month) throws IOException {
        Map<LocalDate, String> rows;
        String fileName;
        if (month != null && !month.isBlank()) {
            YearMonth ym = YearMonth.parse(month);
            rows = schedules.between(ym.atDay(1), ym.atEndOfMonth());
            fileName = "schedule_" + ym + ".csv";
        } else {
            rows = schedules.all();
            fileName = "schedule_all.csv";
        }
        Map<Integer, Map<LocalDate, String>> holidayCache = new HashMap<>();
        StringBuilder sb = new StringBuilder("﻿日付,曜日,祝日,予定\r\n");
        rows.forEach((d, t) -> {
            String holiday = holidayCache.computeIfAbsent(d.getYear(), JapaneseHolidays::of).getOrDefault(d, "");
            sb.append(d).append(',')
                    .append(d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.JAPANESE)).append(',')
                    .append(csvField(holiday)).append(',')
                    .append(csvField(t)).append("\r\n");
        });
        ex.getResponseHeaders().set("Content-Type", "text/csv; charset=UTF-8");
        ex.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
        send(ex, 200, sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String csvField(String s) {
        if (s.contains(",") || s.contains("\"")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    // ---------------------------------------------------------------- 静的ファイル（Reactのビルド結果）

    private void handleStatic(HttpExchange ex) throws IOException {
        try (ex) {
            String p = URLDecoder.decode(ex.getRequestURI().getPath(), StandardCharsets.UTF_8);
            Path file = webDir.resolve(p.substring(1)).normalize();
            if (!file.startsWith(webDir) || !Files.isRegularFile(file)) {
                file = webDir.resolve("index.html");
            }
            if (!Files.isRegularFile(file)) {
                send(ex, 503, "フロントエンドが未ビルドです。build.ps1 を実行してください。"
                        .getBytes(StandardCharsets.UTF_8), "text/plain; charset=UTF-8");
                return;
            }
            send(ex, 200, Files.readAllBytes(file), contentType(file.getFileName().toString()));
        }
    }

    private static String contentType(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.endsWith(".html")) return "text/html; charset=UTF-8";
        if (n.endsWith(".js")) return "text/javascript; charset=UTF-8";
        if (n.endsWith(".css")) return "text/css; charset=UTF-8";
        if (n.endsWith(".svg")) return "image/svg+xml";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".ico")) return "image/x-icon";
        if (n.endsWith(".json")) return "application/json";
        return "application/octet-stream";
    }

    // ---------------------------------------------------------------- ユーティリティ

    private static Map<String, String> query(HttpExchange ex) {
        Map<String, String> m = new HashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null) {
            return m;
        }
        for (String kv : raw.split("&")) {
            int i = kv.indexOf('=');
            if (i > 0) {
                m.put(URLDecoder.decode(kv.substring(0, i), StandardCharsets.UTF_8),
                        URLDecoder.decode(kv.substring(i + 1), StandardCharsets.UTF_8));
            }
        }
        return m;
    }

    private static byte[] readBody(InputStream in) throws IOException {
        byte[] b = in.readNBytes(4096);
        if (in.read() != -1) {
            throw new IllegalArgumentException("入力が長すぎます");
        }
        return b;
    }

    private static void json(HttpExchange ex, int status, String body) throws IOException {
        send(ex, status, body.getBytes(StandardCharsets.UTF_8), "application/json; charset=UTF-8");
    }

    private static void send(HttpExchange ex, int status, byte[] body, String type) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        send(ex, status, body);
    }

    private static void send(HttpExchange ex, int status, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Cache-Control",
                ex.getResponseHeaders().getFirst("Cache-Control") != null
                        ? ex.getResponseHeaders().getFirst("Cache-Control") : "no-store");
        ex.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        if (body.length > 0) {
            try (OutputStream os = ex.getResponseBody()) {
                os.write(body);
            }
        }
    }

}
