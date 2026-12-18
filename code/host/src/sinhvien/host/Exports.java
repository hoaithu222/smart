package sinhvien.host;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Nội dung các file xuất ra.
 * File danh sách sinh viên và file kết quả KHÔNG BAO GIỜ có PIN, PUK, khóa, giá trị băm hay chữ ký.
 * Chỉ "phiếu bàn giao" (HandoverFile) có PIN/PUK, và chỉ được tạo khi quản trị chọn rõ ràng.
 */
public final class Exports {

    static final String[] STUDENT_HEADER = {"STT", "Mã sinh viên", "Họ và tên", "Ngày sinh", "Giới tính", "Lớp",
        "Khoa / ngành", "Khóa học", "Hạn thẻ", "Quê quán", "Số điện thoại", "Email", "Có ảnh", "Trạng thái thẻ",
        "Lý do khóa", "Ngày phát hành gần nhất", "Số lần phát hành", "Số dư (nghìn đồng)"};

    private static final int[] PROFILE_COLUMNS = {ProfileTlv.HO_TEN, ProfileTlv.NGAY_SINH, ProfileTlv.GIOI_TINH,
        ProfileTlv.LOP, ProfileTlv.KHOA_NGANH, ProfileTlv.KHOA_HOC, ProfileTlv.HAN_THE, ProfileTlv.QUE_QUAN,
        ProfileTlv.SDT, ProfileTlv.EMAIL};

    private Exports() {
    }

    public static String cardLabel(String dbStatus) {
        if ("ACTIVE".equals(dbStatus)) {
            return "Đang hoạt động";
        }
        if ("LOCKED".equals(dbStatus)) {
            return "Bị khóa";
        }
        if ("REVOKED".equals(dbStatus)) {
            return "Đã thu hồi";
        }
        return "Chưa cấp";
    }

    /** Dòng tiêu đề + một dòng cho mỗi sinh viên. only = null: tất cả. */
    public static List<String[]> students(CardRepository repo, Collection<String> only) throws SQLException {
        Map<String, CardRepository.CardRow> latest = new HashMap<String, CardRepository.CardRow>();
        Map<String, Integer> times = new HashMap<String, Integer>();
        for (CardRepository.CardRow c : repo.allCards()) {     // mới nhất trước
            if (!latest.containsKey(c.maSv)) {
                latest.put(c.maSv, c);
            }
            Integer n = times.get(c.maSv);
            times.put(c.maSv, n == null ? 1 : n + 1);
        }
        List<String[]> out = new ArrayList<String[]>();
        out.add(STUDENT_HEADER.clone());
        for (CardRepository.StudentRow s : repo.listStudents("")) {
            if (only != null && !only.contains(s.maSv)) {
                continue;
            }
            Map<Integer, String> m = repo.findStudent(s.maSv);
            byte[] photo = repo.findPhoto(s.maSv);
            CardRepository.CardRow c = latest.get(s.maSv);
            String[] r = new String[STUDENT_HEADER.length];
            int i = 0;
            r[i++] = String.valueOf(out.size());
            r[i++] = s.maSv;
            for (int tag : PROFILE_COLUMNS) {
                r[i++] = m == null ? "" : m.get(tag);
            }
            r[i++] = photo == null || photo.length == 0 ? "Không" : "Có";
            r[i++] = cardLabel(c == null ? null : c.trangThai);
            r[i++] = c == null ? "" : c.lyDoKhoa;
            r[i++] = c == null || c.ngayPhatHanh == null ? ""
                    : c.ngayPhatHanh.substring(0, Math.min(19, c.ngayPhatHanh.length()));
            int issued = times.containsKey(s.maSv) ? times.get(s.maSv) : 0;
            r[i++] = String.valueOf(issued);
            r[i] = s.soDu < 0 ? "" : String.valueOf(s.soDu);
            out.add(r);
        }
        return out;
    }

    /** Kết quả một đợt cấp thẻ. */
    public static List<String[]> batchResults(IssueQueue q) {
        List<String[]> out = new ArrayList<String[]>();
        out.add(new String[] {"STT", "Mã sinh viên", "Họ và tên", "Lớp", "Thẻ trước đợt cấp", "Kết quả", "Ghi chú",
            "Thời gian"});
        for (IssueQueue.Item i : q.items()) {
            out.add(new String[] {String.valueOf(out.size()), i.maSv, i.hoTen, i.lop, cardLabel(i.existingCard),
                i.state().label, i.note(), i.time() == 0 ? "" : timestamp(i.time())});
        }
        return out;
    }

    public static String timestamp(long millis) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        f.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        return f.format(new Date(millis));
    }

    /** Tên file gợi ý, ví dụ "ket-qua-cap-the-20261205-1730.csv". */
    public static String fileName(String prefix) {
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd-HHmm");
        f.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        return prefix + "-" + f.format(new Date()) + ".csv";
    }

    /** Thư mục kho git chứa file này (null nếu không nằm trong kho nào): file xuất ra có thể bị đẩy lên GitHub. */
    public static File gitRepositoryOf(File f) throws IOException {
        File dir = f.getCanonicalFile().getParentFile();
        while (dir != null) {
            if (new File(dir, ".git").exists()) {
                return dir;
            }
            dir = dir.getParentFile();
        }
        return null;
    }

    // ------------------------------------------------------------ phiếu bàn giao PIN/PUK

    /** File PIN/PUK giao cho sinh viên. Tạo sẵn khi bắt đầu đợt, ghi thêm ngay sau mỗi thẻ cấp xong. */
    public static final class HandoverFile {
        public final File file;
        private final char delimiter;

        private HandoverFile(File file, char delimiter) {
            this.file = file;
            this.delimiter = delimiter;
        }

        public static HandoverFile create(File file, char delimiter) throws IOException {
            List<String[]> head = new ArrayList<String[]>();
            head.add(new String[] {"TÀI LIỆU MẬT - chứa PIN và PUK. Giao tận tay từng sinh viên rồi xóa file này."});
            head.add(new String[] {"Mã sinh viên", "Họ và tên", "Lớp", "PIN ban đầu", "Mã PUK", "Thời gian cấp", "Số thẻ",
                "Bắt đổi PIN lần đầu"});
            CsvFile.write(file, delimiter, head);
            return new HandoverFile(file, delimiter);
        }

        public void add(String maSv, String hoTen, String lop, String pin, String puk) throws IOException {
            add(maSv, hoTen, lop, pin, puk, null, false);
        }

        public void add(String maSv, String hoTen, String lop, String pin, String puk, String cardNo, boolean mustChange)
                throws IOException {
            CsvFile.append(file, delimiter, new String[] {maSv, hoTen, lop, pin, puk, timestamp(System.currentTimeMillis()),
                cardNo == null ? "" : cardNo, mustChange ? "Có" : "Không"});
        }
    }
}
