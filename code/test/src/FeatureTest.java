import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import sinhvien.host.AppConfig;
import sinhvien.host.CardClient;
import sinhvien.host.CardIssuer;
import sinhvien.host.CardNumber;
import sinhvien.host.CardRepository;
import sinhvien.host.DatabaseBootstrap;
import sinhvien.host.Permissions;
import sinhvien.host.PhotoCheck;
import sinhvien.host.PinPolicy;
import sinhvien.host.ProfileTlv;
import sinhvien.host.ProfileValidator;
import sinhvien.host.SchoolKey;
import sinhvien.host.SimCardChannel;

/**
 * Kiểm thử các tính năng theo yêu cầu của cô (buổi 16/12/2026): PIN mặc định + bắt đổi lần đầu, khóa PIN sau 3 lần sai,
 * KDF PBKDF2, escrow (cấp lại PIN khi quên cả PIN lẫn PUK mà dữ liệu vẫn giải mã được), số thẻ có quy tắc, kiểm dữ liệu
 * (ngày sinh, SĐT, email, CCCD, ảnh), trường chỉ lưu CSDL, ảnh mã hóa trong CSDL, ma trận phân quyền.
 *
 * Chạy bằng run-feature-test.cmd (thẻ giả lập jCardSim + SQLite tạm, không cần JCIDE / SQL Server).
 * Đối chiếu độc lập mật mã (PBKDF2 của JDK so với applet) nằm ở DeepTest.
 */
public class FeatureTest {

    static final String ADMIN = "87654321", ADMIN_PUK = "876543210987";
    static final String DEFAULT_PIN = "111111", PUK = "55667788", OWN_PIN = "483920";
    static int passed, failed;

    interface Op {
        void run() throws Exception;
    }

