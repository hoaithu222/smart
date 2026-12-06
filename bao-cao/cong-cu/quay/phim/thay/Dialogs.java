package sinhvien.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import javax.swing.Icon;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;

/**
 * Bản THAY THẾ chỉ dùng khi dựng video (không vào phần mềm thật): cùng chữ ký hàm với Dialogs của phần mềm,
 * nhưng không mở cửa sổ - đưa yêu cầu cho DungPhim để vẽ hộp thoại vào khung hình và trả lời theo kịch bản.
 * chay.ps1 chép file này đè lên bản sao tạm của mã nguồn trước khi biên dịch.
 */
public final class Dialogs {

    /** Một lần phần mềm muốn mở hộp thoại. */
    public static final class Req {
        public String title;
        public Object message;
        public int messageType = JOptionPane.PLAIN_MESSAGE;
        public int optionType = JOptionPane.DEFAULT_OPTION;
        public Object[] options;
        public Object initial;
        public JPasswordField secret;
        public boolean input;
        public String inputText;
        public JFileChooser chooser;
    }

    public interface Handler {
        int show(Req r);
    }

    public static Handler handler;

    private Dialogs() {
    }

    private static Req req(String title, Object msg, int messageType, int optionType) {
        Req r = new Req();
        r.title = title;
        r.message = msg;
        r.messageType = messageType;
        r.optionType = optionType;
        return r;
    }

    public static void error(Component owner, String msg) {
        handler.show(req("Không thực hiện được", msg, JOptionPane.ERROR_MESSAGE, JOptionPane.DEFAULT_OPTION));
    }

    public static void info(Component owner, String title, String msg) {
        handler.show(req(title, msg, JOptionPane.INFORMATION_MESSAGE, JOptionPane.DEFAULT_OPTION));
    }

    public static boolean confirm(Component owner, String title, String msg) {
        return handler.show(req(title, msg, JOptionPane.WARNING_MESSAGE, JOptionPane.OK_CANCEL_OPTION))
                == JOptionPane.OK_OPTION;
    }

    public static int choose(Component owner, String title, Object msg, String... options) {
        Req r = req(title, msg, JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION);
        r.options = options;
        r.initial = options[options.length - 1];
        return handler.show(r);
    }

    public static String input(Component owner, String title, String msg) {
        Req r = req(title, msg, JOptionPane.QUESTION_MESSAGE, JOptionPane.OK_CANCEL_OPTION);
        r.input = true;
        return handler.show(r) == JOptionPane.OK_OPTION ? r.inputText : null;
    }

    public static String askSecret(Component owner, String title, String msg) {
        JPasswordField f = Ui.password("••••••", 14);
        JPanel p = new JPanel(new BorderLayout(0, 8));
        JLabel l = new JLabel(msg);
        l.setFont(Theme.font(Font.PLAIN, 13.5f));
        p.add(l, BorderLayout.NORTH);
        p.add(f, BorderLayout.CENTER);
        Req r = req(title, p, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION);
        r.secret = f;
        if (handler.show(r) != JOptionPane.OK_OPTION) {
            return null;
        }
        String s = new String(f.getPassword());
        return s.isEmpty() ? null : s;
    }

    /** Thay cho JOptionPane.showOptionDialog ở các màn gọi thẳng JOptionPane. */
    public static int optionDialog(Component owner, Object message, String title, int optionType, int messageType,
            Icon icon, Object[] options, Object initial) {
        Req r = req(title, message, messageType, optionType);
        r.options = options;
        r.initial = initial;
        return handler.show(r);
    }

    /** Thay cho JOptionPane.showMessageDialog. */
    public static void messageDialog(Component owner, Object message, String title, int messageType) {
        handler.show(req(title, message, messageType, JOptionPane.DEFAULT_OPTION));
    }

    /** Thay cho JFileChooser.showSaveDialog. */
    public static int saveDialog(JFileChooser fc, Component owner) {
        Req r = req(fc.getDialogTitle(), fc, JOptionPane.PLAIN_MESSAGE, JOptionPane.DEFAULT_OPTION);
        r.chooser = fc;
        return handler.show(r);
    }
}
