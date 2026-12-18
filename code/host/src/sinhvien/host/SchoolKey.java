package sinhvien.host;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * KHÓA TRƯỜNG - khóa gốc 256 bit do PHÒNG ĐÀO TẠO giữ (file escrow.key), không nằm trong CSDL, không nằm trên thẻ.
 * Từ nó tính ra (không cần lưu thêm gì):
 * <ul>
 *   <li><b>Khóa khôi phục của từng thẻ</b> (escrow): HMAC-SHA256(khóa trường, "ESC1|" ‖ số thẻ ‖ "|" ‖ nonce)[0..16].
 *       Thẻ giữ DEK bọc bằng khóa này; Admin tính lại khóa từ số thẻ + nonce (nonce lưu ở bảng the, không bí mật)
 *       để cấp lại PIN khi sinh viên quên cả PIN lẫn PUK.</li>
 *   <li><b>Khóa mã hóa ảnh trong CSDL</b>: HMAC-SHA256(khóa trường, "PHOTO1")[0..16], dùng AES-128-GCM.</li>
 * </ul>
 * Mất file này = mất khả năng cấp lại PIN bằng escrow và đọc ảnh trong CSDL (thẻ vẫn dùng bình thường): phải sao lưu.
 */
public final class SchoolKey {

    private static final String HEADER = "SBC-SCHOOL-KEY-V1 ";
    /** Mở đầu mọi ảnh đã mã hóa trong CSDL; ảnh JPEG thật bắt đầu bằng FF D8 nên không thể nhầm. */
    private static final byte[] MAGIC = {'S', 'B', 'C', '1'};
    private static final SecureRandom RANDOM = new SecureRandom();

    private final byte[] key;

    private SchoolKey(byte[] key) {
        if (key.length != 32) {
            throw new IllegalArgumentException("Khóa trường phải đúng 32 byte");
        }
        this.key = key.clone();
    }

    /** Dùng cho kiểm thử: khóa có sẵn. */
    public static SchoolKey of(byte[] key32) {
        return new SchoolKey(key32);
    }

    /** Đọc file khóa; chưa có thì sinh ngẫu nhiên 32 byte và ghi ra (lần chạy đầu tiên). */
    public static SchoolKey loadOrCreate(File file) throws IOException {
        if (file.isFile()) {
            String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.US_ASCII).trim();
            if (!text.startsWith(HEADER)) {
                throw new IOException("File khóa trường sai định dạng: " + file.getAbsolutePath());
            }
            byte[] k = AppConfig.hex(text.substring(HEADER.length()));
            return new SchoolKey(k);
        }
        byte[] k = new byte[32];
        RANDOM.nextBytes(k);
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Không tạo được thư mục " + parent);
        }
        Files.write(file.toPath(), (HEADER + CardCrypto.hex(k).replace(" ", "") + "\n").getBytes(StandardCharsets.US_ASCII));
        file.setReadable(false, false);      // cố gắng chỉ chủ file đọc được (trên Windows quyền do thư mục quyết định)
        file.setReadable(true, true);
        file.setWritable(false, false);
        file.setWritable(true, true);
        return new SchoolKey(k);
    }

    /** 8 ký tự đầu của SHA-256(khóa): để nhân viên đối chiếu hai máy dùng cùng khóa mà không lộ khóa. */
    public String fingerprint() {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(key);
            return CardCrypto.hex(Arrays.copyOf(h, 4)).replace(" ", "");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------ khóa khôi phục của từng thẻ

    /** 16 byte nonce ngẫu nhiên (hex) cho một lần phát hành; lưu ở bảng the, không bí mật. */
    public static String newNonce() {
        byte[] n = new byte[8];
        RANDOM.nextBytes(n);
        return CardCrypto.hex(n).replace(" ", "").toLowerCase();
    }

    /** Khóa khôi phục AES-128 của thẻ có số thẻ + nonce này. Cùng đầu vào luôn ra cùng khóa. */
    public byte[] escrowKey(String cardNo, String nonceHex) {
        return Arrays.copyOf(hmac("ESC1|" + cardNo + "|" + nonceHex), 16);
    }

    private byte[] photoKey() {
        return Arrays.copyOf(hmac("PHOTO1"), 16);
    }

    private byte[] hmac(String message) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------ ảnh trong CSDL

    public static boolean isEncryptedPhoto(byte[] stored) {
        return stored != null && stored.length > MAGIC.length + 12 + 16
                && Arrays.equals(Arrays.copyOf(stored, MAGIC.length), MAGIC);
    }

    /** SBC1 ‖ IV(12) ‖ AES-GCM(ảnh), AAD = mã sinh viên: ảnh của người này không đem gắn sang hàng của người khác được. */
    public byte[] encryptPhoto(String maSv, byte[] photo) {
        if (photo == null) {
            return null;
        }
        try {
            byte[] iv = new byte[12];
            RANDOM.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(photoKey(), "AES"), new GCMParameterSpec(128, iv));
            c.updateAAD(maSv.getBytes(StandardCharsets.UTF_8));
            byte[] ct = c.doFinal(photo);
            byte[] out = new byte[MAGIC.length + iv.length + ct.length];
            System.arraycopy(MAGIC, 0, out, 0, MAGIC.length);
            System.arraycopy(iv, 0, out, MAGIC.length, iv.length);
            System.arraycopy(ct, 0, out, MAGIC.length + iv.length, ct.length);
            return out;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Giải mã; ảnh lưu kiểu cũ (chưa mã hóa) trả nguyên. Sai khóa / bị sửa / sai mã SV -> IOException. */
    public byte[] decryptPhoto(String maSv, byte[] stored) throws IOException {
        if (!isEncryptedPhoto(stored)) {
            return stored;
        }
        try {
            byte[] iv = Arrays.copyOfRange(stored, MAGIC.length, MAGIC.length + 12);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(photoKey(), "AES"), new GCMParameterSpec(128, iv));
            c.updateAAD(maSv.getBytes(StandardCharsets.UTF_8));
            return c.doFinal(stored, MAGIC.length + 12, stored.length - MAGIC.length - 12);
        } catch (GeneralSecurityException e) {
            throw new IOException("Không giải mã được ảnh trong CSDL (sai khóa trường, hoặc dữ liệu bị sửa)", e);
        }
    }
}
