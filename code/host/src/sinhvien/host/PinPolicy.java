package sinhvien.host;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Chính sách PIN ở phía phần mềm (thẻ chỉ kiểm độ dài 4–16 và rule "PIN mới ≠ PIN ban đầu" ở lần đổi đầu tiên).
 *
 * Gồm hai việc:
 * <ol>
 *   <li><b>PIN ban đầu</b> theo cấu hình app.pin.initial: <code>default</code> (mọi thẻ cùng PIN mặc định, vd 111111),
 *       <code>random</code> (mỗi thẻ một PIN ngẫu nhiên, in trên phiếu bàn giao), <code>own</code> (sinh viên tự đặt
 *       tại quầy, không bắt đổi lần đầu).</li>
 *   <li><b>PIN mới hợp lệ</b> khi sinh viên đổi: đủ độ dài, chỉ chữ số, khác PIN hiện tại và PIN mặc định,
 *       không lặp một chữ số (111111), không dãy liên tiếp (123456 / 654321), không nằm trong danh sách PIN hay gặp,
 *       không trùng ngày sinh (ddMMyy / ddMMyyyy).</li>
 * </ol>
 */
public final class PinPolicy {

    public enum Mode {
        /** Mọi thẻ cùng một PIN mặc định, thẻ bắt đổi ở lần dùng đầu. */
        DEFAULT,
        /** Mỗi thẻ một PIN ngẫu nhiên, thẻ bắt đổi ở lần dùng đầu. */
        RANDOM,
        /** Sinh viên tự đặt PIN tại quầy, không bắt đổi. */
        OWN;

        public boolean mustChange() {
            return this != OWN;
        }
    }

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Set<String> COMMON = new HashSet<String>(Arrays.asList(
            "000000", "111111", "123456", "654321", "123123", "112233", "121212", "696969", "159753", "147258",
            "123321", "456789", "987654", "010203", "102030", "202020", "666666", "888888", "999999", "520520"));

    private PinPolicy() {
    }

    public static Mode modeOf(String s) {
        if ("random".equalsIgnoreCase(s)) {
            return Mode.RANDOM;
        }
        if ("own".equalsIgnoreCase(s)) {
            return Mode.OWN;
        }
        return Mode.DEFAULT;
    }

    /** PIN ban đầu cho một thẻ. Chế độ OWN: không có (trả null), sinh viên nhập tại quầy. */
    public static String initialPin(Mode mode, String defaultPin, int length) {
        switch (mode) {
        case DEFAULT:
            return defaultPin;
        case RANDOM:
            return CardIssuer.randomCode(length);
        default:
            return null;
        }
    }

    /**
     * Kiểm PIN mới. Trả null nếu hợp lệ, ngược lại là lý do (tiếng Việt).
     *
     * @param current    PIN đang dùng (có thể null)
     * @param defaultPin PIN mặc định của hệ thống (có thể null)
     * @param birth      ngày sinh của chủ thẻ (có thể null)
     */
    public static String problem(String pin, int length, String current, String defaultPin, LocalDate birth) {
        if (pin == null || !pin.matches("\\d{" + length + "}")) {
            return "PIN phải đúng " + length + " chữ số";
        }
        if (pin.equals(current)) {
            return "PIN mới phải khác PIN hiện tại";
        }
        if (pin.equals(defaultPin)) {
            return "PIN mới không được là PIN mặc định của hệ thống";
        }
        if (allSame(pin)) {
            return "PIN không được lặp một chữ số (vd 111111)";
        }
        if (sequential(pin)) {
            return "PIN không được là dãy liên tiếp (vd 123456, 654321)";
        }
        if (COMMON.contains(pin)) {
            return "PIN quá phổ biến, dễ đoán – chọn PIN khác";
        }
        if (birth != null) {
            String ddMMyy = String.format("%02d%02d%02d", birth.getDayOfMonth(), birth.getMonthValue(), birth.getYear() % 100);
            String yyyy = String.valueOf(birth.getYear());
            if (pin.equals(ddMMyy) || pin.startsWith(yyyy) || pin.endsWith(yyyy)) {
                return "PIN không nên trùng ngày / năm sinh của chính bạn";
            }
        }
        return null;
    }

    private static boolean allSame(String s) {
        for (int i = 1; i < s.length(); i++) {
            if (s.charAt(i) != s.charAt(0)) {
                return false;
            }
        }
        return true;
    }

    /** Tăng dần hoặc giảm dần từng đơn vị (123456, 345678, 987654). */
    private static boolean sequential(String s) {
        boolean up = true;
        boolean down = true;
        for (int i = 1; i < s.length(); i++) {
            int d = s.charAt(i) - s.charAt(i - 1);
            up &= d == 1;
            down &= d == -1;
        }
        return up || down;
    }
}