    static void check(String name, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("OK   " + name);
        } else {
            failed++;
            System.out.println("SAI  " + name);
        }
    }

    /** Mã SW của một thao tác với thẻ: 0x9000 nếu thành công, -1 nếu lỗi khác. */
    static int sw(Op op) {
        try {
            op.run();
            return 0x9000;
        } catch (CardClient.CardSwException e) {
            return e.sw;
        } catch (Exception e) {
            return -1;
        }
    }

    static void section(String s) {
        System.out.println("\n== " + s);
    }

    static byte[] jpeg(int w, int h) throws Exception {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                img.setRGB(x, y, (x * 255 / w) << 16 | (y * 255 / h) << 8 | 0x80);
            }
        }
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        ImageIO.write(img, "jpg", o);
        return o.toByteArray();
    }

    static Map<Integer, String> student(String id, String name, String birth, String gender, String cccd) {
        Map<Integer, String> m = new LinkedHashMap<Integer, String>();
        m.put(ProfileTlv.MA_SV, id);
        m.put(ProfileTlv.HO_TEN, name);
        m.put(ProfileTlv.NGAY_SINH, birth);
        m.put(ProfileTlv.GIOI_TINH, gender);
        m.put(ProfileTlv.LOP, "CT7A");
        m.put(ProfileTlv.KHOA_NGANH, "Công nghệ thông tin");
        m.put(ProfileTlv.KHOA_HOC, "CT7 (2022–2027)");
        m.put(ProfileTlv.HAN_THE, "30/06/2028");
        m.put(ProfileTlv.QUE_QUAN, "Hà Nội");
        m.put(ProfileTlv.SDT, "0912345678");
        m.put(ProfileTlv.EMAIL, "an@actvn.edu.vn");
        if (cccd != null) {
            m.put(ProfileTlv.CCCD, cccd);
            m.put(ProfileTlv.THUONG_TRU, "Số 1 Phố Huế, Hà Nội");
        }
        return m;
    }

    static AppConfig cfg;
    static CardRepository repo;
    static SimCardChannel sim;
    static CardClient c;

    static void newBlankCard() {
        sim.replaceWithBlankCard();
        sim.insert();
    }

    public static void main(String[] args) throws Exception {
        File dir = Files.createTempDirectory("feature-test").toFile();
        File props = new File(dir, "t.properties");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(props), StandardCharsets.UTF_8)) {
            w.write("card.mode=jcardsim\ncard.sim.adminPin=" + ADMIN + "\ncard.sim.adminPuk=" + ADMIN_PUK
                    + "\nlog.apdu=false\ndb.url=jdbc:sqlite:" + new File(dir, "t.db").getAbsolutePath().replace('\\', '/') + "\n");
        }
        cfg = AppConfig.load(props.getPath());
        // có -Dtest.config=<file .properties> thì CSDL là SQL Server thật (database tên *_test, tự tạo + tự xóa), như SimTest
        String testConfig = System.getProperty("test.config");
        AppConfig dbCfg = null;
        if (testConfig == null) {
            repo = DatabaseBootstrap.open(cfg);
        } else {
            File sqlProps = new File(dir, "sqlserver.properties");
            String text = new String(Files.readAllBytes(new File(testConfig).toPath()), StandardCharsets.UTF_8);
            Files.write(sqlProps.toPath(), (text + "\napp.escrow.keyFile=" + new File(dir, "escrow.key").getAbsolutePath().replace('\\', '/')
                    + "\n").getBytes(StandardCharsets.UTF_8));
            dbCfg = AppConfig.load(sqlProps.getPath());
            SimTest.dropTestDatabase(dbCfg);
            repo = DatabaseBootstrap.open(dbCfg);
            check("CSDL thật: " + repo.productName() + " (tự tạo database + schema có cột mới)",
                    repo.productName().toLowerCase().contains("sql server"));
        }
        sim = new SimCardChannel(cfg.appletAid(), cfg.simAdminPin(), cfg.simAdminPuk(), cfg.simKdfIter());
        sim.insert();
        c = new CardClient(sim);

        kdfAndPinLock();
        defaultPinFlow();
        escrowFlow();
        cardNumber();
        validators();
        photo();
        dbOnlyAndPhotoEncryption();
        schoolKey();
        pinPolicy();
        permissions();

        if (dbCfg != null) {
            repo.connection().close();
            SimTest.dropTestDatabase(dbCfg);
            System.out.println("     (đã xóa database test " + SimTest.testDbName(dbCfg) + ")");
        }
        System.out.println();
        if (failed == 0) {
            System.out.println("TẤT CẢ " + passed + " KIỂM TRA TÍNH NĂNG MỚI ĐỀU ĐÚNG");
        } else {
            System.out.println("CÓ " + failed + " KIỂM TRA SAI / " + (passed + failed));
            System.exit(1);
        }
    }

    // ================================================================ KDF + khóa sau 3 lần sai

    static void kdfAndPinLock() throws Exception {
        section("KDF (PBKDF2) và khóa PIN sau 3 lần nhập sai");
        CardClient.CardStatus st = c.status();
        check("Thẻ mới: GET_STATUS báo số vòng PBKDF2 mặc định 1000", st.state == 0 && st.kdfIter == 1000);

        SimCardChannel fast = new SimCardChannel(cfg.appletAid(), ADMIN, ADMIN_PUK, 50);
        fast.insert();
        check("Tham số cài đặt thứ 3 đặt số vòng = 50", new CardClient(fast).status().kdfIter == 50);

        c.verifyAdmin(ADMIN);
        c.initCard("KDF001", OWN_PIN, PUK);          // kiểu cũ: sinh viên tự đặt PIN, không bắt đổi
        check("INIT kiểu cũ (P1=00): không bắt đổi PIN, không escrow, không số thẻ",
                !c.status().pinMustChange && !c.status().hasEscrow && c.status().cardNo.isEmpty());
        sim.remove();
        sim.insert();
        check("Sai PIN lần 1 -> 63C2", sw(() -> c.verifyPin("000000")) == 0x63C2);
        check("Sai PIN lần 2 -> 63C1", sw(() -> c.verifyPin("000000")) == 0x63C1);
        check("Sai PIN lần 3 -> 6983 (khóa PIN)", sw(() -> c.verifyPin("000000")) == 0x6983);
        check("Khóa rồi: GET_STATUS báo còn 0 lượt PIN", c.status().pinTries == 0);
        check("Khóa rồi: nhập ĐÚNG PIN vẫn bị từ chối 6983", sw(() -> c.verifyPin(OWN_PIN)) == 0x6983);
        c.unblockPin(PUK, "246813");
        check("Mở khóa bằng PUK: lượt PIN về 3 và PIN mới dùng được", c.status().pinTries == 3 && sw(() -> c.verifyPin("246813")) == 0x9000);
        newBlankCard();
    }

    // ================================================================ PIN mặc định + bắt đổi lần đầu

    static void defaultPinFlow() throws Exception {
        section("PIN mặc định, bắt đổi PIN ở lần dùng đầu");
        newBlankCard();
        Map<Integer, String> m = student("FT0001", "Nguyễn Văn An", "01/02/2004", "Nam", "079204123456");
        byte[] photo = jpeg(120, 160);
        check("Thêm sinh viên vào CSDL (có CCCD + thường trú)", repo.insertStudent(m, photo));
        CardIssuer.Profile p = CardIssuer.load(repo, "FT0001");
        check("Hồ sơ hợp lệ qua CardIssuer.validate", CardIssuer.validate(p) == null);

        CardIssuer.Options opt = CardIssuer.Options.full("KMA", repo.schoolKey(), PinPolicy.Mode.DEFAULT, "tester");
        CardIssuer.Result res = CardIssuer.issue(c, repo, p, DEFAULT_PIN, PUK, ADMIN, false, opt);
        String today = "KMA-" + LocalDate.now().toString().replace("-", "") + "-";
        check("Số thẻ đúng quy tắc KMA-yyyyMMdd-NNNNNN, số thứ tự 000001",
                res.cardNo.equals(today + "000001") && CardNumber.isValid(res.cardNo));
        sim.remove();
        sim.insert();
        CardClient.CardStatus st = c.status();
        check("Thẻ lưu số thẻ, cờ 'chưa đổi PIN', cờ escrow, số vòng KDF",
                res.cardNo.equals(st.cardNo) && st.pinMustChange && st.hasEscrow && st.kdfIter == 1000);

        CardRepository.CardRow row = repo.activeCard("FT0001");
        check("CSDL ghi số thẻ, nonce escrow, số vòng, chế độ PIN, người phát hành, vân tay khóa; chưa kích hoạt",
                res.cardNo.equals(row.soThe) && row.escrowNonce != null && row.escrowNonce.length() == 16 && row.kdfIter == 1000
                        && "DEFAULT".equals(row.cheDoPin) && "tester".equals(row.nguoiPhatHanh)
                        && row.vanTayKhoa != null && row.vanTayKhoa.length() == 64 && row.ngayKichHoat == null);
        byte[][] key = c.publicKeyParts();
        check("Vân tay khóa trong CSDL = SHA-256(modulus thẻ)", CardRepository.keyFingerprint(key[0]).equals(row.vanTayKhoa));

        // ---- cổng 6986 ----
        check("PIN mặc định đúng -> vào được phiên", sw(() -> c.verifyPin(DEFAULT_PIN)) == 0x9000);
        final CardClient.CardStatus s2 = c.status();
        check("Chưa đổi PIN: ĐỌC thông tin -> 6986", sw(() -> c.readObject(CardClient.OBJ_INFO, s2.infoLen)) == 0x6986);
        check("Chưa đổi PIN: GHI thông tin (không phải admin) -> 6986", sw(() -> c.writeObject(CardClient.OBJ_CONTACT, new byte[] {1, 2})) == 0x6986);
        check("Chưa đổi PIN: NẠP TIỀN -> 6986", sw(() -> c.topUp(DEFAULT_PIN, 100)) == 0x6986);
        check("Chưa đổi PIN: THANH TOÁN -> 6986", sw(() -> c.pay(DEFAULT_PIN, 10)) == 0x6986);
        check("Chưa đổi PIN: ĐIỂM DANH -> 6986", sw(() -> c.checkIn(0x0203)) == 0x6986);
        check("Đổi PIN lần đầu sang CHÍNH PIN mặc định -> 6A80", sw(() -> c.changePin(DEFAULT_PIN, DEFAULT_PIN)) == 0x6A80);
        check("Đổi PIN với PIN cũ sai -> 63Cx", (sw(() -> c.changePin("999999", OWN_PIN)) & 0xFFF0) == 0x63C0);
        c.verifyPin(DEFAULT_PIN);
        c.changePin(DEFAULT_PIN, OWN_PIN);
        final CardClient.CardStatus s3 = c.status();
        check("Đổi PIN lần đầu xong: hết cờ 'chưa đổi PIN', phiên PIN vẫn mở", !s3.pinMustChange && s3.pinVerified);
        Map<Integer, String> info = ProfileTlv.decode(c.readObject(CardClient.OBJ_INFO, s3.infoLen));
        check("Sau khi đổi PIN đọc được dữ liệu cũ (DEK không đổi, chỉ bọc lại)", "Nguyễn Văn An".equals(info.get(ProfileTlv.HO_TEN)));
        check("Ảnh trên thẻ vẫn đọc ra đúng sau khi đổi PIN", Arrays.equals(photo, c.readObject(CardClient.OBJ_PHOTO, s3.photoLen)));
        check("Nạp tiền được sau khi đổi PIN", sw(() -> c.topUp(OWN_PIN, 100)) == 0x9000);
        sim.remove();
        sim.insert();
        check("PIN mặc định cũ KHÔNG còn dùng được", (sw(() -> c.verifyPin(DEFAULT_PIN)) & 0xFFF0) == 0x63C0);

        // ---- PUK cũng gỡ cờ ----
        newBlankCard();
        repo.insertStudent(student("FT0002", "Trần Thị Bình", "05/06/2003", "Nữ", "001303123456"), photo);
        CardIssuer.Result r2 = CardIssuer.issue(c, repo, CardIssuer.load(repo, "FT0002"), "222222", PUK, ADMIN, false,
                CardIssuer.Options.full("KMA", repo.schoolKey(), PinPolicy.Mode.RANDOM, "tester"));
        check("Số thẻ thứ hai trong ngày có số thứ tự 000002", r2.cardNo.equals(today + "000002"));
        sim.remove();
        sim.insert();
        check("Thẻ mới đang chờ đổi PIN", c.status().pinMustChange);
        c.unblockPin(PUK, "135792");
        check("Mở khóa bằng PUK + PIN mới cũng gỡ cờ 'chưa đổi PIN'", !c.status().pinMustChange);
        c.verifyPin("135792");
        check("...và đọc được dữ liệu", c.status().infoLen > 0 && sw(() -> c.readObject(CardClient.OBJ_INFO, c.status().infoLen)) == 0x9000);
    }

    // ================================================================ escrow

    static void escrowFlow() throws Exception {
        section("Quên cả PIN lẫn PUK: admin cấp lại PIN bằng khóa khôi phục (escrow)");
        newBlankCard();
        byte[] photo = jpeg(120, 160);
        repo.insertStudent(student("FT0003", "Lê Minh Châu", "09/10/2002", "Nữ", "001302654321"), photo);
        CardIssuer.Result r = CardIssuer.issue(c, repo, CardIssuer.load(repo, "FT0003"), DEFAULT_PIN, PUK, ADMIN, false,
                CardIssuer.Options.full("KMA", repo.schoolKey(), PinPolicy.Mode.DEFAULT, "tester"));
        sim.remove();
        sim.insert();
        c.verifyPin(DEFAULT_PIN);
        c.changePin(DEFAULT_PIN, OWN_PIN);
        CardClient.CardStatus st0 = c.status();
        byte[] photoBefore = c.readObject(CardClient.OBJ_PHOTO, st0.photoLen);
        check("Trước khi quên: ảnh đọc đúng", Arrays.equals(photo, photoBefore));

        // sinh viên nhập sai PIN 3 lần -> khóa PIN, và (giả sử) mất luôn PUK
        sim.remove();
        sim.insert();
        for (int i = 0; i < 3; i++) {
            sw(() -> c.verifyPin("000000"));
        }
        check("PIN bị khóa (còn 0 lượt)", c.status().pinTries == 0);

        CardRepository.CardRow row = repo.activeCard("FT0003");
        final byte[] rk = repo.schoolKey().escrowKey(r.cardNo, row.escrowNonce);
        check("Khóa khôi phục tính lại được từ khóa trường + số thẻ + nonce (không lưu ở đâu cả)", rk.length == 16);
        check("Chưa xác thực admin -> RESET_PIN_ESCROW bị từ chối 6982", sw(() -> c.resetPinEscrow(rk, "777777")) == 0x6982);
        c.verifyAdmin(ADMIN);
        final byte[] wrong = rk.clone();
        wrong[0] ^= 1;
        check("Khóa khôi phục SAI 1 bit -> 6984 (thẻ kiểm khóa TRƯỚC khi mở DEK)", sw(() -> c.resetPinEscrow(wrong, "777777")) == 0x6984);
        check("Khóa sai không làm hỏng gì: còn lại PIN cũ vẫn bị khóa, dữ liệu chưa mất", c.status().pinTries == 0);

        c.resetPinEscrow(rk, "777777");
        CardClient.CardStatus st1 = c.status();
        check("Cấp lại PIN tạm: PIN hết khóa (3 lượt), thẻ bắt đổi PIN lần dùng đầu", st1.pinTries == 3 && st1.pinMustChange);
        sim.remove();
        sim.insert();
        check("PIN cũ không còn dùng được (thay bằng PIN tạm)", (sw(() -> c.verifyPin(OWN_PIN)) & 0xFFF0) == 0x63C0);
        c.verifyPin("777777");
        check("Dù có PIN tạm đúng vẫn bị 6986 cho tới khi đổi", sw(() -> c.readObject(CardClient.OBJ_INFO, st1.infoLen)) == 0x6986);
        c.changePin("777777", "864209");
        CardClient.CardStatus st2 = c.status();
        byte[] photoAfter = c.readObject(CardClient.OBJ_PHOTO, st2.photoLen);
        check("DỮ LIỆU CŨ VẪN GIẢI MÃ ĐƯỢC sau khi admin cấp lại PIN (DEK giữ nguyên, chỉ bọc lại)", Arrays.equals(photo, photoAfter));
        check("Thông tin họ tên đọc đúng", "Lê Minh Châu".equals(
                ProfileTlv.decode(c.readObject(CardClient.OBJ_INFO, st2.infoLen)).get(ProfileTlv.HO_TEN)));
        check("Đổi PIN xong: hết cờ, dùng bình thường", !c.status().pinMustChange && sw(() -> c.topUp("864209", 50)) == 0x9000);

        // thẻ không có escrow
        newBlankCard();
        repo.insertStudent(student("FT0004", "Phạm Quốc Dũng", "12/12/2003", "Nam", null), photo);
        CardIssuer.issue(c, repo, CardIssuer.load(repo, "FT0004"), "246813", PUK, ADMIN, false, CardIssuer.Options.legacy());
        c.verifyAdmin(ADMIN);
        check("Thẻ phát hành kiểu cũ KHÔNG có escrow -> cấp lại PIN bị từ chối 6985",
                !c.status().hasEscrow && sw(() -> c.resetPinEscrow(rk, "777777")) == 0x6985);
    }

    // ================================================================ số thẻ

    static void cardNumber() throws Exception {
        section("Số thẻ có quy tắc: đơn vị - ngày cấp - số thứ tự");
        LocalDate d = LocalDate.of(2026, 12, 18);
        check("format = KMA-20261218-000007", CardNumber.format("KMA", d, 7).equals("KMA-20261218-000007"));
        check("Phân tích ngược: đơn vị / ngày / số thứ tự", CardNumber.unitOf("KMA-20261218-000007").equals("KMA")
                && CardNumber.dateOf("KMA-20261218-000007").equals(d) && CardNumber.seqOf("KMA-20261218-000007") == 7);
        check("Số thẻ sai định dạng bị nhận ra", !CardNumber.isValid("KMA-2026121-000007") && !CardNumber.isValid("kma-20261218-000007")
                && !CardNumber.isValid("KMA-20261318-000007") && !CardNumber.isValid(null));
        check("Mã đơn vị chữ thường / quá dài bị từ chối", sw(() -> CardNumber.format("kma", d, 1)) == -1
                && sw(() -> CardNumber.format("QUADAI12", d, 1)) == -1);
        check("nextCardNo sang ngày khác bắt đầu lại từ 000001", repo.nextCardNo("KMA", LocalDate.of(2030, 1, 1)).equals("KMA-20300101-000001"));

        // chỉ mục UNIQUE: hai thẻ không thể trùng số
        repo.insertStudent(student("FT0010", "Hoàng Gia Huy", "03/03/2003", "Nam", null), null);
        CardRepository.IssueMeta meta = new CardRepository.IssueMeta();
        meta.soThe = repo.activeCard("FT0001").soThe;      // số thẻ đã cấp cho FT0001 lúc đầu
        boolean dup = false;
        try {
            repo.saveIssuedCard("FT0010", new byte[] {1, 2, 3}, new byte[] {1, 0, 1}, meta);
        } catch (java.sql.SQLException e) {
            dup = true;
        }
        check("Trùng số thẻ bị CSDL chặn (chỉ mục UNIQUE uq_the_so_the)", dup);
    }

    // ================================================================ kiểm dữ liệu

    static ProfileValidator.Result v(Map<Integer, String> m) {
        return ProfileValidator.validate(m, LocalDate.of(2026, 12, 18));
    }

    static void validators() throws Exception {
        section("Kiểm dữ liệu hồ sơ (ngày sinh, SĐT, email, CCCD, tên)");
        Map<Integer, String> ok = student("SV1", "Nguyễn Văn An", "01/02/2004", "Nam", "079204123456");
        check("Hồ sơ đúng: không lỗi", v(ok).ok());

        Map<Integer, String> m = new LinkedHashMap<Integer, String>(ok);
        m.put(ProfileTlv.NGAY_SINH, "31/02/2004");
        check("Ngày sinh 31/02/2004 (không có thật) bị từ chối", v(m).has(ProfileTlv.NGAY_SINH));
        m.put(ProfileTlv.NGAY_SINH, "1/2/2004");
        check("Ngày sinh sai dạng 1/2/2004 bị từ chối (bắt dd/MM/yyyy)", v(m).has(ProfileTlv.NGAY_SINH));
        m.put(ProfileTlv.NGAY_SINH, "01/02/2030");
        check("Ngày sinh ở tương lai bị từ chối", v(m).has(ProfileTlv.NGAY_SINH));
        m.put(ProfileTlv.NGAY_SINH, "01/02/2020");
        check("Ngày sinh khiến tuổi < 14 bị từ chối", v(m).has(ProfileTlv.NGAY_SINH));
        m.put(ProfileTlv.NGAY_SINH, "01/02/1900");
        check("Ngày sinh khiến tuổi > 80 bị từ chối", v(m).has(ProfileTlv.NGAY_SINH));

        m = new LinkedHashMap<Integer, String>(ok);
        m.put(ProfileTlv.SDT, "+84 912 345 678");
        ProfileValidator.Result r = v(m);
        check("SĐT +84 912 345 678 được chuẩn hóa về 0912345678", r.ok() && "0912345678".equals(r.values.get(ProfileTlv.SDT)));
        m.put(ProfileTlv.SDT, "0123456789");
        check("SĐT đầu 012 (không còn tồn tại) bị từ chối", v(m).has(ProfileTlv.SDT));
        m.put(ProfileTlv.SDT, "091234567");
        check("SĐT thiếu số bị từ chối", v(m).has(ProfileTlv.SDT));
        m.put(ProfileTlv.SDT, "02437654321");
        check("SĐT cố định 02437654321 được chấp nhận", !v(m).has(ProfileTlv.SDT));
        m.put(ProfileTlv.SDT, "09123abc78");
        check("SĐT có chữ bị từ chối", v(m).has(ProfileTlv.SDT));

        m = new LinkedHashMap<Integer, String>(ok);
        m.put(ProfileTlv.EMAIL, "an@");
        check("Email 'an@' bị từ chối", v(m).has(ProfileTlv.EMAIL));
        m.put(ProfileTlv.EMAIL, "an..b@x.vn");
        check("Email có '..' bị từ chối", v(m).has(ProfileTlv.EMAIL));
        m.put(ProfileTlv.EMAIL, "An@ACTVN.edu.vn");
        r = v(m);
        check("Email hợp lệ được hạ chữ thường", r.ok() && "an@actvn.edu.vn".equals(r.values.get(ProfileTlv.EMAIL)));

        m = new LinkedHashMap<Integer, String>(ok);
        m.put(ProfileTlv.CCCD, "07920412345");
        check("CCCD thiếu số bị từ chối", v(m).has(ProfileTlv.CCCD));
        m.put(ProfileTlv.CCCD, "099204123456");
        check("CCCD mã tỉnh 099 (ngoài 001–096) bị từ chối", v(m).has(ProfileTlv.CCCD));
        m.put(ProfileTlv.CCCD, "079304123456");
        check("CCCD số thứ 4 = 3 (nữ) nhưng giới tính Nam -> bị từ chối", v(m).has(ProfileTlv.CCCD));
        m.put(ProfileTlv.CCCD, "079205123456");
        check("CCCD số 5–6 = 05 nhưng sinh 2004 -> bị từ chối", v(m).has(ProfileTlv.CCCD));

        m = new LinkedHashMap<Integer, String>(ok);
        m.put(ProfileTlv.HO_TEN, "=HYPERLINK(\"http://x\")");
        check("Họ tên kiểu công thức Excel bị từ chối", v(m).has(ProfileTlv.HO_TEN));
        m.put(ProfileTlv.HO_TEN, "An2");
        check("Họ tên có chữ số bị từ chối", v(m).has(ProfileTlv.HO_TEN));
        m.put(ProfileTlv.HO_TEN, "  Nguyễn   Văn  An ");
        r = v(m);
        check("Họ tên được gọn khoảng trắng", r.ok() && "Nguyễn Văn An".equals(r.values.get(ProfileTlv.HO_TEN)));

        m = new LinkedHashMap<Integer, String>(ok);
        m.put(ProfileTlv.HAN_THE, "30/06/2026");
        check("Hạn thẻ đã qua bị từ chối", v(m).has(ProfileTlv.HAN_THE));
        m.put(ProfileTlv.HAN_THE, "30/06/2040");
        check("Hạn thẻ quá 10 năm bị từ chối", v(m).has(ProfileTlv.HAN_THE));

        m = new LinkedHashMap<Integer, String>(ok);
        m.put(ProfileTlv.NGAY_SINH, "31/02/2004");
        m.put(ProfileTlv.SDT, "123");
        m.put(ProfileTlv.EMAIL, "x");
        r = v(m);
        check("Nhiều lỗi báo MỘT LƯỢT (ngày sinh + SĐT + email = 3 lỗi)", r.issues.size() >= 3
                && r.message().split("\n").length >= 3);

        check("CardIssuer.validate chặn hồ sơ sai trước khi đụng tới thẻ", sw(() -> {
            CardIssuer.Profile p = new CardIssuer.Profile("SVX");
            p.info.put(ProfileTlv.HO_TEN, "An");
            p.info.put(ProfileTlv.NGAY_SINH, "30/02/2003");
            if (CardIssuer.validate(p) == null) {
                throw new IllegalStateException("không chặn");
            }
        }) == 0x9000);
    }

    // ================================================================ ảnh

    static void photo() throws Exception {
        section("Kiểm tra ảnh trước khi gửi xuống thẻ");
        byte[] good = jpeg(120, 160);
        check("Nhận dạng JPEG theo byte đầu FF D8 FF", "JPEG".equals(PhotoCheck.sniff(good)));
        check("JPEG hợp lệ qua verifyCardJpeg", sw(() -> PhotoCheck.verifyCardJpeg(good, 7600)) == 0x9000);
        check("Ảnh lớn hơn ô nhớ bị từ chối", sw(() -> PhotoCheck.verifyCardJpeg(good, 100)) == -1);
        byte[] cut = Arrays.copyOf(good, good.length - 2);
        check("JPEG bị cắt cụt (mất FF D9) bị từ chối", sw(() -> PhotoCheck.verifyCardJpeg(cut, 7600)) == -1);
        byte[] fake = "đây không phải ảnh, chỉ là file .jpg giả".getBytes(StandardCharsets.UTF_8);
        check("File giả đuôi .jpg (không có chữ ký JPEG/PNG) bị từ chối", PhotoCheck.sniff(fake) == null
                && sw(() -> PhotoCheck.decodeChecked(fake)) == -1);
        byte[] tiny = jpeg(30, 30);
        check("Ảnh quá nhỏ (30×30 < 60×80) bị từ chối", sw(() -> PhotoCheck.decodeChecked(tiny)) == -1);
        check("Ảnh đủ cỡ giải mã được", sw(() -> PhotoCheck.decodeChecked(good)) == 0x9000);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(100, 130, BufferedImage.TYPE_INT_RGB), "png", png);
        check("PNG hợp lệ nhận dạng đúng và giải mã được", "PNG".equals(PhotoCheck.sniff(png.toByteArray()))
                && sw(() -> PhotoCheck.decodeChecked(png.toByteArray())) == 0x9000);
        File f = File.createTempFile("anh", ".jpg");
        f.deleteOnExit();
        Files.write(f.toPath(), fake);
        check("loadChecked file giả -> từ chối trước khi giải mã", sw(() -> PhotoCheck.loadChecked(f)) == -1);
    }

    // ================================================================ trường chỉ ở CSDL + ảnh mã hóa trong CSDL

    static void dbOnlyAndPhotoEncryption() throws Exception {
        section("Trường chỉ lưu CSDL (CCCD, thường trú) và ảnh mã hóa trong CSDL");
        Map<Integer, String> db = repo.findStudent("FT0001");
        check("CSDL giữ CCCD và địa chỉ thường trú của FT0001", "079204123456".equals(db.get(ProfileTlv.CCCD))
                && "Số 1 Phố Huế, Hà Nội".equals(db.get(ProfileTlv.THUONG_TRU)));

        CardIssuer.Profile p = CardIssuer.load(repo, "FT0001");
        boolean onCard = false;
        for (String s : p.info.values()) {
            onCard |= s.contains("079204123456") || s.contains("Phố Huế");
        }
        for (String s : p.contact.values()) {
            onCard |= s.contains("079204123456") || s.contains("Phố Huế");
        }
        check("Hồ sơ dùng để ghi thẻ (info + contact) KHÔNG chứa CCCD / thường trú", !onCard);
        check("Mã TLV của trường chỉ-CSDL (0x21, 0x22) nằm ngoài hai đối tượng trên thẻ",
                !p.info.containsKey(ProfileTlv.CCCD) && !p.contact.containsKey(ProfileTlv.THUONG_TRU));

        // sửa thông tin trên thẻ (upsert không có CCCD) không được xóa CCCD
        Map<Integer, String> edit = repo.findStudent("FT0001");
        edit.remove(ProfileTlv.CCCD);
        edit.remove(ProfileTlv.THUONG_TRU);
        edit.put(ProfileTlv.LOP, "CT7B");
        repo.upsertStudent(edit, repo.findPhoto("FT0001"));
        Map<Integer, String> after = repo.findStudent("FT0001");
        check("Sửa thông tin trên thẻ KHÔNG làm mất CCCD / thường trú trong CSDL (COALESCE giữ giá trị cũ)",
                "CT7B".equals(after.get(ProfileTlv.LOP)) && "079204123456".equals(after.get(ProfileTlv.CCCD)));

        byte[] plain = jpeg(120, 160);
        byte[] raw = repo.findPhotoRaw("FT0001");
        check("Ảnh trong CSDL là bản MÃ HÓA (tiền tố SBC1), khác ảnh gốc", raw != null && SchoolKey.isEncryptedPhoto(raw)
                && !Arrays.equals(raw, plain) && new String(raw, 0, 4, StandardCharsets.US_ASCII).equals("SBC1"));
        check("findPhoto tự giải mã đúng ảnh gốc", Arrays.equals(plain, repo.findPhoto("FT0001")));

        SchoolKey k = repo.schoolKey();
        byte[] enc = k.encryptPhoto("FT0001", plain);
        byte[] enc2 = k.encryptPhoto("FT0001", plain);
        check("Mã hóa ảnh dùng IV ngẫu nhiên: hai lần mã hóa cùng ảnh cho bản mã khác nhau", !Arrays.equals(enc, enc2));
        byte[] flipped = enc.clone();
        flipped[flipped.length / 2] ^= 1;
        check("Sửa 1 bit bản mã bị phát hiện (AES-GCM có tag toàn vẹn)", sw(() -> k.decryptPhoto("FT0001", flipped)) == -1);
        check("Bản mã của sinh viên này không giải được khi gắn sang mã SV khác (AAD = mã SV)",
                sw(() -> k.decryptPhoto("FT0002", enc)) == -1);
        SchoolKey other = SchoolKey.of(new byte[32]);
        check("Khóa trường khác không giải mã được", sw(() -> other.decryptPhoto("FT0001", enc)) == -1);

        // xuất danh sách không lộ CCCD
        StringBuilder all = new StringBuilder();
        for (String[] row : sinhvien.host.Exports.students(repo, null)) {
            all.append(String.join("|", row)).append('\n');
        }
        check("File xuất danh sách sinh viên KHÔNG chứa CCCD / thường trú", !all.toString().contains("079204123456")
                && !all.toString().contains("Phố Huế"));
    }

    // ================================================================ khóa trường

    static void schoolKey() throws Exception {
        section("Khóa trường (escrow.key)");
        File dir = Files.createTempDirectory("sk").toFile();
        File f = new File(dir, "escrow.key");
        SchoolKey a = SchoolKey.loadOrCreate(f);
        String text = f.isFile() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.US_ASCII).trim() : "";
        check("Lần đầu tự sinh file khóa (SBC-SCHOOL-KEY-V1 + 64 ký tự hex = 32 byte)", text.matches("SBC-SCHOOL-KEY-V1 [0-9A-Fa-f]{64}"));
        SchoolKey b = SchoolKey.loadOrCreate(f);
        check("Lần sau nạp lại đúng khóa cũ (cùng vân tay)", a.fingerprint().equals(b.fingerprint()));
        check("Khóa khôi phục: cùng (số thẻ, nonce) luôn ra cùng khóa", Arrays.equals(a.escrowKey("KMA-20261218-000001", "00ff00ff00ff00ff"),
                b.escrowKey("KMA-20261218-000001", "00ff00ff00ff00ff")));
        check("Khác số thẻ hoặc khác nonce -> khóa khác (mỗi thẻ một khóa)",
                !Arrays.equals(a.escrowKey("KMA-20261218-000001", "00ff00ff00ff00ff"), a.escrowKey("KMA-20261218-000002", "00ff00ff00ff00ff"))
                        && !Arrays.equals(a.escrowKey("KMA-20261218-000001", "00ff00ff00ff00ff"), a.escrowKey("KMA-20261218-000001", "00ff00ff00ff00fe")));
        check("Khóa trường khác -> khóa khôi phục khác", !Arrays.equals(a.escrowKey("KMA-20261218-000001", "00ff00ff00ff00ff"),
                SchoolKey.of(new byte[32]).escrowKey("KMA-20261218-000001", "00ff00ff00ff00ff")));
        check("Đường dẫn khóa tương đối nằm CẠNH app.properties (không lẫn giữa bản thật và bản thử)",
                new File(cfg.schoolKeyFile()).getParentFile().getName().startsWith("feature-test") && new File(cfg.schoolKeyFile()).isFile());
    }

    // ================================================================ chính sách PIN

    static void pinPolicy() throws Exception {
        section("Chính sách PIN mới (phần mềm)");
        LocalDate birth = LocalDate.of(2004, 2, 1);
        check("PIN hợp lệ 483920 được chấp nhận", PinPolicy.problem("483920", 6, "111111", "111111", birth) == null);
        check("PIN sai độ dài bị từ chối", PinPolicy.problem("1234", 6, null, "111111", null) != null);
        check("PIN có chữ bị từ chối", PinPolicy.problem("12ab56", 6, null, "111111", null) != null);
        check("PIN trùng PIN hiện tại bị từ chối", PinPolicy.problem("483920", 6, "483920", "111111", null) != null);
        check("PIN trùng PIN mặc định bị từ chối", PinPolicy.problem("111111", 6, null, "111111", null) != null);
        check("PIN lặp một chữ số (777777) bị từ chối", PinPolicy.problem("777777", 6, null, "111111", null) != null);
        check("PIN dãy liên tiếp (123456, 654321) bị từ chối", PinPolicy.problem("123456", 6, null, "111111", null) != null
                && PinPolicy.problem("654321", 6, null, "111111", null) != null);
        check("PIN phổ biến (159753) bị từ chối", PinPolicy.problem("159753", 6, null, "111111", null) != null);
        check("PIN trùng ngày sinh ddMMyy (010204) bị từ chối", PinPolicy.problem("010204", 6, null, "111111", birth) != null);
        check("PIN chứa năm sinh (200413) bị từ chối", PinPolicy.problem("200413", 6, null, "111111", birth) != null);
        check("Chế độ PIN: default/random bắt đổi, own không bắt", PinPolicy.Mode.DEFAULT.mustChange() && PinPolicy.Mode.RANDOM.mustChange()
                && !PinPolicy.Mode.OWN.mustChange());
        String rp = PinPolicy.initialPin(PinPolicy.Mode.RANDOM, "111111", 6);
        check("PIN ngẫu nhiên: 6 chữ số, chữ số đầu khác 0", rp.matches("[1-9]\\d{5}"));
        check("Cấu hình mặc định: PIN ban đầu = default, PIN mặc định 111111, đơn vị KMA",
                cfg.pinInitialMode() == PinPolicy.Mode.DEFAULT && "111111".equals(cfg.defaultPin()) && "KMA".equals(cfg.cardUnit()));
    }

    // ================================================================ phân quyền

    static void permissions() throws Exception {
        section("Ma trận phân quyền");
        boolean adminAll = true;
        boolean adminNoMobile = true;
        for (Permissions.Function f : Permissions.Function.values()) {
            adminAll &= Permissions.allowed(Permissions.Role.ADMIN, f);
            adminNoMobile &= !Permissions.allowed(Permissions.Role.ADMIN, f, Permissions.Platform.MOBILE)
                    && Permissions.allowed(Permissions.Role.ADMIN, f, Permissions.Platform.DESKTOP);
        }
        check("Quản trị có đủ mọi chức năng trên máy tính để bàn", adminAll);
        check("Quản trị KHÔNG được dùng trên ứng dụng điện thoại (yêu cầu của cô)", adminNoMobile);
        for (Permissions.Role r : new Permissions.Role[] {Permissions.Role.THU_NGAN, Permissions.Role.GIANG_VIEN, Permissions.Role.SINH_VIEN}) {
            check(r.label + ": không phát hành thẻ, không cấp thẻ hàng loạt, không cấp lại PIN bằng escrow, không khóa/mở thẻ",
                    !Permissions.allowed(r, Permissions.Function.ISSUE_CARD) && !Permissions.allowed(r, Permissions.Function.BATCH_ISSUE)
                            && !Permissions.allowed(r, Permissions.Function.RESET_PIN_ESCROW)
                            && !Permissions.allowed(r, Permissions.Function.LOCK_UNLOCK_CARD)
                            && !Permissions.allowed(r, Permissions.Function.MANAGE_STUDENTS));
        }
        check("Thu ngân nạp tiền / thanh toán được; giảng viên điểm danh được; sinh viên đổi PIN / đọc thẻ được",
                Permissions.allowed(Permissions.Role.THU_NGAN, Permissions.Function.TOPUP)
                        && Permissions.allowed(Permissions.Role.THU_NGAN, Permissions.Function.PAY)
                        && Permissions.allowed(Permissions.Role.GIANG_VIEN, Permissions.Function.CHECK_IN)
                        && Permissions.allowed(Permissions.Role.SINH_VIEN, Permissions.Function.CHANGE_PIN)
                        && Permissions.allowed(Permissions.Role.SINH_VIEN, Permissions.Function.READ_CARD_INFO));
        check("Sinh viên KHÔNG nạp tiền / thanh toán / điểm danh (không có quầy thu ngân trong tay sinh viên)",
                !Permissions.allowed(Permissions.Role.SINH_VIEN, Permissions.Function.TOPUP)
                        && !Permissions.allowed(Permissions.Role.SINH_VIEN, Permissions.Function.PAY)
                        && !Permissions.allowed(Permissions.Role.SINH_VIEN, Permissions.Function.CHECK_IN));
        check("Số màn hình: quản trị 11, thu ngân 3, giảng viên 2, sinh viên 4",
                Permissions.screens(Permissions.Role.ADMIN).size() == 11 && Permissions.screens(Permissions.Role.THU_NGAN).size() == 3
                        && Permissions.screens(Permissions.Role.GIANG_VIEN).size() == 2 && Permissions.screens(Permissions.Role.SINH_VIEN).size() == 4);
        check("Mọi vai trò (trừ quản trị) không thấy màn Phát hành / Cấp hàng loạt / Sinh viên & thẻ",
                !EnumSet.copyOf(Permissions.screens(Permissions.Role.SINH_VIEN)).contains(Permissions.Screen.ISSUE_CARD)
                        && !Permissions.screens(Permissions.Role.THU_NGAN).contains(Permissions.Screen.BATCH_ISSUE)
                        && !Permissions.screens(Permissions.Role.GIANG_VIEN).contains(Permissions.Screen.STUDENTS));
        check("Ma trận dạng bảng có đủ một dòng cho mỗi chức năng", Permissions.matrix().size() == Permissions.Function.values().length);
        check("Vai trò lạ / null được coi là sinh viên (không bao giờ nâng quyền)", Permissions.Role.of("HACKER") == Permissions.Role.SINH_VIEN
                && Permissions.Role.of(null) == Permissions.Role.SINH_VIEN);
    }
}
