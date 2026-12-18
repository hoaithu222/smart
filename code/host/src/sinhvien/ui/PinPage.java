package sinhvien.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import java.time.LocalDate;
import sinhvien.host.CardClient;
import sinhvien.host.CardRepository;
import sinhvien.host.PinPolicy;
import sinhvien.host.ProfileTlv;
import sinhvien.host.ProfileValidator;
import sinhvien.host.SchoolKey;

/**
 * Vòng đời PIN: đổi PIN (kể cả đổi lần đầu), quên PIN → mở khóa bằng PUK, quên cả PIN lẫn PUK → quản trị cấp lại bằng khóa
 * khôi phục (escrow).
 * Thẻ không lưu PIN: PIN đi qua PBKDF2 (có salt, nhiều vòng) ra DK, từ DK có giá trị đối chiếu PIN (cho OwnerPIN) và KEK
 * bọc khóa dữ liệu DEK. Đổi PIN / cấp lại PIN chỉ bọc lại DEK nên thông tin đã mã hóa không phải mã lại.
 */
public class PinPage extends Page {

    private final JPasswordField oldPin = Ui.password("PIN hiện tại", 10);
    private final JPasswordField newPin = Ui.password("PIN mới", 10);
    private final JPasswordField newPin2 = Ui.password("Nhập lại PIN mới", 10);
    private final JPasswordField puk = Ui.password("Mã PUK", 10);
    private final JPasswordField pukNew = Ui.password("PIN mới", 10);
    private final JPasswordField pukNew2 = Ui.password("Nhập lại PIN mới", 10);
    private final Dots pinDots = new Dots(3);
    private final Dots pukDots = new Dots(5);
    private final JLabel pinText = Ui.bold("—", 15);
    private final JLabel pukText = Ui.bold("—", 15);
    private final JPanel banner = Ui.transparent(new BorderLayout());
    private final JLabel bannerText = Ui.bold("", 14);

    public PinPage(Ctx ctx) {
        super(ctx);
        JPanel status = Ui.transparent(new GridLayout(1, 2, 16, 0));
        status.add(statusCard("Lượt nhập PIN còn lại", pinText, pinDots, "Sai 3 lần → khóa PIN (thẻ trả 69 83), mở bằng PUK"));
        status.add(statusCard("Lượt nhập PUK còn lại", pukText, pukDots, "Sai 5 lần → khóa thẻ, quản trị mở bằng PIN quản trị"));

        bannerText.setForeground(Theme.WARNING);
        banner.add(Ui.card("Thẻ chưa kích hoạt – phải đổi PIN lần đầu", null, Ui.vstack(6, bannerText,
                Ui.paragraph("Thẻ được phát hành với PIN ban đầu (mặc định hoặc ngẫu nhiên) nên mọi chức năng đang bị khóa. "
                        + "Điền PIN ban đầu ở ô \"PIN hiện tại\" và đặt PIN riêng của bạn. PIN mới phải khác PIN ban đầu."))),
                BorderLayout.CENTER);
        banner.setVisible(false);
        JPanel top = Ui.vstack(12, banner, status);
        add(top, BorderLayout.NORTH);

        Ui.Form a = new Ui.Form(1);
        a.add("PIN hiện tại", oldPin).add("PIN mới (" + ctx.cfg.pinLength() + " chữ số)", newPin).add("Nhập lại PIN mới", newPin2);
        JButton change = Ui.button("Đổi PIN", Ui.Kind.PRIMARY, Icons.of(Icons.Kind.KEY, 16, Color.WHITE));
        change.addActionListener(e -> changePin());
        JPanel ab = Ui.vstack(4, a, Ui.row(0, change));

        Ui.Form b = new Ui.Form(1);
        b.add("Mã PUK (" + ctx.cfg.pukLength() + " chữ số, nhận lúc phát hành)", puk).add("PIN mới", pukNew).add("Nhập lại PIN mới", pukNew2);
        JButton unblock = Ui.button("Mở khóa và đặt PIN mới", Ui.Kind.DANGER, Icons.of(Icons.Kind.UNLOCK, 16, Color.WHITE));
        unblock.addActionListener(e -> unblock());
        JPanel bb = Ui.vstack(4, b, Ui.row(0, unblock));

        JPanel forms = Ui.transparent(new GridLayout(1, ctx.isAdmin() ? 3 : 2, 16, 0));
        forms.add(Ui.card("Đổi mã PIN", "Kiểm PIN mới theo chính sách, bọc lại khóa dữ liệu – không mất thông tin", ab));
        forms.add(Ui.card("Quên PIN – mở khóa bằng PUK", "PUK mở bản sao khóa dữ liệu, đặt PIN mới, dữ liệu còn nguyên", bb));
        if (ctx.isAdmin()) {
            JButton esc = Ui.button("Cấp lại PIN bằng khóa khôi phục", Ui.Kind.DANGER, Icons.of(Icons.Kind.UNLOCK, 16, Color.WHITE));
            esc.addActionListener(e -> escrowReset());
            JPanel eb = Ui.vstack(8, Ui.paragraph("Dùng khi sinh viên quên cả PIN lẫn PUK. Cần PIN quản trị của thẻ. Phần mềm tính "
                    + "khóa khôi phục từ khóa trường (file escrow.key) + số thẻ, thẻ bọc lại DEK dưới PIN tạm mới, dữ liệu cũ vẫn đọc "
                    + "được. Sinh viên phải đổi PIN tạm ở lần dùng đầu."), Ui.row(0, esc));
            forms.add(Ui.card("Quản trị: cấp lại PIN (escrow)", "Chỉ quản trị, chỉ trên máy tính", eb));
        }
        add(forms, BorderLayout.CENTER);

        add(Ui.card("Cách thẻ giữ PIN", null, Ui.paragraph("Thẻ KHÔNG lưu PIN. PIN đi qua PBKDF2-HMAC-SHA256 (salt 16 byte + vai trò, "
                + "~" + (ctx.cfg.simKdfIter() == null ? 1000 : ctx.cfg.simKdfIter()) + " vòng) ra DK 32 byte; từ DK lấy giá trị đối chiếu PIN "
                + "= H(P ‖ DK) cho OwnerPIN và KEK = H(K ‖ DK)[0..16] để bọc khóa dữ liệu DEK (AES-128). Đổi PIN chỉ bọc lại DEK và "
                + "cập nhật giá trị đối chiếu trong một giao dịch nguyên tử, nên thông tin đã mã hóa không phải mã lại.")),
                BorderLayout.SOUTH);
    }

