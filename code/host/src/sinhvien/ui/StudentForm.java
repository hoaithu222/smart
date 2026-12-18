package sinhvien.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import sinhvien.host.PhotoCheck;
import sinhvien.host.AppConfig;
import sinhvien.host.CardIssuer;
import sinhvien.host.CardRepository;
import sinhvien.host.ProfileTlv;
import sinhvien.host.ProfileValidator;

/**
 * Thêm sinh viên vào CSDL mà CHƯA cấp thẻ (không cần đầu đọc). Không bao giờ ghi đè hồ sơ đã có.
 * Dữ liệu qua {@link ProfileValidator} (ngày thật, SĐT Việt Nam, email, CCCD…) trước khi vào CSDL; CCCD và địa chỉ thường trú
 * chỉ lưu CSDL, không bao giờ ghi lên thẻ.
 */
class StudentForm extends JPanel {

    private final AppConfig cfg;
    final JTextField maSv = Ui.field("vd: CT070101", 12);
    final JTextField hoTen = Ui.field("Họ và tên đầy đủ", 18);
    final JTextField ngaySinh = Ui.field("dd/MM/yyyy", 10);
    final JComboBox<String> gioiTinh = new JComboBox<String>(new String[] {"Nữ", "Nam"});
    final JTextField lop = Ui.field("vd: CT7C", 10);
    final JTextField khoaNganh = Ui.field("Công nghệ thông tin", 18);
    final JTextField khoaHoc = Ui.field("CT7 (2022–2027)", 12);
    final JTextField hanThe = Ui.field("dd/MM/yyyy", 10);
    final JTextField queQuan = Ui.field("Tỉnh / thành phố", 18);
    final JTextField sdt = Ui.field("09xxxxxxxx", 12);
    final JTextField email = Ui.field("ten@actvn.edu.vn", 18);
    final JTextField cccd = Ui.field("12 chữ số (chỉ lưu CSDL)", 14);
    final JTextField thuongTru = Ui.field("Địa chỉ thường trú (chỉ lưu CSDL)", 18);
    private final JLabel photoInfo = Ui.muted("Chưa chọn ảnh (không bắt buộc)");
    private byte[] photoJpeg;

    StudentForm(AppConfig cfg) {
        super(new BorderLayout(0, 8));
        this.cfg = cfg;
        Ui.Form f = new Ui.Form(3);
        f.add("Mã sinh viên *", maSv).add("Họ và tên *", hoTen, 2)
                .add("Ngày sinh", ngaySinh).add("Giới tính", gioiTinh).add("Lớp", lop)
                .add("Khoa / ngành", khoaNganh).add("Khóa học", khoaHoc).add("Hạn thẻ", hanThe)
                .add("Quê quán", queQuan, 2).add("Số điện thoại", sdt)
                .add("Email", email, 2)
                .add("Số CCCD (DB)", cccd).add("Địa chỉ thường trú (DB)", thuongTru, 2);
        add(f, BorderLayout.CENTER);
        JButton choose = Ui.button("Chọn ảnh…", Ui.Kind.DEFAULT, Icons.of(Icons.Kind.PHOTO, 16));
        choose.addActionListener(e -> choosePhoto());
        add(Ui.row(8, choose, photoInfo), BorderLayout.SOUTH);
    }

