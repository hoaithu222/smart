package sinhvien.host;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tầng CSDL (JDBC thuần). Mọi câu SQL ở đây viết theo cú pháp chung, chạy được trên
 * SQL Server và SQLite (không dùng TOP/LIMIT - giới hạn số dòng bằng setMaxRows;
 * nhóm theo ngày bằng phép chia số nguyên trên cột thoi_gian).
 * Giao diện gọi CardClient để nói chuyện với thẻ, gọi CardRepository để ghi sổ.
 */
public class CardRepository {

    /** Kết quả ghi một biên nhận. */
    public enum RecordResult { OK, BAD_SIGNATURE, REPLAY, UNKNOWN_CARD, BAD_TYPE }

    // ------------------------------------------------------------ kiểu dữ liệu

    public static class UserAccount {
        public String username, role, fullName;
    }

    public static class StudentRow {
        public String maSv, hoTen, lop, khoaNganh, trangThaiThe, lyDoKhoa;
        public int soDu;          // số dư theo biên nhận gần nhất (nghìn đồng), -1 nếu chưa có
    }

    /**
     * Một dòng bảng the (một lần phát hành). Không có PIN/PUK/DEK/khóa khôi phục: CSDL không lưu bí mật nào của thẻ.
     * Chỉ có khóa CÔNG KHAI RSA và các thông tin quản lý (số thẻ, nonce của escrow, số vòng KDF, kiểu PIN, ngày kích hoạt…).
     */
    public static class CardRow {
        public int id;
        public String maSv, trangThai, lyDoKhoa, ngayPhatHanh, modulusHex, exponentHex;
        /** Số thẻ KMA-yyyyMMdd-NNNNNN; null với thẻ phát hành trước khi có quy tắc. */
        public String soThe;
        /** Nonce ngẫu nhiên của escrow (không bí mật): khóa khôi phục = HMAC(khóa trường, số thẻ ‖ nonce). null: thẻ không có escrow. */
        public String escrowNonce;
        public int kdfIter;
        /** DEFAULT / RANDOM / OWN: cách cấp PIN ban đầu. */
        public String cheDoPin;
        public String nguoiPhatHanh;
        /** Thời điểm sinh viên đổi PIN lần đầu (kích hoạt); null: chưa. */
        public String ngayKichHoat;
        /** SHA-256 của modulus RSA (hex 64 ký tự): "vân tay" khóa công khai để đối chiếu bằng mắt. */
        public String vanTayKhoa;
    }

    /** Thông tin quản lý ghi cùng lần phát hành (bảng the). */
    public static class IssueMeta {
        public String soThe, escrowNonce, cheDoPin, nguoiPhatHanh;
        public int kdfIter;
    }

    public static class TxRow {
        public String maSv, hoTen, loai, dichVu;
        public int giaTri, soDuSau, boDem;
        public long thoiGian;
    }

    public static class Room {
        public int code;
        public String name;

        public String toString() {
            return name + String.format("  (%04X)", code);
        }
    }

    public static class DayTotal {
        public long dayStart;     // giây
        public long topup, pay;
        public int checkins;
    }

    private final Connection conn;
    /** Khóa trường: khác null thì ảnh trong CSDL được mã hóa AES-GCM khi ghi và giải mã khi đọc. */
    private SchoolKey schoolKey;

    public CardRepository(Connection conn) {
        this.conn = conn;
    }

    public void setSchoolKey(SchoolKey key) {
        this.schoolKey = key;
    }

    public SchoolKey schoolKey() {
        return schoolKey;
    }

    public Connection connection() {
        return conn;
    }

    public String productName() throws SQLException {
        return conn.getMetaData().getDatabaseProductName();
    }

