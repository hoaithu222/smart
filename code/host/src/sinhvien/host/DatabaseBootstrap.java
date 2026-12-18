package sinhvien.host;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mở CSDL theo app.properties và chuẩn bị sẵn mọi thứ:
 * 1. SQL Server: nếu database (databaseName=...) chưa có và db.autoCreate=true -> nối vào master, CREATE DATABASE.
 * 2. Chạy file schema phù hợp (SQL Server / SQLite) - mọi câu đều "tạo nếu chưa có", chạy lại không sao.
 */
public final class DatabaseBootstrap {

    private static final Pattern DB_NAME = Pattern.compile("(?i)databaseName=([^;]+)");
    /** Mã lỗi SQL Server "Cannot open database ... requested by the login". */
    private static final int SQLSERVER_CANNOT_OPEN_DB = 4060;

    private DatabaseBootstrap() {
    }

    public static CardRepository open(AppConfig cfg) throws SQLException, IOException {
        String url = cfg.dbUrl();
        Connection c;
        try {
            c = connect(cfg, url);
        } catch (SQLException e) {
            Matcher m = DB_NAME.matcher(url);
            boolean sqlServer = url.startsWith("jdbc:sqlserver:");
            if (sqlServer && cfg.dbAutoCreate() && m.find() && e.getErrorCode() == SQLSERVER_CANNOT_OPEN_DB) {
                createSqlServerDatabase(cfg, url, m.group(1).trim());
                c = connect(cfg, url);
            } else {
                throw e;
            }
        }
        CardRepository repo = new CardRepository(c);
        String product = repo.productName().toLowerCase();
        String script = product.contains("sql server") ? "db/schema-sqlserver.sql"
                : product.contains("sqlite") ? "db/schema-sqlite.sql" : null;
        if (script == null) {
            throw new SQLException("Chưa hỗ trợ CSDL: " + repo.productName());
        }
        InputStream in = DatabaseBootstrap.class.getResourceAsStream(script);
        if (in == null) {
            throw new IOException("Không tìm thấy sinhvien/host/" + script + " trong classpath");
        }
        boolean chuyenSqlite = product.contains("sqlite") && sqliteGiaoDichCu(repo);
        if (chuyenSqlite) {
            // CSDL cũ: giao_dich chưa có the_id, UNIQUE (ma_sv, bo_dem). Đổi tên bảng cũ, để schema tạo bảng mới rồi chép sang.
            try (Statement st = repo.connection().createStatement()) {
                st.execute("DROP INDEX IF EXISTS idx_giao_dich_sv");
                st.execute("ALTER TABLE giao_dich RENAME TO giao_dich_cu");
            }
        }
        repo.runScript(in);
        if (chuyenSqlite) {
            try (Statement st = repo.connection().createStatement()) {
                // biên nhận cũ gắn với thẻ phát hành trước thời điểm ghi (không có thì thẻ đầu tiên của sinh viên)
                st.execute("INSERT INTO giao_dich (id, ma_sv, the_id, loai, gia_tri, so_du_sau, bo_dem, thoi_gian, nonce,"
                        + " chu_ky, dich_vu, ghi_luc) SELECT g.id, g.ma_sv,"
                        + " COALESCE((SELECT MAX(t.id) FROM the t WHERE t.ma_sv = g.ma_sv AND t.ngay_phat_hanh <= g.ghi_luc),"
                        + " (SELECT MIN(t2.id) FROM the t2 WHERE t2.ma_sv = g.ma_sv), 0),"
                        + " g.loai, g.gia_tri, g.so_du_sau, g.bo_dem, g.thoi_gian, g.nonce, g.chu_ky, g.dich_vu, g.ghi_luc"
                        + " FROM giao_dich_cu g");
                st.execute("DROP TABLE giao_dich_cu");
            }
        }
        if (product.contains("sql server")) {
            tuneSqlServer(repo);
        }
        if (product.contains("sqlite")) {
            upgradeSqlite(repo);
        }
        // Khóa trường: tự sinh ở lần chạy đầu. Có khóa thì ảnh trong CSDL được mã hóa khi ghi, giải mã khi đọc.
        repo.setSchoolKey(SchoolKey.loadOrCreate(new java.io.File(cfg.schoolKeyFile())));
        return repo;
    }

