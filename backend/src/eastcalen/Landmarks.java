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
import java.util.List;

/**
 * 旧東ドイツ地域の観光名所12件（1月〜12月に1件ずつ割り当て）。
 * 写真は Wikimedia Commons の実写真。初回取得時に data/photos にキャッシュする。
 */
public final class Landmarks {

    public record Landmark(int month, String id, String nameJa, String nameDe, String place,
                           String description, String imageUrl, String fileName) {
        public String commonsPage() {
            return "https://commons.wikimedia.org/wiki/File:" + fileName;
        }
    }

    private static final String THUMB = "https://upload.wikimedia.org/wikipedia/commons/thumb/";

    public static final List<Landmark> ALL = List.of(
            new Landmark(1, "brandenburger-tor", "ブランデンブルク門", "Brandenburger Tor", "ベルリン",
                    "1791年完成の新古典主義の門。冷戦期はベルリンの壁のすぐ東側に位置し、東西分断の象徴だった。写真は統一前の1988年撮影。",
                    THUMB + "7/7d/Brandenburger_Tor_%281988%29.jpg/960px-Brandenburger_Tor_%281988%29.jpg",
                    "Brandenburger_Tor_(1988).jpg"),
            new Landmark(2, "semperoper", "ゼンパー・オーパー", "Semperoper", "ドレスデン",
                    "建築家ゼンパー設計のザクセン州立歌劇場。戦災で焼失後、東ドイツ時代の1985年に再建された。冬には華やかな舞踏会が開かれる。",
                    THUMB + "f/f0/Semperoper_at_night.jpg/960px-Semperoper_at_night.jpg",
                    "Semperoper_at_night.jpg"),
            new Landmark(3, "zwinger", "ツヴィンガー宮殿", "Dresdner Zwinger", "ドレスデン",
                    "18世紀前半、アウグスト強王が築いたバロック建築の傑作。アルテ・マイスター絵画館ではラファエロ『システィーナの聖母』を鑑賞できる。",
                    THUMB + "0/0f/Dresden_Germany_Zwinger-01.jpg/960px-Dresden_Germany_Zwinger-01.jpg",
                    "Dresden_Germany_Zwinger-01.jpg"),
            new Landmark(4, "wartburg", "ヴァルトブルク城", "Wartburg", "アイゼナハ（テューリンゲン州）",
                    "ルターが新約聖書をドイツ語に翻訳した城。中世の面影を残す世界遺産で、森の丘の上から街を見下ろす。",
                    THUMB + "c/c2/Thuringia_Eisenach_asv2020-07_img23_Wartburg_Castle.jpg/960px-Thuringia_Eisenach_asv2020-07_img23_Wartburg_Castle.jpg",
                    "Thuringia_Eisenach_asv2020-07_img23_Wartburg_Castle.jpg"),
            new Landmark(5, "sanssouci", "サンスーシ宮殿", "Schloss Sanssouci", "ポツダム",
                    "フリードリヒ大王の夏の離宮。ぶどう畑の段々テラスの上に建つロココ様式の宮殿で、広大な庭園とともに世界遺産に登録されている。",
                    THUMB + "9/97/Reflection_of_Sanssouci_Palace.jpg/960px-Reflection_of_Sanssouci_Palace.jpg",
                    "Reflection_of_Sanssouci_Palace.jpg"),
            new Landmark(6, "koenigsstuhl", "ケーニヒスシュトゥール（リューゲン島）", "Königsstuhl", "リューゲン島（メクレンブルク＝フォアポンメルン州）",
                    "ヤスムント国立公園にそびえる高さ約118mの白亜の断崖。バルト海とブナの古木の森が織りなす景観は世界遺産にも含まれる。",
                    THUMB + "5/54/K%C3%B6nigsstuhl_R%C3%BCgen_2012.JPG/960px-K%C3%B6nigsstuhl_R%C3%BCgen_2012.JPG",
                    "Königsstuhl_Rügen_2012.JPG"),
            new Landmark(7, "bastei", "バスタイ", "Bastei", "ザクセン・スイス",
                    "エルベ川を約190m下に望む砂岩の奇岩群。1851年完成の石造りのバスタイ橋が岩峰を結び、絶景の展望地となっている。",
                    THUMB + "e/eb/Rathen_und_Elbsandsteingebirge_asv2022-08_img04.jpg/960px-Rathen_und_Elbsandsteingebirge_asv2022-08_img04.jpg",
                    "Rathen_und_Elbsandsteingebirge_asv2022-08_img04.jpg"),
            new Landmark(8, "schwerin", "シュヴェリーン城", "Schweriner Schloss", "シュヴェリーン",
                    "湖に浮かぶ島に建つおとぎ話のような城。現在は州議会が置かれ、2024年に「シュヴェリーン宮廷都市群」として世界遺産に登録された。",
                    THUMB + "3/37/Aerial_image_of_Schwerin_Castle_%28view_from_the_east%29.jpg/960px-Aerial_image_of_Schwerin_Castle_%28view_from_the_east%29.jpg",
                    "Aerial_image_of_Schwerin_Castle_(view_from_the_east).jpg"),
            new Landmark(9, "fernsehturm", "ベルリン・テレビ塔", "Berliner Fernsehturm", "ベルリン（アレクサンダー広場）",
                    "1969年に東ドイツが建設した高さ368mの塔で、ドイツで最も高い建造物。球体部分の展望台と回転レストランからベルリンを一望できる。",
                    THUMB + "a/a3/Berliner_Fernsehturm%2C_Sicht_vom_Neptunbrunnen_-_Berlin_Mitte.jpg/960px-Berliner_Fernsehturm%2C_Sicht_vom_Neptunbrunnen_-_Berlin_Mitte.jpg",
                    "Berliner_Fernsehturm,_Sicht_vom_Neptunbrunnen_-_Berlin_Mitte.jpg"),
            new Landmark(10, "voelkerschlachtdenkmal", "諸国民戦争記念碑", "Völkerschlachtdenkmal", "ライプツィヒ",
                    "1813年10月の「諸国民の戦い」から100年を記念し1913年に完成した高さ91mの巨大記念碑。屋上からライプツィヒ市街を見渡せる。",
                    THUMB + "c/cf/V%C3%B6lkerschlachtdenkmal_Leipzig_beim_Nacht.jpg/960px-V%C3%B6lkerschlachtdenkmal_Leipzig_beim_Nacht.jpg",
                    "Völkerschlachtdenkmal_Leipzig_beim_Nacht.jpg"),
            new Landmark(11, "east-side-gallery", "イーストサイド・ギャラリー", "East Side Gallery", "ベルリン（フリードリヒスハイン）",
                    "シュプレー川沿いに約1.3km残るベルリンの壁に、1990年に世界中の芸術家が絵を描いた屋外ギャラリー。11月9日は壁崩壊の記念日。",
                    THUMB + "2/23/Bundesarchiv_B_145_Bild-F088809-0038%2C_Berlin%2C_East_Side_Gallery.jpg/960px-Bundesarchiv_B_145_Bild-F088809-0038%2C_Berlin%2C_East_Side_Gallery.jpg",
                    "Bundesarchiv_B_145_Bild-F088809-0038,_Berlin,_East_Side_Gallery.jpg"),
            new Landmark(12, "frauenkirche", "フラウエン教会", "Frauenkirche Dresden", "ドレスデン",
                    "1945年の空襲で崩壊し、東ドイツ時代は瓦礫のまま反戦の記念碑とされた。2005年に再建。12月は近くで伝統のシュトリーツェルマルクトが開かれる。",
                    THUMB + "2/23/Dresden_Germany_Exterior-of-Frauenkirche-04.jpg/960px-Dresden_Germany_Exterior-of-Frauenkirche-04.jpg",
                    "Dresden_Germany_Exterior-of-Frauenkirche-04.jpg"));

