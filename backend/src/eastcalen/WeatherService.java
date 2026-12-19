package eastcalen;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Open-Meteo（APIキー不要）からベルリンとドレスデンの天気を取得し、10分間キャッシュする。 */
public final class WeatherService {

    private record City(String id, String name, double lat, double lon) {
    }

    private static final List<City> CITIES = List.of(
            new City("berlin", "ベルリン", 52.5200, 13.4050),
            new City("dresden", "ドレスデン", 51.0504, 13.7373));

    private static final String BASE = "https://api.open-meteo.com/v1/forecast"
            + "?current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m"
            + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max"
            + "&timezone=Europe%2FBerlin&forecast_days=3";

    private static final Duration TTL = Duration.ofMinutes(10);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private String cached;
    private Instant cachedAt = Instant.EPOCH;

    /** 全都市の天気を JSON で返す。取得に失敗した場合は前回の値があればそれを返す。 */
    public synchronized String get() throws IOException, InterruptedException {
        if (cached != null && Instant.now().isBefore(cachedAt.plus(TTL))) {
            return cached;
        }
        try {
            StringBuilder cities = new StringBuilder();
            for (City c : CITIES) {
                if (!cities.isEmpty()) {
                    cities.append(',');
                }
                cities.append("{\"id\":").append(Json.str(c.id()))
                        .append(",\"name\":").append(Json.str(c.name()))
                        .append(",\"data\":").append(fetch(c)).append('}');
            }
            cachedAt = Instant.now();
            cached = "{\"fetchedAt\":" + Json.str(cachedAt.toString()) + ",\"cities\":[" + cities + "]}";
            return cached;
        } catch (IOException e) {
            if (cached != null) {
                return cached;
            }
            throw e;
        }
    }

    private String fetch(City c) throws IOException, InterruptedException {
        URI uri = URI.create(BASE + "&latitude=" + c.lat() + "&longitude=" + c.lon());
        HttpRequest req = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15)).build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) {
            throw new IOException("天気の取得に失敗しました (HTTP " + res.statusCode() + ")");
        }
        return res.body();
    }
}
