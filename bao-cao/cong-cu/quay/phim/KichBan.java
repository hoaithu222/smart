package sinhvien.ui;

import java.awt.Component;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RepaintManager;
import javax.swing.text.JTextComponent;
import sinhvien.host.AppConfig;
import sinhvien.host.CardClient;
import sinhvien.host.CardRepository;
import sinhvien.host.DatabaseBootstrap;
import sinhvien.host.PcscChannel;
import sinhvien.host.ProfileTlv;

/**
 * Kịch bản video demo: thao tác thật trên phần mềm (đúng các nút, đúng luồng xử lý, thẻ và CSDL thật theo cấu
 * hình), mỗi bước vẽ một khung có khoanh và chú thích. Dữ liệu sinh viên hoàn toàn giả.
 *
 * Tham số: sim | pcsc  <thư mục ra>  <app.local.properties>  [hậu tố database SQL Server]
 *   sim  : thẻ giả lập jCardSim + SQLite tạm (chạy thử, không cần JCIDE)
 *   pcsc : thẻ ảo JCIDE qua PC/SC + SQL Server, database riêng the_sinh_vien_video
 */
public class KichBan {

    static final String ADMIN = "87654321";

    static Phim phim;
    static AppConfig cfg;
    static CardRepository repo;
    static CardSession session;
    static MainView view;
    static boolean sim;
    static File ra;
    static File xuatFile;
    static final List<Phim> tatCa = new ArrayList<Phim>();

    // ================================================================ khởi động

    public static void main(String[] args) throws Exception {
        sim = !"pcsc".equals(args[0]);
        ra = new File(args[1]).getAbsoluteFile();
        ra.mkdirs();
        // ngoài kho git (phần mềm sẽ hỏi lại nếu lưu vào kho), đường dẫn không chứa tên người dùng
        xuatFile = new File("D:\\demo-xuat-file");
        xuatFile.mkdirs();
        File[] cu = xuatFile.listFiles();
        if (cu != null) {
            for (File f : cu) {
                if (f.getName().endsWith(".csv")) {
                    f.delete();
                }
            }
        }

        cfg = AppConfig.load(sim ? "khong-co" : args[2]);   // sim: không đụng cấu hình thật
        Field pf = AppConfig.class.getDeclaredField("p");
        pf.setAccessible(true);
        Properties p = (Properties) pf.get(cfg);
        p.setProperty("log.apdu", "false");
        p.setProperty("ui.theme", "light");
        if (sim) {
            File db = new File(ra, "thu.db");
            db.delete();
            p.setProperty("card.mode", "jcardsim");
            p.setProperty("card.sim.adminPin", ADMIN);
            p.setProperty("db.url", "jdbc:sqlite:" + db.getAbsolutePath().replace('\\', '/'));
        } else {
            String url = cfg.dbUrl().replaceAll("(?i)databaseName=[^;]+",
                    "databaseName=the_sinh_vien_video" + (args.length > 3 ? args[3] : ""));
            p.setProperty("card.mode", "pcsc");
            p.setProperty("db.url", url);
            p.setProperty("db.autoCreate", "true");
        }

        Theme.install(cfg);
        Phim.ui(() -> RepaintManager.currentManager(null).setDoubleBufferingEnabled(false));
        if ("A".equals(System.getProperty("chi"))) {
            quayLaiApdu();      // không cần CSDL
            System.out.println("XONG");
            System.exit(0);
        }
        repo = DatabaseBootstrap.open(cfg);
        if (repo.countStudents() != 0) {
            System.out.println("CSDL da co du lieu: dung hau to database khac");
            System.exit(2);
        }
        session = new CardSession(cfg, repo);
        Task.session = session;
        Task.sync = true;
        Dialogs.handler = r -> phim.hopThoai(r);
        seed();

        String chi = System.getProperty("chi", "01234");
        if (chi.contains("0")) {
            cauHinh(args.length > 2 ? new File(args[2]) : null);
        }
        if (chi.contains("1")) {
            lan1();
        }
        if (chi.contains("2")) {
            lan2();
        }
        if (chi.contains("3")) {
            lan3();
        }
        if (chi.contains("4")) {
            capHangLoat();
        }
        gop();
        session.disconnect();
        System.out.println("XONG");
        System.exit(0);
    }

    static void seed() throws Exception {
        student("CT070904", "Nguyễn Gia Duy", "CT7C", "Nam", "05/06/2004", "Bắc Ninh", "0900000904", "duy");
        student("CT070905", "Hoàng Hải Yến", "CT7D", "Nữ", "17/11/2004", "Hải Dương", "0900000905", "yen");
    }

    static void student(String id, String ten, String lop, String gt, String sinh, String que, String sdt, String mail)
            throws Exception {
        Map<Integer, String> m = new LinkedHashMap<Integer, String>();
        m.put(ProfileTlv.MA_SV, id);
        m.put(ProfileTlv.HO_TEN, ten);
        m.put(ProfileTlv.NGAY_SINH, sinh);
        m.put(ProfileTlv.GIOI_TINH, gt);
        m.put(ProfileTlv.LOP, lop);
        m.put(ProfileTlv.KHOA_NGANH, "Công nghệ thông tin");
        m.put(ProfileTlv.KHOA_HOC, "CT7 (2022–2027)");
        m.put(ProfileTlv.HAN_THE, "30/06/2027");
        m.put(ProfileTlv.QUE_QUAN, que);
        m.put(ProfileTlv.SDT, sdt);
        m.put(ProfileTlv.EMAIL, mail + "@example.com");
        repo.upsertStudent(m, ImageUtil.jpeg(ImageUtil.sampleAvatar(ten, 120, 160), 0.7f));
    }

    // ================================================================ tiện ích

    static Object truong(Object o, String ten) throws Exception {
        Class<?> c = o.getClass();
        while (c != null) {
            try {
                Field f = c.getDeclaredField(ten);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException e) {
                c = c.getSuperclass();
            }
        }
        throw new NoSuchFieldException(ten);
    }

    static <T extends JComponent> T o(Object chu, String ten, Class<T> loai) throws Exception {
        return loai.cast(truong(chu, ten));
    }

    static JTextComponent chu(Object trang, String ten) throws Exception {
        return o(trang, ten, JTextComponent.class);
    }

    static <T extends Page> T trang(Class<T> c) {
        return view.find(c);
    }

    /** Mở video mới. */
    static void videoMoi(String ten, String tieuDe) throws Exception {
        phim = new Phim(ra, ten, tieuDe);
        phim.view = view;
        tatCa.add(phim);
    }

    static void taoCuaSo() throws Exception {
        final CardRepository.UserAccount u = repo.login("admin", "admin@123");
        Phim.ui(() -> view = new MainView(new Page.Ctx(cfg, repo, session, u)));
        Phim.ui(() -> Phim.sap(view, Phim.APP_W, Phim.APP_H));
        phim.view = view;
    }

    static void flush() throws Exception {
        Phim.ui(() -> { });
    }

    /** Khoanh nút rồi bấm thật. */
    static void bam(final AbstractButton b, String chinh, String phu) throws Exception {
        if (b == null) {
            throw new IllegalStateException("Không thấy nút cho bước: " + chinh);
        }
        phim.bam(b, chinh, phu);
        Phim.ui(() -> b.doClick(0));
        flush();
    }

    static AbstractButton nut(Component goc, String nhan) {
        return Phim.nutBatKy(goc, nhan);
    }

    /** Nút trên màn hình đang mở (bỏ qua mục menu bên trái). */
    static void bamNut(Class<? extends Page> trang, String nhan, String chinh, String phu) throws Exception {
        bam(nut(trang(trang), nhan), chinh, phu);
    }

    static Component mucMenu(String tieuDe) throws Exception {
        for (Component c : Phim.tim(view, Component.class)) {
            if (c.getClass().getSimpleName().equals("NavItem")) {
                Page pg = (Page) truong(c, "page");
                if (pg.title().equals(tieuDe)) {
                    return c;
                }
            }
        }
        throw new IllegalStateException("Không có mục menu " + tieuDe);
    }

    static <T extends Page> T moTrang(Class<T> c, String phu) throws Exception {
        final T t = view.find(c);
        phim.bam(mucMenu(t.title()), "Mở màn “" + t.title() + "” ở menu bên trái", phu);
        Phim.ui(() -> {
            view.open(t);
            // màn mới mở luôn cuộn về đầu trang (màn vẽ ngoài cửa sổ không tự đặt lại)
            if (t.getParent() instanceof javax.swing.JViewport) {
                ((javax.swing.JViewport) t.getParent()).setViewPosition(new java.awt.Point(0, 0));
            }
        });
        flush();
        return t;
    }

