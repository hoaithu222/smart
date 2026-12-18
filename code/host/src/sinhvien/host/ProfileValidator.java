package sinhvien.host;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * KIỂM TRA DỮ LIỆU hồ sơ sinh viên MỘT CHỖ DUY NHẤT, dùng cho mọi đường đi vào hệ thống:
 * form thêm sinh viên, màn phát hành thẻ, sửa thông tin trên thẻ và cấp thẻ hàng loạt (đọc hồ sơ từ CSDL rồi kiểm lại).
 * (Thẻ vẫn kiểm độ dài/định dạng ở lớp applet - phòng thủ nhiều lớp; đây là lớp cho người dùng thấy lỗi rõ ràng.)
 *
 * Trả về TẤT CẢ lỗi một lượt (không dừng ở lỗi đầu) kèm giá trị đã chuẩn hóa (cắt khoảng trắng, SĐT về dạng 0xxxxxxxxx,
 * email chữ thường) để ghi lên thẻ và CSDL.
 */
public final class ProfileValidator {

    /** Ngày dạng dd/MM/yyyy, nghiêm ngặt: 31/02/2002 hoặc 5/3/2002 đều bị từ chối. */
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final Pattern NAME = Pattern.compile("^\\p{L}[\\p{L} .'’\\-]*$");
    private static final Pattern CLASS_ = Pattern.compile("^[\\p{L}\\p{N}][\\p{L}\\p{N} .\\-_/]{0,19}$");
    private static final Pattern MOBILE = Pattern.compile("^0(3[2-9]|5[25689]|7[06-9]|8[1-9]|9[0-9])\\d{7}$");
    private static final Pattern LANDLINE = Pattern.compile("^02\\d{9}$");
    private static final Pattern EMAIL = Pattern.compile(
            "^[A-Za-z0-9](?:[A-Za-z0-9._%+\\-]*[A-Za-z0-9])?@[A-Za-z0-9](?:[A-Za-z0-9\\-]*[A-Za-z0-9])?"
            + "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9\\-]*[A-Za-z0-9])?)*\\.[A-Za-z]{2,}$");
    private static final Pattern CCCD = Pattern.compile("^\\d{12}$");
    private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}");

    public static final int MIN_AGE = 14;
    public static final int MAX_AGE = 80;
    public static final int MAX_CARD_YEARS = 10;

    private ProfileValidator() {
    }

    public static final class Issue {
        public final int tag;
        public final String field;
        public final String message;

        Issue(int tag, String field, String message) {
            this.tag = tag;
            this.field = field;
            this.message = message;
        }

        public String toString() {
            return field + ": " + message;
        }
    }

    public static final class Result {
        /** Giá trị đã chuẩn hóa của các trường hợp lệ (trường trống bị bỏ). */
        public final Map<Integer, String> values = new LinkedHashMap<Integer, String>();
        public final List<Issue> issues = new ArrayList<Issue>();

        public boolean ok() {
            return issues.isEmpty();
        }

        /** Nhiều dòng "• Trường: lý do", để hiện trong hộp thoại. */
        public String message() {
            StringBuilder sb = new StringBuilder();
            for (Issue i : issues) {
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append("• ").append(i);
            }
            return sb.toString();
        }

        public boolean has(int tag) {
            for (Issue i : issues) {
                if (i.tag == tag) {
                    return true;
                }
            }
            return false;
        }
    }

    /** Kiểm toàn bộ hồ sơ (mã SV và họ tên bắt buộc). */
    public static Result validate(Map<Integer, String> raw, LocalDate today) {
        return validate(raw, today, true);
    }

    /**
     * @param requireIdentity false khi chỉ kiểm một nhóm trường (vd sinh viên sửa liên lạc: không có mã SV / họ tên trong map)
     */
    public static Result validate(Map<Integer, String> raw, LocalDate today, boolean requireIdentity) {
        Result r = new Result();
        String maSv = val(raw, ProfileTlv.MA_SV);
        String hoTen = val(raw, ProfileTlv.HO_TEN);

        if (requireIdentity || maSv != null) {
            if (maSv == null) {
                r.issues.add(new Issue(ProfileTlv.MA_SV, "Mã sinh viên", "không được để trống"));
            } else if (!maSv.matches("[A-Za-z0-9]{1,16}")) {
                r.issues.add(new Issue(ProfileTlv.MA_SV, "Mã sinh viên", "chỉ gồm chữ không dấu và số, 1–16 ký tự"));
            } else {
                r.values.put(ProfileTlv.MA_SV, maSv);
            }
        }
        if (requireIdentity || hoTen != null) {
            String why = hoTen == null ? "không được để trống" : nameProblem(hoTen);
            if (why != null) {
                r.issues.add(new Issue(ProfileTlv.HO_TEN, "Họ và tên", why));
            } else {
                r.values.put(ProfileTlv.HO_TEN, collapse(hoTen));
            }
        }

        LocalDate birth = null;
        String ns = val(raw, ProfileTlv.NGAY_SINH);
        if (ns != null) {
            String why = birthProblem(ns, today);
            if (why != null) {
                r.issues.add(new Issue(ProfileTlv.NGAY_SINH, "Ngày sinh", why));
            } else {
                birth = parseDate(ns);
                r.values.put(ProfileTlv.NGAY_SINH, ns);
            }
        }

        String gt = val(raw, ProfileTlv.GIOI_TINH);
        if (gt != null) {
            if (!"Nam".equals(gt) && !"Nữ".equals(gt)) {
                r.issues.add(new Issue(ProfileTlv.GIOI_TINH, "Giới tính", "chỉ nhận \"Nam\" hoặc \"Nữ\""));
            } else {
                r.values.put(ProfileTlv.GIOI_TINH, gt);
            }
        }

        String lop = val(raw, ProfileTlv.LOP);
        if (lop != null) {
            if (!CLASS_.matcher(lop).matches()) {
                r.issues.add(new Issue(ProfileTlv.LOP, "Lớp", "tối đa 20 ký tự gồm chữ, số, khoảng trắng và . - _ /"));
            } else {
                r.values.put(ProfileTlv.LOP, lop);
            }
        }
        text(r, raw, ProfileTlv.KHOA_NGANH, "Khoa / ngành", 100);
        text(r, raw, ProfileTlv.KHOA_HOC, "Khóa học", 30);

        String ht = val(raw, ProfileTlv.HAN_THE);
        if (ht != null) {
            String why = expiryProblem(ht, today, birth);
            if (why != null) {
                r.issues.add(new Issue(ProfileTlv.HAN_THE, "Hạn thẻ", why));
            } else {
                r.values.put(ProfileTlv.HAN_THE, ht);
            }
        }

        text(r, raw, ProfileTlv.QUE_QUAN, "Quê quán", 200);

        String sdt = val(raw, ProfileTlv.SDT);
        if (sdt != null) {
            String n = normalizePhone(sdt);
            if (n == null) {
                r.issues.add(new Issue(ProfileTlv.SDT, "Số điện thoại",
                        "không đúng số Việt Nam (di động 10 số bắt đầu 03/05/07/08/09, hoặc cố định 02x; "
                        + "cho phép +84, dấu cách, dấu chấm, gạch ngang)"));
            } else {
                r.values.put(ProfileTlv.SDT, n);
            }
        }

        String email = val(raw, ProfileTlv.EMAIL);
        if (email != null) {
            if (!isEmail(email)) {
                r.issues.add(new Issue(ProfileTlv.EMAIL, "Email", "không đúng dạng ten@ten-mien.xx (tối đa 100 ký tự)"));
            } else {
                r.values.put(ProfileTlv.EMAIL, email.toLowerCase());
            }
        }

        // ---- trường chỉ có trong CSDL ----
        String cccd = val(raw, ProfileTlv.CCCD);
        if (cccd != null) {
            String why = cccdProblem(cccd, birth, r.values.get(ProfileTlv.GIOI_TINH));
            if (why != null) {
                r.issues.add(new Issue(ProfileTlv.CCCD, "Số CCCD", why));
            } else {
                r.values.put(ProfileTlv.CCCD, cccd);
            }
        }
        text(r, raw, ProfileTlv.THUONG_TRU, "Địa chỉ thường trú", 200);
        return r;
    }

    // ------------------------------------------------------------ từng loại trường

    /** Trả null nếu hợp lệ. Ngày sinh: đúng lịch, không ở tương lai, tuổi 14–80. */
    public static String birthProblem(String v, LocalDate today) {
        LocalDate d = parseDate(v);
        if (d == null) {
            return "phải là ngày có thật theo dạng dd/MM/yyyy (vd 09/10/2002)";
        }
        if (d.isAfter(today)) {
            return "không được ở tương lai";
        }
        int age = Period.between(d, today).getYears();
        if (age < MIN_AGE) {
            return "tuổi " + age + " quá nhỏ cho sinh viên (tối thiểu " + MIN_AGE + ")";
        }
        if (age > MAX_AGE) {
            return "tuổi " + age + " vượt " + MAX_AGE + " – kiểm tra lại năm sinh";
        }
        return null;
    }

    /** Hạn thẻ: ngày có thật, chưa hết hạn, không quá 10 năm nữa, sau ngày sinh. */
    public static String expiryProblem(String v, LocalDate today, LocalDate birth) {
        LocalDate d = parseDate(v);
        if (d == null) {
            return "phải là ngày có thật theo dạng dd/MM/yyyy (vd 30/06/2027)";
        }
        if (d.isBefore(today)) {
            return "thẻ đã hết hạn từ " + v;
        }
        if (d.isAfter(today.plusYears(MAX_CARD_YEARS))) {
            return "quá " + MAX_CARD_YEARS + " năm kể từ hôm nay";
        }
        if (birth != null && !d.isAfter(birth)) {
            return "phải sau ngày sinh";
        }
        return null;
    }

    /** null nếu hợp lệ. Họ tên chỉ gồm chữ (có dấu), khoảng trắng, dấu chấm, nháy, gạch nối; 2–100 ký tự; không có số. */
    public static String nameProblem(String v) {
        String c = collapse(v);
        if (c.length() < 2 || c.length() > 100) {
            return "dài 2–100 ký tự";
        }
        if (!NAME.matcher(c).matches()) {
            return "chỉ gồm chữ cái, khoảng trắng, dấu chấm, dấu nháy, gạch nối (không có chữ số hay ký hiệu lạ)";
        }
        return null;
    }

    /**
     * Chuẩn hóa số điện thoại Việt Nam về dạng 0xxxxxxxxx (di động 10 số) hoặc 02xxxxxxxxx (cố định 11 số).
     * Trả null nếu không phải số hợp lệ.
     */
    public static String normalizePhone(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim().replaceAll("[\\s.\\-()]", "");
        if (s.startsWith("+84")) {
            s = "0" + s.substring(3);
        } else if (s.startsWith("0084")) {
            s = "0" + s.substring(4);
        } else if (s.startsWith("84") && s.length() >= 11) {
            s = "0" + s.substring(2);
        }
        if (MOBILE.matcher(s).matches() || LANDLINE.matcher(s).matches()) {
            return s;
        }
        return null;
    }

    public static boolean isEmail(String v) {
        return v != null && v.length() <= 100 && !v.contains("..") && EMAIL.matcher(v).matches();
    }

    /**
     * Số CCCD 12 chữ số: 3 số đầu = mã tỉnh (001–096), số thứ 4 = thế kỷ + giới tính (chẵn nam / lẻ nữ;
     * 0-1 sinh 1900–1999, 2-3 sinh 2000–2099), số 5–6 = hai số cuối năm sinh. Có ngày sinh / giới tính thì đối chiếu.
     */
    public static String cccdProblem(String v, LocalDate birth, String gender) {
        if (!CCCD.matcher(v).matches()) {
            return "phải đúng 12 chữ số";
        }
        int province = Integer.parseInt(v.substring(0, 3));
        if (province < 1 || province > 96) {
            return "3 số đầu (mã tỉnh) phải từ 001 đến 096";
        }
        int d4 = v.charAt(3) - '0';
        if (gender != null) {
            boolean female = d4 % 2 == 1;
            if (female != "Nữ".equals(gender)) {
                return "số thứ 4 cho biết giới tính " + (female ? "Nữ" : "Nam") + ", không khớp trường Giới tính";
            }
        }
        if (birth != null) {
            int century = 1900 + (d4 / 2) * 100;
            int year = century + Integer.parseInt(v.substring(4, 6));
            if (year != birth.getYear()) {
                return "số thứ 4–6 cho biết sinh năm " + year + ", không khớp ngày sinh (năm " + birth.getYear() + ")";
            }
        }
        return null;
    }

    /** Ngày dd/MM/yyyy nghiêm ngặt; null nếu sai. */
    public static LocalDate parseDate(String v) {
        if (v == null) {
            return null;
        }
        try {
            return LocalDate.parse(v.trim(), DATE);
        } catch (DateTimeException e) {
            return null;
        }
    }

    public static String formatDate(LocalDate d) {
        return DATE.format(d);
    }

    // ------------------------------------------------------------ phụ

    private static void text(Result r, Map<Integer, String> raw, int tag, String name, int max) {
        String v = val(raw, tag);
        if (v == null) {
            return;
        }
        if (v.length() > max) {
            r.issues.add(new Issue(tag, name, "dài quá " + max + " ký tự (hiện " + v.length() + ")"));
        } else if (CONTROL.matcher(v).find()) {
            r.issues.add(new Issue(tag, name, "chứa ký tự điều khiển (xuống dòng, tab…)"));
        } else {
            r.values.put(tag, collapse(v));
        }
    }

    /** Giá trị đã cắt khoảng trắng đầu/cuối; null nếu không có hoặc rỗng. */
    private static String val(Map<Integer, String> m, int tag) {
        String v = m.get(tag);
        if (v == null) {
            return null;
        }
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }

    private static String collapse(String s) {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFC).trim().replaceAll("\\s+", " ");
    }
}
