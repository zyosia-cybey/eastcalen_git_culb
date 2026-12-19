package eastcalen;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

/** /api/ 以下のエンドポイント。 */
final class ApiHandler implements HttpHandler {

    @FunctionalInterface
    private interface Endpoint {
        /** @param param プレフィックス一致のルートでは残りのパス、完全一致では空文字 */
        void handle(HttpExchange ex, String param) throws IOException, InterruptedException;
    }

    private record Route(String method, String path, boolean prefix, Endpoint endpoint) {
        /** 一致すればパラメータ（残りのパス）を、一致しなければ null を返す。 */
        String match(String reqMethod, String reqPath) {
            if (!method.equals(reqMethod)) {
                return null;
            }
            if (prefix) {
                return reqPath.startsWith(path) ? reqPath.substring(path.length()) : null;
            }
            return reqPath.equals(path) ? "" : null;
        }
    }

    private final App.Settings settings;
    private final ScheduleStore schedules;
    private final PhotoCache photos;
    private final WeatherService weather;
    private final Runnable onShutdown;
    private final List<Route> routes;

    ApiHandler(App.Settings settings, ScheduleStore schedules, PhotoCache photos,
               WeatherService weather, Runnable onShutdown) {
        this.settings = settings;
        this.schedules = schedules;
        this.photos = photos;
        this.weather = weather;
        this.onShutdown = onShutdown;
        this.routes = List.of(
                new Route("GET", "/api/config", false, (ex, p) -> config(ex)),
                new Route("GET", "/api/holidays", false, (ex, p) -> holidays(ex)),
                new Route("GET", "/api/schedules", false, (ex, p) -> listSchedules(ex)),
                new Route("PUT", "/api/schedules/", true, this::saveSchedule),
                new Route("GET", "/api/schedules.csv", false, (ex, p) -> csv(ex)),
                new Route("GET", "/api/landmarks", false, (ex, p) -> Http.json(ex, 200, Landmarks.toJson())),
                new Route("GET", "/api/photos/", true, this::photo),
                new Route("GET", "/api/weather", false, (ex, p) -> weather(ex)),
                new Route("POST", "/api/shutdown", false, (ex, p) -> shutdown(ex)));
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        try (ex) {
            try {
                dispatch(ex);
            } catch (Http.StatusException e) {
                Http.error(ex, e.status, e.getMessage());
            } catch (DateTimeParseException | NumberFormatException e) {
                Http.error(ex, 400, "パラメータが不正です");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                Http.error(ex, 500, "interrupted");
            } catch (RuntimeException e) {
                e.printStackTrace();
                Http.error(ex, 500, String.valueOf(e.getMessage()));
            }
        }
    }

    private void dispatch(HttpExchange ex) throws IOException, InterruptedException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();
        for (Route r : routes) {
            String param = r.match(method, path);
            if (param != null) {
                r.endpoint().handle(ex, param);
                return;
            }
        }
        throw notFound();
    }

    private static Http.StatusException notFound() {
        return new Http.StatusException(404, "not found");
    }

    // ---------------------------------------------------------------- エンドポイント

    private void config(HttpExchange ex) throws IOException {
        Http.json(ex, 200, "{\"firstMonth\":" + Json.str(settings.firstMonth().toString())
                + ",\"lastMonth\":" + Json.str(settings.lastMonth().toString())
                + ",\"closeAt\":" + settings.closeAt().toInstant().toEpochMilli()
                + ",\"maxLength\":" + ScheduleStore.MAX_LENGTH + "}");
    }

    private void holidays(HttpExchange ex) throws IOException {
        String year = Http.query(ex).get("year");
        int y = year != null ? Integer.parseInt(year) : LocalDate.now().getYear();
        Http.json(ex, 200, Json.object(JapaneseHolidays.of(y)));
    }

    private void listSchedules(HttpExchange ex) throws IOException {
        Http.json(ex, 200, Json.object(schedules.in(monthParam(ex, YearMonth.now()))));
    }

    private void saveSchedule(HttpExchange ex, String dateParam) throws IOException {
        LocalDate date = LocalDate.parse(dateParam);
        String text = Http.readBody(ex);
        String saved;
        try {
            saved = schedules.put(date, text);
        } catch (IllegalArgumentException e) {
            throw new Http.StatusException(400, e.getMessage());
        }
        Http.json(ex, 200, "{\"date\":" + Json.str(date.toString()) + ",\"text\":" + Json.str(saved) + "}");
    }

    /** 予定を CSV で出力する。month 未指定（空）なら全件。 */
    private void csv(HttpExchange ex) throws IOException {
        YearMonth month = monthParam(ex, null);
        Map<LocalDate, String> rows = month != null ? schedules.in(month) : schedules.all();
        String fileName = "schedule_" + (month != null ? month : "all") + ".csv";
        ex.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
        Http.send(ex, 200, CsvExport.toCsv(rows).getBytes(StandardCharsets.UTF_8), "text/csv; charset=UTF-8");
    }

    private void photo(HttpExchange ex, String id) throws IOException, InterruptedException {
        Landmarks.Landmark landmark = Landmarks.find(id);
        if (landmark == null) {
            throw notFound();
        }
        byte[] img;
        try {
            img = photos.get(landmark);
        } catch (IOException e) {
            throw new Http.StatusException(502, e.getMessage());
        }
        ex.getResponseHeaders().set("Cache-Control", "max-age=86400");
        Http.send(ex, 200, img, "image/jpeg");
    }

    private void weather(HttpExchange ex) throws IOException, InterruptedException {
        String body;
        try {
            body = weather.get();
        } catch (IOException e) {
            throw new Http.StatusException(502, e.getMessage());
        }
        Http.json(ex, 200, body);
    }

    private void shutdown(HttpExchange ex) throws IOException {
        Http.json(ex, 200, "{\"ok\":true}");
        onShutdown.run();
    }

    // ---------------------------------------------------------------- ユーティリティ

    /** クエリの month（yyyy-MM）を返す。未指定・空なら defaultValue。 */
    private static YearMonth monthParam(HttpExchange ex, YearMonth defaultValue) {
        String month = Http.query(ex).get("month");
        return month == null || month.isBlank() ? defaultValue : YearMonth.parse(month);
    }
}
