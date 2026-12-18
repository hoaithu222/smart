package sinhvien.host;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * Cấu hình phần mềm đọc từ file app.properties đặt cạnh file .jar (hoặc thư mục project khi chạy NetBeans).
 * Không có file / thiếu khóa nào thì dùng giá trị mặc định bên dưới.
 * Bảng giải thích từng khóa: notes/04-moi-truong-cau-hinh.md, mục 6.
 */
public final class AppConfig {

    private final Properties p = new Properties();
    /** Thư mục chứa app.properties (null nếu không có file): đường dẫn tương đối trong file cấu hình tính từ đây. */
    private File baseDir;

    private AppConfig() {
    }

    public static AppConfig load(String path) {
        AppConfig c = new AppConfig();
        File f = new File(path);
        if (f.isFile()) {
            c.baseDir = f.getAbsoluteFile().getParentFile();
            InputStream in = null;
            try {
                in = new FileInputStream(f);
                Reader r = new InputStreamReader(in, StandardCharsets.UTF_8);
                c.p.load(r);
            } catch (IOException e) {
                System.err.println("Không đọc được " + path + ": " + e.getMessage() + " -> dùng mặc định");
            } finally {
                if (in != null) {
                    try {
                        in.close();
                    } catch (IOException ignored) {
                        // bỏ qua
                    }
                }
            }
        }
        return c;
    }

    // ---- Thẻ ----
    /** "pcsc": JCIDE / đầu đọc thật (mặc định, dùng khi báo cáo). "jcardsim": thẻ giả lập chạy ngay trong phần mềm. */
    public String cardMode() {
        return get("card.mode", "pcsc").toLowerCase();
    }

    /** PIN quản trị nạp vào thẻ giả lập jcardsim lúc "cài applet" (giống tham số cài đặt trong JCIDE). */
    public String simAdminPin() {
        return get("card.sim.adminPin", "87654321");
    }

    /**
     * PUK quản trị (12-16 ký tự) nạp cùng PIN quản trị lúc "cài applet" ở chế độ jcardsim: đường khôi phục khi
     * PIN quản trị bị khóa (F-02). Trống = thẻ không có đường khôi phục này.
     */
    public String simAdminPuk() {
        String v = get("card.sim.adminPuk", "");
        return v.isEmpty() ? null : v;
    }

    /**
     * Số vòng PBKDF2 nạp lúc "cài applet" ở chế độ jcardsim (tham số cài đặt thứ 3, giống ô Application Specific
     * Parameters trong JCIDE). Trống = applet dùng mặc định (1000). Thẻ giữ nguyên số này suốt đời.
     */
    public Integer simKdfIter() {
        String v = get("card.sim.kdfIter", "");
        return v.isEmpty() ? null : Integer.valueOf(v);
    }

    /** Một phần tên đầu đọc, ví dụ "JAVACOS Virtual". Để trống = lấy đầu đọc đầu tiên có thẻ. */
    public String readerName() {
        return get("card.reader", "");
    }

    /** "T=0" (như tài liệu của cô), "T=1" hoặc "*". */
    public String protocol() {
        return get("card.protocol", "T=0");
    }

    public byte[] appletAid() {
        return hex(get("card.aid", "4B 4D 41 53 56 01 01"));
    }

    public int rsaChallengeBytes() {
        return Integer.parseInt(get("card.challenge.bytes", "16"));
    }

    // ---- CSDL ----
    public String dbUrl() {
        return get("db.url", "jdbc:sqlserver://localhost:1433;databaseName=the_sinh_vien;encrypt=false");
    }

    public String dbUser() {
        return get("db.user", "");
    }

    public String dbPassword() {
        return get("db.password", "");
    }

    /** SQL Server: database chưa có thì tự tạo (cần tài khoản có quyền CREATE DATABASE, ví dụ sa). */
    public boolean dbAutoCreate() {
        return Boolean.parseBoolean(get("db.autoCreate", "true"));
    }

    // ---- Nghiệp vụ ----
    public int pinLength() {
        return Integer.parseInt(get("app.pin.length", "6"));
    }

    public int pukLength() {
        return Integer.parseInt(get("app.puk.length", "8"));
    }

    /** "default" (mọi thẻ cùng PIN mặc định, bắt đổi lần đầu), "random" (mỗi thẻ một PIN, bắt đổi), "own" (sinh viên tự đặt tại quầy). */
    public PinPolicy.Mode pinInitialMode() {
        return PinPolicy.modeOf(get("app.pin.initial", "default"));
    }

    /** PIN mặc định dùng khi app.pin.initial=default. Phải đúng app.pin.length chữ số. */
    public String defaultPin() {
        return get("app.pin.default", "111111");
    }

    /** Mã đơn vị cấp thẻ trong số thẻ KMA-yyyyMMdd-NNNNNN. */
    public String cardUnit() {
        return get("app.card.unit", CardNumber.DEFAULT_UNIT).toUpperCase();
    }

    /** File khóa trường (khóa gốc của escrow và mã hóa ảnh trong CSDL). Chưa có thì phần mềm tự sinh ở lần chạy đầu. */
    public String schoolKeyFile() {
        String v = get("app.escrow.keyFile", "escrow.key");
        File f = new File(v);
        if (!f.isAbsolute() && baseDir != null) {
            f = new File(baseDir, v);     // cạnh app.properties: bản chạy thật và bản kiểm thử (file cấu hình tạm) không lẫn khóa
        }
        return f.getPath();
    }

    public int maxTopUpThousand() {
        return Integer.parseInt(get("app.topup.max", "5000"));
    }

    public int photoMaxBytes() {
        return Integer.parseInt(get("app.photo.maxBytes", "7600"));
    }

    public int photoWidth() {
        return Integer.parseInt(get("app.photo.width", "120"));
    }

    public int photoHeight() {
        return Integer.parseInt(get("app.photo.height", "160"));
    }

    /** Mã phòng mặc định của máy điểm danh, ví dụ 0x0203 = tầng 2 phòng 03. */
    public int defaultRoom() {
        return Integer.decode(get("app.checkin.room", "0x0203"));
    }

    /**
     * Thông tin liên hệ quản trị hiện thêm trong hộp thoại "thẻ bị khóa", ví dụ "Phòng A1-101, giờ hành chính".
     * Trống = chỉ hiện câu "Liên hệ phòng Đào tạo / quản trị viên".
     */
    public String adminContact() {
        return get("app.contact", "");
    }

    // ---- Giao diện ----
    /** "light", "dark" hoặc "system" (không dùng FlatLaf). */
    public String uiTheme() {
        return get("ui.theme", "light");
    }

    public String uiFont() {
        return get("ui.font", "Segoe UI");
    }

    public int uiFontSize() {
        return Integer.parseInt(get("ui.fontSize", "14"));
    }

    // ---- Nhật ký ----
    /** true: in mọi APDU gửi/nhận ra console (giống Debug Shell của JCIDE). */
    public boolean logApdu() {
        return Boolean.parseBoolean(get("log.apdu", "true"));
    }

    private String get(String key, String def) {
        String v = p.getProperty(key);
        return v == null || v.trim().isEmpty() ? def : v.trim();
    }

    static byte[] hex(String s) {
        String clean = s.replaceAll("[^0-9A-Fa-f]", "");
        if (clean.length() % 2 != 0) {
            throw new IllegalArgumentException("Chuỗi hex lẻ ký tự: " + s);
        }
        byte[] out = new byte[clean.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(clean.substring(2 * i, 2 * i + 2), 16);
        }
        return out;
    }
}
