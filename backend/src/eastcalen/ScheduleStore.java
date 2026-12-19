package eastcalen;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 日ごとの予定（1日1件・30文字まで）をUTF-8のTSVファイルに保存する。 */
public final class ScheduleStore {

    public static final int MAX_LENGTH = 30;

    private final Path file;
    private final TreeMap<LocalDate, String> entries = new TreeMap<>();

    public ScheduleStore(Path file) throws IOException {
        this.file = file;
        Files.createDirectories(file.getParent());
        if (Files.exists(file)) {
            load();
        }
    }

    private void load() throws IOException {
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            int tab = line.indexOf('\t');
            if (tab <= 0) {
                continue;
            }
            try {
                entries.put(LocalDate.parse(line.substring(0, tab)), line.substring(tab + 1));
            } catch (RuntimeException ignored) {
                // 壊れた行は読み飛ばす
            }
        }
    }

    /** 改行・タブを除去し前後の空白を取り除いた値を返す。 */
    private static String normalize(String text) {
        return text == null ? "" : text.replaceAll("[\\r\\n\\t]", " ").strip();
    }

    private static int length(String text) {
        return text.codePointCount(0, text.length());
    }

    /** 指定月の予定（日付順のコピー）。 */
    public synchronized Map<LocalDate, String> in(YearMonth month) {
        return new TreeMap<>(entries.subMap(month.atDay(1), true, month.atEndOfMonth(), true));
    }

    /** 全予定（日付順のコピー）。 */
    public synchronized Map<LocalDate, String> all() {
        return new TreeMap<>(entries);
    }

    /**
     * 予定を保存する（正規化後に空なら削除）。
     *
     * @return 正規化して保存した値
     * @throws IllegalArgumentException {@link #MAX_LENGTH} 文字を超える場合
     */
    public synchronized String put(LocalDate date, String text) throws IOException {
        String t = normalize(text);
        if (length(t) > MAX_LENGTH) {
            throw new IllegalArgumentException("予定は" + MAX_LENGTH + "文字以内で入力してください");
        }
        if (t.isEmpty()) {
            entries.remove(date);
        } else {
            entries.put(date, t);
        }
        save();
        return t;
    }

    private void save() throws IOException {
        List<String> lines = new ArrayList<>();
        entries.forEach((d, t) -> lines.add(d + "\t" + t));
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(tmp, lines, StandardCharsets.UTF_8);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