    static AbstractButton nutHeader(String ten) throws Exception {
        return o(view, ten, AbstractButton.class);
    }

    static void ketNoi(String phu) throws Exception {
        AbstractButton b = nutHeader("connectBtn");
        if (session.isConnected()) {
            throw new IllegalStateException("Đang cắm thẻ rồi");
        }
        bam(b, "Bấm “Kết nối thẻ” ở góc trên bên phải", phu);
    }

    static void rutThe(String phu) throws Exception {
        bam(nutHeader("connectBtn"), "Bấm “Rút thẻ”", phu);
    }

    static Component chip() throws Exception {
        return o(view, "chip", JComponent.class);
    }

    static Component banner() throws Exception {
        return o(view, "banner", JComponent.class);
    }

    static Component nhatKy() throws Exception {
        return o(view, "logPane", JComponent.class);
    }

    static void nhatKyApdu(boolean hien) {
        view.setLogVisible(hien);
    }

    /** Lấy một thẻ trắng mới. Giả lập: tự thay. PC/SC: chờ người vận hành Stop/Run lại applet trong JCIDE. */
    static void theTrang(String lyDo) throws Exception {
        if (sim) {
            Phim.ui(() -> session.newBlankSimCard());
            flush();
            return;
        }
        if (session != null && session.isConnected()) {
            Phim.ui(() -> session.disconnect());
        }
        System.out.println("CAN-THE-TRANG " + lyDo);
        System.out.flush();
        // KHÔNG dò thẻ trong lúc JCIDE đang cài applet: dò lúc đó làm JCIDE không chuyển được sang PC/SC.
        // Người vận hành Stop/Run xong, thấy "You can send apdu with PC/SC interface now" thì tạo file tín hiệu.
        File tinHieu = new File(ra, "the-trang.ok");
        long het = System.currentTimeMillis() + 15 * 60 * 1000L;
        while (!tinHieu.exists()) {
            if (System.currentTimeMillis() > het) {
                throw new IllegalStateException("Quá thời gian chờ thẻ trắng");
            }
            Thread.sleep(500);
        }
        tinHieu.delete();
        while (true) {
            PcscChannel ch = new PcscChannel(cfg.protocol(), cfg.readerName());
            try {
                if (ch.connect(cfg.appletAid()) == PcscChannel.SelectResult.OK) {
                    int state = new CardClient(ch).status().state;
                    ch.disconnect();
                    if (state == 0) {
                        break;
                    }
                }
            } catch (Exception e) {
                // JCIDE đang Stop: chưa có thẻ
            } finally {
                ch.disconnect();
            }
            if (System.currentTimeMillis() > het) {
                throw new IllegalStateException("Không thấy thẻ trắng");
            }
            Thread.sleep(1200);
        }
        System.out.println("DA-CO-THE-TRANG");
        System.out.flush();
    }

    static void caiTheTrang(String lyDo, String phu) throws Exception {
        phim.bia("Đưa một thẻ TRẮNG vào đầu đọc",
                "Thẻ ảo JCIDE: bấm Stop (Shift+F5) rồi Run lại applet; chờ dòng “You can send apdu with PC/SC "
                        + "interface now”. " + phu, 6);
        theTrang(lyDo);
    }

    static List<String> sql(String cauLenh, String... thamSo) throws Exception {
        List<String> out = new ArrayList<String>();
        out.add("> " + cauLenh);
        for (String s : thamSo) {
            out.add("  tham số: " + s);
        }
        out.add("");
        try (PreparedStatement st = repo.connection().prepareStatement(cauLenh)) {
            for (int i = 0; i < thamSo.length; i++) {
                st.setString(i + 1, thamSo[i]);
            }
            try (ResultSet rs = st.executeQuery()) {
                int cols = rs.getMetaData().getColumnCount();
                List<String[]> rows = new ArrayList<String[]>();
                String[] head = new String[cols];
                for (int i = 0; i < cols; i++) {
                    head[i] = rs.getMetaData().getColumnLabel(i + 1);
                }
                rows.add(head);
                while (rs.next()) {
                    String[] r = new String[cols];
                    for (int i = 0; i < cols; i++) {
                        String v = rs.getString(i + 1);
                        if (v != null && v.length() > 44) {
                            v = v.substring(0, 40) + "… (" + v.length() + " ký tự)";
                        }
                        r[i] = v == null ? "NULL" : v;
                    }
                    rows.add(r);
                }
                out.addAll(bang(rows));
            }
        }
        return out;
    }

