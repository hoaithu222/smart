package sinhvien.ui;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.smartcardio.CardException;
import javax.smartcardio.CommandAPDU;
import javax.smartcardio.ResponseAPDU;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import sinhvien.host.ApduChannel;
import sinhvien.host.AppConfig;
import sinhvien.host.CardCheck;
import sinhvien.host.CardClient;
import sinhvien.host.CardCrypto;
import sinhvien.host.CardIssuer;
import sinhvien.host.CardRepository;
import sinhvien.host.CsvFile;
import sinhvien.host.DatabaseBootstrap;
import sinhvien.host.Exports;
import sinhvien.host.IssueQueue;
import sinhvien.host.LoggingChannel;
import sinhvien.host.ProfileTlv;

/**
 * Kiểm thử cấp thẻ hàng loạt, thêm sinh viên, file CSV và cảnh báo thẻ khóa.
 * Thẻ giả lập jCardSim + SQLite trong thư mục tạm: không cần JCIDE, không đụng SQL Server. Dữ liệu hoàn toàn giả.
 * Chạy: code\run-batch-test.cmd [thư mục xuất ảnh]
 */
public class BatchLockTest {

    static final String ADMIN = "87654321";
    static final String ADMIN_PUK = "876543210987";

    static int passed;
    static AppConfig cfg;
    static CardRepository repo;
    static CardSession session;
    static MainView view;
    static BatchIssuePage batch;
    static File work, shots;
    static final List<String> apduLog = Collections.synchronizedList(new ArrayList<String>());

    static void check(String name, boolean ok) {
        if (!ok) {
            System.out.println("SAI  " + name);
            System.exit(1);
        }
        passed++;
        System.out.println("OK   " + name);
    }

    static void section(String s) {
        System.out.println();
        System.out.println("== " + s);
    }

    interface Job {
        void run() throws Exception;
    }

