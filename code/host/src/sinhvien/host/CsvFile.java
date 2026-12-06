package sinhvien.host;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Ghi CSV cho Excel: UTF-8 có BOM (hiện đúng tiếng Việt), ô nào cũng đặt trong ngoặc kép, xuống dòng CRLF.
 *
 * Chống "CSV injection": ô bắt đầu bằng = + - @ (kể cả dạng toàn chiều rộng) được thêm dấu ' phía trước để Excel coi
 * là chữ; ký tự điều khiển (tab, xuống dòng) đổi thành dấu cách; công thức nấp sau dấu , ; giữa ô cũng được chặn
 * (phòng khi Excel mở bằng dấu phân cách khác).
 */
public final class CsvFile {

    private static final String BOM = "﻿";
    private static final String FORMULA_START = "=+-@＝＋－＠";
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}\\u0085\\u2028\\u2029]+");
    private static final Pattern HIDDEN_FORMULA = Pattern.compile("([,;][\\s\"]*)([=+\\-@\\uFF1D\\uFF0B\\uFF0D\\uFF20])");
    /** Số bắt đầu bằng 0, số rất dài, ngày dd/MM/yyyy: Excel tự đổi nếu không ép thành chữ. */
    private static final Pattern KEEP_AS_TEXT = Pattern.compile("0\\d+|\\d{12,}|\\d{2}/\\d{2}/\\d{4}");

    private CsvFile() {
    }

    /** Dấu phân cách Excel trên máy này thường dùng: máy ghi số thập phân bằng dấu phẩy thì dùng chấm phẩy. */
    public static char defaultDelimiter() {
        Locale l = Locale.getDefault(Locale.Category.FORMAT);
        return DecimalFormatSymbols.getInstance(l).getDecimalSeparator() == ',' ? ';' : ',';
    }

    /** Làm sạch nội dung một ô (chưa thêm ngoặc kép). */
    public static String safe(String v) {
        if (v == null) {
            return "";
        }
        String s = CONTROL.matcher(v).replaceAll(" ").trim();
        if (s.isEmpty()) {
            return "";
        }
        s = HIDDEN_FORMULA.matcher(s).replaceAll("$1'$2");
        return FORMULA_START.indexOf(s.charAt(0)) >= 0 ? "'" + s : s;
    }

    static String cell(String v) {
        String s = safe(v);
        if (KEEP_AS_TEXT.matcher(s).matches()) {
            s = "\t" + s;
        }
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    static String line(char delimiter, String[] row) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < row.length; i++) {
            if (i > 0) {
                sb.append(delimiter);
            }
            sb.append(cell(row[i]));
        }
        return sb.append("\r\n").toString();
    }

    /** Tạo mới (ghi đè) file CSV. */
    public static void write(File f, char delimiter, List<String[]> rows) throws IOException {
        try (Writer w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
            w.write(BOM);
            for (String[] r : rows) {
                w.write(line(delimiter, r));
            }
        }
    }

    /** Ghi thêm một dòng vào file đã tạo; đóng file ngay để dữ liệu nằm trên đĩa. */
    public static void append(File f, char delimiter, String[] row) throws IOException {
        if (!f.isFile()) {
            throw new IOException("File không còn: " + f);
        }
        try (Writer w = new OutputStreamWriter(new FileOutputStream(f, true), StandardCharsets.UTF_8)) {
            w.write(line(delimiter, row));
        }
    }
}
