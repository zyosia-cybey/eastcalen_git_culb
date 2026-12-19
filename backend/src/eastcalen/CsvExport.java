package eastcalen;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** 予定を CSV（Excel で開けるよう BOM 付き・CRLF）に変換する。 */
final class CsvExport {

    private static final String BOM = "\uFEFF";
    private static final String HEADER = "日付,曜日,祝日,予定";
    private static final String CRLF = "\r\n";

    private CsvExport() {
    }

    static String toCsv(Map<LocalDate, String> schedules) {
        Map<Integer, Map<LocalDate, String>> holidaysByYear = new HashMap<>();
        StringBuilder sb = new StringBuilder(BOM).append(HEADER).append(CRLF);
        schedules.forEach((date, text) -> {
            String holiday = holidaysByYear
                    .computeIfAbsent(date.getYear(), JapaneseHolidays::of)
                    .getOrDefault(date, "");
            sb.append(date).append(',')
                    .append(date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.JAPANESE)).append(',')
                    .append(field(holiday)).append(',')
                    .append(field(text)).append(CRLF);
        });
        return sb.toString();
    }

    private static String field(String s) {
        if (s.contains(",") || s.contains("\"")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
