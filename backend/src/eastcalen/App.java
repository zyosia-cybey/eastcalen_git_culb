package eastcalen;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 旧東ドイツ観光名所カレンダーのバックエンド（JDK標準のHTTPサーバー、外部ライブラリなし）。
 *
 * <p>システムプロパティ:
 * app.home（データ等の基準フォルダ、既定はカレントフォルダ）, app.port（既定 8080）,
 * app.closeTime（自動終了時刻、既定 05:50）,
 * app.firstMonth / app.lastMonth（表示期間、既定 2026-12〜2027-11）
 */
public final class App {

    private static final ZoneId LOCAL = ZoneId.systemDefault();
    /** 終了前に最後のレスポンスを送り切るための待ち時間。 */
    private static final long SHUTDOWN_GRACE_MS = 800;

    /** 画面に渡す設定値。 */
    record Settings(YearMonth firstMonth, YearMonth lastMonth, ZonedDateTime closeAt) {

        static Settings fromSystemProperties() {
            return new Settings(
                    YearMonth.parse(System.getProperty("app.firstMonth", "2026-12")),
                    YearMonth.parse(System.getProperty("app.lastMonth", "2027-11")),
                    nextOccurrence(LocalTime.parse(System.getProperty("app.closeTime", "05:50"))));
        }

        /** 次に来る指定時刻（今日の時刻を過ぎていれば翌日）。 */
        static ZonedDateTime nextOccurrence(LocalTime time) {
            ZonedDateTime now = ZonedDateTime.now(LOCAL);
            ZonedDateTime target = now.with(time).withSecond(0).withNano(0);
            return target.isAfter(now) ? target : target.plusDays(1);
        }
    }

    private final Settings settings;
    private final PhotoCache photos;
    private final HttpServer server;

    App(Path root, int port, Settings settings) throws IOException {
        this.settings = settings;
        Path data = root.resolve("data");
        this.photos = new PhotoCache(data.resolve("photos"));
        ScheduleStore schedules = new ScheduleStore(data.resolve("schedules.tsv"));

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/api/", new ApiHandler(settings, schedules, photos, new WeatherService(),
                () -> shutdown("終了ボタン")));
        server.createContext("/", new StaticFiles(root.resolve("backend").resolve("web")));
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(System.getProperty("app.home", ".")).toAbsolutePath().normalize();
        int port = Integer.getInteger("app.port", 8080);
        new App(root, port, Settings.fromSystemProperties()).start();
    }

    void start() {
        server.start();
        scheduleAutoClose();
        photos.prefetchInBackground();
        System.out.println("起動しました: http://localhost:" + server.getAddress().getPort()
                + "/  （自動終了: " + settings.closeAt().toLocalDateTime() + "）");
    }

    private void scheduleAutoClose() {
        long delayMs = Duration.between(ZonedDateTime.now(LOCAL), settings.closeAt()).toMillis();
        Executors.newSingleThreadScheduledExecutor(r -> Thread.ofPlatform().daemon().unstarted(r))
                .schedule(() -> shutdown("自動終了時刻"), delayMs, TimeUnit.MILLISECONDS);
    }

    private void shutdown(String reason) {
        System.out.println("終了します: " + reason);
        Thread.ofPlatform().start(() -> {
            try {
                Thread.sleep(SHUTDOWN_GRACE_MS);
            } catch (InterruptedException ignored) {
                // そのまま終了する
            }
            server.stop(0);
            System.exit(0);
        });
    }
}