    /** Hộp thoại thêm sinh viên; nhập sai thì giữ nguyên dữ liệu để sửa. Trả mã SV vừa thêm, null nếu hủy. */
    static String ask(Component owner, Page.Ctx ctx) {
        if (!ctx.isAdmin()) {
            Dialogs.error(owner, "Chỉ quản trị viên được thêm sinh viên");
            return null;
        }
        StudentForm form = new StudentForm(ctx.cfg);
        String[] options = {"Thêm vào danh sách", "Hủy"};
        while (true) {
            int r = JOptionPane.showOptionDialog(owner, form, "Thêm sinh viên (chưa cấp thẻ)",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
            if (r != 0) {
                return null;
            }
            try {
                return form.save(ctx.repo);
            } catch (Exception e) {
                Dialogs.error(owner, Task.message(e));
            }
        }
    }

    /** Kiểm rồi ghi. Ném Task.UserError nếu dữ liệu sai hoặc mã đã có. */
    String save(CardRepository repo) throws java.sql.SQLException {
        Map<Integer, String> m = validate(fields(), photoJpeg);   // đã chuẩn hóa (SĐT 0xxxxxxxxx, email chữ thường…)
        if (!repo.insertStudent(m, photoJpeg)) {
            throw new Task.UserError("Đã có sinh viên mã " + m.get(ProfileTlv.MA_SV)
                    + " trong CSDL – hồ sơ cũ được giữ nguyên.");
        }
        return m.get(ProfileTlv.MA_SV);
    }

    Map<Integer, String> fields() {
        Map<Integer, String> m = new LinkedHashMap<Integer, String>();
        put(m, ProfileTlv.MA_SV, maSv.getText());
        put(m, ProfileTlv.HO_TEN, hoTen.getText());
        put(m, ProfileTlv.NGAY_SINH, ngaySinh.getText());
        put(m, ProfileTlv.GIOI_TINH, String.valueOf(gioiTinh.getSelectedItem()));
        put(m, ProfileTlv.LOP, lop.getText());
        put(m, ProfileTlv.KHOA_NGANH, khoaNganh.getText());
        put(m, ProfileTlv.KHOA_HOC, khoaHoc.getText());
        put(m, ProfileTlv.HAN_THE, hanThe.getText());
        put(m, ProfileTlv.QUE_QUAN, queQuan.getText());
        put(m, ProfileTlv.SDT, sdt.getText());
        put(m, ProfileTlv.EMAIL, email.getText());
        put(m, ProfileTlv.CCCD, cccd.getText());
        put(m, ProfileTlv.THUONG_TRU, thuongTru.getText());
        return m;
    }

    private static void put(Map<Integer, String> m, int tag, String v) {
        if (v != null && !v.trim().isEmpty()) {
            m.put(tag, v.trim());
        }
    }

    /**
     * Kiểm toàn bộ hồ sơ một lượt bằng {@link ProfileValidator} (báo MỌI lỗi cùng lúc), rồi kiểm vừa ô nhớ thẻ + ảnh.
     * Trả về hồ sơ đã chuẩn hóa để ghi CSDL.
     */
    static Map<Integer, String> validate(Map<Integer, String> m, byte[] photo) {
        ProfileValidator.Result r = ProfileValidator.validate(m, java.time.LocalDate.now());
        if (!r.ok()) {
            throw new Task.UserError("Dữ liệu chưa hợp lệ, sửa rồi thêm lại:\n" + r.message());
        }
        Map<Integer, String> norm = new LinkedHashMap<Integer, String>(r.values);
        CardIssuer.Profile p = new CardIssuer.Profile(norm.get(ProfileTlv.MA_SV));
        for (Map.Entry<Integer, String> e : norm.entrySet()) {
            int tag = e.getKey();
            if (tag == ProfileTlv.CCCD || tag == ProfileTlv.THUONG_TRU) {
                continue;     // chỉ ở CSDL: không tính vào ô nhớ trên thẻ
            }
            (tag >= ProfileTlv.QUE_QUAN ? p.contact : p.info).put(tag, e.getValue());
        }
        p.photo = photo;
        String why = CardIssuer.validate(p);
        if (why != null) {
            throw new Task.UserError(why);
        }
        return norm;
    }

    private void choosePhoto() {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter("Ảnh (jpg, png)", "jpg", "jpeg", "png"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            File file = fc.getSelectedFile();
            BufferedImage img = PhotoCheck.loadChecked(file);
            if (img == null) {
                throw new Task.UserError("Không đọc được ảnh " + file.getName());
            }
            photoJpeg = ImageUtil.toCardJpeg(img, cfg);
            photoInfo.setText(file.getName() + " · JPEG " + photoJpeg.length + " byte");
        } catch (Exception e) {
            Dialogs.error(this, Task.message(e));
        }
    }
}
