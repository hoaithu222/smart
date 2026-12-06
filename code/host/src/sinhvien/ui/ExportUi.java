package sinhvien.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JPanel;
import javax.swing.filechooser.FileNameExtensionFilter;
import sinhvien.host.CsvFile;
import sinhvien.host.Exports;

/** Hộp thoại chọn nơi lưu file CSV (dùng cho mọi file xuất ra). */
final class ExportUi {

    /** Nơi lưu + dấu phân cách đã chọn. */
    static final class Target {
        final File file;
        final char delimiter;

        Target(File file, char delimiter) {
            this.file = file;
            this.delimiter = delimiter;
        }
    }

    private static File lastFolder;

    private ExportUi() {
    }

    /**
     * Hỏi nơi lưu. Hỏi lại trước khi ghi đè, và khi thư mục thuộc một kho git (file có thể bị đẩy lên GitHub).
     * Trả null nếu hủy.
     */
    static Target chooseTarget(Component owner, String title, String suggestedName) {
        JFileChooser fc = new JFileChooser(lastFolder);
        fc.setDialogTitle(title);
        fc.setFileFilter(new FileNameExtensionFilter("CSV cho Excel (*.csv)", "csv"));
        File dir = fc.getCurrentDirectory();
        fc.setSelectedFile(new File(dir, suggestedName));
        JComboBox<String> delim = new JComboBox<String>(new String[] {"Dấu phẩy  ,", "Chấm phẩy  ;"});
        delim.setSelectedIndex(CsvFile.defaultDelimiter() == ';' ? 1 : 0);
        JPanel side = new JPanel(new BorderLayout(0, 6));
        side.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 0));
        side.add(Ui.vstack(6, Ui.muted("Dấu phân cách cột"), delim,
                Ui.muted("<html>Excel mở ra dồn hết<br>vào một cột thì chọn<br>dấu còn lại.</html>")), BorderLayout.NORTH);
        fc.setAccessory(side);
        while (true) {
            if (fc.showSaveDialog(owner) != JFileChooser.APPROVE_OPTION) {
                return null;
            }
            File f = fc.getSelectedFile();
            if (!f.getName().toLowerCase().endsWith(".csv")) {
                f = new File(f.getParentFile(), f.getName() + ".csv");
            }
            try {
                File repo = Exports.gitRepositoryOf(f);
                if (repo != null && !Dialogs.confirm(owner, "Thư mục mã nguồn", "Thư mục này nằm trong kho git:\n" + repo
                        + "\nFile chứa dữ liệu sinh viên có thể bị đẩy lên GitHub công khai.\n\nVẫn lưu ở đây?")) {
                    continue;
                }
            } catch (IOException e) {
                Dialogs.error(owner, "Không đọc được đường dẫn: " + e.getMessage());
                continue;
            }
            if (f.exists() && !Dialogs.confirm(owner, "Ghi đè file", f.getName() + " đã có. Ghi đè?")) {
                continue;
            }
            lastFolder = f.getParentFile();
            return new Target(f, delim.getSelectedIndex() == 1 ? ';' : ',');
        }
    }

    /**
     * Xuất file thông tin sinh viên (không có PIN/PUK/khóa). Có người đang chọn thì hỏi xuất người đã chọn hay tất cả.
     */
    static void exportStudents(Component owner, Page.Ctx ctx, Collection<String> selected) {
        if (!ctx.isAdmin()) {
            Dialogs.error(owner, "Chỉ quản trị viên được xuất danh sách");
            return;
        }
        List<String> only = null;
        if (selected != null && !selected.isEmpty()) {
            int c = Dialogs.choose(owner, "Xuất file thông tin", "Xuất những sinh viên nào?",
                    "Đang chọn (" + selected.size() + ")", "Tất cả sinh viên", "Hủy");
            if (c != 0 && c != 1) {
                return;
            }
            only = c == 0 ? new ArrayList<String>(selected) : null;
        }
        Target t = chooseTarget(owner, "Lưu file thông tin sinh viên", Exports.fileName("danh-sach-sinh-vien"));
        if (t == null) {
            return;
        }
        final List<String> ids = only;
        Task.run(owner, "Đang xuất file…", () -> {
            List<String[]> rows = Exports.students(ctx.repo, ids);
            try {
                CsvFile.write(t.file, t.delimiter, rows);
            } catch (IOException e) {
                throw new Task.UserError(saveError(t.file, e));
            }
            return rows.size() - 1;
        }, n -> Dialogs.info(owner, "Đã xuất file", "Đã ghi " + n + " sinh viên vào\n" + t.file.getAbsolutePath()
                + "\n\nFile có thông tin cá nhân (không có PIN/PUK). Chỉ gửi cho người cần dùng."));
    }

    static String saveError(File f, Exception e) {
        return "Không ghi được " + f + "\n" + e.getMessage() + "\n(Nếu file đang mở trong Excel thì đóng lại rồi thử lại.)";
    }
}
