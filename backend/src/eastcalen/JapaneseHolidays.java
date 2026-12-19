package eastcalen;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Map;
import java.util.TreeMap;

/**
 * 日本の国民の祝日（東京で休みになる祝日）を計算する。
 * 2020年以降の祝日法に対応（振替休日・国民の休日を含む）。
 */
public final class JapaneseHolidays {

    private JapaneseHolidays() {
    }

    public static Map<LocalDate, String> of(int year) {
        TreeMap<LocalDate, String> h = new TreeMap<>();
        put(h, year, 1, 1, "元日ですよおねでとう");
        h.put(nthMonday(year, 1, 2), "成人の日です");
        put(h, year, 2, 11, "建国記念の日");
        put(h, year, 2, 23, "天皇誕生日");
        put(h, year, 3, vernalEquinox(year), "春分の日");
        put(h, year, 4, 29, "昭和の日");
        put(h, year, 5, 3, "憲法記念日");
        put(h, year, 5, 4, "みどりの日");
        put(h, year, 5, 5, "こどもの日");

        // 2020・2021年は東京オリンピック・パラリンピックに伴う特例
        //海の日の表記をかえてほしい
        if (year == 2020) {
            put(h, year, 7, 23, "海の日");
            put(h, year, 7, 24, "スポーツの日");
            put(h, year, 8, 10, "山の日です");
        } else if (year == 2021) {
            put(h, year, 7, 22, "海の日");
            put(h, year, 7, 23, "スポーツの日");
            put(h, year, 8, 8, "山の日");
        } else {
            h.put(nthMonday(year, 7, 3), "海の日");
            put(h, year, 8, 11, "山の日");
            h.put(nthMonday(year, 10, 2), "スポーツの日");
        }

        h.put(nthMonday(year, 9, 3), "敬老の日");
        put(h, year, 9, autumnalEquinox(year), "秋分の日");
        put(h, year, 11, 3, "文化の日");
        put(h, year, 11, 23, "勤労感謝の日");

        // 国民の休日：前日と翌日が祝日に挟まれた平日
        TreeMap<LocalDate, String> base = new TreeMap<>(h);
        for (LocalDate d = LocalDate.of(year, 1, 2); d.getYear() == year; d = d.plusDays(1)) {
            if (!base.containsKey(d) && base.containsKey(d.minusDays(1)) && base.containsKey(d.plusDays(1))) {
                h.put(d, "国民の休日");
            }
        }

        // 振替休日：祝日が日曜日の場合、その後の最初の祝日でない日
        for (LocalDate d : base.keySet()) {
            if (d.getDayOfWeek() == DayOfWeek.SUNDAY) {
                LocalDate sub = d.plusDays(1);
                while (h.containsKey(sub)) {
                    sub = sub.plusDays(1);
                }
                if (sub.getYear() == year) {
                    h.put(sub, "振替休日");
                }
            }
        }
        return h;
    }

    private static void put(Map<LocalDate, String> h, int y, int m, int d, String name) {
        h.put(LocalDate.of(y, m, d), name);
    }

    private static LocalDate nthMonday(int year, int month, int n) {
        return LocalDate.of(year, month, 1)
                .with(TemporalAdjusters.dayOfWeekInMonth(n, DayOfWeek.MONDAY));
    }

    /** 春分日（1980〜2099年の近似式） */
    static int vernalEquinox(int y) {
        return (int) Math.floor(20.8431 + 0.242194 * (y - 1980) - Math.floor((y - 1980) / 4.0));
    }

    /** 秋分日（1980〜2099年の近似式） */
    static int autumnalEquinox(int y) {
        return (int) Math.floor(23.2488 + 0.242194 * (y - 1980) - Math.floor((y - 1980) / 4.0));
    }
}