    /** Chạy trên luồng giao diện (như người dùng bấm) rồi đợi các sự kiện thẻ xử lý xong. */
    static void ui(final Job job) throws Exception {
        final Exception[] error = new Exception[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                job.run();
            } catch (Exception e) {
                error[0] = e;
            }
        });
        SwingUtilities.invokeAndWait(() -> { });
        if (error[0] != null) {
            throw error[0];
        }
    }

    public static void main(String[] args) throws Exception {
        work = new File(System.getProperty("java.io.tmpdir"), "batchlocktest-" + System.nanoTime());
        work.mkdirs();
        shots = args.length > 0 ? new File(args[0]) : null;
        if (shots != null) {
            shots.mkdirs();
        }

        queueRules();
        csvRules();
        classifyRules();
        setUp();
        addStudents();
        batchIssue();
        failuresPartWay();
        exportFiles();
        lockStates();

        session.disconnect();
        repo.connection().close();
        for (File f : work.listFiles()) {
            f.delete();
        }
        work.delete();
        System.out.println();
        System.out.println("TẤT CẢ " + passed + " KIỂM TRA CẤP HÀNG LOẠT / XUẤT FILE / KHÓA THẺ ĐỀU ĐÚNG"
                + (shots == null ? "" : " · ảnh ở " + shots.getAbsolutePath()));
        System.exit(0);
    }

    // ================================================================ 1. hàng đợi (thuần logic)

    static IssueQueue.Item item(String id, String existing) {
        return new IssueQueue.Item(id, "SV " + id, "L1", existing);
    }

    static boolean refused(Job job) {
        try {
            job.run();
            return false;
        } catch (IllegalStateException e) {
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static void queueRules() {
        section("Hàng đợi cấp thẻ");
        IssueQueue.Item d = item("D", "ACTIVE");
        d.reissueApproved = true;
        final IssueQueue q = new IssueQueue(Arrays.asList(item("A", null), item("a", null), item("B", "ACTIVE"),
                item("C", "LOCKED"), d, item("E", "REVOKED")));
        check("Mã trùng (kể cả khác hoa thường) chỉ vào hàng đợi một lần", q.items().size() == 5);
        check("Đang có thẻ (ACTIVE/LOCKED) mà không đồng ý cấp lại -> bỏ qua ngay; đồng ý hoặc REVOKED -> chờ cấp",
                q.items().get(1).state() == IssueQueue.ItemState.SKIPPED
                        && q.items().get(2).state() == IssueQueue.ItemState.SKIPPED
                        && q.items().get(3).state() == IssueQueue.ItemState.PENDING
                        && q.items().get(4).state() == IssueQueue.ItemState.PENDING);

        q.pause();
        check("Tạm dừng: không bắt đầu cấp được", refused(q::begin));
        q.resume();
        check("Tiếp tục: người đầu là A", q.begin().maSv.equals("A") && q.phase() == IssueQueue.Phase.ISSUING);
        check("Đang cấp: không bấm cấp / bỏ qua lần nữa được", refused(q::begin) && refused(q::skip));
        q.notStarted("thẻ không trắng");
        check("Thẻ không trắng: A vẫn chờ, vẫn đang tới lượt", q.current().maSv.equals("A")
                && q.current().state() == IssueQueue.ItemState.PENDING && q.phase() == IssueQueue.Phase.WAIT_BLANK);
        q.begin();
        q.failed("rút thẻ giữa chừng", true);
        check("Lỗi giữa chừng: bắt rút thẻ, chưa sang người khác",
                q.phase() == IssueQueue.Phase.WAIT_REMOVE && q.current().maSv.equals("A") && refused(q::begin));
        q.cardRemoved();
        check("Rút thẻ xong: thử lại đúng A", q.phase() == IssueQueue.Phase.WAIT_BLANK && q.current().maSv.equals("A")
                && q.current().state() == IssueQueue.ItemState.FAILED);
        q.begin();
        q.succeeded("");
        check("Cấp xong A: chờ rút thẻ trước khi sang người kế",
                q.phase() == IssueQueue.Phase.WAIT_REMOVE && refused(q::begin));
        q.cardRemoved();
        check("Rút thẻ: sang D", q.current().maSv.equals("D"));
        q.skip();
        check("Bỏ qua D: sang E", q.current().maSv.equals("E"));
        q.begin();
        q.rejected("hồ sơ sai");
        check("Hồ sơ không cấp được: ghi lỗi, không bắt rút thẻ, hết người -> xong",
                q.phase() == IssueQueue.Phase.FINISHED && q.current() == null);
        check("Làm lại được mục lỗi / bỏ qua", q.canRetry());
        q.retryUnfinished();
        check("Làm lại: D, E chờ cấp; người không đồng ý cấp lại vẫn bỏ qua",
                q.current().maSv.equals("D") && q.count(IssueQueue.ItemState.PENDING) == 2
                        && q.count(IssueQueue.ItemState.SKIPPED) == 2);
        q.begin();
        q.cancel();
        check("Hủy khi đang cấp: đợi lệnh hiện tại xong", q.phase() == IssueQueue.Phase.ISSUING);
        q.succeeded("");
        check("Xong lệnh: thẻ đã cấp vẫn tính, phần còn lại bị hủy", q.phase() == IssueQueue.Phase.CANCELLED
                && q.count(IssueQueue.ItemState.DONE) == 2 && q.count(IssueQueue.ItemState.CANCELLED) == 1
                && !q.canRetry());
    }

    // ================================================================ 2. CSV

    static void csvRules() throws Exception {
        section("File CSV");
        String[] bad = {"=1+1", "+84900000001", "-2", "@SUM(A1)", "\t=cmd", "\r\n=cmd", "   =cmd", "＝1+1"};
        boolean all = true;
        for (String s : bad) {
            all &= CsvFile.safe(s).startsWith("'");
        }
        check("Ô bắt đầu bằng = + - @ (kể cả có tab/xuống dòng/dấu cách phía trước, dạng toàn chiều rộng) bị vô hiệu", all);
        check("Công thức nấp sau dấu , ; giữa ô cũng bị chặn",
                CsvFile.safe("abc;=1+1").equals("abc;'=1+1") && CsvFile.safe("a, \"@x").equals("a, \"'@x"));
        check("Chữ bình thường (dấu gạch giữa từ, tiếng Việt) giữ nguyên",
                CsvFile.safe("Kỹ thuật Điện - Điện tử").equals("Kỹ thuật Điện - Điện tử")
                        && CsvFile.safe(null).isEmpty());

        File f = new File(work, "a.csv");
        List<String[]> rows = new ArrayList<String[]>();
        rows.add(new String[] {"Họ và tên", "Ghi chú", "SĐT", "Ngày sinh"});
        rows.add(new String[] {"Đỗ Thị Ánh", "nói \"chào\"\nxuống dòng", "0900000009", "09/10/2002"});
        CsvFile.write(f, ',', rows);
        byte[] b = Files.readAllBytes(f.toPath());
        String text = new String(b, StandardCharsets.UTF_8);
        check("File bắt đầu bằng BOM UTF-8 (EF BB BF) để Excel hiện đúng tiếng Việt",
                (b[0] & 0xFF) == 0xEF && (b[1] & 0xFF) == 0xBB && (b[2] & 0xFF) == 0xBF);
        check("Tiếng Việt có dấu đọc lại đúng, mỗi bản ghi đúng một dòng CRLF",
                text.contains("\"Đỗ Thị Ánh\"") && text.split("\r\n").length == 2 && text.endsWith("\r\n"));
        check("Ngoặc kép được nhân đôi; số 0 đầu và ngày được ép thành chữ (tab) để Excel không tự đổi",
                text.contains("\"nói \"\"chào\"\" xuống dòng\"") && text.contains("\"\t0900000009\"")
                        && text.contains("\"\t09/10/2002\""));
    }

    // ================================================================ 3. phân loại (thuần logic)

    static void classifyRules() {
        section("Phân loại tình trạng thẻ");
        check("Thẻ trắng", CardCheck.classify(0, 3, false, null) == CardCheck.State.BLANK);
        check("Chip khóa -> LOCKED_ON_CARD dù CSDL ghi gì",
                CardCheck.classify(2, 3, true, "ACTIVE") == CardCheck.State.LOCKED_ON_CARD
                        && CardCheck.classify(2, 0, false, null) == CardCheck.State.LOCKED_ON_CARD);
        check("Không khớp khóa: có dòng -> NOT_GENUINE, không có dòng -> NOT_REGISTERED",
                CardCheck.classify(1, 3, true, null) == CardCheck.State.NOT_GENUINE
                        && CardCheck.classify(1, 3, false, null) == CardCheck.State.NOT_REGISTERED);
        check("Khớp dòng LOCKED / REVOKED -> đúng tình trạng, ưu tiên hơn khóa PIN",
                CardCheck.classify(1, 0, true, "LOCKED") == CardCheck.State.LOCKED_IN_DB
                        && CardCheck.classify(1, 0, true, "REVOKED") == CardCheck.State.REVOKED);
        check("Dòng ACTIVE: hết lượt PIN -> PIN_BLOCKED, còn lượt -> OK",
                CardCheck.classify(1, 0, true, "ACTIVE") == CardCheck.State.PIN_BLOCKED
                        && CardCheck.classify(1, 1, true, "ACTIVE") == CardCheck.State.OK
                        && !CardCheck.State.OK.isProblem() && !CardCheck.State.BLANK.isProblem());
    }

    // ================================================================ chuẩn bị

    static void setUp() throws Exception {
        File props = new File(work, "t.properties");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(props), StandardCharsets.UTF_8)) {
            w.write("card.mode=jcardsim\ncard.sim.adminPin=" + ADMIN + "\ncard.sim.adminPuk=" + ADMIN_PUK
                    + "\nlog.apdu=false\nui.theme=light\ndb.url=jdbc:sqlite:"
                    + new File(work, "t.db").getAbsolutePath().replace('\\', '/') + "\n");
        }
        cfg = AppConfig.load(props.getPath());
        Theme.install(cfg);
        repo = DatabaseBootstrap.open(cfg);
        session = new CardSession(cfg, repo);
        session.log().addListener(new LoggingChannel.Listener() {
            public void onLine(String line) {
                apduLog.add(line);
            }
        });
        Task.session = session;
        Task.sync = true;
        final Page.Ctx ctx = new Page.Ctx(cfg, repo, session, repo.login("admin", "admin@123"));
        ui(() -> view = new MainView(ctx));
        batch = view.find(BatchIssuePage.class);
        check("Quản trị có màn Cấp thẻ hàng loạt", batch != null);
        for (String role : new String[] {"THU_NGAN", "GIANG_VIEN", "SINH_VIEN"}) {
            CardRepository.UserAccount u = null;
            if (!"SINH_VIEN".equals(role)) {
                u = new CardRepository.UserAccount();
                u.role = role;
            }
            boolean none = true;
            for (Page p : MainView.pagesFor(new Page.Ctx(cfg, repo, session, u))) {
                none &= !(p instanceof BatchIssuePage) && !(p instanceof StudentsPage);
            }
            check("Vai trò " + role + " không có màn cấp hàng loạt / quản lý sinh viên", none);
        }
    }

    // ================================================================ 4. thêm sinh viên

    static StudentForm form(String id, String name) {
        StudentForm f = new StudentForm(cfg);
        f.maSv.setText(id);
        f.hoTen.setText(name);
        f.ngaySinh.setText("01/02/2004");
        f.hanThe.setText("30/06/2028");
        f.lop.setText("LOP01");
        f.khoaNganh.setText("Công nghệ thông tin");
        f.queQuan.setText("Tỉnh Thử Nghiệm");
        f.sdt.setText("0900000009");
        f.email.setText("thu@example.com");
        return f;
    }

    static boolean userError(Job job) {
        try {
            job.run();
            return false;
        } catch (Task.UserError e) {
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static void addStudents() throws Exception {
        section("Thêm sinh viên (chưa cấp thẻ)");
        ui(() -> {
            form("TEST0001", "Sinh Viên Thử Một").save(repo);
            form("TEST0002", "Sinh Viên Thử Hai").save(repo);
            form("TEST0003", "Sinh Viên Thử Ba").save(repo);
            // tên kiểu công thức Excel: form chặn (kiểm tên chỉ chữ cái), nên chèn thẳng CSDL như dữ liệu nhập từ nguồn khác
            repo.insertStudent(form("TEST0004", "Sinh Viên Thử Bốn").fields(), null);
            Map<Integer, String> formula = repo.findStudent("TEST0004");
            formula.put(ProfileTlv.HO_TEN, "=HYPERLINK(\"http://example.com\")");
            repo.upsertStudent(formula, null);
        });
        byte[] photo = ImageUtil.jpeg(ImageUtil.sampleAvatar("Thử Một", 120, 160), 0.7f);
        Map<Integer, String> m = repo.findStudent("TEST0001");
        repo.upsertStudent(m, photo);
        check("Thêm 4 sinh viên, chưa ai có thẻ", repo.countStudents() == 4 && repo.countActiveCards() == 0);
        final StudentForm sample = form("TEST0005", "Sinh Viên Thử Năm");
        java.awt.Dimension d = sample.getPreferredSize();
        shot(sample, "19-them-sinh-vien", d.width + 20, d.height + 10);
        check("Mã đã có (kể cả viết thường) bị từ chối, hồ sơ cũ không bị ghi đè",
                userError(() -> form("test0001", "Người Khác").save(repo))
                        && "Sinh Viên Thử Một".equals(repo.findStudent("TEST0001").get(ProfileTlv.HO_TEN))
                        && repo.countStudents() == 4);
        check("Thiếu họ tên / mã có dấu / ngày sai / trường quá dài bị từ chối",
                userError(() -> form("TEST0009", " ").save(repo))
                        && userError(() -> form("SV 09", "A").save(repo))
                        && userError(() -> {
                            StudentForm f = form("TEST0009", "A");
                            f.ngaySinh.setText("2004-01-01");
                            f.save(repo);
                        })
                        && userError(() -> {
                            StudentForm f = form("TEST0009", "A");
                            f.sdt.setText("0123456789012345");
                            f.save(repo);
                        })
                        && repo.countStudents() == 4);
    }

    // ================================================================ 5. cấp hàng loạt

    static String csvText(File f) throws Exception {
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    static int rows(String maSv) throws Exception {
        return repo.cardsOf(maSv).size();
    }

    static void shot(String name) throws Exception {
        shot(view, name, 1360, 820);
    }

    static void shot(final JComponent c, final String name, final int w, final int h) throws Exception {
        if (shots == null) {
            return;
        }
        ui(() -> {
            c.setSize(w, h);
            UiShots.layoutTree(c);
            UiShots.layoutTree(c);
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            c.paint(g);
            g.dispose();
            ImageIO.write(img, "png", new File(shots, name + ".png"));
        });
    }

    static Map<String, String[]> secrets = new LinkedHashMap<String, String[]>();
    static Exports.HandoverFile handover;

    static void batchIssue() throws Exception {
        section("Cấp thẻ hàng loạt trên thẻ giả lập");
        ui(() -> view.open(batch));
        ui(() -> batch.preselect(Arrays.asList("TEST0001", "TEST0002", "TEST0003")));
        ui(() -> view.open(batch));
        shot("20-cap-hang-loat-chon");

        handover = Exports.HandoverFile.create(new File(work, "phieu.csv"), ',');
        final Map<Integer, String> before = repo.findStudent("TEST0001");
        final byte[] photoBefore = repo.findPhoto("TEST0001");

        // sai PIN quản trị: dừng lại, không tốn thẻ, không tự thử lại
        ui(() -> batch.startForTest(Arrays.asList("TEST0001", "TEST0002", "TEST0003"), false, handover, "00000000"));
        final IssueQueue q = batch.queue();
        check("Lập hàng đợi 3 người, đang chờ thẻ trắng cho TEST0001",
                q.items().size() == 3 && q.current().maSv.equals("TEST0001") && q.phase() == IssueQueue.Phase.WAIT_BLANK);
        ui(batch::issueCurrent);
        check("Sai PIN quản trị: TEST0001 vẫn chờ, có ghi chú, thẻ còn trắng, CSDL không đổi",
                q.phase() == IssueQueue.Phase.WAIT_BLANK && q.current().state() == IssueQueue.ItemState.PENDING
                        && q.current().note().contains("PIN quản trị") && session.status().state == 0
                        && repo.countActiveCards() == 0);

        shot(view, "37-cap-hang-loat-cua-so-nho", 1180, 690);

        ui(() -> {
            batch.setAdminPinForTest(ADMIN);
            batch.pauseForTest(true);
            batch.issueCurrent();
        });
        check("Đang tạm dừng thì bấm cấp không có tác dụng", repo.countActiveCards() == 0);
        ui(() -> {
            batch.pauseForTest(false);
            batch.issueCurrent();
        });
        check("Cấp TEST0001 xong, chờ rút thẻ", q.items().get(0).state() == IssueQueue.ItemState.DONE
                && q.phase() == IssueQueue.Phase.WAIT_REMOVE && rows("TEST0001") == 1);
        check("Thẻ vừa cấp: xác thực RSA đạt, đã đóng phiên quản trị và phiên PIN",
                session.isGenuine() && "TEST0001".equals(session.cardId()) && !session.status().adminVerified
                        && !session.status().pinVerified && session.notice() == null);
        check("Hồ sơ trong CSDL giữ nguyên (không bị ghi đè trường trống), ảnh giữ nguyên",
                before.equals(repo.findStudent("TEST0001")) && Arrays.equals(photoBefore, repo.findPhoto("TEST0001")));
        secrets.put("TEST0001", batch.lastSecret());
        final String[] s1 = batch.lastSecret();
        check("PIN 6 số, PUK 8 số, chữ số đầu khác 0", s1[2].matches("[1-9]\\d{5}") && s1[3].matches("[1-9]\\d{7}"));
        ui(() -> {
            session.verifyPin(s1[2]);
            CardClient c = session.client;
            CardClient.CardStatus st = c.status();
            // PIN ban đầu (mặc định) chưa đổi: thẻ chặn MỌI chức năng bằng 6986 dù PIN đúng, cho tới khi sinh viên đổi PIN
            int blockedSw = 0;
            try {
                c.readObject(CardClient.OBJ_INFO, st.infoLen);
            } catch (CardClient.CardSwException ex) {
                blockedSw = ex.sw;
            } catch (Exception ex) {
                blockedSw = -1;
            }
            check("Thẻ cấp hàng loạt bằng PIN ban đầu: báo chưa đổi PIN và đọc dữ liệu bị chặn 6986 (PIN đúng cũng chưa đủ)",
                    st.pinMustChange && blockedSw == 0x6986 && session.mustChangePin());
            try {
                session.changePin(s1[2], s1[2]);
                check("Đổi PIN lần đầu sang CHÍNH PIN cũ bị thẻ từ chối", false);
            } catch (CardClient.CardSwException ex) {
                check("Đổi PIN lần đầu sang CHÍNH PIN cũ bị thẻ từ chối (6A80)", ex.sw == 0x6A80);
            }
            session.changePin(s1[2], "483920");
            st = c.status();
            check("Đổi PIN lần đầu thành công: hết chặn, CSDL ghi ngày kích hoạt",
                    !st.pinMustChange && !session.mustChangePin() && repo.activeCard("TEST0001").ngayKichHoat != null);
            Map<Integer, String> info = ProfileTlv.decode(c.readObject(CardClient.OBJ_INFO, st.infoLen));
            Map<Integer, String> contact = ProfileTlv.decode(c.readObject(CardClient.OBJ_CONTACT, st.contactLen));
            check("Đọc thẻ bằng PIN được giao: đúng học vụ, liên lạc, ảnh của TEST0001",
                    "Sinh Viên Thử Một".equals(info.get(ProfileTlv.HO_TEN))
                            && "TEST0001".equals(info.get(ProfileTlv.MA_SV))
                            && "0900000009".equals(contact.get(ProfileTlv.SDT))
                            && Arrays.equals(photoBefore, c.readObject(CardClient.OBJ_PHOTO, st.photoLen)));
        });
        shot("21-cap-hang-loat-cho-rut-the");

        // thẻ đã phát hành không bao giờ nhận người thứ hai
        CardIssuer.Profile p2 = CardIssuer.load(repo, "TEST0002");
        CardIssuer.IssueException e = fail(session.client, p2, ADMIN, false);
        check("Cắm lại thẻ vừa cấp rồi cấp cho TEST0002 -> từ chối NOT_BLANK, không ghi gì",
                e != null && e.problem == CardIssuer.Problem.NOT_BLANK && !e.cardTouched && rows("TEST0002") == 0
                        && "TEST0001".equals(session.client.status().cardId));
        ui(batch::issueCurrent);
        check("Chưa xác nhận rút thẻ thì không cấp tiếp được", rows("TEST0002") == 0);

        ui(batch::removeCard);
        check("Rút thẻ: giả lập tự có thẻ trắng, tới lượt TEST0002, xóa PIN/PUK khỏi màn hình",
                !session.isConnected() && q.current().maSv.equals("TEST0002") && batch.lastSecret() == null);
        ui(batch::issueCurrent);
        secrets.put("TEST0002", batch.lastSecret());
        check("Cấp TEST0002 trên thẻ trắng mới", rows("TEST0002") == 1 && session.isGenuine()
                && "TEST0002".equals(session.cardId()));
        ui(batch::removeCard);
        ui(() -> {
            view.open(batch);
        });
        shot("22-cap-hang-loat-cho-the-trang");
        ui(() -> batch.queue().skip());
        check("Bỏ qua người cuối -> đợt kết thúc", q.phase() == IssueQueue.Phase.FINISHED
                && q.count(IssueQueue.ItemState.DONE) == 2 && q.count(IssueQueue.ItemState.SKIPPED) == 1
                && rows("TEST0003") == 0);

        String file = csvText(handover.file);
        check("Phiếu bàn giao (chọn rõ ràng) có đúng PIN/PUK của 2 người đã cấp, không có người bỏ qua",
                file.contains(secrets.get("TEST0001")[2]) && file.contains(secrets.get("TEST0001")[3])
                        && file.contains(secrets.get("TEST0002")[2]) && file.contains(secrets.get("TEST0002")[3])
                        && file.contains("TÀI LIỆU MẬT") && !file.contains("TEST0003") && !file.contains(ADMIN));

        boolean clean = true;
        synchronized (apduLog) {
            for (String line : apduLog) {
                for (String[] s : secrets.values()) {
                    clean &= !line.contains(hex(s[2])) && !line.contains(hex(s[3]));
                }
                clean &= !line.contains(hex(ADMIN));
            }
        }
        check("Nhật ký APDU không chứa PIN, PUK, PIN quản trị (" + apduLog.size() + " dòng)", clean && apduLog.size() > 20);

        // người đã có thẻ: phải đồng ý mới cấp lại
        ui(() -> batch.startForTest(Arrays.asList("TEST0001", "TEST0002"), false, null, ADMIN));
        check("Không đồng ý cấp lại: người đang có thẻ bị bỏ qua hết, không có gì để cấp",
                batch.queue().phase() == IssueQueue.Phase.FINISHED
                        && batch.queue().count(IssueQueue.ItemState.SKIPPED) == 2 && rows("TEST0001") == 1);
        CardIssuer.IssueException again = fail(session.client, CardIssuer.load(repo, "TEST0001"), ADMIN, false);
        check("Lớp cấp thẻ tự kiểm lại: chưa đồng ý cấp lại -> NEEDS_REISSUE",
                again != null && again.problem == CardIssuer.Problem.NEEDS_REISSUE && !again.cardTouched);

        session.newBlankSimCard();
        ui(() -> batch.startForTest(Collections.singletonList("TEST0001"), true, null, ADMIN));
        ui(batch::issueCurrent);
        List<CardRepository.CardRow> cards = repo.cardsOf("TEST0001");
        check("Đồng ý cấp lại: thẻ mới ACTIVE, thẻ cũ REVOKED", cards.size() == 2
                && "ACTIVE".equals(cards.get(0).trangThai) && "REVOKED".equals(cards.get(1).trangThai)
                && batch.queue().phase() == IssueQueue.Phase.FINISHED);
        secrets.put("TEST0001", batch.lastSecret());
        shot("23-cap-hang-loat-xong");
    }

    static String hex(String ascii) {
        return CardCrypto.hex(ascii.getBytes(StandardCharsets.US_ASCII));
    }

    static CardIssuer.IssueException fail(CardClient c, CardIssuer.Profile p, String admin, boolean reissue) {
        try {
            CardIssuer.issue(c, repo, p, "246810", "13579135", admin, reissue);
            return null;
        } catch (CardIssuer.IssueException e) {
            return e;
        }
    }

    // ================================================================ 6. lỗi giữa chừng

    static void failuresPartWay() throws Exception {
        section("Lỗi giữa chừng");
        session.newBlankSimCard();
        session.connect();
        // mất kết nối khi đang ghi dữ liệu (sau INIT_CARD)
        CardClient broken = new CardClient(new ApduChannel() {
            public ResponseAPDU transmit(CommandAPDU c) throws CardException {
                if (c.getINS() == 0x40) {
                    throw new CardException("giả lập rút thẻ");
                }
                return session.log().transmit(c);
            }
        });
        int idBefore = repo.activeCardId("TEST0002");
        CardIssuer.IssueException e = fail(broken, CardIssuer.load(repo, "TEST0002"), ADMIN, true);
        check("Rút thẻ lúc đang ghi: báo thẻ đã bị ghi dở (phải bỏ thẻ)",
                e != null && e.problem == CardIssuer.Problem.CARD && e.cardTouched);
        check("CSDL không đổi: thẻ cũ của sinh viên vẫn ACTIVE", repo.activeCardId("TEST0002") == idBefore
                && rows("TEST0002") == 1);
        CardIssuer.IssueException e2 = fail(session.client, CardIssuer.load(repo, "TEST0003"), ADMIN, false);
        check("Thẻ ghi dở không dùng được cho người khác", e2 != null && e2.problem == CardIssuer.Problem.NOT_BLANK
                && rows("TEST0003") == 0);
        session.refresh();
        check("Thẻ ghi dở (chưa vào CSDL) bị cảnh báo là thẻ không hợp lệ, không phải thẻ thật",
                session.notice() != null && !session.isGenuine()
                        && session.notice().state == CardCheck.State.NOT_GENUINE);

        // lỗi CSDL ở bước ghi sổ: transaction phải trả lại thẻ cũ
        session.newBlankSimCard();
        session.connect();
        try (Statement st = repo.connection().createStatement()) {
            st.execute("CREATE TRIGGER hong_the BEFORE INSERT ON the BEGIN SELECT RAISE(ABORT, 'gia lap loi CSDL'); END");
        }
        e = fail(session.client, CardIssuer.load(repo, "TEST0002"), ADMIN, true);
        try (Statement st = repo.connection().createStatement()) {
            st.execute("DROP TRIGGER hong_the");
        }
        check("CSDL lỗi khi ghi sổ: báo DATABASE + bỏ thẻ; thẻ cũ không bị thu hồi oan",
                e != null && e.problem == CardIssuer.Problem.DATABASE && e.cardTouched
                        && repo.activeCardId("TEST0002") == idBefore);

        // hồ sơ không ghi được lên thẻ: loại trước, không tốn thẻ trắng
        try (Statement st = repo.connection().createStatement()) {
            st.execute("INSERT INTO sinh_vien (ma_sv, ho_ten) VALUES ('SV-LOI', 'Mã có gạch nối')");
        }
        session.newBlankSimCard();
        ui(() -> batch.startForTest(Arrays.asList("SV-LOI", "TEST0003"), false, null, ADMIN));
        IssueQueue q = batch.queue();
        IssueQueue.Item bad = q.items().get(0).maSv.equals("SV-LOI") ? q.items().get(0) : q.items().get(1);
        check("Hồ sơ sai định dạng bị đánh dấu lỗi ngay, hàng đợi đứng ở người hợp lệ",
                bad.state() == IssueQueue.ItemState.FAILED && q.current().maSv.equals("TEST0003"));
        ui(batch::issueCurrent);
        check("Người hợp lệ vẫn được cấp bình thường (sinh viên không có ảnh)", rows("TEST0003") == 1);
        secrets.put("TEST0003", batch.lastSecret());
        try (Statement st = repo.connection().createStatement()) {
            st.execute("DELETE FROM sinh_vien WHERE ma_sv = 'SV-LOI'");
        }
    }

    // ================================================================ 7. file xuất

    static List<String> sensitive() throws Exception {
        List<String> out = new ArrayList<String>();
        out.add(ADMIN);
        out.add(ADMIN_PUK);
        for (String[] s : secrets.values()) {
            out.add(s[2]);
            out.add(s[3]);
        }
        for (CardRepository.CardRow c : repo.allCards()) {
            out.add(c.modulusHex.substring(0, 24));
        }
        try (Statement st = repo.connection().createStatement();
             ResultSet rs = st.executeQuery("SELECT mat_khau_bam, salt FROM nguoi_dung")) {
            while (rs.next()) {
                out.add(rs.getString(1));
                out.add(rs.getString(2));
            }
        }
        return out;
    }

    static void exportFiles() throws Exception {
        section("Xuất file thông tin");
        File students = new File(work, "sv.csv");
        List<String[]> all = Exports.students(repo, null);
        CsvFile.write(students, ',', all);
        String text = csvText(students);
        check("Danh sách: đủ tiêu đề + 4 sinh viên, tiếng Việt đúng", all.size() == 5
                && text.contains("\"Mã sinh viên\"") && text.contains("\"Sinh Viên Thử Một\""));
        check("Có trạng thái thẻ và số lần phát hành", text.contains("\"Đang hoạt động\"")
                && text.contains("\"Chưa cấp\""));
        check("Họ tên dạng công thức bị vô hiệu", text.contains("\"'=HYPERLINK(") && !text.contains("\"=HYPERLINK("));
        File results = new File(work, "kq.csv");
        CsvFile.write(results, ',', Exports.batchResults(batch.queue()));
        String both = text + csvText(results);
        boolean clean = true;
        for (String s : sensitive()) {
            clean &= !both.contains(s);
        }
        check("Danh sách và kết quả đợt cấp KHÔNG có PIN, PUK, khóa RSA, mật khẩu băm, salt (" + sensitive().size()
                + " chuỗi nhạy cảm đã dò)", clean);
        check("Tiêu đề không có cột PIN / PUK / khóa", !all.get(0)[0].isEmpty()
                && !Arrays.toString(all.get(0)).matches("(?s).*(PIN|PUK|RSA|[Kk]hóa RSA|[Mm]ật khẩu).*"));
        check("Xuất riêng người đã chọn", Exports.students(repo, Collections.singletonList("TEST0002")).size() == 2);
        check("Nhận ra thư mục thuộc kho git (để cảnh báo trước khi lưu)",
                new File(work, ".git").mkdir() && Exports.gitRepositoryOf(students) != null);
        new File(work, ".git").delete();
    }

    // ================================================================ 8. thẻ khóa

    static CardCheck.Result reconnect() throws Exception {
        session.disconnect();
        session.connect();
        SwingUtilities.invokeAndWait(() -> { });
        return session.notice();
    }

    static CardCheck.Result refresh() throws Exception {
        session.refresh();
        SwingUtilities.invokeAndWait(() -> { });
        return session.notice();
    }

    static CardNotice.Banner banner(java.awt.Container c) {
        for (java.awt.Component k : c.getComponents()) {
            if (k instanceof CardNotice.Banner) {
                return (CardNotice.Banner) k;
            }
            if (k instanceof java.awt.Container) {
                CardNotice.Banner b = banner((java.awt.Container) k);
                if (b != null) {
                    return b;
                }
            }
        }
        return null;
    }

    static String text(java.awt.Container c) {
        StringBuilder sb = new StringBuilder();
        for (java.awt.Component k : c.getComponents()) {
            if (k instanceof javax.swing.text.JTextComponent) {
                sb.append(((javax.swing.text.JTextComponent) k).getText()).append('\n');
            } else if (k instanceof javax.swing.JLabel && ((javax.swing.JLabel) k).getText() != null) {
                sb.append(((javax.swing.JLabel) k).getText()).append('\n');
            } else if (k instanceof javax.swing.AbstractButton) {
                sb.append(((javax.swing.AbstractButton) k).getText()).append('\n');
            }
            if (k instanceof java.awt.Container) {
                sb.append(text((java.awt.Container) k));
            }
        }
        return sb.toString();
    }

    static void dialogShot(CardCheck.Result r, String role, String name) throws Exception {
        final javax.swing.JPanel p = CardNotice.content(r, role, "", () -> { },
                "ADMIN".equals(role) ? () -> { } : null);
        java.awt.Dimension d = p.getPreferredSize();
        shot(p, name, d.width, d.height);
    }

    static void lockStates() throws Exception {
        section("Cảnh báo thẻ khóa / không hợp lệ");
        // thẻ đang cắm: TEST0003 vừa cấp
        final String[] s = secrets.get("TEST0003");
        CardCheck.Result r = reconnect();
        final CardNotice.Banner banner = banner(view);
        check("Thẻ bình thường: không cảnh báo, dải đỏ ẩn", r == null && banner != null && !banner.isVisible());

        // -- quản trị khóa trên chip
        session.client.verifyAdmin(ADMIN);
        session.client.setLocked(true);
        r = refresh();
        check("Khóa trên chip -> LOCKED_ON_CARD (lý do: quản trị khóa)", r != null
                && r.state == CardCheck.State.LOCKED_ON_CARD && r.pukTries > 0
                && CardNotice.reason(r).contains("Quản trị viên"));
        int seq = session.connectionSeq();
        r = reconnect();
        check("Cắm lại thẻ khóa (SELECT 6400): vẫn đọc được mã SV, lấy được họ tên, tính là lần cắm mới",
                r != null && r.state == CardCheck.State.LOCKED_ON_CARD && "TEST0003".equals(r.cardId)
                        && "Sinh Viên Thử Ba".equals(r.hoTen) && session.connectionSeq() == seq + 1);
        check("Thẻ khóa: GET_STATUS trả 9000 (state=2), lệnh khác trả 6400", session.status().state == 2
                && swOf(() -> session.client.publicKeyParts()) == 0x6400
                && swOf(() -> session.client.verifyPin(s[2])) == 0x6400);
        check("Chip header báo 'Thẻ bị khóa', dải đỏ hiện 'THẺ BỊ KHÓA' kèm câu liên hệ",
                session.chipText().contains("Thẻ bị khóa") && banner.isVisible()
                        && "THẺ BỊ KHÓA".equals(banner.headlineText())
                        && text(banner).contains("Liên hệ phòng Đào tạo / quản trị viên"));
        boolean everyPage = true;
        for (final Page p : view.pages()) {
            ui(() -> view.open(p));
            everyPage &= banner.isVisible();
        }
        check("Dải đỏ còn nguyên ở mọi màn hình (" + view.pages().size() + " màn)", everyPage);
        boolean first = view.claimPopup();
        refresh();
        refresh();
        boolean again = view.claimPopup();
        reconnect();
        check("Hộp thoại tự bật đúng một lần cho mỗi lần cắm: làm mới không bật lại, cắm lại thì bật",
                first && !again && view.claimPopup());
        boolean blocked = userError(session::requireGenuine);
        check("Mọi nghiệp vụ bị chặn với câu liên hệ quản trị", blocked);
        check("Lỗi 6400 hiện kèm câu liên hệ",
                Task.message(new CardClient.CardSwException(0x6400)).contains("Liên hệ phòng Đào tạo"));

        javax.swing.JPanel content = CardNotice.content(r, "ADMIN", "Phòng thử 101", () -> { }, () -> { });
        String t = text(content);
        check("Hộp thoại có mã SV, họ tên, trạng thái, lý do, việc cần làm, liên hệ quản trị",
                t.contains("TEST0003") && t.contains("Sinh Viên Thử Ba") && t.contains("64 00")
                        && t.contains("Quản trị viên đã khóa") && t.contains("Mở khóa thẻ đang cắm")
                        && t.contains("LIÊN HỆ PHÒNG ĐÀO TẠO / QUẢN TRỊ VIÊN") && t.contains("Phòng thử 101"));
        String st = text(CardNotice.content(r, "SINH_VIEN", "", () -> { }, null));
        check("Chế độ sinh viên: không hướng dẫn thao tác quản trị, có liên hệ", st.contains("LIÊN HỆ PHÒNG")
                && st.contains("phòng Đào tạo") && !st.contains("Mở khóa thẻ đang cắm")
                && !st.contains("Mở màn Sinh viên"));

        ui(() -> view.open(view.pages().get(0)));
        shot("30-the-khoa-header");
        shot(view, "31-the-khoa-header-cua-so-nho", 1180, 690);
        dialogShot(r, "ADMIN", "32-hop-thoai-the-khoa-quan-tri");
        dialogShot(r, "SINH_VIEN", "33-hop-thoai-the-khoa-sinh-vien");

        // chế độ sinh viên
        final MainView[] sv = new MainView[1];
        ui(() -> sv[0] = new MainView(new Page.Ctx(cfg, repo, session, null)));
        CardNotice.Banner svBanner = banner(sv[0]);
        check("Chế độ sinh viên cũng thấy dải đỏ trên header", svBanner != null && svBanner.isVisible());
        shot(sv[0], "34-che-do-sinh-vien-the-khoa", 1360, 820);

        // -- mở khóa
        session.client.verifyAdmin(ADMIN);
        session.client.setLocked(false);
        r = refresh();
        check("Mở khóa trên chip: hết cảnh báo, dải đỏ ẩn", r == null && !banner.isVisible() && !svBanner.isVisible()
                && session.isGenuine());

        // -- khóa PIN
        r = reconnect();
        for (int i = 0; i < 3; i++) {
            swOf(() -> session.verifyPin("000000"));
        }
        SwingUtilities.invokeAndWait(() -> { });
        r = session.notice();
        check("Sai PIN 3 lần -> PIN_BLOCKED (cảnh báo vàng, còn PUK), thẻ vẫn là thẻ thật", r != null
                && r.state == CardCheck.State.PIN_BLOCKED && r.pukTries == 5 && session.isGenuine()
                && session.chipText().contains("PIN bị khóa") && CardNotice.tone(r.state) == Theme.WARNING);
        check("Hướng dẫn sinh viên mở bằng PUK ở màn Mã PIN",
                CardNotice.todo(r, "SINH_VIEN").toString().contains("PUK"));
        ui(() -> view.open(view.find(PinPage.class)));
        shot("35-pin-bi-khoa");
        check("Thẻ cấp hàng loạt chưa kích hoạt: CSDL chưa có ngày kích hoạt", repo.activeCard("TEST0003").ngayKichHoat == null
                && session.status().pinMustChange);
        session.unblockPin(s[3], "135790");
        check("Mở bằng PUK: hết cảnh báo", refresh() == null);
        check("Mở bằng PUK cũng kích hoạt thẻ: hết cờ chưa đổi PIN, CSDL ghi ngày kích hoạt",
                !session.status().pinMustChange && repo.activeCard("TEST0003").ngayKichHoat != null);

        // -- hết lượt PUK -> chip tự khóa
        for (int i = 0; i < 5; i++) {
            swOf(() -> session.client.unblockPin("99999999", "135790"));
        }
        r = refresh();
        check("Sai PUK 5 lần -> LOCKED_ON_CARD, lý do ghi rõ PUK", r != null
                && r.state == CardCheck.State.LOCKED_ON_CARD && r.pukTries == 0
                && CardNotice.reason(r).contains("PUK"));
        session.client.verifyAdmin(ADMIN);
        session.client.setLocked(false);
        check("Quản trị mở khóa: bộ đếm PUK đặt lại, hết cảnh báo", refresh() == null && session.status().pukTries == 5);

        // -- báo mất trong CSDL
        repo.setCardStatus("TEST0003", "LOCKED", "Sinh viên báo mất (dữ liệu thử)");
        r = reconnect();
        check("Báo mất trong CSDL -> LOCKED_IN_DB, hiện đúng lý do đã ghi", r != null
                && r.state == CardCheck.State.LOCKED_IN_DB && r.dbReason.contains("báo mất")
                && CardNotice.reason(r).contains("dữ liệu thử") && !session.isGenuine()
                && session.chipText().contains("Đã báo mất") && "THẺ BỊ KHÓA – ĐÃ BÁO MẤT".equals(banner.headlineText()));
        dialogShot(r, "ADMIN", "36-hop-thoai-bao-mat");
        repo.setCardStatus("TEST0003", "ACTIVE");
        check("Mở khóa trong CSDL: hết cảnh báo", refresh() == null);

        // -- thẻ cũ đã thu hồi (cấp thẻ khác cho cùng mã)
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(1024);
        KeyPair other = g.generateKeyPair();
        RSAPublicKey k = (RSAPublicKey) other.getPublic();
        repo.saveIssuedCard("TEST0003", k.getModulus().toByteArray(), k.getPublicExponent().toByteArray());
        r = reconnect();
        check("Đã cấp thẻ mới cho cùng mã -> thẻ đang cắm là REVOKED (không bị gọi nhầm là thẻ giả)", r != null
                && r.state == CardCheck.State.REVOKED && session.chipText().contains("thu hồi")
                && userError(session::requireGenuine));
        repo.setCardStatus("TEST0003", "LOCKED", "khóa thẻ mới");
        check("Thẻ mới bị báo mất không làm thẻ cũ đổi tình trạng", refresh().state == CardCheck.State.REVOKED);

        // -- không có khóa nào khớp / không có trong CSDL
        try (Statement stmt = repo.connection().createStatement()) {
            stmt.execute("DELETE FROM the WHERE ma_sv = 'TEST0003' AND trang_thai = 'REVOKED'");
        }
        check("CSDL có thẻ của mã này nhưng khóa không khớp -> NOT_GENUINE",
                refresh().state == CardCheck.State.NOT_GENUINE);
        try (Statement stmt = repo.connection().createStatement()) {
            stmt.execute("DELETE FROM the WHERE ma_sv = 'TEST0003'");
        }
        r = refresh();
        check("CSDL không có thẻ nào của mã này -> NOT_REGISTERED", r.state == CardCheck.State.NOT_REGISTERED);

        session.disconnect();
        SwingUtilities.invokeAndWait(() -> { });
        check("Rút thẻ: hết cảnh báo", session.notice() == null && !banner.isVisible());
        session.newBlankSimCard();
        session.connect();
        SwingUtilities.invokeAndWait(() -> { });
        check("Thẻ trắng: không cảnh báo", session.notice() == null && !banner.isVisible());
    }

    static int swOf(Job job) {
        try {
            job.run();
            return 0x9000;
        } catch (CardClient.CardSwException e) {
            return e.sw;
        } catch (Exception e) {
            return -1;
        }
    }
}
