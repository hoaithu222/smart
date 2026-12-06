package sinhvien.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import sinhvien.host.CardCheck;

/**
 * Cảnh báo thẻ bị khóa / thu hồi / không hợp lệ / khóa PIN: câu chữ, dải đỏ dưới header (thấy ở mọi màn hình)
 * và hộp thoại chi tiết. Tình trạng thẻ do CardCheck phân loại.
 */
final class CardNotice {

    private static final int DIALOG_TEXT_WIDTH = 520;

    private CardNotice() {
    }

    // ------------------------------------------------------------ câu chữ

    static Color tone(CardCheck.State s) {
        return s == CardCheck.State.PIN_BLOCKED ? Theme.WARNING : Theme.DANGER;
    }

    static String headline(CardCheck.State s) {
        switch (s) {
        case LOCKED_ON_CARD:
            return "THẺ BỊ KHÓA";
        case LOCKED_IN_DB:
            return "THẺ BỊ KHÓA – ĐÃ BÁO MẤT";
        case REVOKED:
            return "THẺ ĐÃ BỊ THU HỒI";
        case NOT_REGISTERED:
            return "THẺ CHƯA ĐĂNG KÝ";
        case NOT_GENUINE:
            return "THẺ KHÔNG HỢP LỆ";
        case PIN_BLOCKED:
            return "MÃ PIN BỊ KHÓA";
        default:
            return "";
        }
    }

    static String stateText(CardCheck.State s) {
        switch (s) {
        case LOCKED_ON_CARD:
            return "Bị khóa trên chip (thẻ trả 64 00)";
        case LOCKED_IN_DB:
            return "Bị khóa trong hệ thống (CSDL ghi LOCKED)";
        case REVOKED:
            return "Thẻ cũ đã thu hồi (CSDL ghi REVOKED)";
        case NOT_REGISTERED:
            return "Không có trong CSDL";
        case NOT_GENUINE:
            return "Không xác thực được bằng chữ ký RSA";
        case PIN_BLOCKED:
            return "PIN bị khóa, thẻ chưa khóa";
        default:
            return "";
        }
    }

    static String reason(CardCheck.Result r) {
        String db = r.dbReason == null || r.dbReason.trim().isEmpty() ? null : r.dbReason.trim();
        switch (r.state) {
        case LOCKED_ON_CARD: {
            String s = r.pukTries == 0 ? "Nhập sai mã PUK quá 5 lần nên thẻ tự khóa."
                    : r.pukTries > 0 ? "Quản trị viên đã khóa thẻ bằng lệnh khóa trên chip."
                    : "Thẻ từ chối lệnh chọn ứng dụng (64 00).";
            if ("LOCKED".equals(r.dbStatus)) {
                s += " CSDL cũng đang khóa mã này" + (db == null ? "." : ": " + db);
            }
            return s;
        }
        case LOCKED_IN_DB:
            return db == null ? "Thẻ đã được báo mất / khóa trong CSDL (không ghi lý do)." : db;
        case REVOKED:
            return "Sinh viên đã được cấp thẻ mới nên thẻ này không còn giá trị.";
        case NOT_REGISTERED:
            return "CSDL không có lần phát hành nào cho mã này (thẻ phát hành ngoài hệ thống, hoặc việc cấp thẻ bị dừng giữa chừng).";
        case NOT_GENUINE:
            return "Khóa RSA của thẻ không khớp khóa đã đăng ký cho mã sinh viên này: có thể là thẻ giả hoặc thẻ cấp dở dang.";
        case PIN_BLOCKED:
            return "Nhập sai PIN 3 lần liên tiếp.";
        default:
            return "";
        }
    }

    static String effect(CardCheck.State s) {
        if (s == CardCheck.State.PIN_BLOCKED) {
            return "Không đọc được thông tin, không nạp tiền / thanh toán được cho tới khi đặt PIN mới.";
        }
        if (s == CardCheck.State.LOCKED_ON_CARD) {
            return "Chip từ chối mọi lệnh đọc thông tin, nạp tiền, thanh toán, điểm danh.";
        }
        return "Phần mềm từ chối đọc thông tin, nạp tiền, thanh toán, điểm danh với thẻ này.";
    }

