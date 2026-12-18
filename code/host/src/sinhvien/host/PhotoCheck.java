package sinhvien.host;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/**
 * Kiểm tra ảnh TRƯỚC khi nén và ghi xuống thẻ. Ảnh do người dùng đưa vào nên không tin phần đuôi tên file:
 * kiểm tra các byte đầu (magic number), kích thước điểm ảnh, dung lượng, và giải mã thử.
 *
 * Hai cửa: {@link #loadChecked(File)} cho file người dùng chọn; {@link #verifyCardJpeg(byte[], int)} cho ảnh JPEG
 * đã thu nhỏ sắp ghi lên thẻ (hoặc đọc từ CSDL để cấp lại).
 */
public final class PhotoCheck {

    public static final long MAX_FILE_BYTES = 8L * 1024 * 1024;
    public static final int MIN_WIDTH = 60;
    public static final int MIN_HEIGHT = 80;
    public static final long MAX_PIXELS = 25_000_000L;

    private PhotoCheck() {
    }

    /** Lỗi cho người dùng đọc, tiếng Việt. */
    public static final class PhotoException extends IOException {
        public PhotoException(String message) {
            super(message);
        }
    }

    /** "JPEG", "PNG" hoặc null nếu không phải hai định dạng được nhận. Dựa vào byte đầu, không dựa vào đuôi file. */
    public static String sniff(byte[] head) {
        if (head.length >= 3 && (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8 && (head[2] & 0xFF) == 0xFF) {
            return "JPEG";
        }
        if (head.length >= 8 && (head[0] & 0xFF) == 0x89 && head[1] == 'P' && head[2] == 'N' && head[3] == 'G'
                && head[4] == 0x0D && head[5] == 0x0A && head[6] == 0x1A && head[7] == 0x0A) {
            return "PNG";
        }
        return null;
    }

    /** Đọc ảnh người dùng chọn, kiểm đủ điều kiện rồi mới giải mã. Ném PhotoException nếu không đạt. */
    public static BufferedImage loadChecked(File f) throws IOException {
        if (!f.isFile()) {
            throw new PhotoException("Không thấy file ảnh " + f.getName());
        }
        long size = f.length();
        if (size == 0) {
            throw new PhotoException("File ảnh rỗng");
        }
        if (size > MAX_FILE_BYTES) {
            throw new PhotoException("File ảnh " + size / 1024 / 1024 + " MB, tối đa " + MAX_FILE_BYTES / 1024 / 1024
                    + " MB (hãy chọn ảnh nhỏ hơn)");
        }
        byte[] all = Files.readAllBytes(f.toPath());
        return decodeChecked(all);
    }

    /** Kiểm byte đầu + kích thước điểm ảnh (trước khi cấp bộ nhớ giải mã - chặn "bom ảnh") rồi giải mã. */
    public static BufferedImage decodeChecked(byte[] data) throws IOException {
        String kind = sniff(data);
        if (kind == null) {
            throw new PhotoException("Không phải ảnh JPEG hoặc PNG (kiểm tra theo nội dung file, không theo đuôi tên)");
        }
        int[] wh = dimensions(data);
        if (wh == null) {
            throw new PhotoException("Ảnh " + kind + " hỏng hoặc không đọc được");
        }
        if ((long) wh[0] * wh[1] > MAX_PIXELS) {
            throw new PhotoException("Ảnh " + wh[0] + "×" + wh[1] + " điểm ảnh quá lớn (tối đa " + MAX_PIXELS / 1_000_000 + " triệu)");
        }
        if (wh[0] < MIN_WIDTH || wh[1] < MIN_HEIGHT) {
            throw new PhotoException("Ảnh " + wh[0] + "×" + wh[1] + " quá nhỏ, tối thiểu " + MIN_WIDTH + "×" + MIN_HEIGHT);
        }
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(data));
        if (img == null) {
            throw new PhotoException("Không giải mã được ảnh " + kind);
        }
        return img;
    }

    /**
     * Ảnh đã thu nhỏ sắp ghi lên thẻ: phải là JPEG giải mã được, đúng cỡ, vừa ô nhớ.
     *
     * @param maxBytes dung lượng tối đa (app.photo.maxBytes)
     */
    public static void verifyCardJpeg(byte[] jpeg, int maxBytes) throws PhotoException {
        if (jpeg == null || jpeg.length == 0) {
            throw new PhotoException("Ảnh rỗng");
        }
        if (jpeg.length > maxBytes) {
            throw new PhotoException("Ảnh " + jpeg.length + " byte, lớn hơn giới hạn " + maxBytes + " byte của ô nhớ ảnh trên thẻ");
        }
        if (!"JPEG".equals(sniff(jpeg))) {
            throw new PhotoException("Ảnh ghi lên thẻ phải là JPEG");
        }
        // JPEG hợp lệ kết thúc bằng FF D9; thiếu nghĩa là bị cắt cụt
        if (jpeg.length < 4 || (jpeg[jpeg.length - 2] & 0xFF) != 0xFF || (jpeg[jpeg.length - 1] & 0xFF) != 0xD9) {
            throw new PhotoException("Ảnh JPEG bị cắt cụt (thiếu dấu kết thúc FF D9)");
        }
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(jpeg));
            if (img == null) {
                throw new PhotoException("Không giải mã được ảnh JPEG");
            }
        } catch (IOException e) {
            throw new PhotoException("Ảnh JPEG hỏng: " + e.getMessage());
        }
    }

    /** {rộng, cao} đọc từ tiêu đề ảnh, không giải mã toàn bộ; null nếu không đọc được. */
    static int[] dimensions(byte[] data) throws IOException {
        InputStream in = new ByteArrayInputStream(data);
        try (ImageInputStream iis = ImageIO.createImageInputStream(in)) {
            Iterator<ImageReader> it = ImageIO.getImageReaders(iis);
            if (!it.hasNext()) {
                return null;
            }
            ImageReader reader = it.next();
            try {
                reader.setInput(iis, true, true);
                return new int[] {reader.getWidth(0), reader.getHeight(0)};
            } catch (IOException | RuntimeException e) {
                return null;
            } finally {
                reader.dispose();
            }
        }
    }
}
