package sinhvien.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.time.LocalDate;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;
import sinhvien.host.PinPolicy;

/**
 * Hộp thoại BẮT BUỘC đổi PIN ở lần dùng đầu (thẻ phát hành với PIN mặc định / ngẫu nhiên).
 * Hỏi PIN mới 2 lần, kiểm theo {@link PinPolicy} và hiện lý do nếu chưa đạt rồi hỏi lại; chỉ thoát khi hợp lệ hoặc bấm Hủy.
 */
public final class FirstPinDialog {

    private FirstPinDialog() {
    }

    /** @return PIN mới hợp lệ, hoặc null nếu người dùng bấm Hủy */
    public static String ask(Component owner, int length, String current, String defaultPin, LocalDate birth,
            boolean firstUse) {
        String problem = null;
        while (true) {
            final JPasswordField a = Ui.password("PIN mới", 14);
            final JPasswordField b = Ui.password("Nhập lại PIN mới", 14);
            JPanel p = new JPanel(new BorderLayout(0, 8));
            String head = firstUse
                    ? "Thẻ đang dùng PIN ban đầu nên CHƯA mở các chức năng.\nĐặt PIN riêng của bạn (" + length + " chữ số):"
                    : "Đặt PIN mới (" + length + " chữ số):";
            if (problem != null) {
                head = "⚠ " + problem + "\n\n" + head;
            }
            JLabel l = new JLabel("<html>" + head.replace("\n", "<br>") + "</html>");
            l.setFont(Theme.font(Font.PLAIN, 13.5f));
            p.add(l, BorderLayout.NORTH);
            JPanel f = new JPanel(new java.awt.GridLayout(2, 1, 0, 6));
            f.add(a);
            f.add(b);
            p.add(f, BorderLayout.CENTER);
            SwingUtilities.invokeLater(new Runnable() {
                public void run() {
                    a.requestFocusInWindow();
                }
            });
            int r = JOptionPane.showConfirmDialog(owner, p, firstUse ? "Đổi PIN lần đầu" : "Đổi PIN",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (r != JOptionPane.OK_OPTION) {
                return null;
            }
            String n = new String(a.getPassword());
            problem = PinPolicy.problem(n, length, current, defaultPin, birth);
            if (problem == null && !n.equals(new String(b.getPassword()))) {
                problem = "PIN mới nhập lại không khớp";
            }
            if (problem == null) {
                return n;
            }
        }
    }
}
