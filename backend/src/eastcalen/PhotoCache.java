package eastcalen;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;

/** 名所の写真を Wikimedia Commons から取得し、再圧縮して data/photos にキャッシュする。 */
public final class PhotoCache {

    private static final String USER_AGENT = "EastGermanyCalendar/1.0 (personal desktop app)";
    private static final float JPEG_QUALITY = 0.75f;
    /** Wikimedia の制限対策として、先読み時は取得ごとに間隔をあける。 */
    private static final long PREFETCH_INTERVAL_MS = 1500;
    private static final long PREFETCH_RETRY_WAIT_MS = 5000;

    private final Path cacheDir;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public PhotoCache(Path cacheDir) throws IOException {
        this.cacheDir = cacheDir;
        Files.createDirectories(cacheDir);
    }

    private Path cacheFile(Landmarks.Landmark l) {
        return cacheDir.resolve(l.id() + ".jpg");
    }

    /** キャッシュ済みの写真を返す。無ければ Wikimedia から取得して保存する。 */
    public synchronized byte[] get(Landmarks.Landmark l) throws IOException, InterruptedException {
        Path f = cacheFile(l);
        if (Files.exists(f) && Files.size(f) > 0) {
            return Files.readAllBytes(f);
        }
        byte[] data = compress(download(l.imageUrl()));
        Path tmp = cacheDir.resolve(l.id() + ".tmp");
        Files.write(tmp, data);
        Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
        return data;
    }

    private byte[] download(String url) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", USER_AGENT)
                .build();
        HttpResponse<byte[]> res = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
        String type = res.headers().firstValue("Content-Type").orElse("");
        if (res.statusCode() != 200 || !type.startsWith("image/")) {
            throw new IOException("写真の取得に失敗しました (HTTP " + res.statusCode() + ")");
        }
        return res.body();
    }

    /** 起動時に未取得の写真を間隔をあけて順に取得する。 */
    public void prefetchInBackground() {
        Thread.ofVirtual().start(() -> {
            try {
                for (Landmarks.Landmark l : Landmarks.ALL) {
                    if (Files.exists(cacheFile(l))) {
                        continue;
                    }
                    try {
                        get(l);
                        Thread.sleep(PREFETCH_INTERVAL_MS);
                    } catch (IOException | RuntimeException e) {
                        System.err.println("[photo] " + l.id() + ": " + e.getMessage());
                        Thread.sleep(PREFETCH_RETRY_WAIT_MS);
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }

    /** 画面表示に十分な画質で JPEG を再圧縮する。小さくならなければ元のまま返す。 */
    public static byte[] compress(byte[] jpeg) {
        try {
            BufferedImage src = ImageIO.read(new ByteArrayInputStream(jpeg));
            if (src == null) {
                return jpeg;
            }
            BufferedImage rgb = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
            rgb.createGraphics().drawImage(src, 0, 0, null);
            ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(JPEG_QUALITY);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
                writer.setOutput(ios);
                writer.write(null, new IIOImage(rgb, null, null), param);
            } finally {
                writer.dispose();
            }
            return out.size() < jpeg.length ? out.toByteArray() : jpeg;
        } catch (IOException | RuntimeException e) {
            return jpeg;
        }
    }

    /** キャッシュ済みの写真をまとめて再圧縮する（java -cp backend/out eastcalen.PhotoCache [data/photos]）。 */
    public static void main(String[] args) throws IOException {
        Path dir = Path.of(args.length > 0 ? args[0] : "data/photos");
        long before = 0;
        long after = 0;
        try (var files = Files.list(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".jpg")).toList()) {
                byte[] orig = Files.readAllBytes(f);
                byte[] c = compress(orig);
                if (c.length < orig.length) {
                    Files.write(f, c);
                }
                before += orig.length;
                after += Math.min(c.length, orig.length);
            }
        }
        System.out.printf("%,d bytes -> %,d bytes%n", before, after);
    }
}
