package sinhvien.host;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Chuỗi lệnh cấp MỘT thẻ cho một sinh viên ĐÃ CÓ hồ sơ trong CSDL (dùng cho cấp thẻ hàng loạt).
 *
 * Khác màn "Phát hành thẻ" (cấp lẻ) ở hai điểm cố ý:
 * - KHÔNG ghi đè hồ sơ sinh_vien: hồ sơ và ảnh đọc từ CSDL rồi chỉ ghi xuống thẻ.
 * - Ghi bảng the SAU CÙNG, khi thẻ đã ghi đủ dữ liệu và ký đúng challenge. Lỗi giữa chừng thì CSDL không đổi,
 *   thẻ cũ của sinh viên (nếu có) vẫn còn hiệu lực.
 */
public final class CardIssuer {

    public static final int INFO_CAPACITY = 480;
    public static final int CONTACT_CAPACITY = 240;
    public static final int PHOTO_CAPACITY = 7680;

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final int[] INFO_TAGS = {ProfileTlv.MA_SV, ProfileTlv.HO_TEN, ProfileTlv.NGAY_SINH,
        ProfileTlv.GIOI_TINH, ProfileTlv.LOP, ProfileTlv.KHOA_NGANH, ProfileTlv.KHOA_HOC, ProfileTlv.HAN_THE};
    private static final int[] CONTACT_TAGS = {ProfileTlv.QUE_QUAN, ProfileTlv.SDT, ProfileTlv.EMAIL};

    /** Hồ sơ đầy đủ lấy từ CSDL. */
    public static final class Profile {
        public final String maSv;
        public final Map<Integer, String> info = new LinkedHashMap<Integer, String>();
        public final Map<Integer, String> contact = new LinkedHashMap<Integer, String>();
        public byte[] photo;          // null: sinh viên chưa có ảnh

        public Profile(String maSv) {
            this.maSv = maSv;
        }

        public String name() {
            return info.get(ProfileTlv.HO_TEN);
        }
    }

    public enum Problem {
        /** Thẻ đang cắm không trắng: chưa gửi lệnh ghi nào. */
        NOT_BLANK,
        /** PIN quản trị sai hoặc đã bị khóa: phải dừng, không tự thử lại (thẻ chỉ cho sai 5 lần). */
        ADMIN_PIN,
        /** Sinh viên đang có thẻ mà quản trị chưa đồng ý cấp lại. */
        NEEDS_REISSUE,
        /** Lỗi khi nói chuyện với thẻ. */
        CARD,
        /** Lỗi CSDL. */
        DATABASE
    }

    public static final class IssueException extends Exception {
        public final Problem problem;
        /** true: thẻ đang cắm đã bị ghi (hoặc không đọc lại được) - phải bỏ thẻ này, dùng thẻ trắng khác. */
        public final boolean cardTouched;

        public IssueException(Problem problem, boolean cardTouched, String message, Throwable cause) {
            super(message, cause);
            this.problem = problem;
            this.cardTouched = cardTouched;
        }
    }

    private CardIssuer() {
    }

    /** Đọc hồ sơ + ảnh từ CSDL, null nếu không có sinh viên này. */
    public static Profile load(CardRepository repo, String maSv) throws SQLException {
        Map<Integer, String> m = repo.findStudent(maSv);
        if (m == null) {
            return null;
        }
        Profile p = new Profile(maSv);
        copy(m, p.info, INFO_TAGS);
        copy(m, p.contact, CONTACT_TAGS);
        byte[] photo = repo.findPhoto(maSv);
        p.photo = photo == null || photo.length == 0 ? null : photo;
        return p;
    }

    private static void copy(Map<Integer, String> from, Map<Integer, String> to, int[] tags) {
        for (int t : tags) {
            String v = from.get(t);
            if (v != null && !v.trim().isEmpty()) {
                to.put(t, v.trim());
            }
        }
    }

    /** null nếu hồ sơ ghi được lên thẻ, ngược lại là lý do (kiểm trước khi đụng tới thẻ). */
    public static String validate(Profile p) {
        if (p.maSv == null || !p.maSv.matches("[A-Za-z0-9]{1,16}")) {
            return "Mã sinh viên chỉ gồm chữ không dấu và số, 1–16 ký tự";
        }
        if (p.name() == null) {
            return "Hồ sơ chưa có họ tên";
        }
        for (Map<Integer, String> m : java.util.Arrays.asList(p.info, p.contact)) {
            for (String v : m.values()) {
                if (v.getBytes(StandardCharsets.UTF_8).length > 255) {
                    return "Có trường thông tin dài quá 255 byte";
                }
            }
        }
        if (CardCrypto.pad(ProfileTlv.encode(p.info)).length > INFO_CAPACITY) {
            return "Thông tin học vụ quá dài so với ô nhớ trên thẻ";
        }
        if (CardCrypto.pad(ProfileTlv.encode(p.contact)).length > CONTACT_CAPACITY) {
            return "Thông tin liên lạc quá dài so với ô nhớ trên thẻ";
        }
        if (p.photo != null && CardCrypto.pad(p.photo).length > PHOTO_CAPACITY) {
            return "Ảnh lớn hơn ô nhớ ảnh trên thẻ";
        }
        return null;
    }

