package sinhvien.host;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Số thẻ có quy tắc đặt tên (cô yêu cầu: không chỉ sinh ngẫu nhiên rồi kiểm trùng).
 *
 * <pre>
 *   KMA - 20261218 - 000001
 *   │      │          └─ số thứ tự cấp thẻ trong ngày (6 chữ số)
 *   │      └─ ngày cấp thẻ yyyyMMdd
 *   └─ mã đơn vị cấp thẻ (app.card.unit)
 * </pre>
 *
 * Khác với MÃ SINH VIÊN (CT070254): mã SV gắn với người, số thẻ gắn với từng tấm thẻ. Sinh viên mất thẻ, được cấp
 * thẻ mới thì mã SV giữ nguyên còn số thẻ đổi - nhờ vậy nhìn số thẻ biết ngay đơn vị, ngày và lần cấp.
 */
public final class CardNumber {

    public static final String DEFAULT_UNIT = "KMA";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Pattern FORMAT = Pattern.compile("^([A-Z0-9]{2,6})-(\\d{8})-(\\d{6})$");

    private CardNumber() {
    }

    public static String format(String unit, LocalDate date, int seq) {
        if (unit == null || !unit.matches("[A-Z0-9]{2,6}")) {
            throw new IllegalArgumentException("Mã đơn vị gồm 2–6 chữ in hoa / số: " + unit);
        }
        if (seq < 1 || seq > 999999) {
            throw new IllegalArgumentException("Số thứ tự từ 1 đến 999999: " + seq);
        }
        return unit + "-" + DAY.format(date) + "-" + String.format("%06d", seq);
    }

    /** Tiền tố dùng để tìm số thứ tự lớn nhất trong ngày: "KMA-20261218-". */
    public static String dayPrefix(String unit, LocalDate date) {
        return unit + "-" + DAY.format(date) + "-";
    }

    public static boolean isValid(String s) {
        if (s == null) {
            return false;
        }
        Matcher m = FORMAT.matcher(s);
        if (!m.matches()) {
            return false;
        }
        try {
            LocalDate.parse(m.group(2), DAY);
        } catch (RuntimeException e) {
            return false;
        }
        return !"000000".equals(m.group(3));
    }

    public static String unitOf(String s) {
        return parse(s).group(1);
    }

    public static LocalDate dateOf(String s) {
        return LocalDate.parse(parse(s).group(2), DAY);
    }

    public static int seqOf(String s) {
        return Integer.parseInt(parse(s).group(3));
    }

    private static Matcher parse(String s) {
        Matcher m = s == null ? null : FORMAT.matcher(s);
        if (m == null || !m.matches()) {
            throw new IllegalArgumentException("Số thẻ sai quy tắc ĐƠN VỊ-yyyyMMdd-NNNNNN: " + s);
        }
        return m;
    }
}