    private final Path cacheDir;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public Landmarks(Path cacheDir) throws IOException {
        this.cacheDir = cacheDir;
        Files.createDirectories(cacheDir);
    }

    public static Landmark find(String id) {
        return ALL.stream().filter(l -> l.id().equals(id)).findFirst().orElse(null);
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder("[");
        for (Landmark l : ALL) {
            if (sb.length() > 1) {
                sb.append(',');
            }
            sb.append('{')
                    .append("\"month\":").append(l.month()).append(',')
                    .append("\"id\":").append(Json.str(l.id())).append(',')
                    .append("\"nameJa\":").append(Json.str(l.nameJa())).append(',')
                    .append("\"nameDe\":").append(Json.str(l.nameDe())).append(',')
                    .append("\"place\":").append(Json.str(l.place())).append(',')
                    .append("\"description\":").append(Json.str(l.description())).append(',')
                    .append("\"photo\":").append(Json.str("/api/photos/" + l.id())).append(',')
                    .append("\"remoteUrl\":").append(Json.str(l.imageUrl())).append(',')
                    .append("\"credit\":").append(Json.str(l.commonsPage()))
                    .append('}');
        }
        return sb.append(']').toString();
    }

    /** キャッシュ済みの写真を返す。無ければ Wikimedia から取得して保存する。 */
    public synchronized byte[] photo(Landmark l) throws IOException, InterruptedException {
        Path f = cacheDir.resolve(l.id() + ".jpg");
        if (Files.exists(f) && Files.size(f) > 0) {
            return Files.readAllBytes(f);
        }
        HttpRequest req = HttpRequest.newBuilder(URI.create(l.imageUrl()))
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", "EastGermanyCalendar/1.0 (personal desktop app)")
                .build();
        HttpResponse<byte[]> res = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
        String type = res.headers().firstValue("Content-Type").orElse("");
        if (res.statusCode() != 200 || !type.startsWith("image/")) {
            throw new IOException("写真の取得に失敗しました (HTTP " + res.statusCode() + ")");
        }
        byte[] data = compress(res.body());
        Path tmp = cacheDir.resolve(l.id() + ".tmp");
        Files.write(tmp, data);
        Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
        return data;
    }

    /** 起動時に未取得の写真を間隔をあけて順に取得する（Wikimediaの制限対策）。 */
    public void prefetchInBackground() {
        Thread.ofVirtual().start(() -> {
            for (Landmark l : ALL) {
                if (Files.exists(cacheDir.resolve(l.id() + ".jpg"))) {
                    continue;
                }
                try {
                    photo(l);
                    Thread.sleep(1500);
                } catch (InterruptedException e) {
                    return;
                } catch (Exception e) {
                    System.err.println("[photo] " + l.id() + ": " + e.getMessage());
                    try {
                        Thread.sleep(5000);
                    } catch (InterruptedException ie) {
                        return;
                    }
                }
            }
        });
    }

    /** 画面表示に十分な画質(75%)でJPEGを再圧縮する。小さくならなければ元のまま返す。 */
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
            param.setCompressionQuality(0.75f);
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

    /** キャッシュ済みの写真をまとめて再圧縮する（java -cp backend/out eastcalen.Landmarks）。 */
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