    /**
     * SQLite không có "ADD COLUMN IF NOT EXISTS": CSDL tạo trước đợt 18/12 thiếu các cột mới thì thêm ở đây.
     * CSDL mới tạo đã có đủ cột từ CREATE TABLE nên không làm gì.
     */
    static void upgradeSqlite(CardRepository repo) throws SQLException {
        String[][] add = {
            {"sinh_vien", "so_cccd", "VARCHAR(12)"}, {"sinh_vien", "dia_chi_thuong_tru", "VARCHAR(200)"},
            {"sinh_vien", "ngay_tao", "TIMESTAMP"},
            {"the", "so_the", "VARCHAR(24)"}, {"the", "escrow_nonce", "VARCHAR(32)"}, {"the", "kdf_iter", "INTEGER"},
            {"the", "che_do_pin", "VARCHAR(8)"}, {"the", "nguoi_phat_hanh", "VARCHAR(50)"},
            {"the", "ngay_kich_hoat", "TIMESTAMP"}, {"the", "van_tay_khoa", "VARCHAR(64)"}};
        try (Statement st = repo.connection().createStatement()) {
            for (String[] c : add) {
                boolean has = false;
                try (java.sql.ResultSet rs = st.executeQuery("PRAGMA table_info(" + c[0] + ")")) {
                    while (rs.next()) {
                        if (c[1].equalsIgnoreCase(rs.getString("name"))) {
                            has = true;
                        }
                    }
                }
                if (!has) {
                    st.execute("ALTER TABLE " + c[0] + " ADD COLUMN " + c[1] + " " + c[2]);
                }
            }
            st.execute("CREATE UNIQUE INDEX IF NOT EXISTS uq_the_so_the ON the (so_the)");
        }
    }

    /** SQLite: bảng giao_dich đã có nhưng chưa có cột the_id (bản trước khi sửa R-06). */
    private static boolean sqliteGiaoDichCu(CardRepository repo) throws SQLException {
        boolean coBang = false;
        boolean coCot = false;
        try (Statement st = repo.connection().createStatement();
             java.sql.ResultSet rs = st.executeQuery("PRAGMA table_info(giao_dich)")) {
            while (rs.next()) {
                coBang = true;
                if ("the_id".equalsIgnoreCase(rs.getString("name"))) {
                    coCot = true;
                }
            }
        }
        return coBang && !coCot;
    }

    /**
     * Bản Express tạo database với AUTO_CLOSE ON: hết kết nối thì database đóng, lần mở sau phải khởi động lại
     * database nên chậm. Tắt đi. Cần quyền ALTER DATABASE (sa có); không đủ quyền thì bỏ qua, không ảnh hưởng chạy.
     */
    private static void tuneSqlServer(CardRepository repo) {
        try (Statement st = repo.connection().createStatement()) {
            st.execute("IF EXISTS (SELECT 1 FROM sys.databases WHERE database_id = DB_ID() AND is_auto_close_on = 1) "
                    + "ALTER DATABASE CURRENT SET AUTO_CLOSE OFF");
        } catch (SQLException ignored) {
            // không đủ quyền: giữ nguyên cấu hình
        }
    }

    private static Connection connect(AppConfig cfg, String url) throws SQLException {
        return cfg.dbUser().isEmpty()
                ? DriverManager.getConnection(url)
                : DriverManager.getConnection(url, cfg.dbUser(), cfg.dbPassword());
    }

    private static void createSqlServerDatabase(AppConfig cfg, String url, String name) throws SQLException {
        if (!name.matches("[A-Za-z0-9_]+")) {
            throw new SQLException("Tên database chỉ gồm chữ không dấu, số, gạch dưới: " + name);
        }
        String masterUrl = DB_NAME.matcher(url).replaceFirst("databaseName=master");
        try (Connection m = connect(cfg, masterUrl); Statement st = m.createStatement()) {
            st.execute("IF DB_ID(N'" + name + "') IS NULL CREATE DATABASE " + name);
        }
    }

    /** Thông báo lỗi kết nối dễ hiểu cho người dùng (hiện trên hộp thoại lúc khởi động). */
    public static String explain(SQLException e, AppConfig cfg) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        String low = msg.toLowerCase();
        StringBuilder sb = new StringBuilder("Không kết nối được CSDL.\n\n" + msg + "\n\nKiểm tra:\n");
        if (low.contains("no suitable driver")) {
            sb.append("- Thiếu file driver trong lib\\ (mssql-jdbc-12.8.1.jre8.jar hoặc sqlite-jdbc).\n");
        }
        if (low.contains("tcp/ip") || low.contains("connection refused") || low.contains("connect timed out")) {
            sb.append("- SQL Server Configuration Manager > Protocols > TCP/IP = Enabled, cổng 1433, khởi động lại dịch vụ.\n");
            sb.append("- Dùng bản Express có tên instance thì db.url = jdbc:sqlserver://localhost\\\\SQLEXPRESS;...\n");
        }
        if (low.contains("login failed")) {
            sb.append("- Sai db.user / db.password, hoặc SQL Server chưa bật chế độ đăng nhập SQL Server and Windows Authentication.\n");
        }
        if (low.contains("ssl") || low.contains("certificate") || low.contains("encrypt")) {
            sb.append("- Thêm ;encrypt=false (hoặc ;trustServerCertificate=true) vào db.url.\n");
        }
        sb.append("- db.url hiện tại: ").append(cfg.dbUrl()).append('\n');
        sb.append("- Chạy thử không cần SQL Server: đặt db.url=jdbc:sqlite:the_sinh_vien.db");
        return sb.toString();
    }
}
