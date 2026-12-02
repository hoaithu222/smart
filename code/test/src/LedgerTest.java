import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import sinhvien.host.AppConfig;
import sinhvien.host.CardClient;
import sinhvien.host.CardCrypto;
import sinhvien.host.CardRepository;
import sinhvien.host.CardRepository.RecordResult;
import sinhvien.host.DatabaseBootstrap;

/**
 * Kiểm thử hồi quy R-06: bộ đếm giao dịch là của TỪNG THẺ, nên phát hành lại thẻ cho cùng mã SV (bộ đếm thẻ mới
 * chạy lại từ 0) vẫn ghi sổ được, và CSDL cũ (UNIQUE (ma_sv, bo_dem), chưa có the_id) được nâng cấp giữ nguyên dữ liệu.
 * "Thẻ" ở đây là cặp khóa RSA của JDK ký biên nhận đúng định dạng thẻ (tránh SIM-03: jCardSim chỉ có một môi trường thẻ).
 * Chạy: code\run-ledger-test.cmd (dùng SQLite trong thư mục tạm, không đụng CSDL thật).
 */
public class LedgerTest {
    static int passed = 0;

    static void check(String name, boolean ok) {
        if (!ok) {
            System.out.println("SAI  " + name);
            System.exit(1);
        }
        passed++;
        System.out.println("OK   " + name);
    }