    private JComponent statusCard(String title, JLabel value, Dots dots, String note) {
        JPanel p = Ui.transparent(new BorderLayout(0, 8));
        JPanel top = Ui.transparent(new BorderLayout());
        top.add(Ui.muted(title), BorderLayout.WEST);
        top.add(value, BorderLayout.EAST);
        p.add(top, BorderLayout.NORTH);
        p.add(dots, BorderLayout.CENTER);
        p.add(Ui.muted(note), BorderLayout.SOUTH);
        return Ui.card(null, null, p);
    }

    public String title() {
        return "Mã PIN";
    }

    public String subtitle() {
        return "Đổi PIN, giới hạn số lần nhập sai, mở khóa bằng PUK";
    }

    public Icons.Kind icon() {
        return Icons.Kind.KEY;
    }

    public void onShow() {
        onCardChanged();
    }

    public void onCardChanged() {
        CardClient.CardStatus st = ctx.session.status();
        boolean must = ctx.session.mustChangePin();
        banner.setVisible(must);
        if (must) {
            bannerText.setText("Thẻ " + st.cardId + (st.cardNo == null || st.cardNo.isEmpty() ? "" : " (số thẻ " + st.cardNo + ")")
                    + " đang ở trạng thái CHƯA ĐỔI PIN.");
        }
        if (!ctx.session.isConnected() || st == null || st.state == 0 || st.pinTries < 0) {
            pinText.setText("—");
            pukText.setText("—");
            pinDots.set(-1);
            pukDots.set(-1);
            return;
        }
        pinText.setText(st.pinTries + " / 3");
        pukText.setText(st.pukTries + " / 5");
        pinDots.set(st.pinTries);
        pukDots.set(st.pukTries);
    }

    /** Ngày sinh của thẻ đang cắm (để cấm PIN trùng ngày sinh); null nếu không rõ. */
    private LocalDate birthOfCard() {
        try {
            String id = ctx.session.cardId();
            java.util.Map<Integer, String> m = id == null || id.isEmpty() ? null : ctx.repo.findStudent(id);
            return m == null ? null : ProfileValidator.parseDate(m.get(ProfileTlv.NGAY_SINH));
        } catch (java.sql.SQLException e) {
            return null;
        }
    }

    private void changePin() {
        final String o = new String(oldPin.getPassword());
        final String n = new String(newPin.getPassword());
        try {
            ctx.session.requireGenuine();
            Validators.required(o, "PIN hiện tại");
            Validators.newPin(n, new String(newPin2.getPassword()), ctx.cfg.pinLength(), o, ctx.cfg.defaultPin(), birthOfCard());
        } catch (Task.UserError e) {
            Dialogs.error(this, e.getMessage());
            return;
        }
        final boolean first = ctx.session.mustChangePin();
        Task.run(this, "Đang đổi PIN…", () -> {
            ctx.session.changePin(o, n);
            return null;
        }, v -> {
            clear();
            Dialogs.info(this, first ? "Đã kích hoạt thẻ" : "Đã đổi PIN", first
                    ? "Đổi PIN lần đầu thành công, thẻ đã mở đầy đủ chức năng."
                    : "Đổi PIN thành công. Thông tin trên thẻ vẫn đọc được bằng PIN mới.");
        }, () -> ctx.session.refreshQuietly());
    }