    /** Sinh viên đang giữ thẻ (đang hoạt động hoặc đang khóa) thì cấp mới phải được đồng ý rõ ràng. */
    public static boolean hasCard(String dbStatus) {
        return "ACTIVE".equals(dbStatus) || "LOCKED".equals(dbStatus);
    }

    /** Mã số ngẫu nhiên; chữ số đầu khác 0 để mở bằng Excel không bị mất số. */
    public static String randomCode(int length) {
        StringBuilder sb = new StringBuilder();
        sb.append(1 + RANDOM.nextInt(9));
        while (sb.length() < length) {
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }

    /**
     * Kiểm thẻ trắng → xác thực quản trị → INIT_CARD → ghi 3 đối tượng đã mã hóa → xác thực RSA → ghi bảng the.
     * Xong không còn gì phải làm thêm trong CSDL.
     */
    public static void issue(CardClient card, CardRepository repo, Profile p, String pin, String puk, String adminPin,
            boolean reissueApproved) throws IssueException {
        try {
            if (!reissueApproved && hasCard(repo.cardStatus(p.maSv))) {
                throw new IssueException(Problem.NEEDS_REISSUE, false,
                        "Sinh viên đang có thẻ, chưa chọn cấp lại", null);
            }
        } catch (SQLException e) {
            throw new IssueException(Problem.DATABASE, false, "Lỗi CSDL: " + e.getMessage(), e);
        }

        // 1. thẻ phải trắng + 2. PIN quản trị
        try {
            CardClient.CardStatus st = card.status();
            if (st.state != 0) {
                throw new IssueException(Problem.NOT_BLANK, false, "Thẻ đang cắm không trắng (đã phát hành cho "
                        + st.cardId + (st.state == 2 ? ", đang bị khóa" : "") + ")", null);
            }
            card.verifyAdmin(adminPin);
        } catch (IssueException e) {
            throw e;
        } catch (CardClient.CardSwException e) {
            if (e.isWrongPin() || e.sw == 0x6983) {
                throw new IssueException(Problem.ADMIN_PIN, false, "PIN quản trị thẻ: " + e.getMessage(), e);
            }
            throw new IssueException(Problem.CARD, false, e.getMessage(), e);
        } catch (Exception e) {
            throw new IssueException(Problem.CARD, false, "Lỗi kết nối thẻ: " + e.getMessage(), e);
        }

        // 3. từ đây thẻ có thể đã bị ghi
        byte[][] key;
        try {
            card.initCard(p.maSv, pin, puk);
            key = card.publicKeyParts();
            card.verifyPin(pin);
            card.writeObject(CardClient.OBJ_INFO, ProfileTlv.encode(p.info));
            card.writeObject(CardClient.OBJ_CONTACT, ProfileTlv.encode(p.contact));
            if (p.photo != null) {
                card.writeObject(CardClient.OBJ_PHOTO, p.photo);
            }
            if (!card.authenticate(CardCrypto.rsaPublicKey(key[0], key[1]), p.maSv)) {
                throw new IssueException(Problem.CARD, true, "Thẻ ký không đúng bằng cặp khóa vừa sinh", null);
            }
        } catch (IssueException e) {
            throw e;
        } catch (Exception e) {
            throw new IssueException(Problem.CARD, !stillBlank(card), "Lỗi khi ghi thẻ: " + e.getMessage(), e);
        }

        // 4. ghi sổ sau cùng
        try {
            repo.saveIssuedCard(p.maSv, key[0], key[1]);
        } catch (SQLException e) {
            throw new IssueException(Problem.DATABASE, true,
                    "Thẻ đã khởi tạo nhưng chưa ghi được vào CSDL: " + e.getMessage(), e);
        }
    }

    private static boolean stillBlank(CardClient card) {
        try {
            return card.status().state == 0;
        } catch (Exception e) {
            return false;   // không đọc được thì coi như đã bị ghi: bắt rút thẻ cho chắc
        }
    }
}
