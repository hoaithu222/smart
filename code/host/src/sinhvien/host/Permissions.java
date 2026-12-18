package sinhvien.host;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * MA TRẬN PHÂN QUYỀN - một nguồn duy nhất (giao diện, kiểm thử và tài liệu cùng đọc ở đây).
 *
 * Hai tầng quyền, không lẫn vào nhau:
 * <ol>
 *   <li><b>Tầng phần mềm (vai trò đăng nhập)</b>: ADMIN, THU_NGAN, GIANG_VIEN trong bảng nguoi_dung; sinh viên không
 *       đăng nhập, chỉ dùng thẻ + PIN. Vai trò quyết định màn hình nào hiện ra ({@link #screens}) và chức năng nào mở
 *       ({@link #allowed}).</li>
 *   <li><b>Tầng thẻ (bí mật nạp vào chip)</b>: PIN quản trị, PIN sinh viên, PUK, khóa khôi phục. Thẻ tự từ chối nếu
 *       thiếu bí mật, bất kể phần mềm cho phép hay không ({@link Function#cardSecret}).</li>
 * </ol>
 * Quản trị (ADMIN) chỉ chạy trên máy tính để bàn (Desktop, Java Swing) - yêu cầu của cô: không chấp nhận quản trị
 * trên ứng dụng điện thoại. {@link #allowed(Role, Function, Platform)} từ chối ADMIN trên {@link Platform#MOBILE}.
 */
public final class Permissions {

    public enum Role {
        ADMIN("Quản trị (Phòng Đào tạo)"),
        THU_NGAN("Thu ngân"),
        GIANG_VIEN("Giảng viên"),
        SINH_VIEN("Sinh viên (không đăng nhập)");

        public final String label;

        Role(String label) {
            this.label = label;
        }

        /** Chuỗi trong bảng nguoi_dung.vai_tro; null hoặc không nhận ra thì là sinh viên. */
        public static Role of(String dbRole) {
            for (Role r : values()) {
                if (r.name().equals(dbRole)) {
                    return r;
                }
            }
            return SINH_VIEN;
        }
    }

    public enum Platform {
        DESKTOP, MOBILE
    }

    /** Màn hình trong phần mềm (đúng thứ tự thanh bên). */
    public enum Screen {
        DASHBOARD, ISSUE_CARD, BATCH_ISSUE, STUDENTS, MY_INFO, PIN, WALLET, CASHIER, ATTENDANCE, SECURITY, STATS
    }

    /**
     * Chức năng nghiệp vụ. cardSecret = bí mật trên thẻ mà thao tác này BẮT BUỘC có (tầng 2).
     */
    public enum Function {
        ISSUE_CARD("Phát hành thẻ (INIT_CARD, sinh RSA, ghi dữ liệu)", "PIN quản trị thẻ"),
        BATCH_ISSUE("Cấp thẻ hàng loạt", "PIN quản trị thẻ"),
        MANAGE_STUDENTS("Thêm / nhập / sửa hồ sơ sinh viên trong CSDL", "—"),
        EDIT_ACADEMIC_INFO("Sửa thông tin học vụ + ảnh trên thẻ", "PIN quản trị thẻ + PIN sinh viên"),
        LOCK_UNLOCK_CARD("Khóa (báo mất) / mở khóa thẻ", "PIN quản trị thẻ"),
        RESET_PIN_ESCROW("Cấp lại PIN bằng khóa khôi phục (quên PIN và PUK)", "PIN quản trị thẻ + khóa khôi phục"),
        VIEW_DASHBOARD_STATS("Xem tổng quan, thống kê, báo cáo", "—"),
        TOPUP("Nạp tiền vào thẻ", "PIN sinh viên"),
        PAY("Thanh toán tại quầy", "PIN sinh viên"),
        VIEW_WALLET("Xem số dư, lịch sử giao dịch của thẻ", "PIN sinh viên"),
        CHECK_IN("Điểm danh bằng thẻ", "—"),
        READ_CARD_INFO("Đọc thông tin đã mã hóa trên thẻ", "PIN sinh viên"),
        EDIT_CONTACT("Sửa thông tin liên lạc của chính mình", "PIN sinh viên"),
        CHANGE_PIN("Đổi PIN (kể cả đổi PIN lần đầu)", "PIN sinh viên hiện tại"),
        UNBLOCK_PIN_PUK("Quên PIN: mở khóa bằng PUK", "PUK"),
        SECURITY_DEMO("Xem khóa công khai, xác thực thẻ (challenge–response)", "—");

        public final String label;
        public final String cardSecret;

        Function(String label, String cardSecret) {
            this.label = label;
            this.cardSecret = cardSecret;
        }
    }

    private static final Set<Function> ADMIN_FUNCTIONS = EnumSet.allOf(Function.class);
    private static final Set<Function> CASHIER_FUNCTIONS = EnumSet.of(Function.TOPUP, Function.PAY,
            Function.VIEW_WALLET, Function.SECURITY_DEMO);
    private static final Set<Function> LECTURER_FUNCTIONS = EnumSet.of(Function.CHECK_IN, Function.SECURITY_DEMO);
    private static final Set<Function> STUDENT_FUNCTIONS = EnumSet.of(Function.READ_CARD_INFO, Function.EDIT_CONTACT,
            Function.CHANGE_PIN, Function.UNBLOCK_PIN_PUK, Function.VIEW_WALLET, Function.SECURITY_DEMO);

    private Permissions() {
    }

    public static Set<Function> functions(Role role) {
        switch (role) {
        case ADMIN:
            return Collections.unmodifiableSet(ADMIN_FUNCTIONS);
        case THU_NGAN:
            return Collections.unmodifiableSet(CASHIER_FUNCTIONS);
        case GIANG_VIEN:
            return Collections.unmodifiableSet(LECTURER_FUNCTIONS);
        default:
            return Collections.unmodifiableSet(STUDENT_FUNCTIONS);
        }
    }

    public static boolean allowed(Role role, Function f) {
        return functions(role).contains(f);
    }

    /** Quản trị chỉ trên máy tính để bàn; các vai trò khác không phân biệt nền tảng ở đây. */
    public static boolean allowed(Role role, Function f, Platform platform) {
        if (role == Role.ADMIN && platform != Platform.DESKTOP) {
            return false;
        }
        return allowed(role, f);
    }

    /** Màn hình hiện ra cho vai trò (đúng thứ tự thanh bên). */
    public static List<Screen> screens(Role role) {
        switch (role) {
        case ADMIN:
            return Collections.unmodifiableList(Arrays.asList(Screen.values()));
        case THU_NGAN:
            return Collections.unmodifiableList(Arrays.asList(Screen.CASHIER, Screen.WALLET, Screen.SECURITY));
        case GIANG_VIEN:
            return Collections.unmodifiableList(Arrays.asList(Screen.ATTENDANCE, Screen.SECURITY));
        default:
            return Collections.unmodifiableList(Arrays.asList(Screen.MY_INFO, Screen.PIN, Screen.WALLET, Screen.SECURITY));
        }
    }

    /** Ma trận dạng bảng chữ cho tài liệu / màn hình: mỗi dòng {chức năng, ✔/— cho 4 vai trò, bí mật trên thẻ}. */
    public static List<String[]> matrix() {
        List<String[]> rows = new ArrayList<String[]>();
        for (Function f : Function.values()) {
            rows.add(new String[] {f.label,
                allowed(Role.ADMIN, f) ? "✔" : "—", allowed(Role.THU_NGAN, f) ? "✔" : "—",
                allowed(Role.GIANG_VIEN, f) ? "✔" : "—", allowed(Role.SINH_VIEN, f) ? "✔" : "—", f.cardSecret});
        }
        return rows;
    }
}