    /** Chạy file .sql: bỏ dòng chú thích --, tách câu theo dấu ;. */
    public void runScript(InputStream sql) throws IOException, SQLException {
        BufferedReader r = new BufferedReader(new InputStreamReader(sql, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) {
            String t = line.trim();
            if (t.startsWith("--") || t.isEmpty()) {
                continue;
            }
            sb.append(line).append('\n');
        }
        r.close();
        try (Statement st = conn.createStatement()) {
            for (String stmt : sb.toString().split(";")) {
                if (!stmt.trim().isEmpty()) {
                    st.execute(stmt);
                }
            }
        }
    }

    // ------------------------------------------------------------ đăng nhập

    /** Trả về tài khoản nếu đúng mật khẩu, null nếu sai. Mật khẩu băm SHA-256(salt + mật khẩu). */
    public UserAccount login(String username, String password) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT mat_khau_bam, salt, vai_tro, ho_ten FROM nguoi_dung WHERE ten_dang_nhap = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                String expect = rs.getString(1);
                String actual = sha256Hex(rs.getString(2) + password);
                if (!MessageDigest.isEqual(expect.getBytes(StandardCharsets.US_ASCII),
                        actual.getBytes(StandardCharsets.US_ASCII))) {
                    return null;
                }
                UserAccount u = new UserAccount();
                u.username = username;
                u.role = rs.getString(3);
                u.fullName = rs.getString(4);
                return u;
            }
        }
    }

    // ------------------------------------------------------------ sinh viên

    /** Thêm mới hoặc cập nhật hồ sơ (UPDATE trước, không có dòng nào thì INSERT - chạy được mọi CSDL). */
    public void upsertStudent(Map<Integer, String> f, byte[] photo) throws SQLException {
        String maSv = f.get(ProfileTlv.MA_SV);
        // Nhóm 1: cột trùng với thông tin trên thẻ (luôn ghi đè theo form)
        String[] cols = {"ho_ten", "ngay_sinh", "gioi_tinh", "que_quan", "lop", "khoa_nganh", "khoa_hoc",
            "han_the", "sdt", "email"};
        int[] tags = {ProfileTlv.HO_TEN, ProfileTlv.NGAY_SINH, ProfileTlv.GIOI_TINH, ProfileTlv.QUE_QUAN,
            ProfileTlv.LOP, ProfileTlv.KHOA_NGANH, ProfileTlv.KHOA_HOC, ProfileTlv.HAN_THE, ProfileTlv.SDT,
            ProfileTlv.EMAIL};
        // Nhóm 2: cột CHỈ có ở CSDL (không bao giờ xuống thẻ). Form không có thì GIỮ giá trị cũ (COALESCE), để màn
        // "sửa thông tin trên thẻ" không vô tình xóa số CCCD / địa chỉ thường trú mà thẻ không hề giữ.
        String[] dbCols = {"so_cccd", "dia_chi_thuong_tru"};
        int[] dbTags = ProfileTlv.DB_ONLY_TAGS;
        StringBuilder set = new StringBuilder();
        for (String c : cols) {
            set.append(c).append(" = ?, ");
        }
        for (String c : dbCols) {
            set.append(c).append(" = COALESCE(?, ").append(c).append("), ");
        }
        byte[] stored = schoolKey == null ? photo : schoolKey.encryptPhoto(maSv, photo);
        int updated;
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE sinh_vien SET " + set + "anh = ? WHERE ma_sv = ?")) {
            int i = 1;
            for (int t : tags) {
                ps.setString(i++, f.get(t));
            }
            for (int t : dbTags) {
                ps.setString(i++, f.get(t));
            }
            ps.setBytes(i++, stored);
            ps.setString(i, maSv);
            updated = ps.executeUpdate();
        }
        if (updated > 0) {
            return;
        }
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO sinh_vien (ma_sv, " + String.join(", ", cols)
                + ", " + String.join(", ", dbCols) + ", anh) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)")) {
            ps.setString(1, maSv);
            int i = 2;
            for (int t : tags) {
                ps.setString(i++, f.get(t));
            }
            for (int t : dbTags) {
                ps.setString(i++, f.get(t));
            }
            ps.setBytes(i, stored);
            ps.executeUpdate();
        }
    }

    /** Đã có hồ sơ mã này chưa (không phân biệt hoa thường: SQL Server coi "ct01" và "CT01" là một). */
    public boolean studentExists(String maSv) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM sinh_vien WHERE UPPER(ma_sv) = UPPER(?)")) {
            ps.setString(1, maSv);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    /** Thêm sinh viên MỚI (chưa cấp thẻ). Trả false, không ghi gì, nếu mã đã có: không bao giờ đè hồ sơ cũ. */
    public boolean insertStudent(Map<Integer, String> f, byte[] photo) throws SQLException {
        if (studentExists(f.get(ProfileTlv.MA_SV))) {
            return false;
        }
        upsertStudent(f, photo);
        return true;
    }

    public void updateContact(String maSv, String queQuan, String sdt, String email) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE sinh_vien SET que_quan = ?, sdt = ?, email = ? WHERE ma_sv = ?")) {
            ps.setString(1, queQuan);
            ps.setString(2, sdt);
            ps.setString(3, email);
            ps.setString(4, maSv);
            ps.executeUpdate();
        }
    }

    /** Hồ sơ theo TLV tag (ProfileTlv.*), gồm cả trường chỉ-ở-CSDL (CCCD, thường trú); null nếu không có. */
    public Map<Integer, String> findStudent(String maSv) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT ho_ten, ngay_sinh, gioi_tinh, que_quan, lop,"
                + " khoa_nganh, khoa_hoc, han_the, sdt, email, so_cccd, dia_chi_thuong_tru FROM sinh_vien WHERE ma_sv = ?")) {
            ps.setString(1, maSv);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Map<Integer, String> m = new LinkedHashMap<Integer, String>();
                m.put(ProfileTlv.MA_SV, maSv);
                int[] tags = {ProfileTlv.HO_TEN, ProfileTlv.NGAY_SINH, ProfileTlv.GIOI_TINH, ProfileTlv.QUE_QUAN,
                    ProfileTlv.LOP, ProfileTlv.KHOA_NGANH, ProfileTlv.KHOA_HOC, ProfileTlv.HAN_THE, ProfileTlv.SDT,
                    ProfileTlv.EMAIL, ProfileTlv.CCCD, ProfileTlv.THUONG_TRU};
                for (int i = 0; i < tags.length; i++) {
                    String v = rs.getString(i + 1);
                    if (v != null) {
                        m.put(tags[i], v);
                    }
                }
                return m;
            }
        }
    }

    /** Ảnh gốc của sinh viên (đã giải mã nếu CSDL lưu mã hóa). Lỗi giải mã (sai khóa trường / dữ liệu bị sửa) ném SQLException. */
    public byte[] findPhoto(String maSv) throws SQLException {
        byte[] raw = findPhotoRaw(maSv);
        if (raw == null || schoolKey == null) {
            return raw;
        }
        try {
            return schoolKey.decryptPhoto(maSv, raw);
        } catch (java.io.IOException e) {
            throw new SQLException(e.getMessage(), e);
        }
    }

    /** Byte ảnh đúng như đang nằm trong CSDL (có thể là bản mã). Dùng để kiểm chứng ảnh đã được mã hóa. */
    public byte[] findPhotoRaw(String maSv) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT anh FROM sinh_vien WHERE ma_sv = ?")) {
            ps.setString(1, maSv);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBytes(1) : null;
            }
        }
    }

    /** Danh sách sinh viên + trạng thái thẻ mới nhất + số dư theo biên nhận gần nhất. */
    public List<StudentRow> listStudents(String keyword) throws SQLException {
        String k = keyword == null ? "" : keyword.trim();
        String sql = "SELECT s.ma_sv, s.ho_ten, s.lop, s.khoa_nganh,"
                + " (SELECT t.trang_thai FROM the t WHERE t.ma_sv = s.ma_sv AND t.id ="
                + "    (SELECT MAX(t2.id) FROM the t2 WHERE t2.ma_sv = s.ma_sv)) AS trang_thai,"
                + " (SELECT t.ly_do_khoa FROM the t WHERE t.ma_sv = s.ma_sv AND t.id ="
                + "    (SELECT MAX(t2.id) FROM the t2 WHERE t2.ma_sv = s.ma_sv)) AS ly_do,"
                // số dư theo biên nhận nạp/trả gần nhất CỦA THẺ MỚI NHẤT (thẻ cũ đã thu hồi không còn là ví của sinh viên)
                + " (SELECT g.so_du_sau FROM giao_dich g WHERE g.the_id = (SELECT MAX(t3.id) FROM the t3 WHERE t3.ma_sv = s.ma_sv)"
                + "    AND g.loai <> 'CHECKIN' AND g.bo_dem ="
                + "    (SELECT MAX(g2.bo_dem) FROM giao_dich g2 WHERE g2.the_id = g.the_id AND g2.loai <> 'CHECKIN')) AS so_du"
                + " FROM sinh_vien s"
                + " WHERE ? = '' OR s.ma_sv LIKE ? OR s.ho_ten LIKE ? OR s.lop LIKE ?"
                + " ORDER BY s.ma_sv";
        List<StudentRow> out = new ArrayList<StudentRow>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            String like = "%" + k + "%";
            ps.setString(1, k);
            ps.setString(2, like);
            ps.setString(3, like);
            ps.setString(4, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StudentRow r = new StudentRow();
                    r.maSv = rs.getString(1);
                    r.hoTen = rs.getString(2);
                    r.lop = rs.getString(3);
                    r.khoaNganh = rs.getString(4);
                    r.trangThaiThe = rs.getString(5) == null ? "CHƯA CẤP" : rs.getString(5);
                    r.lyDoKhoa = rs.getString(6);
                    int soDu = rs.getInt(7);
                    r.soDu = rs.wasNull() ? -1 : soDu;
                    out.add(r);
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------ thẻ

    /** Ghi khóa công khai của thẻ vừa phát hành; thẻ cũ (nếu có) chuyển REVOKED. Không có thông tin quản lý đi kèm. */
    public void saveIssuedCard(String maSv, byte[] modulus, byte[] exponent) throws SQLException {
        saveIssuedCard(maSv, modulus, exponent, null);
    }

    /**
     * Ghi thẻ vừa phát hành: khóa công khai + số thẻ + nonce escrow + số vòng KDF + kiểu PIN + người phát hành + vân tay khóa.
     * Thẻ cũ (nếu có) chuyển REVOKED trong CÙNG giao dịch: hoặc đổi hết, hoặc không đổi gì.
     * Số thẻ trùng (hai máy cấp cùng lúc) vi phạm UNIQUE -> SQLException, giao dịch hoàn tác.
     */
    public void saveIssuedCard(String maSv, byte[] modulus, byte[] exponent, IssueMeta meta) throws SQLException {
        boolean oldAuto = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try {
            try (PreparedStatement old = conn.prepareStatement(
                    "UPDATE the SET trang_thai = 'REVOKED' WHERE ma_sv = ? AND trang_thai <> 'REVOKED'")) {
                old.setString(1, maSv);
                old.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO the (ma_sv, rsa_modulus, rsa_exponent, trang_thai, so_the, escrow_nonce, kdf_iter,"
                    + " che_do_pin, nguoi_phat_hanh, van_tay_khoa) VALUES (?,?,?,'ACTIVE',?,?,?,?,?,?)")) {
                ps.setString(1, maSv);
                ps.setString(2, hexNoSpace(modulus));
                ps.setString(3, hexNoSpace(exponent));
                ps.setString(4, meta == null ? null : meta.soThe);
                ps.setString(5, meta == null ? null : meta.escrowNonce);
                if (meta == null || meta.kdfIter == 0) {
                    ps.setNull(6, java.sql.Types.INTEGER);
                } else {
                    ps.setInt(6, meta.kdfIter);
                }
                ps.setString(7, meta == null ? null : meta.cheDoPin);
                ps.setString(8, meta == null ? null : meta.nguoiPhatHanh);
                ps.setString(9, keyFingerprint(modulus));
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(oldAuto);
        }
    }

    /** Khóa công khai của thẻ ACTIVE, null nếu không có (chưa phát hành / đã khóa / đã thu hồi). */
    public PublicKey activePublicKey(String maSv) throws SQLException, GeneralSecurityException {
        byte[][] p = activePublicKeyParts(maSv);
        return p == null ? null : CardCrypto.rsaPublicKey(p[0], p[1]);
    }

    public byte[][] activePublicKeyParts(String maSv) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT rsa_modulus, rsa_exponent FROM the WHERE ma_sv = ? AND trang_thai = 'ACTIVE'")) {
            ps.setString(1, maSv);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new byte[][] {AppConfig.hex(rs.getString(1)), AppConfig.hex(rs.getString(2))};
            }
        }
    }

    /** Trạng thái thẻ mới nhất trong CSDL: ACTIVE / LOCKED / REVOKED, null nếu chưa cấp. */
    public String cardStatus(String maSv) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT trang_thai FROM the WHERE ma_sv = ? AND id ="
                + " (SELECT MAX(id) FROM the WHERE ma_sv = ?)")) {
            ps.setString(1, maSv);
            ps.setString(2, maSv);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    /** SHA-256 của modulus (bỏ byte 00 đầu nếu có), hex thường 64 ký tự: "vân tay" khóa công khai. */
    public static String keyFingerprint(byte[] modulus) {
        int skip = 0;
        while (skip < modulus.length - 1 && modulus[skip] == 0) {
            skip++;
        }
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(Arrays.copyOfRange(modulus, skip, modulus.length));
            return hexNoSpace(h).toLowerCase();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Số thẻ kế tiếp trong ngày: KMA-yyyyMMdd-NNNNNN với NNNNNN = số lớn nhất đã cấp trong ngày + 1.
     * Chỉ ĐỀ XUẤT số; chỗ chặn trùng thật sự là chỉ mục UNIQUE uq_the_so_the khi ghi ({@link #saveIssuedCard}).
     */
    public String nextCardNo(String unit, java.time.LocalDate date) throws SQLException {
        String prefix = CardNumber.dayPrefix(unit, date);
        try (PreparedStatement ps = conn.prepareStatement("SELECT MAX(so_the) FROM the WHERE so_the LIKE ?")) {
            ps.setString(1, prefix + "%");
            try (ResultSet rs = ps.executeQuery()) {
                String max = rs.next() ? rs.getString(1) : null;
                int seq = 1;
                if (max != null && CardNumber.isValid(max)) {
                    seq = CardNumber.seqOf(max) + 1;
                }
                return CardNumber.format(unit, date, seq);
            }
        }
    }

    /** Dòng thẻ ACTIVE của sinh viên, null nếu không có. */
    public CardRow activeCard(String maSv) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(CARD_COLUMNS + " WHERE ma_sv = ? AND trang_thai = 'ACTIVE'")) {
            ps.setString(1, maSv);
            List<CardRow> l = readCards(ps);
            return l.isEmpty() ? null : l.get(0);
        }
    }

    /** Ghi nhận sinh viên đã đổi PIN lần đầu (kích hoạt thẻ). Chỉ ghi lần đầu, các lần sau giữ nguyên. */
    public void markActivated(String maSv) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE the SET ngay_kich_hoat = ? WHERE ma_sv = ? AND trang_thai = 'ACTIVE' AND ngay_kich_hoat IS NULL")) {
            ps.setString(1, java.time.LocalDateTime.now().format(
                    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            ps.setString(2, maSv);
            ps.executeUpdate();
        }
    }

    /** Admin cấp lại PIN: thẻ về trạng thái "chưa kích hoạt" cho tới khi sinh viên đổi PIN tạm. */
    public void markDeactivated(String maSv) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE the SET ngay_kich_hoat = NULL WHERE ma_sv = ? AND trang_thai = 'ACTIVE'")) {
            ps.setString(1, maSv);
            ps.executeUpdate();
        }
    }

    /** Mọi lần phát hành của một sinh viên, mới nhất trước. */
    public List<CardRow> cardsOf(String maSv) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(CARD_COLUMNS + " WHERE ma_sv = ? ORDER BY id DESC")) {
            ps.setString(1, maSv);
            return readCards(ps);
        }
    }

    /** Mọi dòng thẻ của toàn trường, mới nhất trước (dùng khi xuất file). */
    public List<CardRow> allCards() throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(CARD_COLUMNS + " ORDER BY id DESC")) {
            return readCards(ps);
        }
    }

    private static final String CARD_COLUMNS =
            "SELECT id, ma_sv, trang_thai, ly_do_khoa, ngay_phat_hanh, rsa_modulus, rsa_exponent, so_the,"
            + " escrow_nonce, kdf_iter, che_do_pin, nguoi_phat_hanh, ngay_kich_hoat, van_tay_khoa FROM the";

    private static List<CardRow> readCards(PreparedStatement ps) throws SQLException {
        List<CardRow> out = new ArrayList<CardRow>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                CardRow c = new CardRow();
                c.id = rs.getInt(1);
                c.maSv = rs.getString(2);
                c.trangThai = rs.getString(3);
                c.lyDoKhoa = rs.getString(4);
                c.ngayPhatHanh = rs.getString(5);
                c.modulusHex = rs.getString(6);
                c.exponentHex = rs.getString(7);
                c.soThe = rs.getString(8);
                c.escrowNonce = rs.getString(9);
                c.kdfIter = rs.getInt(10);
                c.cheDoPin = rs.getString(11);
                c.nguoiPhatHanh = rs.getString(12);
                c.ngayKichHoat = rs.getString(13);
                c.vanTayKhoa = rs.getString(14);
                out.add(c);
            }
        }
        return out;
    }

    /** Khóa (báo mất) / mở khóa trong CSDL - không cần có thẻ. */
    public void setCardStatus(String maSv, String status, String reason) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE the SET trang_thai = ?, ly_do_khoa = ? WHERE ma_sv = ? AND trang_thai <> 'REVOKED'")) {
            ps.setString(1, status);
            ps.setString(2, reason);
            ps.setString(3, maSv);
            ps.executeUpdate();
        }
    }

    public void setCardStatus(String maSv, String status) throws SQLException {
        setCardStatus(maSv, status, null);
    }

    // ------------------------------------------------------------ biên nhận

    /**
     * Kiểm chữ ký bằng khóa công khai trong CSDL, kiểm bộ đếm tăng dần rồi mới ghi.
     * Biên nhận giả / phát lại đều bị từ chối.
     */
    public RecordResult recordReceipt(String maSv, CardClient.Receipt r, String service)
            throws SQLException, GeneralSecurityException {
        PublicKey key = activePublicKey(maSv);
        if (key == null) {
            return RecordResult.UNKNOWN_CARD;
        }
        // F-10: chỉ 3 loại biên nhận hợp lệ. Chữ ký xác thực thẻ (AUTH_CARD) mang tiền tố 0x41 và thẻ ký cho
        // challenge tùy ý, nên không được để nó lọt vào sổ như một biên nhận.
        if (r.type != CardClient.TX_TOPUP && r.type != CardClient.TX_PAY && r.type != CardClient.TX_CHECKIN) {
            return RecordResult.BAD_TYPE;
        }
        if (!CardCrypto.verify(key, CardCrypto.receiptMessage(maSv, r), r.signature)) {
            return RecordResult.BAD_SIGNATURE;
        }
        boolean oldAuto = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try {
            // R-06: bộ đếm là của TỪNG THẺ (chạy lại từ 0 khi phát hành thẻ mới cho cùng mã SV), nên sổ ghi kèm
            // mã dòng `the` đang ACTIVE (the_id) và so bộ đếm với bo_dem_cuoi của đúng dòng đó.
            int theId = activeCardId(maSv);
            if (theId < 0) {
                conn.rollback();
                return RecordResult.UNKNOWN_CARD;
            }
            if (r.counter <= lastCounterOfCard(theId)) {
                conn.rollback();
                return RecordResult.REPLAY;
            }
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO giao_dich (ma_sv, the_id, loai, gia_tri,"
                    + " so_du_sau, bo_dem, thoi_gian, nonce, chu_ky, dich_vu) VALUES (?,?,?,?,?,?,?,?,?,?)")) {
                ps.setString(1, maSv);
                ps.setInt(2, theId);
                ps.setString(3, typeName(r.type));
                ps.setInt(4, r.value);
                ps.setInt(5, r.balance);
                ps.setInt(6, r.counter);
                ps.setLong(7, r.time());
                ps.setString(8, hexNoSpace(Arrays.copyOfRange(r.timeAndNonce, 4, 12)));
                ps.setString(9, hexNoSpace(r.signature));
                ps.setString(10, service);
                ps.executeUpdate();
            }
            try (PreparedStatement up = conn.prepareStatement("UPDATE the SET bo_dem_cuoi = ? WHERE id = ?")) {
                up.setInt(1, r.counter);
                up.setInt(2, theId);
                up.executeUpdate();
            }
            conn.commit();
            return RecordResult.OK;
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(oldAuto);
        }
    }

    public int lastCounter(String maSv) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT bo_dem_cuoi FROM the WHERE ma_sv = ? AND trang_thai = 'ACTIVE'")) {
            ps.setString(1, maSv);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Mã dòng `the` đang ACTIVE của sinh viên (mỗi sinh viên tối đa một), -1 nếu không có. */
    public int activeCardId(String maSv) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id FROM the WHERE ma_sv = ? AND trang_thai = 'ACTIVE'")) {
            ps.setString(1, maSv);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }

    /** Bộ đếm đã ghi sổ của một thẻ (một dòng `the`). */
    public int lastCounterOfCard(int theId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT bo_dem_cuoi FROM the WHERE id = ?")) {
            ps.setInt(1, theId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Lịch sử biên nhận của thẻ đang ACTIVE (không lẫn biên nhận của thẻ cũ đã thu hồi), mới nhất trước. */
    public List<TxRow> historyOfActiveCard(String maSv, int limit) throws SQLException {
        String sql = "SELECT g.ma_sv, s.ho_ten, g.loai, g.dich_vu, g.gia_tri, g.so_du_sau, g.bo_dem, g.thoi_gian"
                + " FROM giao_dich g JOIN sinh_vien s ON s.ma_sv = g.ma_sv"
                + " WHERE g.the_id = (SELECT t.id FROM the t WHERE t.ma_sv = ? AND t.trang_thai = 'ACTIVE')"
                + " ORDER BY g.thoi_gian DESC, g.id DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSv);
            ps.setMaxRows(limit);
            return readTx(ps);
        }
    }

    /** Lịch sử của một sinh viên (maSv = null: toàn trường), mới nhất trước. */
    public List<TxRow> history(String maSv, int limit) throws SQLException {
        String sql = "SELECT g.ma_sv, s.ho_ten, g.loai, g.dich_vu, g.gia_tri, g.so_du_sau, g.bo_dem, g.thoi_gian"
                + " FROM giao_dich g JOIN sinh_vien s ON s.ma_sv = g.ma_sv"
                + (maSv == null ? "" : " WHERE g.ma_sv = ?")
                + " ORDER BY g.thoi_gian DESC, g.id DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (maSv != null) {
                ps.setString(1, maSv);
            }
            ps.setMaxRows(limit);
            return readTx(ps);
        }
    }

    /** Lượt điểm danh của một phòng từ thời điểm fromSec. */
    public List<TxRow> checkins(int room, long fromSec) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT g.ma_sv, s.ho_ten, g.loai, g.dich_vu, g.gia_tri, g.so_du_sau, g.bo_dem, g.thoi_gian"
                + " FROM giao_dich g JOIN sinh_vien s ON s.ma_sv = g.ma_sv"
                + " WHERE g.loai = 'CHECKIN' AND g.gia_tri = ? AND g.thoi_gian >= ?"
                + " ORDER BY g.thoi_gian DESC")) {
            ps.setInt(1, room);
            ps.setLong(2, fromSec);
            return readTx(ps);
        }
    }

    private static List<TxRow> readTx(PreparedStatement ps) throws SQLException {
        List<TxRow> out = new ArrayList<TxRow>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                TxRow t = new TxRow();
                t.maSv = rs.getString(1);
                t.hoTen = rs.getString(2);
                t.loai = rs.getString(3);
                t.dichVu = rs.getString(4);
                t.giaTri = rs.getInt(5);
                t.soDuSau = rs.getInt(6);
                t.boDem = rs.getInt(7);
                t.thoiGian = rs.getLong(8);
                out.add(t);
            }
        }
        return out;
    }

    // ------------------------------------------------------------ thống kê

    public List<Room> rooms() throws SQLException {
        List<Room> out = new ArrayList<Room>();
        try (Statement st = conn.createStatement();
                ResultSet rs = st.executeQuery("SELECT ma_phong, ten_phong FROM phong ORDER BY ma_phong")) {
            while (rs.next()) {
                Room r = new Room();
                r.code = rs.getInt(1);
                r.name = rs.getString(2);
                out.add(r);
            }
        }
        return out;
    }

    public int countStudents() throws SQLException {
        return scalarInt("SELECT COUNT(*) FROM sinh_vien");
    }

    public int countActiveCards() throws SQLException {
        return scalarInt("SELECT COUNT(*) FROM the WHERE trang_thai = 'ACTIVE'");
    }

    public int countCheckinsSince(long fromSec) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM giao_dich WHERE loai = 'CHECKIN' AND thoi_gian >= ?")) {
            ps.setLong(1, fromSec);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** Tổng tiền theo loại giao dịch (nghìn đồng). */
    public long sumByType(String type) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COALESCE(SUM(gia_tri), 0) FROM giao_dich WHERE loai = ?")) {
            ps.setString(1, type);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    /** Tổng chi theo dịch vụ. */
    public Map<String, Long> payByService() throws SQLException {
        Map<String, Long> out = new LinkedHashMap<String, Long>();
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(
                "SELECT COALESCE(dich_vu, 'Khác') AS dv, SUM(gia_tri) AS tong FROM giao_dich"
                + " WHERE loai = 'PAY' GROUP BY COALESCE(dich_vu, 'Khác') ORDER BY tong DESC")) {
            while (rs.next()) {
                out.put(rs.getString(1), rs.getLong(2));
            }
        }
        return out;
    }

    /**
     * Tổng nạp / chi / lượt điểm danh theo ngày (giờ Việt Nam, UTC+7) cho `days` ngày gần nhất.
     * Gộp trong Java để không phụ thuộc hàm ngày giờ riêng của từng CSDL.
     */
    public List<DayTotal> dailyTotals(int days, long nowSec) throws SQLException {
        long tz = 7 * 3600L;
        long today = ((nowSec + tz) / 86400L) * 86400L - tz;
        long from = today - (days - 1) * 86400L;
        DayTotal[] arr = new DayTotal[days];
        for (int i = 0; i < days; i++) {
            arr[i] = new DayTotal();
            arr[i].dayStart = from + i * 86400L;
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT loai, gia_tri, thoi_gian FROM giao_dich WHERE thoi_gian >= ?")) {
            ps.setLong(1, from);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int idx = (int) ((rs.getLong(3) - from) / 86400L);
                    if (idx < 0 || idx >= days) {
                        continue;
                    }
                    String loai = rs.getString(1);
                    if ("TOPUP".equals(loai)) {
                        arr[idx].topup += rs.getInt(2);
                    } else if ("PAY".equals(loai)) {
                        arr[idx].pay += rs.getInt(2);
                    } else {
                        arr[idx].checkins++;
                    }
                }
            }
        }
        return Arrays.asList(arr);
    }

    private int scalarInt(String sql) throws SQLException {
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    public static String typeName(int type) {
        return type == CardClient.TX_TOPUP ? "TOPUP" : type == CardClient.TX_PAY ? "PAY" : "CHECKIN";
    }

    static String hexNoSpace(byte[] b) {
        return CardCrypto.hex(b).replace(" ", "");
    }

    public static String sha256Hex(String s) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return hexNoSpace(h).toLowerCase();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