    /** Việc cần làm theo vai trò đang đăng nhập (SINH_VIEN = chế độ dùng thẻ + PIN). */
    static List<String> todo(CardCheck.Result r, String role) {
        List<String> t = new ArrayList<String>();
        boolean admin = "ADMIN".equals(role);
        boolean student = "SINH_VIEN".equals(role);
        if (!admin && !student) {
            t.add("Không thực hiện giao dịch với thẻ này; hướng dẫn chủ thẻ đến phòng Đào tạo.");
        }
        switch (r.state) {
        case LOCKED_ON_CARD:
            if (admin) {
                t.add("Xác minh chủ thẻ, rồi vào Sinh viên & thẻ → chọn sinh viên → Mở khóa thẻ đang cắm (cần PIN quản trị thẻ).");
                if ("LOCKED".equals(r.dbStatus)) {
                    t.add("Bấm thêm Mở khóa trong CSDL, nếu không thẻ vẫn bị coi là đã báo mất.");
                }
                t.add("Nếu không mở khóa: cấp thẻ mới (thẻ cũ tự chuyển sang thu hồi).");
            } else {
                t.add("Mang thẻ và giấy tờ tùy thân đến phòng Đào tạo để được mở khóa hoặc cấp lại thẻ.");
                t.add("Không thử nhập PIN / PUK thêm.");
            }
            break;
        case LOCKED_IN_DB:
            if (admin) {
                t.add("Chủ thẻ đã tìm lại được: Sinh viên & thẻ → Mở khóa trong CSDL.");
                t.add("Thẻ mất thật: cấp thẻ mới cho sinh viên (thẻ này tự chuyển sang thu hồi).");
            } else {
                t.add("Nếu đây là thẻ của bạn và đã tìm lại được: đề nghị phòng Đào tạo mở khóa.");
                t.add("Nếu nhặt được thẻ: nộp lại phòng Đào tạo.");
            }
            break;
        case REVOKED:
            t.add("Sử dụng thẻ mới đã được cấp.");
            t.add(admin ? "Thu hồi thẻ cũ. Muốn dùng lại chip thì cài lại applet để có thẻ trắng."
                    : "Nộp lại thẻ cũ cho phòng Đào tạo.");
            break;
        case NOT_REGISTERED:
        case NOT_GENUINE:
            t.add("Không dùng thẻ này để giao dịch.");
            t.add(admin ? "Kiểm tra bảng the của mã này; nếu là thẻ cấp dở dang thì cài lại applet rồi cấp lại."
                    : "Mang thẻ đến phòng Đào tạo để kiểm tra.");
            break;
        case PIN_BLOCKED:
            if (r.pukTries > 0) {
                t.add((student || admin ? "Mở màn Mã PIN" : "Chủ thẻ vào chế độ Sinh viên, màn Mã PIN")
                        + " → Quên PIN: nhập PUK để đặt PIN mới (còn " + r.pukTries + " lần; sai hết thì thẻ bị khóa).");
            }
            t.add("Không còn nhớ PUK: đừng thử đoán, đến phòng Đào tạo để được cấp lại thẻ.");
            break;
        default:
            break;
        }
        return t;
    }

    static String bannerText(CardCheck.Result r) {
        StringBuilder sb = new StringBuilder();
        if (!r.cardId.isEmpty()) {
            sb.append("Mã ").append(r.cardId);
            if (r.hoTen != null) {
                sb.append(" – ").append(r.hoTen);
            }
            sb.append(". ");
        }
        if (r.state == CardCheck.State.PIN_BLOCKED && r.pukTries > 0) {
            return sb.append("Đặt PIN mới bằng PUK ở màn Mã PIN; quên PUK: liên hệ phòng Đào tạo / quản trị viên.")
                    .toString();
        }
        return sb.append(CardSession.CONTACT_ADMIN).toString();
    }

    // ------------------------------------------------------------ dải cảnh báo

    /** Dải màu nằm ngay dưới header; ẩn khi thẻ bình thường. */
    static final class Banner extends JPanel {
        private final JLabel head = new JLabel();
        private final JLabel text = new JLabel();
        private final JButton details = new JButton("Xem chi tiết");
        private Color tone = Theme.DANGER;

        Banner(final Runnable openDetails) {
            super(new BorderLayout(14, 0));
            setBorder(BorderFactory.createEmptyBorder(8, 24, 8, 18));
            head.setForeground(Color.WHITE);
            head.setFont(Theme.font(Font.BOLD, 15));
            head.setIcon(Icons.of(Icons.Kind.LOCK, 20, Color.WHITE));
            head.setIconTextGap(10);
            text.setForeground(Color.WHITE);
            text.setFont(Theme.font(Font.PLAIN, 13.5f));
            text.setMinimumSize(new Dimension(0, 0));
            details.setFont(Theme.font(Font.BOLD, 13));
            details.setFocusable(false);
            details.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            details.addActionListener(e -> openDetails.run());
            add(head, BorderLayout.WEST);
            add(text, BorderLayout.CENTER);
            add(details, BorderLayout.EAST);
            setVisible(false);
        }

        /** null = ẩn. */
        void show(CardCheck.Result r) {
            if (r != null) {
                tone = tone(r.state);
                head.setText(headline(r.state));
                text.setText(bannerText(r));
                text.setToolTipText(reason(r));
            }
            setVisible(r != null);
            repaint();
        }

        String headlineText() {
            return head.getText();
        }

        protected void paintComponent(java.awt.Graphics g) {
            g.setColor(tone);
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }

    // ------------------------------------------------------------ hộp thoại

