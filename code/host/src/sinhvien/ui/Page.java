package sinhvien.ui;

import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import sinhvien.host.AppConfig;
import sinhvien.host.CardRepository;

/**
 * Một màn hình trong cửa sổ chính. Luôn khớp bề rộng khung cuộn (không cuộn ngang),
 * chỉ cuộn dọc khi nội dung cao hơn cửa sổ.
 */
public abstract class Page extends Ui.PageBg implements javax.swing.Scrollable {

    public java.awt.Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    public int getScrollableUnitIncrement(java.awt.Rectangle r, int orientation, int direction) {
        return 18;
    }

    public int getScrollableBlockIncrement(java.awt.Rectangle r, int orientation, int direction) {
        return r.height - 40;
    }

    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    public boolean getScrollableTracksViewportHeight() {
        return getParent() instanceof javax.swing.JViewport
                && getParent().getHeight() > getPreferredSize().height;
    }

    /** Mọi thứ một màn hình cần: cấu hình, CSDL, phiên thẻ, người đăng nhập. */
    public static class Ctx {
        public final AppConfig cfg;
        public final CardRepository repo;
        public final CardSession session;
        /** null = chế độ sinh viên (không đăng nhập, dùng thẻ + PIN). */
        public final CardRepository.UserAccount user;

        public Ctx(AppConfig cfg, CardRepository repo, CardSession session, CardRepository.UserAccount user) {
            this.cfg = cfg;
            this.repo = repo;
            this.session = session;
            this.user = user;
        }

        public String role() {
            return user == null ? "SINH_VIEN" : user.role;
        }

        public boolean isAdmin() {
            return "ADMIN".equals(role());
        }
    }

    protected final Ctx ctx;

    protected Page(Ctx ctx) {
        super(new BorderLayout(0, 16));
        this.ctx = ctx;
        setBorder(BorderFactory.createEmptyBorder(20, 24, 24, 24));
    }

    public abstract String title();

    public abstract String subtitle();

    public abstract Icons.Kind icon();

    /** Gọi mỗi khi mở màn hình. */
    public void onShow() {
    }

    /** Gọi khi thẻ được cắm / rút / đổi trạng thái. */
    public void onCardChanged() {
    }

    /**
     * Chạy `next` sau khi chắc chắn đã nhập PIN đúng (hỏi PIN nếu cần).
     * Thẻ còn PIN ban đầu (mặc định / ngẫu nhiên): sau khi nhập PIN đúng, BẮT đổi PIN ngay - chưa đổi thì `next` không chạy
     * (thẻ cũng tự từ chối bằng SW 6986).
     */
    protected void withPin(final Runnable next) {
        try {
            ctx.session.requireGenuine();
        } catch (Task.UserError e) {
            Dialogs.error(this, e.getMessage());
            return;
        }
        if (ctx.session.isPinVerified() && !ctx.session.mustChangePin()) {
            next.run();
            return;
        }
        int left = ctx.session.status() == null ? 3 : ctx.session.status().pinTries;
        final String pin = Dialogs.askSecret(this, "Nhập mã PIN",
                "Nhập PIN của thẻ " + ctx.session.cardId() + " (còn " + left + " lần thử):");
        if (pin == null) {
            return;
        }
        Task.run(this, "Đang kiểm tra PIN…", () -> {
            ctx.session.verifyPin(pin);
            return null;
        }, v -> {
            if (ctx.session.mustChangePin()) {
                forceFirstPinChange(pin, next);
            } else {
                next.run();
            }
        });
    }

    /** Hộp thoại bắt buộc đổi PIN ban đầu; đổi xong mới chạy `next`. */
    protected void forceFirstPinChange(final String currentPin, final Runnable next) {
        final String id = ctx.session.cardId();
        java.time.LocalDate birth = null;
        try {
            java.util.Map<Integer, String> m = id == null ? null : ctx.repo.findStudent(id);
            birth = m == null ? null : sinhvien.host.ProfileValidator.parseDate(m.get(sinhvien.host.ProfileTlv.NGAY_SINH));
        } catch (java.sql.SQLException ignored) {
            // không có ngày sinh thì bỏ qua luật "không trùng ngày sinh"
        }
        final String np = FirstPinDialog.ask(this, ctx.cfg.pinLength(), currentPin, ctx.cfg.defaultPin(), birth, true);
        if (np == null) {
            Dialogs.info(this, "Chưa đổi PIN", "Thẻ đang dùng PIN ban đầu nên chưa dùng được chức năng nào.\n"
                    + "Vào lại và đặt PIN riêng để kích hoạt thẻ.");
            return;
        }
        Task.run(this, "Đang đổi PIN…", () -> {
            ctx.session.changePin(currentPin, np);
            return null;
        }, v -> {
            Dialogs.info(this, "Đã kích hoạt thẻ", "Đổi PIN lần đầu thành công. Thẻ đã mở đầy đủ chức năng.");
            next.run();
        }, () -> ctx.session.refreshQuietly());
    }

    /** Hỏi PIN quản trị của thẻ, trả về null nếu hủy. */
    protected String askAdminPin() {
        return Dialogs.askSecret(this, "PIN quản trị thẻ",
                "Thao tác này cần PIN quản trị của thẻ (tham số cài đặt applet):");
    }
}