    static List<String> bang(List<String[]> rows) {
        int cols = rows.get(0).length;
        int[] w = new int[cols];
        for (String[] r : rows) {
            for (int i = 0; i < cols; i++) {
                w[i] = Math.max(w[i], r[i] == null ? 0 : r[i].length());
            }
        }
        List<String> out = new ArrayList<String>();
        for (int k = 0; k < rows.size(); k++) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < cols; i++) {
                String v = rows.get(k)[i] == null ? "" : rows.get(k)[i];
                sb.append(v);
                for (int s = v.length(); s < w[i] + 2; s++) {
                    sb.append(' ');
                }
            }
            out.add(sb.toString());
            if (k == 0) {
                StringBuilder g = new StringBuilder();
                for (int i = 0; i < cols; i++) {
                    for (int s = 0; s < w[i]; s++) {
                        g.append('-');
                    }
                    g.append("  ");
                }
                out.add(g.toString());
            }
        }
        return out;
    }

    static String tenCsdl() throws Exception {
        return repo.productName().toLowerCase().contains("sql server") ? "SQL Server" : "SQLite (chạy thử)";
    }

    static String bytes(String h) {
        return h.replaceAll("(..)(?=.)", "$1 ");
    }

    /** Điền trọn hồ sơ trên màn Phát hành. */
    static void dienHoSo(IssueCardPage t, String[] hs, boolean tungO) throws Exception {
        String[] o = {"maSv", "hoTen", "ngaySinh", "lop", "khoaNganh", "khoaHoc", "hanThe", "queQuan", "sdt", "email"};
        String[] ten = {"Mã sinh viên", "Họ và tên", "Ngày sinh", "Lớp", "Khoa / ngành", "Khóa học", "Hạn thẻ",
            "Quê quán", "Số điện thoại", "Email"};
        for (int i = 0; i < o.length; i++) {
            final JTextComponent c = chu(t, o[i]);
            if (tungO) {
                phim.go(c, hs[i], "Gõ ô “" + ten[i] + "”: " + hs[i], i == 0 ? "Các ô có dấu * là bắt buộc" : "");
            } else {
                final String v = hs[i];
                Phim.ui(() -> c.setText(v));
            }
        }
        if (!tungO) {
            phim.xem(chu(t, "hoTen"), "Điền đủ hồ sơ sinh viên " + hs[1] + " (" + hs[0] + ") như đã hướng dẫn ở Lần 1",
                    "Gõ lần lượt từng ô trong khung Thông tin sinh viên");
        }
    }

    static String[] hoSo(String id, String ten, String sinh, String lop, String que, String sdt, String mail) {
        return new String[] {id, ten, sinh, lop, "Công nghệ thông tin", "CT7 (2022–2027)", "30/06/2027", que, sdt,
            mail + "@example.com"};
    }

    /** Ảnh mẫu, PIN, PUK, PIN quản trị, bấm Phát hành. Trả PUK đã sinh. */
    static String phatHanh(IssueCardPage t, String pin) throws Exception {
        bam(nut(t, "Tạo ảnh mẫu"), "Bấm “Tạo ảnh mẫu” (hoặc “Chọn ảnh…” để lấy ảnh thật)",
                "Ảnh được thu nhỏ thành JPEG 120×160 cho vừa bộ nhớ thẻ");
        phim.go(chu(t, "pin"), pin, "Gõ PIN ban đầu của sinh viên: " + pin, "6 chữ số");
        bam(nut(t, "Sinh PUK"), "Bấm “Sinh PUK”", "PUK 8 số ngẫu nhiên, dùng khi quên PIN");
        final String puk = chu(t, "puk").getText();
        phim.xem(chu(t, "puk"), "PUK vừa sinh: " + puk + " (đưa cho sinh viên giữ)", "");
        phim.go(chu(t, "adminPin"), ADMIN, "Gõ PIN quản trị thẻ: " + ADMIN,
                "Là tham số cài applet; thẻ khóa quyền quản trị sau 5 lần sai");
        phim.choSan.add(Phim.dong("Phát hành thành công: thẻ đã sinh cặp khóa RSA ngay trên chip",
                "Hộp thoại in PUK và phần đầu khóa công khai (modulus)"));
        phim.bam(nut(t, "Phát hành thẻ"), "Bấm “Phát hành thẻ”",
                "Kiểm thẻ trắng → xác thực quản trị → khởi tạo → lưu CSDL → ghi dữ liệu mã hóa → xác thực RSA");
        final AbstractButton b = nut(t, "Phát hành thẻ");
        Phim.ui(() -> b.doClick(0));
        flush();
        return puk;
    }

    static void docThe(MyInfoPage t, String chinh, String phu) throws Exception {
        bam(nut(t, "Đọc thẻ (nhập PIN)"), chinh, phu);
    }

    // ================================================================ CẤU HÌNH

    static List<String> chayLenh(File thuMuc, String... lenh) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(lenh);
        pb.directory(thuMuc);
        pb.redirectErrorStream(true);
        Process pr = pb.start();
        pr.getOutputStream().close();
        List<String> out = new ArrayList<String>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(pr.getInputStream(), StandardCharsets.UTF_8))) {
            String s;
            while ((s = in.readLine()) != null) {
                out.add(s.replace(System.getProperty("user.home"), "%USERPROFILE%"));
            }
        }
        pr.waitFor();
        return out;
    }

    static void cauHinh(File fileCauHinh) throws Exception {
        videoMoi("cau-hinh", "Cài đặt và cấu hình môi trường");
        phim.bia("Phần 0: Cài đặt và kiểm tra cấu hình",
                "Phần mềm cần có · kiểm tra môi trường · file cấu hình · dự án JCIDE · cách mở", 6);
        phim.lenh("Những thứ cần cài (chi tiết và link tải: bao-cao/cai-dat-cau-hinh.md)", Arrays.asList(
                "1. JDK 8                    biên dịch applet và chạy phần mềm",
                "2. SQL Server Express       CSDL, instance SQLEXPRESS, bật đăng nhập SQL Server",
                "3. JavaCardKit 7.3          JCIDE: viết, build applet và chạy THẺ ẢO",
                "4. Mã nguồn dự án           thư viện tải bằng code\\host\\tai-thu-vien.cmd",
                "",
                "Cấu hình:",
                "- Applet: Instance AID 4B 4D 41 53 56 01 01",
                "- Tham số cài đặt applet = PIN quản trị thẻ (38 37 36 35 34 33 32 31 = 87654321)",
                "- Phần mềm: code\\host\\app.local.properties",
                "- JCIDE: mỗi lần mở lại phải đánh dấu Enable PCSC Interface trước khi Run"), null,
                "Chuẩn bị một lần trên mỗi máy", "", 12);
        File goc = new File(".").getAbsoluteFile();
        List<String> kt = chayLenh(goc, "powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command",
                "[Console]::OutputEncoding=[Text.Encoding]::UTF8; & .\\kiem-tra-moi-truong.ps1 6>&1");
        List<String> sach = new ArrayList<String>();
        for (String s : kt) {
            sach.add(s.length() > 150 ? s.substring(0, 148) + "…" : s);
        }
        phim.lenh("PS> .\\kiem-tra-moi-truong.ps1", Arrays.asList("PS D:\\sbc\\smart> .\\kiem-tra-moi-truong.ps1"), null,
                "Bước kiểm tra: mở PowerShell trong thư mục dự án, chạy lệnh này", "Nó chỉ đọc, không thay đổi gì", 7);
        for (int i = 0; i < sach.size(); i += 33) {
            phim.lenh("Kết quả kiểm tra môi trường (" + (i / 33 + 1) + "/" + ((sach.size() + 32) / 33) + ")",
                    sach.subList(i, Math.min(sach.size(), i + 33)), new String[] {"Tổng:"},
                    "Mỗi dòng [ĐẠT] là một thành phần đã sẵn sàng",
                    "Cảnh báo “JCIDE chưa chạy thẻ ảo” là bình thường khi chưa bấm Run", 11);
        }
        if (fileCauHinh != null && fileCauHinh.isFile()) {
            List<String> ch = new ArrayList<String>();
            for (String s : Files.readAllLines(fileCauHinh.toPath(), StandardCharsets.UTF_8)) {
                // không bao giờ đưa mật khẩu vào video
                ch.add(s.matches("(?i)\\s*#?\\s*db\\.password.*") ? "db.password=********" : s);
            }
            phim.lenh("code\\host\\app.local.properties (mật khẩu CSDL đã che)", ch,
                    new String[] {"card.mode=", "card.reader=", "card.protocol=", "card.aid=", "db.url=jdbc:sqlserver"},
                    "File cấu hình riêng của máy: dùng thẻ qua PC/SC, T=0, AID của applet, CSDL SQL Server",
                    "File này nằm trong .gitignore, không đưa lên GitHub", 12);
        }
        phim.bia("Tiếp theo: mở JCIDE và phần mềm",
                "Xem phần “Mở phần mềm”: bật Enable PCSC Interface → Build All Projects → Run → mở phần mềm, đăng nhập", 6);
        phim.ketThuc();
    }

    // ================================================================ LẦN 1

    static void lan1() throws Exception {
        videoMoi("lan1", "Lần 1 · Giao diện, PIN, lưu thông tin lên thẻ");
        phim.bia("Lần 1: Giao diện, mã PIN, lưu thông tin lên thẻ",
                "Đăng nhập · phát hành thẻ · kiểm PIN · đổi PIN · khóa khi sai 3 lần · mở khóa bằng PUK", 6);

        // đăng nhập
        final LoginDialog[] d = new LoginDialog[1];
        Phim.ui(() -> d[0] = new LoginDialog(null, repo));
        JComponent form = (JComponent) d[0].getContentPane();
        phim.view = form;
        phim.viewW = 860;
        phim.viewH = 500;
        phim.xem(null, "Mở phần mềm (lối tắt “The Sinh Vien 2”): màn đăng nhập hiện ra",
                "Cán bộ đăng nhập bằng tài khoản; sinh viên bấm nút “Sinh viên – dùng thẻ và mã PIN”");
        phim.go(chu(d[0], "user"), "admin", "Gõ tên đăng nhập: admin", "Tài khoản mẫu ghi ngay dưới màn đăng nhập");
        phim.go(chu(d[0], "pass"), "admin@123", "Gõ mật khẩu: admin@123", "Mật khẩu trong CSDL chỉ lưu dạng băm");
        phim.bam(nut(form, "Đăng nhập"), "Bấm “Đăng nhập”", "");
        phim.viewW = Phim.APP_W;
        phim.viewH = Phim.APP_H;
        taoCuaSo();
        phim.xem(null, "Vào màn Tổng quan. Menu bên trái là toàn bộ chức năng của quản trị",
                "Góc trên bên phải: trạng thái thẻ và nút Kết nối thẻ");

        nhatKyApdu(true);
        ketNoi("Thẻ đã đặt sẵn trên đầu đọc (JCIDE đang Run)");
        phim.xem(chip(), "Thẻ trắng – chưa phát hành", "Phần mềm đã SELECT applet và đọc trạng thái (B0 10)");
        phim.xem(nhatKy(), "Khung dưới là Nhật ký APDU: mọi lệnh gửi xuống thẻ và thẻ trả về",
                "Bật / tắt bằng biểu tượng cửa sổ lệnh cạnh nút Kết nối thẻ");

        IssueCardPage ic = moTrang(IssueCardPage.class, "Nơi khởi tạo thẻ trắng cho một sinh viên");
        dienHoSo(ic, hoSo("CT070901", "Phạm Minh Anh", "12/03/2004", "CT7C", "Hà Nội", "0900000901", "minhanh"), true);
        String puk = phatHanh(ic, "123456");
        phim.xem(chip(), "Thẻ đã phát hành và xác thực RSA đạt: “CT070901 · Thẻ thật”", "");

        MyInfoPage mi = moTrang(MyInfoPage.class, "Dữ liệu trên thẻ đã mã hóa AES: phải nhập PIN mới đọc được");
        phim.choSan.add(Phim.matKhau("000000", "Thử gõ PIN SAI: 000000", "Để thấy thẻ đếm số lần sai"));
        phim.choSan.add(Phim.dong("Thẻ báo sai mã và còn 2 lần thử (SW 63 C2)", ""));
        docThe(mi, "Bấm “Đọc thẻ (nhập PIN)”", "");
        phim.choSan.add(Phim.matKhau("123456", "Gõ PIN đúng: 123456", ""));
        docThe(mi, "Bấm “Đọc thẻ (nhập PIN)” lần nữa", "");
        phim.xem(mi, "PIN đúng: thẻ giải mã và trả về thông tin cùng ảnh", "Đọc xong, bộ đếm sai về lại 3 lần");

        phim.go(chu(mi, "sdt"), "0900111222", "Sửa ô Số điện thoại: 0900111222",
                "Sinh viên được tự sửa phần liên lạc sau khi nhập PIN");
        phim.choSan.add(Phim.dong("Đã ghi lên thẻ (mã hóa AES) và cập nhật CSDL", ""));
        bam(nut(mi, "Lưu thay đổi"), "Bấm “Lưu thay đổi”", "");

        PinPage pp = moTrang(PinPage.class, "Đổi PIN và mở khóa PIN");
        phim.xem(pp, "Còn 3/3 lượt nhập PIN và 5/5 lượt nhập PUK",
                "Thẻ chỉ lưu giá trị băm SHA-256 của PIN, không lưu PIN");
        phim.go(chu(pp, "oldPin"), "123456", "Gõ PIN hiện tại: 123456", "");
        phim.go(chu(pp, "newPin"), "654321", "Gõ PIN mới: 654321", "");
        phim.go(chu(pp, "newPin2"), "654321", "Gõ lại PIN mới: 654321", "");
        phim.choSan.add(Phim.dong("Đổi PIN thành công", "Thẻ chỉ bọc lại khóa dữ liệu, không phải mã hóa lại dữ liệu"));
        bam(nut(pp, "Đổi PIN"), "Bấm “Đổi PIN”", "");

        rutThe("Rút thẻ để đóng phiên PIN");
        ketNoi("Cắm lại thẻ");
        mi = moTrang(MyInfoPage.class, "Kiểm lại: dữ liệu còn nguyên với PIN mới không");
        phim.choSan.add(Phim.matKhau("654321", "Gõ PIN mới: 654321", ""));
        docThe(mi, "Bấm “Đọc thẻ (nhập PIN)”", "");
        phim.xem(mi, "Dữ liệu còn nguyên sau khi đổi PIN", "");

        rutThe("");
        ketNoi("Cắm lại để thử nhập sai 3 lần liên tiếp");
        for (int i = 1; i <= 3; i++) {
            phim.choSan.add(Phim.matKhau("111111", "Lần " + i + ": gõ PIN sai 111111", ""));
            phim.choSan.add(Phim.dong(i < 3 ? "Còn " + (3 - i) + " lần thử" : "Sai đủ 3 lần: PIN bị khóa (SW 69 83)", ""));
            docThe(mi, "Bấm “Đọc thẻ (nhập PIN)”", "");
        }
        phim.xem(banner(), "Dải cảnh báo trên đầu màn hình: PIN của thẻ đã bị khóa",
                "Cảnh báo này hiện ở mọi màn hình cho tới khi mở khóa");
        hopThoaiThe("Bấm “Xem chi tiết” trên dải cảnh báo");

        pp = moTrang(PinPage.class, "Mở khóa bằng PUK đã nhận lúc phát hành");
        phim.xem(pp, "Lượt PIN còn 0/3, lượt PUK còn 5/5", "");
        phim.go(chu(pp, "puk"), puk, "Gõ mã PUK: " + puk, "Chính là PUK sinh lúc phát hành");
        phim.go(chu(pp, "pukNew"), "123456", "Gõ PIN mới: 123456", "");
        phim.go(chu(pp, "pukNew2"), "123456", "Gõ lại PIN mới: 123456", "");
        phim.choSan.add(Phim.dong("Đã mở khóa: đặt PIN mới, bộ đếm về 3, dữ liệu còn nguyên", ""));
        bam(nut(pp, "Mở khóa và đặt PIN mới"), "Bấm “Mở khóa và đặt PIN mới”", "");
        phim.xem(chip(), "Cảnh báo biến mất, thẻ dùng lại bình thường", "");

        if (!sim) {
            kichBanApdu();
        }
        phim.bia("Hết phần Lần 1", "Đã làm: giao diện, phát hành, kiểm PIN, sửa thông tin, đổi PIN, khóa và mở khóa", 5);
        nhatKyApdu(false);
        phim.ketThuc();
    }

    /** Hộp thoại chi tiết cảnh báo thẻ (đúng nội dung phần mềm sẽ hiện). */
    static void hopThoaiThe(String cachMo) throws Exception {
        final sinhvien.host.CardCheck.Result r = session.notice();
        if (r == null) {
            throw new IllegalStateException("Không có cảnh báo để mở");
        }
        AbstractButton b = null;
        for (AbstractButton x : Phim.tim(banner(), AbstractButton.class)) {
            b = x;
        }
        if (b != null) {
            phim.bam(b, cachMo, "Hộp thoại cũng tự bật một lần mỗi khi cắm thẻ có vấn đề");
        }
        final JComponent[] c = new JComponent[1];
        Phim.ui(() -> c[0] = CardNotice.content(r, "ADMIN", cfg.adminContact(), () -> { }, () -> { }));
        final Phim.Hop[] h = new Phim.Hop[1];
        Phim.ui(() -> h[0] = phim.dung(CardNotice.headline(r.state), c[0], false));
        phim.khungHop(h[0], null, Phim.Kieu.XEM, "Hộp thoại chi tiết: mã sinh viên, lý do, việc cần làm",
                "Luôn có dòng LIÊN HỆ PHÒNG ĐÀO TẠO / QUẢN TRỊ VIÊN");
        phim.khungHop(h[0], Phim.nut(c[0], "Đã hiểu"), Phim.Kieu.BAM, "Bấm “Đã hiểu” để đóng", "");
    }

    static void kichBanApdu() throws Exception {
        String daChay = System.getProperty("apduLog");   // dựng lại từ nhật ký của lần chạy thật, không gửi lệnh
        if (daChay != null) {
            phim.bia("Đưa một thẻ TRẮNG vào đầu đọc",
                    "Thẻ ảo JCIDE: bấm Stop (Shift+F5) rồi Run lại applet; chờ dòng “You can send apdu with PC/SC "
                            + "interface now”. Phần này gửi lệnh APDU thẳng vào thẻ, không qua giao diện.", 6);
            List<String> cu = new ArrayList<String>();
            for (String s : Files.readAllLines(new File(daChay).toPath(), StandardCharsets.UTF_8)) {
                if (s.startsWith("APDU|")) {
                    cu.add(s.length() > 6 ? s.substring(6) : "");
                }
            }
            khungApdu(cu);
            return;
        }
        caiTheTrang("kich ban APDU", "Phần này gửi lệnh APDU thẳng vào thẻ, không qua giao diện.");
        File th = new File("thuc-hanh").getAbsoluteFile();
        ProcessBuilder pb = new ProcessBuilder("cmd", "/c", ".\\chay.cmd", "--pcsc=JAVACOS",
                "..\\bao-cao\\kich-ban\\lan1-jcide.apdu");
        pb.directory(th);
        pb.redirectErrorStream(true);
        pb.environment().put("JAVA_TOOL_OPTIONS", "-Dfile.encoding=UTF-8");
        Process pr = pb.start();
        pr.getOutputStream().write("\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
        pr.getOutputStream().close();
        List<String> lines = new ArrayList<String>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(pr.getInputStream(), Charset.forName("UTF-8")))) {
            String s;
            while ((s = in.readLine()) != null) {
                if (!s.startsWith("Picked up JAVA_TOOL_OPTIONS")) {
                    lines.add(s);
                    System.out.println("APDU| " + s);
                }
            }
        }
        pr.waitFor();
        boolean coKetQua = false;
        for (String s : lines) {
            coKetQua |= s.contains("[ĐẠT]");
        }
        khungApdu(lines);
    }

    static void khungApdu(List<String> ra0) throws Exception {
        List<String> lines = new ArrayList<String>();
        boolean coKetQua = false;
        for (String s : ra0) {
            coKetQua |= s.contains("[ĐẠT]");
            // hai dòng chú thích cũ ở đầu file kịch bản (viết trước khi chạy trên JCIDE) không còn đúng
            if (!s.contains("Chua chay tren JCIDE") && !s.contains("Ket qua duoi day da chay")) {
                lines.add(s);
            }
        }
        if (!coKetQua) {
            throw new IllegalStateException("Kịch bản APDU không chạy được, không dựng khung từ kết quả lỗi");
        }
        String lenhGo = "PS thuc-hanh> .\\chay.cmd --pcsc=JAVACOS ..\\bao-cao\\kich-ban\\lan1-jcide.apdu";
        phim.lenh("Chạy kịch bản APDU của Lần 1 trên thẻ ảo JCIDE", Arrays.asList(lenhGo), null,
                "Gõ lệnh này trong thư mục thuc-hanh", "38 lệnh APDU gửi thẳng vào thẻ, mỗi lệnh có kết quả mong đợi", 7);
        int moi = 33;
        for (int i = 0; i < lines.size(); i += moi) {
            List<String> trangRa = lines.subList(i, Math.min(lines.size(), i + moi));
            phim.lenh("Kết quả kịch bản APDU (" + (i / moi + 1) + "/" + ((lines.size() + moi - 1) / moi) + ")", trangRa,
                    null, "Mỗi dòng [ĐẠT] là thẻ trả đúng mã trạng thái mong đợi", "", 8);
        }
    }

    // ================================================================ LẦN 2

    static void lan2() throws Exception {
        videoMoi("lan2", "Lần 2 · Mã hóa AES, xác thực thẻ bằng RSA");
        phim.bia("Lần 2: Mã hóa AES và xác thực thẻ bằng RSA",
                "Khóa công khai · challenge–response · biên nhận có chữ ký · thẻ giả bị chặn", 6);
        if (session.isConnected()) {
            Phim.ui(() -> session.disconnect());
        }
        taoCuaSo();     // cửa sổ mới cho mỗi phần: biểu mẫu và nhật ký sạch
        nhatKyApdu(true);
        caiTheTrang("lan 2 phat hanh", "");
        ketNoi("Thẻ trắng mới");
        IssueCardPage ic = moTrang(IssueCardPage.class, "Phát hành thẻ cho sinh viên thứ hai");
        String[] bao = hoSo("CT070902", "Trần Quốc Bảo", "30/09/2004", "CT7D", "Nam Định", "0900000902", "quocbao");
        dienHoSo(ic, bao, false);
        phatHanh(ic, "123456");

        SecurityPage sp = moTrang(SecurityPage.class, "Xem khóa RSA và xác thực thẻ");
        bam(nut(sp, "Đọc khóa công khai"), "Bấm “Đọc khóa công khai”", "Lệnh B0 31 đọc modulus và số mũ từ thẻ");
        phim.xem((Component) truong(sp, "keyMatch"), "Khóa trên thẻ TRÙNG với khóa đã lưu trong CSDL",
                "Khóa bí mật không có lệnh nào đọc ra khỏi thẻ");
        bam(nut(sp, "Xác thực thẻ (challenge–response)"), "Bấm “Xác thực thẻ (challenge–response)”",
                "Phần mềm sinh 16 byte ngẫu nhiên, thẻ ký, phần mềm kiểm bằng khóa công khai trong CSDL");
        phim.xem((Component) truong(sp, "authResult"), "Chữ ký hợp lệ → THẺ THẬT", "");
        bam(nut(sp, "Xác thực thẻ (challenge–response)"), "Bấm xác thực thêm một lần",
                "Để thấy challenge và chữ ký đổi mỗi lần");
        phim.xem((Component) truong(sp, "signature"), "Challenge mới → chữ ký mới: không phát lại được chữ ký cũ", "");

        phim.lenh("Truy vấn CSDL (" + tenCsdl() + "): bảng the", sql(
                "SELECT ma_sv, rsa_modulus, rsa_exponent, trang_thai FROM the WHERE ma_sv = ? ORDER BY id", "CT070902"),
                new String[] {"ACTIVE"}, "CSDL lưu khóa CÔNG KHAI RSA của từng thẻ",
                "Dùng để kiểm chữ ký; không có khóa bí mật nào trong CSDL", 0);

        rutThe("");
        ketNoi("Cắm lại: chưa nhập PIN");
        Phim.ui(() -> {
            try {
                session.client.readObject(CardClient.OBJ_INFO, session.status().infoLen);
                throw new IllegalStateException("Thẻ cho đọc khi chưa nhập PIN");
            } catch (CardClient.CardSwException e) {
                if (e.sw != 0x6982) {
                    throw e;
                }
            }
        });
        flush();
        phim.xem(nhatKy(), "Gửi thử lệnh đọc B0 41 khi CHƯA nhập PIN: thẻ trả 69 82",
                "Lệnh gửi bằng công cụ dựng video (không có nút nào cho đọc khi chưa nhập PIN). Không có PIN thì thẻ không có khóa AES");

        MyInfoPage mi = moTrang(MyInfoPage.class, "Đọc đúng cách: nhập PIN");
        phim.choSan.add(Phim.matKhau("123456", "Gõ PIN: 123456", ""));
        docThe(mi, "Bấm “Đọc thẻ (nhập PIN)”", "");
        phim.xem(mi, "Có PIN: thẻ mở khóa AES (DEK) rồi giải mã thông tin và ảnh", "Dữ liệu trong EEPROM luôn ở dạng mã hóa");

        CashierPage ca = moTrang(CashierPage.class, "Mỗi giao dịch: nhập PIN và thẻ ký biên nhận bằng RSA");
        phim.go(chu(ca, "amount"), "500", "Gõ số tiền 500 (nghìn đồng)", "Hoặc bấm một trong các nút số tiền nhanh");
        phim.go(chu(ca, "pin"), "123456", "Sinh viên gõ PIN: 123456", "");
        bam(nut(ca, "Nạp tiền"), "Bấm “Nạp tiền”", "");
        phim.xem((Component) truong(ca, "verdict"), "Chữ ký RSA hợp lệ · đã ghi sổ", "Biên nhận bên phải: số dư, bộ đếm, chữ ký 128 byte");
        phim.go(chu(ca, "amount"), "25", "Thanh toán thử: gõ 25", "Dịch vụ đang chọn: Căng tin");
        phim.go(chu(ca, "pin"), "123456", "Gõ lại PIN: 123456", "PIN phải nhập lại cho từng giao dịch");
        bam(nut(ca, "Thanh toán"), "Bấm “Thanh toán”", "");
        phim.xem(ca, "Số dư còn 475 nghìn, bộ đếm tăng, chữ ký mới", "");

        // thẻ giả
        rutThe("Chuẩn bị thử THẺ GIẢ");
        caiTheTrang("the gia", "Thẻ này sẽ bị phát hành “lậu”.");
        Phim.ui(() -> {
            session.connect();
            session.client.verifyAdmin(ADMIN);
            session.client.initCard("CT070902", "123456", "11223344");
            session.disconnect();
        });
        flush();
        phim.lenh("Phát hành “lậu” NGOÀI phần mềm (gửi thẳng APDU, CSDL không biết)", Arrays.asList(
                "/select " + "4B4D4153560101", "",
                "B0 20 00 00 08  38 37 36 35 34 33 32 31      => 90 00   (PIN quản trị)",
                "B0 30 00 00 19  08 43 54 30 37 30 39 30 32 …  => 90 00   (INIT_CARD, cùng mã CT070902)", "",
                "Thẻ này tự sinh một cặp khóa RSA KHÁC với khóa phòng Đào tạo đã lưu."), new String[] {"INIT_CARD"},
                "Kẻ gian tạo một thẻ mang cùng mã sinh viên CT070902",
                "Lệnh được công cụ dựng video gửi thẳng, tương đương gõ trong Debug Shell của JCIDE", 9);
        ketNoi("Cắm thẻ giả vào phần mềm");
        phim.xem(chip(), "Chip đỏ: “CT070902 · Không xác thực được”",
                "Khóa của thẻ không khớp khóa lưu trong CSDL lúc phát hành");
        phim.xem(banner(), "Dải cảnh báo đỏ hiện ngay trên đầu màn hình", "");
        hopThoaiThe("Bấm “Xem chi tiết”");
        ca = moTrang(CashierPage.class, "Thử cho thẻ giả giao dịch");
        phim.go(chu(ca, "amount"), "100", "Gõ số tiền 100", "");
        phim.go(chu(ca, "pin"), "123456", "Gõ PIN 123456", "");
        phim.choSan.add(Phim.dong("Bị từ chối: không xác thực được thẻ bằng RSA", ""));
        bam(nut(ca, "Nạp tiền"), "Bấm “Nạp tiền”", "");

        // phát hành lại đúng quy trình
        rutThe("");
        caiTheTrang("phat hanh lai", "");
        ketNoi("Thẻ trắng để phát hành lại đúng quy trình");
        ic = moTrang(IssueCardPage.class, "Phát hành lại cho CT070902");
        phim.go(chu(ic, "maSv"), "CT070902", "Gõ mã sinh viên: CT070902", "");
        bam(nut(ic, "Lấy từ CSDL (phát hành lại)"), "Bấm “Lấy từ CSDL (phát hành lại)”",
                "Hồ sơ và ảnh được điền lại từ CSDL");
        phim.xem(ic, "Hồ sơ cũ đã điền sẵn", "");
        phim.go(chu(ic, "pin"), "123456", "Gõ PIN ban đầu: 123456", "");
        bam(nut(ic, "Sinh PUK"), "Bấm “Sinh PUK”", "");
        phim.go(chu(ic, "adminPin"), ADMIN, "Gõ PIN quản trị: " + ADMIN, "");
        phim.choSan.add(Phim.dong("Phát hành lại thành công với cặp khóa mới", ""));
        bam(nut(ic, "Phát hành thẻ"), "Bấm “Phát hành thẻ”", "");
        phim.xem(chip(), "Thẻ mới là thẻ thật", "");
        phim.lenh("Truy vấn CSDL (" + tenCsdl() + "): bảng the", sql(
                "SELECT id, ma_sv, rsa_modulus, trang_thai FROM the WHERE ma_sv = ? ORDER BY id", "CT070902"),
                new String[] {"REVOKED", "ACTIVE"}, "Thẻ cũ chuyển REVOKED (thu hồi), thẻ mới ACTIVE", "", 0);
        ca = moTrang(CashierPage.class, "Thẻ mới giao dịch được ngay");
        phim.go(chu(ca, "amount"), "300", "Gõ số tiền 300", "");
        phim.go(chu(ca, "pin"), "123456", "Gõ PIN 123456", "");
        bam(nut(ca, "Nạp tiền"), "Bấm “Nạp tiền”", "");
        phim.xem((Component) truong(ca, "verdict"), "Đã ghi sổ: bộ đếm của thẻ mới chạy lại từ đầu, không đụng sổ thẻ cũ", "");
        phim.bia("Hết phần Lần 2", "Đã làm: khóa RSA, xác thực challenge–response, mã hóa AES, biên nhận ký số, chặn thẻ giả", 5);
        nhatKyApdu(false);
        phim.ketThuc();
    }

    // ================================================================ LẦN 3

    static void lan3() throws Exception {
        videoMoi("lan3", "Lần 3 · Phần mềm + CSDL, đủ chức năng");
        phim.bia("Lần 3: Phần mềm, CSDL và đủ chức năng",
                "Điểm danh · ví và đối soát · báo mất, khóa thẻ và cảnh báo · thống kê · giao diện tối", 6);
        taoCuaSo();
        nhatKyApdu(false);
        if (!session.isConnected()) {
            caiTheTrangVaPhatHanhNhanh("CT070902", "Trần Quốc Bảo");
        }
        DashboardPage db = moTrang(DashboardPage.class, "Số liệu lấy từ CSDL");
        phim.xem(db, "Tổng quan: số sinh viên, thẻ hoạt động, tiền đã nạp, lượt điểm danh, hoạt động gần đây", "");

        AttendancePage at = moTrang(AttendancePage.class, "Quẹt thẻ, không cần PIN nhưng thẻ phải ký");
        phim.xem((Component) truong(at, "room"), "Chọn phòng / buổi học ở ô này", "");
        bam(nut(at, "Quẹt thẻ điểm danh"), "Bấm “Quẹt thẻ điểm danh”",
                "Thẻ ký mã phòng + thời gian + số ngẫu nhiên");
        phim.xem(at, "Đã điểm danh, chữ ký hợp lệ; danh sách bên phải tăng", "Không có thẻ thật thì không điểm danh hộ được");

        WalletPage wa = moTrang(WalletPage.class, "Số dư đọc từ thẻ, lịch sử đọc từ thẻ và CSDL");
        if (!session.isPinVerified()) {
            phim.choSan.add(Phim.matKhau("123456", "Gõ PIN: 123456", ""));
        }
        bam(nut(wa, "Đọc số dư (nhập PIN)"), "Bấm “Đọc số dư (nhập PIN)”", "");
        phim.xem((Component) truong(wa, "recon"), "“Khớp CSDL”: bộ đếm trên thẻ bằng bộ đếm đã ghi sổ",
                "Nếu thẻ có giao dịch chưa ghi, chip sẽ chuyển màu cảnh báo");

        CashierPage ca = moTrang(CashierPage.class, "Thử chi quá số dư");
        phim.go(chu(ca, "amount"), "5000", "Gõ số tiền 5000", "Lớn hơn số dư trên thẻ");
        phim.go(chu(ca, "pin"), "123456", "Gõ PIN 123456", "");
        phim.choSan.add(Phim.dong("Thẻ từ chối: số dư không đủ", "Số dư và bộ đếm không đổi"));
        bam(nut(ca, "Thanh toán"), "Bấm “Thanh toán”", "");

        StudentsPage st = moTrang(StudentsPage.class, "Hồ sơ trong CSDL, báo mất, khóa thẻ, lịch sử");
        chonDong(st, "CT070902");
        phim.xem((Component) truong(st, "table"), "Bấm chọn dòng sinh viên Trần Quốc Bảo", "");
        phim.choSan.add(Phim.dong("Lịch sử giao dịch của sinh viên, lấy từ CSDL", ""));
        bam(nut(st, "Lịch sử giao dịch"), "Bấm “Lịch sử giao dịch”", "");

        // báo mất trong CSDL
        chonDong(st, "CT070902");
        phim.choSan.add(Phim.nhap("Sinh viên báo mất thẻ", "Gõ lý do khóa", ""));
        bam(nut(st, "Báo mất (khóa trong CSDL)"), "Bấm “Báo mất (khóa trong CSDL)”", "Không cần cắm thẻ");
        phim.xem(banner(), "THẺ BỊ KHÓA – ĐÃ BÁO MẤT: cảnh báo hiện trên đầu mọi màn hình", "");
        rutThe("");
        ketNoi("Giả sử người nhặt được thẻ đem cắm vào");
        phim.xem(chip(), "Chip đỏ trên header: đã báo mất", "");
        hopThoaiThe("Bấm “Xem chi tiết”");
        chonDong(st, "CT070902");
        bam(nut(st, "Mở khóa trong CSDL"), "Tìm lại được thẻ: bấm “Mở khóa trong CSDL”", "");
        phim.xem(chip(), "Hết cảnh báo, thẻ dùng lại được", "");

        // khóa trên chip
        phim.choSan.add(Phim.matKhau(ADMIN, "Gõ PIN quản trị thẻ: " + ADMIN, ""));
        phim.choSan.add(Phim.dong("Thẻ đã bị khóa ngay trên chip", "Lần cắm sau thẻ trả 64 00"));
        bam(nut(st, "Khóa thẻ đang cắm"), "Bấm “Khóa thẻ đang cắm”", "Cần cắm thẻ và PIN quản trị");
        rutThe("");
        ketNoi("Cắm lại thẻ bị khóa");
        phim.xem(banner(), "Thẻ bị khóa: dải đỏ trên header", "");
        hopThoaiThe("Bấm “Xem chi tiết”");
        phim.choSan.add(Phim.matKhau(ADMIN, "Quản trị gõ PIN quản trị: " + ADMIN, ""));
        phim.choSan.add(Phim.dong("Đã mở khóa thẻ", ""));
        chonDong(st, "CT070902");
        bam(nut(st, "Mở khóa thẻ đang cắm"), "Bấm “Mở khóa thẻ đang cắm”", "");
        phim.xem(chip(), "Thẻ thật trở lại; số dư và dữ liệu còn nguyên", "");

        phim.lenh("Truy vấn CSDL (" + tenCsdl() + "): bảng giao_dich", sql(
                "SELECT ma_sv, the_id, loai, gia_tri, so_du_sau, bo_dem, chu_ky FROM giao_dich ORDER BY id"), null,
                "Mỗi biên nhận lưu kèm chữ ký RSA của thẻ", "Sổ tách theo từng thẻ (the_id)", 9);

        StatsPage sta = moTrang(StatsPage.class, "Thống kê từ CSDL");
        phim.xem(sta, "Tổng nạp, tổng chi, biểu đồ theo ngày, chi theo dịch vụ", "");
        AbstractButton theme = null;
        for (AbstractButton x : Phim.tim(view, AbstractButton.class)) {
            if ("Giao diện sáng / tối".equals(x.getToolTipText())) {
                theme = x;
            }
        }
        phim.bam(theme, "Bấm biểu tượng mặt trăng để đổi giao diện tối", "");
        doiGiaoDien();
        phim.xem(null, "Giao diện tối", "Bấm lại biểu tượng mặt trời để về giao diện sáng");
        doiGiaoDien();
        phim.bia("Hết phần Lần 3", "Đã làm: điểm danh, ví và đối soát, báo mất, khóa thẻ kèm cảnh báo, thống kê", 5);
        phim.ketThuc();
    }

    static void doiGiaoDien() throws Exception {
        Phim.ui(() -> {
            Theme.toggleDark();
            javax.swing.SwingUtilities.updateComponentTreeUI(view);
            view.find(StatsPage.class).onShow();
        });
        flush();
    }

    static void caiTheTrangVaPhatHanhNhanh(String id, String ten) throws Exception {
        caiTheTrang("phat hanh nhanh", "");
        ketNoi("");
        IssueCardPage ic = moTrang(IssueCardPage.class, "");
        dienHoSo(ic, hoSo(id, ten, "30/09/2004", "CT7D", "Nam Định", "0900000902", "quocbao"), false);
        phatHanh(ic, "123456");
        CashierPage ca = moTrang(CashierPage.class, "");
        phim.go(chu(ca, "amount"), "300", "Nạp 300", "");
        phim.go(chu(ca, "pin"), "123456", "Gõ PIN 123456", "");
        bam(nut(ca, "Nạp tiền"), "Bấm “Nạp tiền”", "");
    }

    static void chonDong(final StudentsPage st, final String maSv) throws Exception {
        final JTable t = o(st, "table", JTable.class);
        Phim.ui(() -> {
            for (int i = 0; i < t.getRowCount(); i++) {
                if (maSv.equals(String.valueOf(t.getValueAt(i, 0)))) {
                    t.setRowSelectionInterval(i, i);
                    return;
                }
            }
            throw new IllegalStateException("Không thấy " + maSv);
        });
        flush();
    }

    // ================================================================ CẤP THẺ HÀNG LOẠT

    static void capHangLoat() throws Exception {
        videoMoi("cap-the-hang-loat", "Cấp thẻ hàng loạt · thêm sinh viên · xuất file");
        phim.bia("Thêm sinh viên, cấp thẻ hàng loạt, xuất file",
                "Thêm sinh viên mới · chọn người cần cấp · cấp lần lượt trên thẻ trắng · xuất kết quả CSV", 6);
        if (session.isConnected()) {
            Phim.ui(() -> session.disconnect());
        }
        taoCuaSo();
        nhatKyApdu(false);

        StudentsPage st = moTrang(StudentsPage.class, "Danh sách sinh viên trong CSDL");
        phim.choSan.add((p, r) -> {
            StudentForm f = (StudentForm) r.message;
            Phim.Hop h = p.dung(r.title, Phim.pane(r), true);
            p.khungHop(h, null, Phim.Kieu.XEM, "Biểu mẫu thêm sinh viên (chưa cấp thẻ, không cần đầu đọc)", "");
            String[][] nhap = {{"maSv", "Mã sinh viên", "CT070903"}, {"hoTen", "Họ và tên", "Lê Thu Cúc"},
                {"ngaySinh", "Ngày sinh", "21/01/2004"}, {"lop", "Lớp", "CT7C"},
                {"khoaNganh", "Khoa / ngành", "Công nghệ thông tin"}, {"khoaHoc", "Khóa học", "CT7 (2022–2027)"},
                {"hanThe", "Hạn thẻ", "30/06/2027"}, {"queQuan", "Quê quán", "Thái Bình"},
                {"sdt", "Số điện thoại", "0900000903"}, {"email", "Email", "thucuc@example.com"}};
            for (String[] n : nhap) {
                JTextField o = (JTextField) truong(f, n[0]);
                o.setText(n[2]);
                p.khungHop(h, o, Phim.Kieu.GO, "Gõ “" + n[1] + "”: " + n[2], "");
            }
            p.khungHop(h, Phim.nut(h.noiDung, "Thêm vào danh sách"), Phim.Kieu.BAM, "Bấm “Thêm vào danh sách”",
                    "Mã đã có thì bị từ chối, hồ sơ cũ không bị ghi đè");
            ((JOptionPane) h.noiDung).removeAll();
            return 0;
        });
        bam(nut(st, "Thêm sinh viên…"), "Bấm “Thêm sinh viên…”", "");
        chonDong(st, "CT070903");
        phim.xem((Component) truong(st, "table"), "Sinh viên mới đã vào danh sách, trạng thái CHƯA CẤP", "");

        BatchIssuePage bp = moTrang(BatchIssuePage.class, "Cấp thẻ cho tất cả hoặc một vài sinh viên");
        bam(nut(bp, "Chọn chưa có thẻ"), "Bấm “Chọn chưa có thẻ”",
                "Hoặc tích từng dòng, hoặc “Chọn tất cả”. Ô tìm kiếm và bộ lọc ở phía trên");
        phim.xem((Component) truong(bp, "pickTable"), "Các sinh viên chưa có thẻ đã được tích chọn", "");

        // xuất danh sách
        phim.choSan.add(Phim.chon("Tất cả sinh viên", "Chọn xuất “Tất cả sinh viên”", "Hoặc chỉ những người đang chọn"));
        phim.choSan.add(luuFile("Chọn nơi lưu rồi bấm nút Lưu", "File CSV mở được bằng Excel; không chứa PIN, PUK hay khóa"));
        phim.choSan.add(Phim.dong("Đã xuất danh sách sinh viên ra file CSV", ""));
        bam(nut(bp, "Xuất danh sách (CSV)"), "Bấm “Xuất danh sách (CSV)”", "");
        noiDungCsv("danh-sach-sinh-vien", "Nội dung file danh sách sinh viên", "Không có cột PIN, PUK, khóa");

        // bắt đầu đợt cấp
        phim.choSan.add((p, r) -> {
            JOptionPane pane = Phim.pane(r);
            Phim.Hop h = p.dung(r.title, pane, true);
            p.khungHop(h, null, Phim.Kieu.XEM, "Chọn cách giao PIN/PUK cho sinh viên",
                    "Mặc định: hiện trên màn hình sau mỗi thẻ. Cách thứ hai: ghi phiếu bàn giao ra file");
            p.khungHop(h, Phim.nut(h.noiDung, "Tiếp tục"), Phim.Kieu.BAM, "Giữ lựa chọn mặc định, bấm “Tiếp tục”", "");
            pane.removeAll();
            return 0;
        });
        phim.choSan.add(Phim.matKhau(ADMIN, "Gõ PIN quản trị thẻ: " + ADMIN, "Chỉ nhập một lần cho cả đợt"));
        AbstractButton batDau = (AbstractButton) truong(bp, "primary");
        bam(batDau, "Bấm nút “" + batDau.getText() + "”", "");
        phim.xem((Component) truong(bp, "queueTable"), "Hàng đợi đã lập: mỗi lúc một sinh viên, một thẻ trắng", "");

        int daCap = 0;
        while (bp.queue() != null && !bp.queue().isOver()) {
            final String ma = bp.queue().current().maSv;
            if (daCap == 2) {
                bam(nut(bp, "Bỏ qua người này"), "Bấm “Bỏ qua người này” với " + ma, "Có thể cấp sau");
                continue;
            }
            if (!sim) {
                caiTheTrang("cap hang loat " + ma, "");
            } else if (daCap == 0) {
                theTrang("the dau tien");
            }
            AbstractButton b = (AbstractButton) truong(bp, "primary");
            phim.xem((Component) truong(bp, "guide"), "Đưa thẻ trắng vào đầu đọc cho " + ma, "");
            phim.choSan.add((p, r) -> {
                JOptionPane pane = Phim.pane(r);
                Phim.Hop h = p.dung(r.title, pane, true);
                p.khungHop(h, null, Phim.Kieu.XEM, "PIN và PUK ngẫu nhiên của thẻ vừa cấp: giao tận tay sinh viên",
                        "Không lưu trong CSDL hay nhật ký");
                p.khungHop(h, Phim.nut(h.noiDung, "Đã ghi nhận"), Phim.Kieu.BAM, "Bấm “Đã ghi nhận”", "");
                pane.removeAll();
                return 0;
            });
            bam(b, "Bấm “" + b.getText() + "”", "Đừng rút thẻ khi đang cấp");
            if (bp.queue().count(sinhvien.host.IssueQueue.ItemState.DONE) != daCap + 1) {
                throw new IllegalStateException("Cấp thẻ cho " + ma + " không thành công: "
                        + bp.queue().current().note());
            }
            daCap++;
            phim.xem((Component) truong(bp, "queueTable"), "Đã cấp xong " + ma, "");
            if (!bp.queue().isOver()) {
                AbstractButton rut = (AbstractButton) truong(bp, "primary");
                bam(rut, "Rút thẻ giao cho sinh viên rồi bấm “" + rut.getText() + "”",
                        sim ? "Chế độ giả lập tự có thẻ trắng mới" : "Thẻ ảo JCIDE: bấm Stop rồi Run lại");
            }
        }
        phim.xem(bp, "Đã xong đợt cấp thẻ: bảng cho biết ai đã cấp, ai bỏ qua", "");

        phim.choSan.add(luuFile("Chọn nơi lưu rồi bấm nút Lưu", "File kết quả đợt cấp, không chứa PIN/PUK"));
        phim.choSan.add(Phim.dong("Đã xuất kết quả đợt cấp", ""));
        bam(nut(bp, "Xuất kết quả đợt cấp (CSV)"), "Bấm “Xuất kết quả đợt cấp (CSV)”", "");
        noiDungCsv("ket-qua-cap-the", "Nội dung file kết quả đợt cấp", "");

        st = moTrang(StudentsPage.class, "Kiểm lại danh sách");
        phim.xem((Component) truong(st, "table"), "Những người vừa cấp đã chuyển sang ACTIVE",
                "Ở màn này cũng chọn nhiều người (Ctrl / Shift + bấm) để cấp thẻ hoặc xuất file");
        phim.bia("Hết phần cấp thẻ hàng loạt", "Đã làm: thêm sinh viên, cấp nhiều thẻ, xuất danh sách và kết quả", 5);
        phim.ketThuc();
    }

    /** Hộp thoại lưu file: vẽ JFileChooser thật (thư mục demo trống) rồi đồng ý. */
    static Phim.TraLoi luuFile(final String chinh, final String phu) {
        return (p, r) -> {
            JFileChooser fc = r.chooser;
            String ten = fc.getSelectedFile().getName();
            fc.setDialogType(JFileChooser.SAVE_DIALOG);
            fc.setCurrentDirectory(xuatFile);
            fc.setSelectedFile(new File(xuatFile, ten));
            fc.setPreferredSize(new java.awt.Dimension(720, 380));
            Phim.Hop h = p.dung(r.title, fc, false);
            AbstractButton luu = null;
            for (AbstractButton b : Phim.tim(fc, AbstractButton.class)) {
                if (fc.getUI().getApproveButtonText(fc) != null
                        && fc.getUI().getApproveButtonText(fc).equals(b.getText())) {
                    luu = b;
                }
            }
            p.khungHop(h, luu, Phim.Kieu.BAM, chinh, phu);
            return JFileChooser.APPROVE_OPTION;
        };
    }

    static void noiDungCsv(String dau, String chinh, String phu) throws Exception {
        File[] all = xuatFile.listFiles();
        for (File f : all) {
            if (f.getName().startsWith(dau)) {
                String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).replace("﻿", "");
                List<String[]> rows = new ArrayList<String[]>();
                char phanCach = text.startsWith("\"STT\";") ? ';' : ',';
                for (String line : text.split("\r\n")) {
                    // mọi ô đều nằm trong ngoặc kép: tách theo "<dấu phân cách>"
                    String than = line.substring(1, line.length() - 1);
                    rows.add(than.replace("\t", "").split("\"" + phanCach + "\"", -1));
                }
                // bảng rộng: chia cột thành từng khối cho đọc được, luôn kèm 2 cột đầu (STT, mã SV)
                List<String> out = new ArrayList<String>();
                int cot = rows.get(0).length;
                for (int dau2 = 2; dau2 < cot; dau2 += 5) {
                    List<String[]> khoi = new ArrayList<String[]>();
                    for (String[] r : rows) {
                        List<String> o = new ArrayList<String>(Arrays.asList(r[0], r[1]));
                        for (int k = dau2; k < Math.min(cot, dau2 + 5); k++) {
                            o.add(r[k].replace("\"\"", "\""));
                        }
                        khoi.add(o.toArray(new String[0]));
                    }
                    out.addAll(bang(khoi));
                    out.add("");
                }
                phim.lenh(f.getName(), out, null, chinh, phu, 10);
                return;
            }
        }
        throw new IllegalStateException("Không thấy file " + dau);
    }

    // ================================================================ quay lại riêng đoạn APDU của Lần 1

    /**
     * Dựng lại đoạn APDU rồi thay vào Lần 1: giữ mọi khung trước đoạn "Đưa thẻ trắng" cuối và thẻ "Hết phần",
     * bỏ 3 khung ở giữa. Cần thẻ trắng và file tín hiệu như mọi lần khác.
     */
    static void quayLaiApdu() throws Exception {
        phim = new Phim(ra, "lan1-apdu", "Lần 1 · Giao diện, PIN, lưu thông tin lên thẻ");
        phim.buoc = Integer.getInteger("buocTruoc", 87);
        kichBanApdu();
        phim.ketThuc();

        File lan1 = new File(ra, "lan1");
        List<String[]> cu = doc(new File(lan1, "thoi-gian.txt"));
        List<String[]> moi = doc(new File(ra, "lan1-apdu/thoi-gian.txt"));
        // đoạn APDU cũ: các khung "a-" của lần thay trước; lần đầu là 3 khung ngay trước thẻ "Hết phần"
        List<String[]> giu = new ArrayList<String[]>();
        boolean daThay = false;
        for (String[] k : cu) {
            daThay |= k[0].startsWith("a-");
            if (!k[0].startsWith("a-")) {
                giu.add(k);
            }
        }
        if (!daThay) {
            for (int i = 0; i < 3; i++) {
                new File(lan1, "khung/" + giu.remove(giu.size() - 2)[0]).delete();
            }
        }
        for (File f : new File(lan1, "khung").listFiles()) {
            if (f.getName().startsWith("a-")) {
                f.delete();
            }
        }
        List<String[]> ghep = new ArrayList<String[]>(giu.subList(0, giu.size() - 1));
        for (String[] k : moi) {
            String ten = "a-" + k[0];
            Files.copy(new File(ra, "lan1-apdu/khung/" + k[0]).toPath(), new File(lan1, "khung/" + ten).toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            ghep.add(new String[] {ten, k[1]});
        }
        ghep.add(giu.get(giu.size() - 1));
        List<String> dong = new ArrayList<String>();
        long ms = 0;
        for (String[] k : ghep) {
            dong.add(k[0] + ";" + ms + ";k;");
            ms += Long.parseLong(k[1]);
        }
        dong.add("HET;" + ms);
        Files.write(new File(lan1, "thoi-gian.txt").toPath(), dong, StandardCharsets.UTF_8);
        System.out.println("KHUNG lan1 (da thay doan APDU) = " + ghep.size() + " khung, " + (ms / 1000) + " giay");
        gop();
    }

    /** Đọc thoi-gian.txt thành {tên khung, độ dài ms}. */
    static List<String[]> doc(File f) throws Exception {
        List<String> t = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
        List<String[]> out = new ArrayList<String[]>();
        for (int i = 0; i + 1 < t.size(); i++) {
            String[] a = t.get(i).split(";");
            out.add(new String[] {a[0], String.valueOf(Long.parseLong(t.get(i + 1).split(";")[1]) - Long.parseLong(a[1]))});
        }
        return out;
    }

    // ================================================================ bản gộp

    /**
     * Gộp các phần đã dựng (đọc từ đĩa, nên dựng lại riêng một phần vẫn gộp được) thành một danh sách khung.
     * Phần "mở phần mềm" là khung chụp màn hình đã dựng trước, nằm ở build\video\mo-phan-mem.
     */
    static void gop() throws Exception {
        List<File> phan = new ArrayList<File>();
        phan.add(new File(ra, "cau-hinh"));
        phan.add(new File(ra.getParentFile(), "mo-phan-mem"));
        for (String s : new String[] {"lan1", "lan2", "lan3", "cap-the-hang-loat"}) {
            phan.add(new File(ra, s));
        }
        for (File p : phan) {
            if (!new File(p, "thoi-gian.txt").isFile()) {
                System.out.println("Chưa gộp được: thiếu phần " + p.getName());
                return;
            }
        }
        File dir = new File(ra, "day-du");
        File khung = new File(dir, "khung");
        khung.mkdirs();
        File[] cu = khung.listFiles();
        if (cu != null) {
            for (File f : cu) {
                f.delete();
            }
        }
        List<String> dong = new ArrayList<String>();
        long ms = 0;
        int n = 0;
        for (File p : phan) {
            List<String> t = Files.readAllLines(new File(p, "thoi-gian.txt").toPath(), StandardCharsets.UTF_8);
            for (int i = 0; i + 1 < t.size(); i++) {
                String[] a = t.get(i).split(";");
                long dai = Long.parseLong(t.get(i + 1).split(";")[1]) - Long.parseLong(a[1]);
                n++;
                String ten = String.format("k%04d.jpg", n);
                Files.copy(new File(p, "khung/" + a[0]).toPath(), new File(khung, ten).toPath());
                dong.add(ten + ";" + ms + ";k;");
                ms += dai;
            }
        }
        dong.add("HET;" + ms);
        Files.write(new File(dir, "thoi-gian.txt").toPath(), dong, StandardCharsets.UTF_8);
        System.out.println("KHUNG day-du = " + n + " khung, " + (ms / 1000) + " giay");
    }
}