    /** Nội dung hộp thoại (tách riêng để vẽ ra ảnh khi kiểm thử). */
    static JPanel content(CardCheck.Result r, String role, String contactLine, Runnable close, Runnable openStudents) {
        final Color tone = tone(r.state);
        JPanel root = new Ui.PageBg(new BorderLayout());

        JPanel head = new JPanel(new BorderLayout(16, 0)) {
            protected void paintComponent(java.awt.Graphics g) {
                g.setColor(tone);
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        head.setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));
        head.add(new JLabel(Icons.of(Icons.Kind.LOCK, 40, Color.WHITE)), BorderLayout.WEST);
        JLabel h = new JLabel(headline(r.state));
        h.setForeground(Color.WHITE);
        h.setFont(Theme.font(Font.BOLD, 22));
        head.add(h, BorderLayout.CENTER);
        root.add(head, BorderLayout.NORTH);

        JPanel body = Ui.transparent(new GridBagLayout());
        body.setBorder(BorderFactory.createEmptyBorder(18, 24, 8, 24));
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.anchor = GridBagConstraints.NORTHWEST;
        row(body, g, "Mã sinh viên", r.cardId.isEmpty() ? "Không đọc được" : r.cardId);
        row(body, g, "Họ và tên", r.hoTen == null ? "Không có trong CSDL"
                : r.hoTen + (r.lop == null ? "" : " · lớp " + r.lop));
        row(body, g, "Trạng thái thẻ", stateText(r.state));
        row(body, g, "Lý do", reason(r));
        row(body, g, "Hệ quả", effect(r.state));
        StringBuilder todo = new StringBuilder();
        for (String s : todo(r, role)) {
            todo.append(todo.length() == 0 ? "" : "\n").append("• ").append(s);
        }
        row(body, g, "Cần làm gì", todo.toString());

        Ui.RoundPanel contact = new Ui.RoundPanel(new BorderLayout(0, 4), 12);
        contact.setFill(Theme.soft(tone));
        JLabel c1 = new JLabel("LIÊN HỆ PHÒNG ĐÀO TẠO / QUẢN TRỊ VIÊN");
        c1.setFont(Theme.font(Font.BOLD, 16));
        c1.setForeground(tone);
        c1.setIcon(Icons.of(Icons.Kind.USER, 22, tone));
        c1.setIconTextGap(10);
        contact.add(c1, BorderLayout.NORTH);
        String more = contactLine == null || contactLine.isEmpty()
                ? "Cung cấp mã sinh viên và tình trạng thẻ ở trên để được hỗ trợ nhanh." : contactLine;
        contact.add(wrap(more, DIALOG_TEXT_WIDTH + 80), BorderLayout.CENTER);
        g.gridx = 0;
        g.gridwidth = 2;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(8, 0, 0, 0);
        body.add(contact, g);
        root.add(body, BorderLayout.CENTER);

        JButton ok = Ui.button("Đã hiểu", Ui.Kind.PRIMARY);
        ok.addActionListener(e -> close.run());
        JPanel buttons = Ui.rowRight(8);
        buttons.setBorder(BorderFactory.createEmptyBorder(8, 18, 16, 16));
        if (openStudents != null) {
            JButton go = Ui.button("Mở màn Sinh viên & thẻ", Ui.Kind.DEFAULT, Icons.of(Icons.Kind.USERS, 16));
            go.addActionListener(e -> {
                close.run();
                openStudents.run();
            });
            buttons.add(go);
        }
        buttons.add(ok);
        root.add(buttons, BorderLayout.SOUTH);
        return root;
    }

    private static void row(JPanel body, GridBagConstraints g, String label, String value) {
        JLabel l = new JLabel(label);
        l.setFont(Theme.font(Font.BOLD, 13));
        g.gridx = 0;
        g.gridwidth = 1;
        g.insets = new Insets(0, 0, 10, 16);
        body.add(l, g);
        g.gridx = 1;
        g.insets = new Insets(0, 0, 10, 0);
        body.add(wrap(value, DIALOG_TEXT_WIDTH - 40), g);
        g.gridy++;
    }

    /** Đoạn văn xuống dòng ở bề rộng cố định (chữ thường, không diễn giải HTML từ dữ liệu). */
    static JTextArea wrap(String text, final int width) {
        JTextArea a = Ui.paragraph(text);
        a.setSize(new Dimension(width, Short.MAX_VALUE));
        a.setPreferredSize(new Dimension(width, a.getPreferredSize().height));
        return a;
    }

    /** Mở hộp thoại chi tiết. openStudents = null nếu vai trò không có màn đó. */
    static void showDialog(Component owner, CardCheck.Result r, String role, String contactLine,
            Runnable openStudents) {
        Window w = owner == null ? null : SwingUtilities.getWindowAncestor(owner);
        final JDialog d = new JDialog(w, headline(r.state), Dialog.ModalityType.APPLICATION_MODAL);
        d.setContentPane(content(r, role, contactLine, d::dispose, openStudents));
        d.getRootPane().registerKeyboardAction(e -> d.dispose(), KeyStroke.getKeyStroke("ESCAPE"),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.setResizable(false);
        d.pack();
        d.setLocationRelativeTo(w);
        d.setVisible(true);
    }
}