    private void unblock() {
        final String p = new String(puk.getPassword());
        final String n = new String(pukNew.getPassword());
        try {
            ctx.session.requireConnected();
            Validators.required(p, "Mã PUK");
            Validators.newPin(n, new String(pukNew2.getPassword()), ctx.cfg.pinLength(), null, ctx.cfg.defaultPin(), birthOfCard());
        } catch (Task.UserError e) {
            Dialogs.error(this, e.getMessage());
            return;
        }
        Task.run(this, "Đang mở khóa PIN…", () -> {
            ctx.session.unblockPin(p, n);
            return null;
        }, v -> {
            clear();
            Dialogs.info(this, "Đã mở khóa", "PIN mới đã được đặt, bộ đếm sai về 3. Dữ liệu trên thẻ còn nguyên.");
        }, () -> ctx.session.refreshQuietly());
    }

    /**
     * Quản trị cấp lại PIN khi sinh viên quên cả PIN lẫn PUK: khóa khôi phục = HMAC(khóa trường, "ESC1|số thẻ|nonce").
     * Thẻ kiểm khóa trước khi mở bản sao DEK dành cho escrow, rồi bọc lại DEK dưới PIN tạm; dữ liệu cũ vẫn đọc được.
     */
    private void escrowReset() {
        final CardClient.CardStatus st = ctx.session.status();
        final SchoolKey key = ctx.repo.schoolKey();
        try {
            ctx.session.requireConnected();
            if (st == null || st.state != 1) {
                throw new Task.UserError("Chỉ cấp lại PIN cho thẻ đã phát hành và đang hoạt động.");
            }
            if (!st.hasEscrow || st.cardNo == null || st.cardNo.isEmpty()) {
                throw new Task.UserError("Thẻ này phát hành KHÔNG kèm khóa khôi phục – không cấp lại PIN được (còn cách PUK).");
            }
            if (key == null) {
                throw new Task.UserError("Máy này chưa có khóa trường (" + ctx.cfg.schoolKeyFile() + ").");
            }
        } catch (Task.UserError e) {
            Dialogs.error(this, e.getMessage());
            return;
        }
        final CardRepository.CardRow row;
        try {
            row = ctx.repo.activeCard(st.cardId);
        } catch (java.sql.SQLException e) {
            Dialogs.error(this, "Lỗi CSDL: " + e.getMessage());
            return;
        }
        if (row == null || row.escrowNonce == null || !st.cardNo.equals(row.soThe)) {
            Dialogs.error(this, "CSDL không có bản ghi thẻ (số thẻ " + st.cardNo + ") khớp với thẻ đang cắm – không tính được khóa khôi phục.");
            return;
        }
        if (!Dialogs.confirm(this, "Cấp lại PIN", "Cấp lại PIN tạm cho thẻ " + st.cardNo + " (" + st.cardId + ")?\n"
                + "Dữ liệu trên thẻ giữ nguyên. Sinh viên phải đổi PIN tạm này ở lần dùng đầu.")) {
            return;
        }
        final String admin = askAdminPin();
        if (admin == null) {
            return;
        }
        PinPolicy.Mode mode = ctx.cfg.pinInitialMode();
        final String temp = mode == PinPolicy.Mode.OWN ? sinhvien.host.CardIssuer.randomCode(ctx.cfg.pinLength())
                : PinPolicy.initialPin(mode, ctx.cfg.defaultPin(), ctx.cfg.pinLength());
        final byte[] rk = key.escrowKey(st.cardNo, row.escrowNonce);
        Task.run(this, "Đang cấp lại PIN…", () -> {
            ctx.session.client.verifyAdmin(admin);
            ctx.session.client.resetPinEscrow(rk, temp);
            ctx.repo.markDeactivated(st.cardId);
            ctx.session.markPinLost();
            ctx.session.refreshQuietly();
            return null;
        }, v -> Dialogs.info(this, "Đã cấp lại PIN", "PIN tạm của thẻ " + st.cardNo + ":  " + temp
                + "\n\nĐưa cho sinh viên; thẻ bắt đổi PIN này ở lần dùng đầu. Dữ liệu trên thẻ vẫn đọc được."),
                () -> ctx.session.refreshQuietly());
    }

    private void clear() {
        for (JPasswordField f : new JPasswordField[] {oldPin, newPin, newPin2, puk, pukNew, pukNew2}) {
            f.setText("");
        }
    }

    /** Dãy chấm tròn: xanh = còn lượt, xám = đã dùng. */
    static class Dots extends JComponent {
        private final int max;
        private int value = -1;

        Dots(int max) {
            this.max = max;
            setPreferredSize(new java.awt.Dimension(10, 22));
        }

        void set(int v) {
            value = v;
            repaint();
        }

        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = (getWidth() - (max - 1) * 8) / max;
            for (int i = 0; i < max; i++) {
                Color c = value < 0 ? Theme.border() : i < value ? (value == 1 ? Theme.WARNING : Theme.SUCCESS) : Theme.soft(Theme.DANGER);
                g.setColor(c);
                g.fillRoundRect(i * (w + 8), 6, w, 10, 10, 10);
            }
            g.dispose();
        }
    }
}
