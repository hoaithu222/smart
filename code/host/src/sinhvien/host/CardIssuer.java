package sinhvien.host;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.LocalDate;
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

    /**
     * null nếu hồ sơ ghi được lên thẻ, ngược lại là lý do (kiểm trước khi đụng tới thẻ).
     * Kiểm theo đúng luật của {@link ProfileValidator} (ngày thật, SĐT Việt Nam, email, CCCD…) và {@link PhotoCheck} (ảnh JPEG
     * thật, đủ dấu kết thúc, vừa ô nhớ) - cùng một bộ luật với form nhập tay, nên dữ liệu nhập thẳng vào CSDL (không qua form)
     * cũng không lọt xuống thẻ nếu sai.
     */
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
        Map<Integer, String> all = new LinkedHashMap<Integer, String>(p.info);
        all.putAll(p.contact);
        all.put(ProfileTlv.MA_SV, p.maSv);
        ProfileValidator.Result r = ProfileValidator.validate(all, LocalDate.now());
        if (!r.ok()) {
            return "Hồ sơ " + p.maSv + " có dữ liệu không hợp lệ:\n" + r.message();
        }
        if (CardCrypto.pad(ProfileTlv.encode(p.info)).length > INFO_CAPACITY) {
            return "Thông tin học vụ quá dài so với ô nhớ trên thẻ";
        }
        if (CardCrypto.pad(ProfileTlv.encode(p.contact)).length > CONTACT_CAPACITY) {
            return "Thông tin liên lạc quá dài so với ô nhớ trên thẻ";
        }
        if (p.photo != null) {
            if (CardCrypto.pad(p.photo).length > PHOTO_CAPACITY) {
                return "Ảnh lớn hơn ô nhớ ảnh trên thẻ";
            }
            try {
                PhotoCheck.verifyCardJpeg(p.photo, PHOTO_CAPACITY);
            } catch (PhotoCheck.PhotoException e) {
                return "Ảnh của " + p.maSv + " không hợp lệ: " + e.getMessage();
            }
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

    /** Tuỳ chọn phát hành: số thẻ có quy tắc, khóa khôi phục (escrow), bắt đổi PIN lần đầu. */
    public static final class Options {
        /** Mã đơn vị trong số thẻ (KMA-yyyyMMdd-NNNNNN). null: thẻ không có số thẻ (kiểu cũ). */
        public String unit;
        /** Khóa trường để sinh khóa khôi phục. null: thẻ không có escrow. */
        public SchoolKey schoolKey;
        /** true: PIN truyền vào là PIN ban đầu/mặc định, thẻ bắt đổi ở lần dùng đầu. */
        public boolean pinMustChange;
        /** Nhãn chế độ PIN ghi vào CSDL: DEFAULT / RANDOM / OWN. */
        public String pinMode;
        /** Người phát hành (tên đăng nhập) để ghi vết. */
        public String issuer;

        /** Kiểu cũ: không số thẻ, không escrow, PIN do sinh viên tự đặt. */
        public static Options legacy() {
            return new Options();
        }

        /** Kiểu đầy đủ theo yêu cầu cô: số thẻ + escrow (nếu có khóa trường) + đổi PIN lần đầu theo chế độ PIN. */
        public static Options full(String unit, SchoolKey key, PinPolicy.Mode mode, String issuer) {
            Options o = new Options();
            o.unit = unit == null || unit.isEmpty() ? CardNumber.DEFAULT_UNIT : unit;
            o.schoolKey = key;
            o.pinMustChange = mode.mustChange();
            o.pinMode = mode.name();
            o.issuer = issuer;
            return o;
        }
    }

    /** Kết quả một lần phát hành thành công. */
    public static final class Result {
        public String cardNo;
        public boolean pinMustChange;
        public boolean escrow;
        public int kdfIter;
        public byte[][] publicKey;
    }

    /** Phát hành kiểu cũ (không số thẻ, không escrow, không bắt đổi PIN). */
    public static void issue(CardClient card, CardRepository repo, Profile p, String pin, String puk, String adminPin,
            boolean reissueApproved) throws IssueException {
        issue(card, repo, p, pin, puk, adminPin, reissueApproved, Options.legacy());
    }

    /**
     * Kiểm thẻ trắng → xác thực quản trị → INIT_CARD → ghi 3 đối tượng đã mã hóa → xác thực RSA → ghi bảng the.
     * Xong không còn gì phải làm thêm trong CSDL.
     *
     * Thứ tự quan trọng: PIN ban đầu (mặc định/ngẫu nhiên) KHÔNG cần mật khẩu riêng của sinh viên. Lúc ghi dữ liệu, người
     * phát hành đã VERIFY_ADMIN nên cổng "chưa đổi PIN" (6986) mở; cổng chỉ đóng với sinh viên sau khi rút thẻ ra.
     */
    public static Result issue(CardClient card, CardRepository repo, Profile p, String pin, String puk, String adminPin,
            boolean reissueApproved, Options opt) throws IssueException {
        if (opt == null) {
            opt = Options.legacy();
        }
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

        // 2b. số thẻ + khóa khôi phục (chưa đụng tới thẻ)
        Result res = new Result();
        CardRepository.IssueMeta meta = new CardRepository.IssueMeta();
        byte[] escrowKey = null;
        if (opt.unit != null) {
            try {
                res.cardNo = repo.nextCardNo(opt.unit, LocalDate.now());
            } catch (SQLException e) {
                throw new IssueException(Problem.DATABASE, false, "Lỗi CSDL khi cấp số thẻ: " + e.getMessage(), e);
            }
            meta.soThe = res.cardNo;
            if (opt.schoolKey != null) {
                meta.escrowNonce = SchoolKey.newNonce();
                escrowKey = opt.schoolKey.escrowKey(res.cardNo, meta.escrowNonce);
                res.escrow = true;
            }
        }
        res.pinMustChange = opt.pinMustChange;
        meta.cheDoPin = opt.pinMode;
        meta.nguoiPhatHanh = opt.issuer;

        // 3. từ đây thẻ có thể đã bị ghi
        byte[][] key;
        try {
            card.initCard(p.maSv, pin, puk, res.cardNo, escrowKey, opt.pinMustChange);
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
            meta.kdfIter = card.status().kdfIter;
            res.kdfIter = meta.kdfIter;
        } catch (IssueException e) {
            throw e;
        } catch (Exception e) {
            throw new IssueException(Problem.CARD, !stillBlank(card), "Lỗi khi ghi thẻ: " + e.getMessage(), e);
        }
        res.publicKey = key;

        // 4. ghi sổ sau cùng
        try {
            repo.saveIssuedCard(p.maSv, key[0], key[1], meta);
        } catch (SQLException e) {
            throw new IssueException(Problem.DATABASE, true,
                    "Thẻ đã khởi tạo nhưng chưa ghi được vào CSDL: " + e.getMessage(), e);
        }
        return res;
    }

    private static boolean stillBlank(CardClient card) {
        try {
            return card.status().state == 0;
        } catch (Exception e) {
            return false;   // không đọc được thì coi như đã bị ghi: bắt rút thẻ cho chắc
        }
    }
}