    static CardRepository open(File db) throws Exception {
        File props = new File(db.getParentFile(), db.getName() + ".properties");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(props), StandardCharsets.UTF_8)) {
            w.write("card.mode=jcardsim\ndb.url=jdbc:sqlite:" + db.getAbsolutePath().replace('\\', '/') + "\n");
        }
        return DatabaseBootstrap.open(AppConfig.load(props.getPath()));
    }

    static KeyPair newCard() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(1024);
        return g.generateKeyPair();
    }

    static byte[][] parts(KeyPair kp) {
        RSAPublicKey k = (RSAPublicKey) kp.getPublic();
        byte[] m = k.getModulus().toByteArray();
        if (m[0] == 0) {
            m = java.util.Arrays.copyOfRange(m, 1, m.length);
        }
        return new byte[][] {m, k.getPublicExponent().toByteArray()};
    }

    /** Khác null khi chạy với -Dtest.config=<file .properties>: dùng SQL Server thật, database tên *_test (tự tạo/xóa). */
    static AppConfig sqlCfg;

    static String testDbName(AppConfig cfg) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)databaseName=([^;]+)").matcher(cfg.dbUrl());
        if (!m.find() || !m.group(1).trim().matches("[A-Za-z0-9_]+_test")) {
            throw new IllegalStateException("Từ chối chạy: db.url phải có databaseName=<tên>_test (tránh xóa nhầm CSDL thật): " + cfg.dbUrl());
        }
        return m.group(1).trim();
    }

    static String masterUrl(AppConfig cfg) {
        return cfg.dbUrl().replaceAll("(?i)databaseName=[^;]+", "databaseName=master");
    }

    /** Xóa database test nếu còn. Chỉ chạy với tên kết thúc bằng _test. */
    static void dropTestDatabase(AppConfig cfg) throws Exception {
        String name = testDbName(cfg);
        try (Connection c = DriverManager.getConnection(masterUrl(cfg), cfg.dbUser(), cfg.dbPassword());
             Statement s = c.createStatement()) {
            s.execute("IF DB_ID(N'" + name + "') IS NOT NULL BEGIN ALTER DATABASE [" + name
                    + "] SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE [" + name + "]; END");
        }
    }

    /** CSDL mới trống: SQLite là file mới trong thư mục tạm, SQL Server là database *_test vừa tạo lại. */
    static CardRepository openFresh(File dir, String ten) throws Exception {
        if (sqlCfg == null) {
            return open(new File(dir, ten + ".db"));
        }
        dropTestDatabase(sqlCfg);
        return DatabaseBootstrap.open(sqlCfg);
    }

    static long clock = 1796000000L;

    /** Biên nhận như thẻ trả về: loại, số tiền, số dư sau, bộ đếm, 4 byte thời gian + 8 byte nonce, chữ ký SHA1withRSA. */
    static CardClient.Receipt receipt(KeyPair card, String maSv, int type, int value, int balance, int counter)
            throws Exception {
        CardClient.Receipt r = new CardClient.Receipt();
        r.type = type;
        r.value = value;
        r.balance = balance;
        r.counter = counter;
        long t = clock++;
        r.timeAndNonce = new byte[] {(byte) (t >> 24), (byte) (t >> 16), (byte) (t >> 8), (byte) t,
            1, 2, 3, 4, 5, 6, 7, (byte) counter};
        Signature s = Signature.getInstance("SHA1withRSA");
        s.initSign(card.getPrivate());
        s.update(CardCrypto.receiptMessage(maSv, r));
        r.signature = s.sign();
        return r;
    }

    static int count(CardRepository repo, String sql) throws Exception {
        try (Statement st = repo.connection().createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    public static void main(String[] args) throws Exception {
        String cfgFile = System.getProperty("test.config");
        if (cfgFile != null) {
            sqlCfg = AppConfig.load(cfgFile);
            testDbName(sqlCfg);
        }
        File dir = new File(System.getProperty("java.io.tmpdir"), "ledgertest-" + System.nanoTime());
        dir.mkdirs();
        final String sv = "CT070254";

        // ================= 1. Phát hành lại cho cùng mã SV rồi nạp/trả (CSDL mới) =================
        CardRepository repo = openFresh(dir, "moi");
        try (Statement st = repo.connection().createStatement()) {
            st.execute("INSERT INTO sinh_vien (ma_sv, ho_ten, lop) VALUES ('" + sv + "', 'Sinh vien thu', 'CT7C')");
            st.execute("INSERT INTO sinh_vien (ma_sv, ho_ten, lop) VALUES ('CT070351', 'Sinh vien khac', 'CT7D')");
        }
        KeyPair cardA = newCard();
        KeyPair cardB = newCard();
        byte[][] pa = parts(cardA);
        repo.saveIssuedCard(sv, pa[0], pa[1]);
        int idA = repo.activeCardId(sv);
        check("Thẻ A phát hành: có dòng ACTIVE trong bảng the", idA > 0);
        check("Thẻ A nạp 500 (bộ đếm 1) ghi sổ OK",
                repo.recordReceipt(sv, receipt(cardA, sv, CardClient.TX_TOPUP, 500, 500, 1), "Quầy") == RecordResult.OK);
        check("Thẻ A thanh toán 25 (bộ đếm 2) ghi sổ OK",
                repo.recordReceipt(sv, receipt(cardA, sv, CardClient.TX_PAY, 25, 475, 2), "Căng tin") == RecordResult.OK);
        check("Thẻ A: bo_dem_cuoi = 2", repo.lastCounter(sv) == 2);

        byte[][] pb = parts(cardB);
        repo.saveIssuedCard(sv, pb[0], pb[1]);
        int idB = repo.activeCardId(sv);
        check("Phát hành lại: thẻ mới là dòng the khác, thẻ A thành REVOKED, bộ đếm thẻ mới = 0",
                idB > idA && count(repo, "SELECT COUNT(*) FROM the WHERE id = " + idA + " AND trang_thai = 'REVOKED'") == 1
                        && repo.lastCounter(sv) == 0);
        CardClient.Receipt b1 = receipt(cardB, sv, CardClient.TX_TOPUP, 500, 500, 1);
        check("R-06: thẻ B (bộ đếm chạy lại từ 1) nạp 500 vẫn ghi sổ OK (trước khi sửa: lỗi UNIQUE)",
                repo.recordReceipt(sv, b1, "Quầy") == RecordResult.OK);
        check("Gửi lại đúng biên nhận B (bộ đếm 1) -> REPLAY", repo.recordReceipt(sv, b1, "Quầy") == RecordResult.REPLAY);
        check("Thẻ B thanh toán 40 (bộ đếm 2) ghi sổ OK",
                repo.recordReceipt(sv, receipt(cardB, sv, CardClient.TX_PAY, 40, 460, 2), "Căng tin") == RecordResult.OK);
        check("Thẻ A đã thu hồi: biên nhận (bộ đếm 3) ký bằng khóa A -> BAD_SIGNATURE (CSDL chỉ tin khóa thẻ B)",
                repo.recordReceipt(sv, receipt(cardA, sv, CardClient.TX_PAY, 10, 465, 3), "Căng tin")
                        == RecordResult.BAD_SIGNATURE);
        check("Sổ giao_dich có 4 dòng, mỗi biên nhận gắn đúng thẻ (A: 2 dòng, B: 2 dòng)",
                count(repo, "SELECT COUNT(*) FROM giao_dich") == 4
                        && count(repo, "SELECT COUNT(*) FROM giao_dich WHERE the_id = " + idA) == 2
                        && count(repo, "SELECT COUNT(*) FROM giao_dich WHERE the_id = " + idB) == 2);
        List<CardRepository.TxRow> cur = repo.historyOfActiveCard(sv, 50);
        check("Lịch sử của thẻ đang dùng chỉ có 2 biên nhận của thẻ B (không lẫn thẻ cũ)",
                cur.size() == 2 && repo.history(sv, 50).size() == 4);
        int soDu = -2;
        for (CardRepository.StudentRow s : repo.listStudents("")) {
            if (sv.equals(s.maSv)) {
                soDu = s.soDu;
            } else {
                check("Sinh viên chưa có giao dịch: số dư không xác định (-1)", s.soDu == -1);
            }
        }
        check("Danh sách sinh viên: số dư lấy theo thẻ B (460), không phải thẻ A (475)", soDu == 460);
        repo.connection().close();

        // ================= 2. Nâng cấp CSDL cũ (UNIQUE (ma_sv, bo_dem), chưa có the_id) =================
        final String dbLabel = sqlCfg == null ? "SQLite" : "SQL Server thật";
        File cu = new File(dir, "cu.db");
        if (sqlCfg == null) {
            try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + cu.getAbsolutePath().replace('\\', '/'));
                 Statement st = c.createStatement()) {
                st.execute("CREATE TABLE sinh_vien (ma_sv VARCHAR(16) PRIMARY KEY, ho_ten VARCHAR(100) NOT NULL,"
                        + " ngay_sinh VARCHAR(10), gioi_tinh VARCHAR(5), que_quan VARCHAR(200), lop VARCHAR(20),"
                        + " khoa_nganh VARCHAR(100), khoa_hoc VARCHAR(30), han_the VARCHAR(10), sdt VARCHAR(15),"
                        + " email VARCHAR(100), anh BLOB)");
                st.execute("CREATE TABLE the (id INTEGER PRIMARY KEY AUTOINCREMENT, ma_sv VARCHAR(16) NOT NULL,"
                        + " rsa_modulus VARCHAR(600) NOT NULL, rsa_exponent VARCHAR(16) NOT NULL,"
                        + " trang_thai VARCHAR(10) NOT NULL DEFAULT 'ACTIVE', ly_do_khoa VARCHAR(200),"
                        + " ngay_phat_hanh TIMESTAMP DEFAULT CURRENT_TIMESTAMP, bo_dem_cuoi INTEGER NOT NULL DEFAULT 0)");
                st.execute("CREATE TABLE giao_dich (id INTEGER PRIMARY KEY AUTOINCREMENT, ma_sv VARCHAR(16) NOT NULL,"
                        + " loai VARCHAR(8) NOT NULL, gia_tri INTEGER NOT NULL, so_du_sau INTEGER NOT NULL,"
                        + " bo_dem INTEGER NOT NULL, thoi_gian BIGINT NOT NULL, nonce VARCHAR(16) NOT NULL,"
                        + " chu_ky VARCHAR(512) NOT NULL, dich_vu VARCHAR(50), ghi_luc TIMESTAMP DEFAULT CURRENT_TIMESTAMP,"
                        + " UNIQUE (ma_sv, bo_dem))");
                st.execute("CREATE INDEX idx_giao_dich_sv ON giao_dich (ma_sv, thoi_gian)");
                themDuLieuCu(st, sv);
            }
            repo = open(cu);
        } else {
            dropTestDatabase(sqlCfg);
            try (Connection c = DriverManager.getConnection(masterUrl(sqlCfg), sqlCfg.dbUser(), sqlCfg.dbPassword());
                 Statement st = c.createStatement()) {
                st.execute("CREATE DATABASE [" + testDbName(sqlCfg) + "]");
            }
            try (Connection c = DriverManager.getConnection(sqlCfg.dbUrl(), sqlCfg.dbUser(), sqlCfg.dbPassword());
                 Statement st = c.createStatement()) {
                // schema của bản trước khi sửa R-06
                st.execute("CREATE TABLE dbo.sinh_vien (ma_sv NVARCHAR(16) NOT NULL PRIMARY KEY, ho_ten NVARCHAR(100) NOT NULL,"
                        + " ngay_sinh NVARCHAR(10) NULL, gioi_tinh NVARCHAR(5) NULL, que_quan NVARCHAR(200) NULL,"
                        + " lop NVARCHAR(20) NULL, khoa_nganh NVARCHAR(100) NULL, khoa_hoc NVARCHAR(30) NULL,"
                        + " han_the NVARCHAR(10) NULL, sdt NVARCHAR(15) NULL, email NVARCHAR(100) NULL, anh VARBINARY(MAX) NULL)");
                st.execute("CREATE TABLE dbo.the (id INT IDENTITY(1,1) PRIMARY KEY,"
                        + " ma_sv NVARCHAR(16) NOT NULL REFERENCES dbo.sinh_vien(ma_sv), rsa_modulus VARCHAR(600) NOT NULL,"
                        + " rsa_exponent VARCHAR(16) NOT NULL, trang_thai VARCHAR(10) NOT NULL DEFAULT 'ACTIVE',"
                        + " ly_do_khoa NVARCHAR(200) NULL, ngay_phat_hanh DATETIME2 NOT NULL DEFAULT SYSDATETIME(),"
                        + " bo_dem_cuoi INT NOT NULL DEFAULT 0)");
                st.execute("CREATE TABLE dbo.giao_dich (id BIGINT IDENTITY(1,1) PRIMARY KEY,"
                        + " ma_sv NVARCHAR(16) NOT NULL REFERENCES dbo.sinh_vien(ma_sv), loai VARCHAR(8) NOT NULL,"
                        + " gia_tri INT NOT NULL, so_du_sau INT NOT NULL, bo_dem INT NOT NULL, thoi_gian BIGINT NOT NULL,"
                        + " nonce VARCHAR(16) NOT NULL, chu_ky VARCHAR(512) NOT NULL, dich_vu NVARCHAR(50) NULL,"
                        + " ghi_luc DATETIME2 NOT NULL DEFAULT SYSDATETIME(),"
                        + " CONSTRAINT uq_giao_dich_sv_bo_dem UNIQUE (ma_sv, bo_dem))");
                st.execute("CREATE INDEX idx_giao_dich_sv ON dbo.giao_dich (ma_sv, thoi_gian)");
                themDuLieuCu(st, sv);
            }
            repo = DatabaseBootstrap.open(sqlCfg);
        }
        check("Nâng cấp CSDL cũ: bảng giao_dich có cột the_id, giữ nguyên 2 biên nhận gắn với thẻ cũ",
                count(repo, "SELECT COUNT(*) FROM giao_dich") == 2
                        && count(repo, "SELECT COUNT(*) FROM giao_dich WHERE the_id = 1") == 2);
        check("Nâng cấp CSDL cũ: bo_dem_cuoi của thẻ vẫn là 2", repo.lastCounter(sv) == 2);
        if (sqlCfg == null) {
            check("Nâng cấp CSDL cũ: bảng tạm giao_dich_cu đã xóa, chỉ mục idx_giao_dich_sv còn",
                    count(repo, "SELECT COUNT(*) FROM sqlite_master WHERE name = 'giao_dich_cu'") == 0
                            && count(repo, "SELECT COUNT(*) FROM sqlite_master WHERE name = 'idx_giao_dich_sv'") == 1);
        } else {
            check("Nâng cấp CSDL cũ: ràng buộc UNIQUE (ma_sv, bo_dem) đã bỏ, UNIQUE (the_id, bo_dem) và khóa ngoại đã có,"
                            + " cột the_id NOT NULL",
                    count(repo, "SELECT COUNT(*) FROM sys.key_constraints WHERE name = 'uq_giao_dich_sv_bo_dem'") == 0
                            && count(repo, "SELECT COUNT(*) FROM sys.key_constraints WHERE name = 'uq_giao_dich_the_bo_dem'") == 1
                            && count(repo, "SELECT COUNT(*) FROM sys.foreign_keys WHERE name = 'fk_giao_dich_the'") == 1
                            && count(repo, "SELECT COUNT(*) FROM sys.columns WHERE object_id = OBJECT_ID(N'dbo.giao_dich')"
                                    + " AND name = N'the_id' AND is_nullable = 0") == 1);
        }
        // trên CSDL đã nâng cấp, phát hành lại cho cùng mã SV rồi nạp (bộ đếm 1) phải ghi được
        KeyPair cardC = newCard();
        byte[][] pc = parts(cardC);
        repo.saveIssuedCard(sv, pc[0], pc[1]);
        check("CSDL đã nâng cấp: thẻ mới phát hành lại cho cùng mã SV nạp 300 (bộ đếm 1) ghi sổ OK",
                repo.recordReceipt(sv, receipt(cardC, sv, CardClient.TX_TOPUP, 300, 300, 1), "Quầy") == RecordResult.OK
                        && count(repo, "SELECT COUNT(*) FROM giao_dich") == 3);
        repo.connection().close();
        if (sqlCfg == null) {
            repo = open(cu); // mở lần hai: không nâng cấp lại, dữ liệu không đổi
        } else {
            repo = DatabaseBootstrap.open(sqlCfg);
        }
        check("Mở lại CSDL đã nâng cấp: vẫn 3 biên nhận (không chạy lại việc chuyển)",
                count(repo, "SELECT COUNT(*) FROM giao_dich") == 3);
        repo.connection().close();

        System.out.println("TẤT CẢ " + passed + " KIỂM TRA SỔ GIAO DỊCH ĐỀU ĐÚNG (CSDL: " + dbLabel + ")");
        if (sqlCfg != null) {
            dropTestDatabase(sqlCfg);
            System.out.println("     (đã xóa database test " + testDbName(sqlCfg) + ")");
        }
        for (File f : dir.listFiles()) {
            f.delete();
        }
        dir.delete();
    }

    /** Một sinh viên, một thẻ ACTIVE (bộ đếm 2) và 2 biên nhận của thẻ đó, theo đúng định dạng CSDL cũ. */
    static void themDuLieuCu(Statement st, String sv) throws Exception {
        String n = sqlCfg == null ? "" : "N"; // SQL Server: chuỗi Unicode N'...'; SQLite không có tiền tố N
        st.execute("INSERT INTO sinh_vien (ma_sv, ho_ten) VALUES ('" + sv + "', 'Sinh vien thu')");
        st.execute("INSERT INTO the (ma_sv, rsa_modulus, rsa_exponent, trang_thai, bo_dem_cuoi)"
                + " VALUES ('" + sv + "', 'AA', '010001', 'ACTIVE', 2)");
        st.execute("INSERT INTO giao_dich (ma_sv, loai, gia_tri, so_du_sau, bo_dem, thoi_gian, nonce, chu_ky, dich_vu)"
                + " VALUES ('" + sv + "', 'TOPUP', 500, 500, 1, 1796000001, '0102030405060701', 'AB', " + n + "'Quầy')");
        st.execute("INSERT INTO giao_dich (ma_sv, loai, gia_tri, so_du_sau, bo_dem, thoi_gian, nonce, chu_ky, dich_vu)"
                + " VALUES ('" + sv + "', 'PAY', 25, 475, 2, 1796000002, '0102030405060702', 'AC', " + n + "'Căng tin')");
    }
}