package sinhvien;

import javacard.framework.*;
import javacard.security.*;
import javacardx.crypto.Cipher;

/**
 * THẺ SINH VIÊN SỬ DỤNG SMART CARD - Nhóm 1 (L02)
 *
 * Applet mẫu viết cho Java Card 2.2.2 (JCIDE, -source 1.5):
 * - Không dùng kiểu int, không dùng @Override, không dùng mảng nhiều chiều (bài 3).
 * - Mọi đối tượng được cấp phát trong hàm tạo (bài thực hành 4).
 *
 * Package AID : 4B 4D 41 53 56 01        ("KMASV" + 01)
 * Applet  AID : 4B 4D 41 53 56 01 01
 * CLA         : B0 (giống ví dụ "Hướng dẫn kết nối" của cô)
 *
 * Thiết kế khóa (cập nhật 18/12/2026 theo yêu cầu của cô):
 * - PIN/PUK KHÔNG lưu nguyên văn và KHÔNG băm 1 lần: PBKDF2-HMAC-SHA256, salt = salt_thẻ ‖ byte vai trò (N/U/A/B),
 *   số vòng kdfIter (mặc định 1000, tham số cài đặt thứ 3). DK -> giá trị đối chiếu H('P'‖DK) cho OwnerPIN
 *   và KEK = H('K'‖DK)[0..16] bọc DEK (khóa AES-128 ngẫu nhiên mã hóa dữ liệu).
 * - Ba bản DEK bọc: dekByPin, dekByPuk, dekByEsc (khóa khôi phục RK do máy trường tính, thẻ chỉ giữ H('E'‖RK)).
 * - PIN ban đầu (INIT_CARD P1=01) hoặc PIN do admin cấp lại (RESET_PIN_ESCROW 0x25) đặt cờ pinMustChange:
 *   mọi chức năng thường trả 6986 cho tới khi CHANGE_PIN / UNBLOCK_PIN. Admin đã xác thực vẫn ghi được dữ liệu lúc phát hành.
 * - Số thẻ có quy tắc (KMA-yyyyMMdd-NNNNNN) lưu trên thẻ, GET_STATUS trả kèm số vòng KDF, cờ chưa đổi PIN, cờ có escrow.
 *
 * Bảng lệnh APDU đầy đủ: xem notes/03-thiet-ke.md mục 3.
 */
public class StudentCard extends Applet {

    // ================== CLA / INS ==================
    static final byte CLA_SV = (byte) 0xB0;

    static final byte INS_GET_STATUS   = (byte) 0x10;
    static final byte INS_VERIFY_ADMIN = (byte) 0x20;
    static final byte INS_VERIFY_PIN   = (byte) 0x21;
    static final byte INS_CHANGE_PIN   = (byte) 0x22;
    static final byte INS_UNBLOCK_PIN  = (byte) 0x23;
    static final byte INS_UNBLOCK_ADMIN = (byte) 0x24;
    static final byte INS_RESET_PIN_ESCROW = (byte) 0x25; // Admin cấp lại PIN bằng khóa khôi phục (escrow)
    static final byte INS_INIT_CARD    = (byte) 0x30;
    static final byte INS_GET_PUBKEY   = (byte) 0x31;
    static final byte INS_AUTH_CARD    = (byte) 0x32;
    static final byte INS_SET_LOCK     = (byte) 0x33;
    static final byte INS_WRITE_OBJ    = (byte) 0x40;
    static final byte INS_READ_OBJ     = (byte) 0x41;
    static final byte INS_GET_BALANCE  = (byte) 0x50;
    static final byte INS_TOPUP        = (byte) 0x51;
    static final byte INS_PAY          = (byte) 0x52;
    static final byte INS_GET_LOG      = (byte) 0x53;
    static final byte INS_CHECK_IN     = (byte) 0x60;

    // ================== Status word riêng ==================
    // 63 Cx : sai PIN, còn x lần thử
    static final short SW_WRONG_SECRET_BASE  = (short) 0x63C0;
    static final short SW_SECRET_BLOCKED     = (short) 0x6983;
    // Ba mã ví lấy theo applet mẫu "Wallet" trong Java Card Kit
    static final short SW_INVALID_AMOUNT     = (short) 0x6A83;
    static final short SW_EXCEED_MAX_BALANCE = (short) 0x6A84;
    static final short SW_NOT_ENOUGH_BALANCE = (short) 0x6A85;
    // Thẻ bị khóa: dùng 6400 giống hàm connectCard() trong tài liệu kết nối
    static final short SW_CARD_LOCKED        = (short) 0x6400;
    // Thẻ còn PIN ban đầu / PIN do Admin cấp lại: phải đổi PIN trước khi dùng chức năng thường (6986)
    static final short SW_PIN_MUST_CHANGE    = (short) 0x6986;
    // Khóa khôi phục (escrow) gửi xuống không đúng (6984 = dữ liệu tham chiếu không hợp lệ)
    static final short SW_ESCROW_WRONG       = (short) 0x6984;

    // ================== Trạng thái thẻ ==================
    static final byte STATE_BLANK  = (byte) 0x00; // vừa cài applet, chưa phát hành
    static final byte STATE_ACTIVE = (byte) 0x01; // đã phát hành
    static final byte STATE_LOCKED = (byte) 0x02; // bị khóa (mất thẻ / hết lượt PUK)

    // ================== Tham số ==================
    static final byte PIN_TRY_LIMIT   = (byte) 3;
    static final byte PUK_TRY_LIMIT   = (byte) 5;
    static final byte ADMIN_TRY_LIMIT = (byte) 5;
    static final byte SECRET_MIN      = (byte) 4;
    static final byte SECRET_MAX      = (byte) 16;
    // PUK quản trị KHÔNG đếm lần sai (đếm lần sai chính là cách kẻ cầm thẻ khóa được quản trị, F-02),
    // nên phải đủ dài để không dò được: >= 12 ký tự
    static final byte ADMIN_PUK_MIN   = (byte) 12;
    static final short SW_ADMIN_PUK_WRONG = (short) 0x6300;
    static final byte HASH_MAX        = (byte) 32;
    static final byte SALT_LEN        = (byte) 16;
    static final byte KEY_LEN         = (byte) 16;   // AES-128
    static final byte CARD_ID_MAX     = (byte) 16;

    static final byte OBJ_INFO    = (byte) 1;  // thông tin hành chính - chỉ admin ghi
    static final byte OBJ_CONTACT = (byte) 2;  // quê quán, SĐT, email - sinh viên tự sửa
    static final byte OBJ_PHOTO   = (byte) 3;  // ảnh - chỉ admin ghi
    static final short CHUNK       = (short) 240; // 15 khối AES, vừa 1 APDU
    static final short INFO_MAX    = (short) 480;
    static final short CONTACT_MAX = (short) 240;
    static final short PHOTO_MAX   = (short) 7680; // 32 khối 240 byte

    static final short MAX_BALANCE = (short) 30000; // đơn vị: nghìn đồng
    static final byte LOG_SIZE = (byte) 10;
    static final byte LOG_REC  = (byte) 12;
    static final byte TX_TOPUP   = (byte) 0x01;
    static final byte TX_PAY     = (byte) 0x02;
    static final byte TX_CHECKIN = (byte) 0x03;
    static final byte AUTH_TAG   = (byte) 0x41; // 'A' - chữ ký xác thực thẻ

    // ---- Hàm dẫn xuất khóa (KDF): PBKDF2-HMAC-SHA256 ----
    // DK = PBKDF2(mật khẩu = PIN/PUK, salt = salt_thẻ(16) ‖ VAI_TRÒ(1), số vòng = kdfIter, dài 1 khối = 32 byte)
    // Từ DK tách hai giá trị KHÁC MIỀN: giá trị kiểm tra H('P'‖DK) và khóa bọc KEK = H('K'‖DK)[0..16].
    // Mỗi vai trò (PIN, PUK, PIN QT, PUK QT) có salt riêng nên PIN trùng PUK vẫn cho DK khác nhau.
    static final byte DOM_VERIFY = (byte) 0x50; // 'P'
    static final byte DOM_KEK    = (byte) 0x4B; // 'K'
    static final byte DOM_ESCROW = (byte) 0x45; // 'E' - giá trị kiểm tra khóa khôi phục
    static final byte ROLE_PIN       = (byte) 0x4E; // 'N'
    static final byte ROLE_PUK       = (byte) 0x55; // 'U'
    static final byte ROLE_ADMIN     = (byte) 0x41; // 'A'
    static final byte ROLE_ADMIN_PUK = (byte) 0x42; // 'B'
    static final short KDF_ITER_DEFAULT = (short) 1000;   // đổi bằng tham số cài đặt thứ 3 (xem hàm tạo)
    static final short KDF_ITER_MAX     = (short) 10000;
    static final byte CARD_NO_MAX     = (byte) 24;   // số thẻ KMA-yyyyMMdd-NNNNNN = 19 ký tự
    static final byte CARD_NO_MIN     = (byte) 4;
    static final byte ESCROW_KEY_LEN  = (byte) 16;   // khóa khôi phục AES-128 sinh ở máy trường
    static final byte FLAG_ADMIN      = (byte) 0x01;
    static final byte FLAG_SESSION    = (byte) 0x02;
    static final byte FLAG_MUST_CHANGE = (byte) 0x04; // còn phải đổi PIN lần đầu
    static final byte FLAG_ESCROW     = (byte) 0x08;  // thẻ có bản DEK bọc bằng khóa khôi phục

    // Bố cục vùng nhớ tạm tmp (RAM)
    static final short OFF_IN  = (short) 0;    // đầu vào hàm băm  (<= 33 byte)
    static final short OFF_H1  = (short) 48;   // kết quả băm 1    (<= 32 byte)
    static final short OFF_H2  = (short) 80;   // DK = kết quả PBKDF2 (<= 32 byte)
    static final short OFF_DK  = OFF_H2;
    static final short OFF_K   = (short) 112;  // 16 byte khóa
    static final short OFF_IV  = (short) 128;  // 16 byte IV
    static final short OFF_S   = (short) 144;  // dữ liệu cần ký  (<= 96 byte)
    static final short TMP_LEN = (short) 240;

    // Bố cục vùng nhớ tạm kdf (RAM) dùng riêng cho PBKDF2
    static final short KD_IPAD = (short) 0;    // 64 byte: khóa XOR 0x36
    static final short KD_OPAD = (short) 64;   // 64 byte: khóa XOR 0x5C
    static final short KD_U    = (short) 128;  // U_i hiện tại (<= 32)
    static final short KD_T    = (short) 160;  // tổng XOR các U_i (<= 32)
    static final short KD_IN   = (short) 192;  // salt(16) ‖ vai trò(1) ‖ 00 00 00 01
    static final short KD_MID  = (short) 224;  // kết quả HMAC bên trong (<= 32)
    static final short KD_LEN  = (short) 256;

    // ================== Dữ liệu bền (EEPROM) ==================
    private byte state;
    private byte[] cardId;
    private byte cardIdLen;
    private byte[] salt;
    private OwnerPIN pin, puk, admin;
    private byte[] adminPukHash;   // băm PUK quản trị (khôi phục PIN quản trị bị khóa); không có bộ đếm
    private boolean adminPukSet;
    private byte[] dekByPin;   // DEK mã bởi KEK sinh từ PIN
    private byte[] dekByPuk;   // DEK mã bởi KEK sinh từ PUK
    private byte[] dekByEsc;   // DEK mã bởi khóa khôi phục (escrow) do máy trường giữ - Admin dùng khi quên PIN và PUK
    private byte[] escCheck;   // H('E' ‖ khóa khôi phục): kiểm khóa gửi xuống đúng TRƯỚC khi giải mã DEK (tránh ghi đè bằng DEK rác)
    private boolean escrowSet;
    private boolean pinMustChange; // true: PIN hiện tại là PIN ban đầu / do Admin cấp lại, phải đổi trước khi dùng
    private short kdfIter;     // số vòng PBKDF2, đặt lúc cài applet và giữ nguyên suốt đời thẻ
    private byte[] cardNo;     // số thẻ có quy tắc (đơn vị-ngày cấp-số thứ tự), khác mã sinh viên
    private byte cardNoLen;
    private KeyPair rsaPair;
    private byte[] infoData, contactData, photoData;
    private short[] objLen;    // độ dài (đã đệm) của từng đối tượng, chỉ số = mã đối tượng
    private byte[] objIv;      // IV gốc của từng đối tượng (4 x 16 byte)
    private short balance;
    private short txCounter;
    private byte[] log;
    private byte logHead, logCount;

    // ================== Dữ liệu tạm (RAM) ==================
    private byte[] tmp;        // CLEAR_ON_RESET (xem giải thích trong notes/th/th2)
    private byte[] kdf;        // CLEAR_ON_RESET: vùng làm việc riêng của PBKDF2 (miếng đệm HMAC, U, T)
    private AESKey dek;        // khóa dữ liệu của phiên, xóa khi bỏ chọn
    private AESKey kek;        // khóa bọc DEK, chỉ dùng trong 1 lệnh

    // ================== Đối tượng mật mã ==================
    private MessageDigest md;
    private byte hashLen;
    private Cipher aesCbc, aesEcb;
    private Signature rsaSig;
    private RandomData rng;

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        new StudentCard(bArray, bOffset, bLength);
    }

    private StudentCard(byte[] bArray, short bOffset, byte bLength) {
        // ---- 0. Đọc và KIỂM tham số cài đặt TRƯỚC khi cấp phát (TH4): [Li][AID][Lc][ctrl][La][dữ liệu] ----
        // Dữ liệu = PIN quản trị, hoặc PIN quản trị | 00 | PUK quản trị (khôi phục, F-02).
        // Thiếu / sai tham số -> từ chối cài đặt (F-01): không có PIN quản trị mặc định công khai.
        short blen = (short) (bLength & 0x00FF);
        if (blen == 0) {
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
        short end = (short) (bOffset + blen);
        short p = (short) (bOffset + (bArray[bOffset] & 0x00FF) + 1);   // qua AID
        if (p >= end) {
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
        p = (short) (p + (bArray[p] & 0x00FF) + 1);                     // qua thông tin điều khiển
        if (p >= end) {
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
        short la = (short) (bArray[p] & 0x00FF);
        p = (short) (p + 1);
        if (la < SECRET_MIN || (short) (p + la) > end) {
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
        // Dữ liệu = [PIN QT] 00 [PUK QT] 00 [số vòng PBKDF2 dạng chữ số ASCII]; hai phần sau là tùy chọn.
        // "PIN 00 00 2000" = có số vòng nhưng không có PUK quản trị.
        short pinLen = 0;
        while (pinLen < la && bArray[(short) (p + pinLen)] != 0) {
            pinLen++;
        }
        short pukOff = 0;
        short pukLen = 0;
        short itOff = 0;
        short itLen = 0;
        if (pinLen < la) {
            pukOff = (short) (p + pinLen + 1);
            short j = (short) (pinLen + 1);
            while (j < la && bArray[(short) (p + j)] != 0) {
                j++;
            }
            pukLen = (short) (j - pinLen - 1);
            if (j < la) {
                itOff = (short) (p + j + 1);
                itLen = (short) (la - j - 1);
            }
        }
        boolean hasPuk = pinLen < la && !(pukLen == 0 && itLen > 0);
        if (pinLen < SECRET_MIN || pinLen > SECRET_MAX) {
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
        if (hasPuk && (pukLen < ADMIN_PUK_MIN || pukLen > SECRET_MAX)) {
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
        short iter = KDF_ITER_DEFAULT;
        if (itLen > 0) {
            if (itLen > 5) {
                ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            }
            iter = 0;
            for (short i = 0; i < itLen; i++) {
                byte d = (byte) (bArray[(short) (itOff + i)] - 0x30);
                if (d < 0 || d > 9) {
                    ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                }
                if (iter > 1000) {                      // nhân 10 sẽ vượt KDF_ITER_MAX (và tránh tràn short)
                    ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                }
                iter = (short) (iter * 10 + d);
            }
            if (iter < 1 || iter > KDF_ITER_MAX) {
                ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            }
        }

        // ---- 1. Cấp phát toàn bộ bộ nhớ ngay khi cài đặt (TH4) ----
        cardId = new byte[CARD_ID_MAX];
        adminPukHash = new byte[HASH_MAX];
        salt = new byte[SALT_LEN];
        dekByPin = new byte[KEY_LEN];
        dekByPuk = new byte[KEY_LEN];
        dekByEsc = new byte[KEY_LEN];
        escCheck = new byte[HASH_MAX];
        cardNo = new byte[CARD_NO_MAX];
        kdfIter = iter;
        infoData = new byte[INFO_MAX];
        contactData = new byte[CONTACT_MAX];
        photoData = new byte[PHOTO_MAX];
        objLen = new short[4];
        objIv = new byte[64];
        log = new byte[(short) (LOG_SIZE * LOG_REC)];

        pin = new OwnerPIN(PIN_TRY_LIMIT, HASH_MAX);
        puk = new OwnerPIN(PUK_TRY_LIMIT, HASH_MAX);
        admin = new OwnerPIN(ADMIN_TRY_LIMIT, HASH_MAX);

        tmp = JCSystem.makeTransientByteArray(TMP_LEN, JCSystem.CLEAR_ON_RESET);
        kdf = JCSystem.makeTransientByteArray(KD_LEN, JCSystem.CLEAR_ON_RESET);
        dek = buildSessionKey();
        kek = buildSessionKey();

        try {
            md = MessageDigest.getInstance(MessageDigest.ALG_SHA_256, false);
        } catch (CryptoException e) {
            md = MessageDigest.getInstance(MessageDigest.ALG_SHA, false); // SHA-1 dự phòng
        }
        hashLen = md.getLength();

        aesCbc = Cipher.getInstance(Cipher.ALG_AES_BLOCK_128_CBC_NOPAD, false);
        aesEcb = Cipher.getInstance(Cipher.ALG_AES_BLOCK_128_ECB_NOPAD, false);
        rsaSig = Signature.getInstance(Signature.ALG_RSA_SHA_PKCS1, false);
        rng = RandomData.getInstance(RandomData.ALG_SECURE_RANDOM);
        try {
            rsaPair = new KeyPair(KeyPair.ALG_RSA_CRT, KeyBuilder.LENGTH_RSA_1024);
        } catch (CryptoException e) {
            rsaPair = new KeyPair(KeyPair.ALG_RSA, KeyBuilder.LENGTH_RSA_1024);
        }

        rng.generateData(salt, (short) 0, SALT_LEN);

        // ---- 2. Nạp PIN quản trị (và PUK quản trị nếu có) dưới dạng giá trị băm ----
        setSecret(admin, ROLE_ADMIN, bArray, p, (byte) pinLen);
        if (hasPuk) {
            deriveDk(ROLE_ADMIN_PUK, bArray, pukOff, (byte) pukLen);
            dkToVerifier(OFF_H1);
            Util.arrayCopy(tmp, OFF_H1, adminPukHash, (short) 0, hashLen);
            Util.arrayFillNonAtomic(tmp, OFF_H1, (short) 32, (byte) 0);
            wipeDk();
            adminPukSet = true;
        }

        state = STATE_BLANK;

        // ---- 3. Đăng ký với JCRE (đặt cuối: lỗi ở trên thì không có applet dở dang) ----
        byte li = bArray[bOffset];
        if (li == 0) {
            register();
        } else {
            register(bArray, (short) (bOffset + 1), li);
        }
    }

    private AESKey buildSessionKey() {
        try {
            return (AESKey) KeyBuilder.buildKey(KeyBuilder.TYPE_AES_TRANSIENT_DESELECT,
                    KeyBuilder.LENGTH_AES_128, false);
        } catch (CryptoException e) {
            // Trình giả lập không có khóa tạm: dùng khóa bền và tự xóa trong deselect()
            return (AESKey) KeyBuilder.buildKey(KeyBuilder.TYPE_AES, KeyBuilder.LENGTH_AES_128, false);
        }
    }

    public void deselect() {
        // Kết thúc phiên: bỏ cờ đã xác thực và xóa khóa phiên
        pin.reset();
        puk.reset();
        admin.reset();
        dek.clearKey();
        kek.clearKey();
    }

    public void process(APDU apdu) {
        byte[] buf = apdu.getBuffer();

        if (selectingApplet()) {
            if (state == STATE_LOCKED) {
                ISOException.throwIt(SW_CARD_LOCKED);
            }
            return;
        }

        if (buf[ISO7816.OFFSET_CLA] != CLA_SV) {
            ISOException.throwIt(ISO7816.SW_CLA_NOT_SUPPORTED);
        }

        byte ins = buf[ISO7816.OFFSET_INS];
        if (state == STATE_LOCKED && ins != INS_GET_STATUS && ins != INS_VERIFY_ADMIN
                && ins != INS_UNBLOCK_ADMIN && ins != INS_SET_LOCK) {
            ISOException.throwIt(SW_CARD_LOCKED);
        }

        switch (ins) {
        case INS_GET_STATUS:   getStatus(apdu);   return;
        case INS_VERIFY_ADMIN: verifyAdmin(apdu); return;
        case INS_UNBLOCK_ADMIN: unblockAdmin(apdu); return;
        case INS_RESET_PIN_ESCROW: resetPinEscrow(apdu); return;
        case INS_VERIFY_PIN:   verifyPin(apdu);   return;
        case INS_CHANGE_PIN:   changePin(apdu);   return;
        case INS_UNBLOCK_PIN:  unblockPin(apdu);  return;
        case INS_INIT_CARD:    initCard(apdu);    return;
        case INS_GET_PUBKEY:   getPubKey(apdu);   return;
        case INS_AUTH_CARD:    authCard(apdu);    return;
        case INS_SET_LOCK:     setLock(apdu);     return;
        case INS_WRITE_OBJ:    writeObj(apdu);    return;
        case INS_READ_OBJ:     readObj(apdu);     return;
        case INS_GET_BALANCE:  getBalance(apdu);  return;
        case INS_TOPUP:        transfer(apdu, TX_TOPUP); return;
        case INS_PAY:          transfer(apdu, TX_PAY);   return;
        case INS_GET_LOG:      getLog(apdu);      return;
        case INS_CHECK_IN:     checkIn(apdu);     return;
        default:
            ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
    }

    // =====================================================================
    // Lệnh 0x10 - trạng thái thẻ (không cần PIN)
    // Trả: state | PIN còn | PUK còn | cờ | len INFO(2) | len CONTACT(2) | len PHOTO(2) | idLen | id
    //      | noLen | số thẻ | số vòng PBKDF2 (2)
    // Cờ: 01 = đã xác thực quản trị · 02 = phiên PIN đang mở · 04 = còn phải đổi PIN lần đầu · 08 = có khóa khôi phục
    // =====================================================================
    private void getStatus(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short p = 0;
        buf[p++] = state;
        buf[p++] = pin.getTriesRemaining();
        buf[p++] = puk.getTriesRemaining();
        byte flags = 0;
        if (admin.isValidated()) {
            flags |= FLAG_ADMIN;
        }
        if (pin.isValidated() && dek.isInitialized()) {
            flags |= FLAG_SESSION;
        }
        if (pinMustChange) {
            flags |= FLAG_MUST_CHANGE;
        }
        if (escrowSet) {
            flags |= FLAG_ESCROW;
        }
        buf[p++] = flags;
        p = Util.setShort(buf, p, objLen[OBJ_INFO]);
        p = Util.setShort(buf, p, objLen[OBJ_CONTACT]);
        p = Util.setShort(buf, p, objLen[OBJ_PHOTO]);
        buf[p++] = cardIdLen;
        p = Util.arrayCopyNonAtomic(cardId, (short) 0, buf, p, cardIdLen);
        buf[p++] = cardNoLen;
        p = Util.arrayCopyNonAtomic(cardNo, (short) 0, buf, p, cardNoLen);
        p = Util.setShort(buf, p, kdfIter);
        apdu.setOutgoingAndSend((short) 0, p);
    }

    // =====================================================================
    // Lệnh 0x20 - xác thực quản trị (PIN quản trị nạp qua tham số cài đặt)
    // =====================================================================
    private void verifyAdmin(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short len = apdu.setIncomingAndReceive();
        checkLen(len, SECRET_MIN, SECRET_MAX);
        if (!checkSecret(admin, ROLE_ADMIN, buf, ISO7816.OFFSET_CDATA, (byte) len)) {
            throwWrongSecret(admin);
        }
        wipeDk();   // checkSecret giữ DK khi đúng; PIN quản trị không bọc khóa nào nên bỏ ngay
    }

    // =====================================================================
    // Lệnh 0x24 - mở khóa PIN quản trị bằng PUK quản trị (F-02). Data: [Lpuk][PUK QT][Lnew][PIN QT mới]
    // Không đụng tới PIN/PUK sinh viên, khóa DEK, ví, nhật ký: dữ liệu thẻ còn nguyên.
    // PUK quản trị không có bộ đếm sai (kẻ cầm thẻ không khóa được nó); độ dài >= 12 thay cho bộ đếm.
    // Chỉ có tác dụng khi lúc cài đặt đã nạp PUK quản trị; sau lệnh này phải VERIFY_ADMIN lại bằng PIN mới.
    // =====================================================================
    private void unblockAdmin(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short end = (short) (ISO7816.OFFSET_CDATA + apdu.setIncomingAndReceive());
        if (!adminPukSet) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        }
        short pukOff = lvValue(buf, ISO7816.OFFSET_CDATA, end);
        byte pukLen = buf[(short) (pukOff - 1)];
        short newOff = lvValue(buf, (short) (pukOff + pukLen), end);
        byte newLen = buf[(short) (newOff - 1)];

        deriveDk(ROLE_ADMIN_PUK, buf, pukOff, pukLen);
        dkToVerifier(OFF_H1);
        wipeDk();
        boolean ok = Util.arrayCompare(tmp, OFF_H1, adminPukHash, (short) 0, hashLen) == 0;
        Util.arrayFillNonAtomic(tmp, OFF_H1, (short) 32, (byte) 0);
        if (!ok) {
            ISOException.throwIt(SW_ADMIN_PUK_WRONG);
        }
        // PBKDF2 (nhiều vòng) chạy NGOÀI giao dịch: giao dịch Java Card chỉ nên bao các lần ghi EEPROM
        deriveDk(ROLE_ADMIN, buf, newOff, newLen);
        dkToVerifier(OFF_H1);
        wipeDk();
        JCSystem.beginTransaction();
        admin.update(tmp, OFF_H1, hashLen); // update(): đặt lại bộ đếm sai và bỏ cờ đã xác thực
        JCSystem.commitTransaction();
        Util.arrayFillNonAtomic(tmp, OFF_H1, (short) 32, (byte) 0);
    }

    // =====================================================================
    // Lệnh 0x21 - xác thực PIN sinh viên, mở khóa dữ liệu (DEK) cho phiên
    // =====================================================================
    private void verifyPin(APDU apdu) {
        requireState(STATE_ACTIVE);
        byte[] buf = apdu.getBuffer();
        short len = apdu.setIncomingAndReceive();
        checkLen(len, SECRET_MIN, SECRET_MAX);
        if (!checkSecret(pin, ROLE_PIN, buf, ISO7816.OFFSET_CDATA, (byte) len)) {
            throwWrongSecret(pin);
        }
        // PIN đúng: DK vừa tính (1 lần PBKDF2) dùng luôn để sinh KEK, mở DEK cho phiên
        dkToKek();
        wipeDk();
        unwrapDek(dekByPin);
    }

    // =====================================================================
    // Lệnh 0x22 - đổi PIN. Data: [Lold][PIN cũ][Lnew][PIN mới]
    // Chỉ bọc lại DEK, không phải mã lại toàn bộ dữ liệu.
    // =====================================================================
    private void changePin(APDU apdu) {
        requireState(STATE_ACTIVE);
        byte[] buf = apdu.getBuffer();
        short end = (short) (ISO7816.OFFSET_CDATA + apdu.setIncomingAndReceive());
        short oldOff = lvValue(buf, ISO7816.OFFSET_CDATA, end);
        byte oldLen = buf[(short) (oldOff - 1)];
        short newOff = lvValue(buf, (short) (oldOff + oldLen), end);
        byte newLen = buf[(short) (newOff - 1)];

        if (!checkSecret(pin, ROLE_PIN, buf, oldOff, oldLen)) {
            throwWrongSecret(pin);
        }
        dkToKek();
        wipeDk();
        unwrapDek(dekByPin);
        // Đổi PIN lần đầu: PIN mới không được trùng PIN ban đầu (nếu không thì "bắt đổi" vô nghĩa)
        if (pinMustChange && oldLen == newLen && Util.arrayCompare(buf, oldOff, buf, newOff, oldLen) == 0) {
            dek.clearKey();
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
        rewrapDekWithNewPin(buf, newOff, newLen, true, false);   // phiên vẫn tiếp tục với PIN mới
    }

    // =====================================================================
    // Lệnh 0x23 - mở khóa PIN bằng PUK. Data: [Lpuk][PUK][Lnew][PIN mới]
    // =====================================================================
    private void unblockPin(APDU apdu) {
        requireState(STATE_ACTIVE);
        byte[] buf = apdu.getBuffer();
        short end = (short) (ISO7816.OFFSET_CDATA + apdu.setIncomingAndReceive());
        short pukOff = lvValue(buf, ISO7816.OFFSET_CDATA, end);
        byte pukLen = buf[(short) (pukOff - 1)];
        short newOff = lvValue(buf, (short) (pukOff + pukLen), end);
        byte newLen = buf[(short) (newOff - 1)];

        if (!checkSecret(puk, ROLE_PUK, buf, pukOff, pukLen)) {
            if (puk.getTriesRemaining() == 0) {
                state = STATE_LOCKED; // hết lượt PUK: khóa thẻ, chỉ admin mở
            }
            throwWrongSecret(puk);
        }
        dkToKek();
        wipeDk();
        unwrapDek(dekByPuk);
        // PUK nằm trong tay chính sinh viên: PIN sinh viên tự chọn nên không còn là PIN ban đầu
        rewrapDekWithNewPin(buf, newOff, newLen, false, false); // pin.update() đặt lại bộ đếm sai
        puk.reset();
        dek.clearKey(); // bắt buộc xác thực lại bằng PIN mới
    }

    // =====================================================================
    // Lệnh 0x25 - Admin cấp lại PIN bằng khóa khôi phục (escrow), dùng khi sinh viên quên cả PIN lẫn PUK.
    // Data: [16][khóa khôi phục 16 byte][Lnew][PIN tạm]
    // Điều kiện: đã VERIFY_ADMIN trong phiên này + thẻ có khóa khôi phục + khóa gửi xuống đúng (H('E'‖khóa) khớp).
    // Kết quả: DEK GIỮ NGUYÊN (ảnh/thông tin cũ vẫn đọc được), chỉ bọc lại bằng KEK(PIN tạm); PIN đếm sai về 3;
    // thẻ đặt cờ "phải đổi PIN" nên sinh viên bắt buộc tự đặt PIN riêng ở lần dùng kế tiếp.
    // =====================================================================
    private void resetPinEscrow(APDU apdu) {
        requireState(STATE_ACTIVE);
        requireAdmin();
        if (!escrowSet) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        }
        byte[] buf = apdu.getBuffer();
        short end = (short) (ISO7816.OFFSET_CDATA + apdu.setIncomingAndReceive());
        short rkOff = lvValueRange(buf, ISO7816.OFFSET_CDATA, end, ESCROW_KEY_LEN, ESCROW_KEY_LEN);
        short newOff = lvValue(buf, (short) (rkOff + ESCROW_KEY_LEN), end);
        byte newLen = buf[(short) (newOff - 1)];

        // Kiểm khóa TRƯỚC khi giải mã: khóa sai mà vẫn giải mã sẽ ra DEK rác, ghi đè dekByPin là mất dữ liệu vĩnh viễn
        escrowCheckValue(buf, rkOff, OFF_H1);
        boolean ok = Util.arrayCompare(tmp, OFF_H1, escCheck, (short) 0, hashLen) == 0;
        Util.arrayFillNonAtomic(tmp, OFF_H1, (short) 32, (byte) 0);
        if (!ok) {
            ISOException.throwIt(SW_ESCROW_WRONG);
        }
        kek.setKey(buf, rkOff);          // khóa khôi phục là khóa AES 128 bit ngẫu nhiên: dùng thẳng, không cần KDF
        unwrapDek(dekByEsc);
        rewrapDekWithNewPin(buf, newOff, newLen, false, true);
        dek.clearKey();
    }

    /**
     * Bọc lại DEK (đang mở trong khóa phiên dek) bằng KEK sinh từ PIN mới và đặt PIN mới.
     * reopen: mở lại phiên PIN (dùng cho đổi PIN). mustChange: giá trị mới của cờ "phải đổi PIN".
     */
    private void rewrapDekWithNewPin(byte[] buf, short newOff, byte newLen, boolean reopen, boolean mustChange) {
        deriveDk(ROLE_PIN, buf, newOff, newLen);   // PBKDF2 chạy trước, ngoài giao dịch
        dkToKek();
        wrapDekInto(tmp, OFF_K);          // tmp[OFF_K..+16] = AES_ECB(KEK_new, DEK)
        dkToVerifier(OFF_H1);
        wipeDk();
        JCSystem.beginTransaction();      // TH3: các thay đổi cùng thành công hoặc cùng hủy
        Util.arrayCopy(tmp, OFF_K, dekByPin, (short) 0, KEY_LEN);
        pin.update(tmp, OFF_H1, hashLen);
        pinMustChange = mustChange;
        JCSystem.commitTransaction();
        if (reopen) {
            pin.check(tmp, OFF_H1, hashLen);   // update() bỏ cờ đã xác thực: mở lại phiên bằng PIN mới
        }
        Util.arrayFillNonAtomic(tmp, (short) 0, TMP_LEN, (byte) 0);
    }

    // =====================================================================
    // Lệnh 0x30 - khởi tạo / phát hành thẻ (cần admin, thẻ đang BLANK)
    // P1: 01 = PIN ban đầu / mặc định, BẮT ĐỔI ở lần dùng đầu · 00 = sinh viên tự đặt PIN ngay tại quầy
    // Data: [Lid][mã SV][Lpin][PIN][Lpuk][PUK]  (+ tùy chọn [Lno][số thẻ] (+ tùy chọn [16][khóa khôi phục]))
    // =====================================================================
    private void initCard(APDU apdu) {
        requireState(STATE_BLANK);
        requireAdmin();
        byte[] buf = apdu.getBuffer();
        byte mustChange = buf[ISO7816.OFFSET_P1];
        if (mustChange != 0 && mustChange != 1) {
            ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        }
        short end = (short) (ISO7816.OFFSET_CDATA + apdu.setIncomingAndReceive());

        if (buf[ISO7816.OFFSET_CDATA] < 1 || buf[ISO7816.OFFSET_CDATA] > CARD_ID_MAX) {
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
        short idOff = (short) (ISO7816.OFFSET_CDATA + 1);
        byte idLen = buf[ISO7816.OFFSET_CDATA];
        short pinOff = lvValue(buf, (short) (idOff + idLen), end);
        byte pinLen = buf[(short) (pinOff - 1)];
        short pukOff = lvValue(buf, (short) (pinOff + pinLen), end);
        byte pukLen = buf[(short) (pukOff - 1)];

        // Phần tùy chọn: số thẻ có quy tắc, rồi khóa khôi phục. Kiểm hết TRƯỚC khi ghi bất cứ thứ gì lên thẻ.
        short next = (short) (pukOff + pukLen);
        short noOff = 0;
        byte noLen = 0;
        short rkOff = 0;
        if (next < end) {
            noOff = lvValueRange(buf, next, end, CARD_NO_MIN, CARD_NO_MAX);
            noLen = buf[(short) (noOff - 1)];
            next = (short) (noOff + noLen);
            if (next < end) {
                rkOff = lvValueRange(buf, next, end, ESCROW_KEY_LEN, ESCROW_KEY_LEN);
                next = (short) (rkOff + ESCROW_KEY_LEN);
                if (next != end) {
                    ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
                }
            }
        }

        Util.arrayCopy(buf, idOff, cardId, (short) 0, idLen);
        cardIdLen = idLen;
        if (noLen > 0) {
            Util.arrayCopy(buf, noOff, cardNo, (short) 0, noLen);
        }
        cardNoLen = noLen;

        // DEK ngẫu nhiên - khóa thật sự mã hóa dữ liệu
        rng.generateData(tmp, OFF_K, KEY_LEN);
        dek.setKey(tmp, OFF_K);

        // Bọc DEK bằng KEK(PIN) và KEK(PUK); mỗi bí mật chạy PBKDF2 đúng một lần, lấy cả KEK lẫn giá trị kiểm tra
        deriveDk(ROLE_PIN, buf, pinOff, pinLen);
        dkToKek();
        wrapDekInto(dekByPin, (short) 0);
        dkToVerifier(OFF_H1);
        pin.update(tmp, OFF_H1, hashLen);
        wipeDk();
        deriveDk(ROLE_PUK, buf, pukOff, pukLen);
        dkToKek();
        wrapDekInto(dekByPuk, (short) 0);
        dkToVerifier(OFF_H1);
        puk.update(tmp, OFF_H1, hashLen);
        wipeDk();
        Util.arrayFillNonAtomic(tmp, OFF_H1, (short) 32, (byte) 0);

        // Khóa khôi phục (escrow): bản DEK thứ ba, bọc bằng khóa 128 bit ngẫu nhiên do máy trường sinh và giữ.
        // Thẻ chỉ giữ H('E'‖khóa) để kiểm tra, không giữ khóa.
        if (rkOff != 0) {
            kek.setKey(buf, rkOff);
            wrapDekInto(dekByEsc, (short) 0);
            escrowCheckValue(buf, rkOff, OFF_H1);
            Util.arrayCopy(tmp, OFF_H1, escCheck, (short) 0, hashLen);
            Util.arrayFillNonAtomic(tmp, OFF_H1, (short) 32, (byte) 0);
            escrowSet = true;
        }
        pinMustChange = mustChange == 1;

        // Cặp khóa RSA sinh ngay trên thẻ, khóa bí mật không bao giờ rời thẻ
        rsaPair.genKeyPair();

        balance = 0;
        txCounter = 0;
        logHead = 0;
        logCount = 0;
        objLen[OBJ_INFO] = 0;
        objLen[OBJ_CONTACT] = 0;
        objLen[OBJ_PHOTO] = 0;

        dek.clearKey();
        Util.arrayFillNonAtomic(tmp, (short) 0, TMP_LEN, (byte) 0);
        state = STATE_ACTIVE; // ghi sau cùng: rút thẻ giữa chừng thì vẫn BLANK, làm lại được
    }

    // =====================================================================
    // Lệnh 0x31 - lấy khóa công khai RSA: [Lmod(2)][modulus][Lexp(2)][exponent]
    // =====================================================================
    private void getPubKey(APDU apdu) {
        requireState(STATE_ACTIVE);
        byte[] buf = apdu.getBuffer();
        RSAPublicKey pub = (RSAPublicKey) rsaPair.getPublic();
        short modLen = pub.getModulus(buf, (short) 2);
        Util.setShort(buf, (short) 0, modLen);
        short p = (short) (2 + modLen);
        short expLen = pub.getExponent(buf, (short) (p + 2));
        Util.setShort(buf, p, expLen);
        apdu.setOutgoingAndSend((short) 0, (short) (p + 2 + expLen));
    }

    // =====================================================================
    // Lệnh 0x32 - xác thực thẻ (challenge-response). Data: challenge 8..64 byte
    // Thẻ ký: 'A' | Lid | mã SV | challenge
    // =====================================================================
    private void authCard(APDU apdu) {
        requireState(STATE_ACTIVE);
        byte[] buf = apdu.getBuffer();
        short len = apdu.setIncomingAndReceive();
        checkLen(len, (short) 8, (short) 64);
        short p = OFF_S;
        tmp[p++] = AUTH_TAG;
        tmp[p++] = cardIdLen;
        p = Util.arrayCopyNonAtomic(cardId, (short) 0, tmp, p, cardIdLen);
        p = Util.arrayCopyNonAtomic(buf, ISO7816.OFFSET_CDATA, tmp, p, len);
        rsaSig.init(rsaPair.getPrivate(), Signature.MODE_SIGN);
        short sigLen = rsaSig.sign(tmp, OFF_S, (short) (p - OFF_S), buf, (short) 0);
        apdu.setOutgoingAndSend((short) 0, sigLen);
    }

    // =====================================================================
    // Lệnh 0x33 - khóa / mở khóa thẻ (admin). P1 = 01 khóa, 00 mở
    // =====================================================================
    private void setLock(APDU apdu) {
        requireAdmin();
        byte[] buf = apdu.getBuffer();
        if (cardIdLen == 0) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED); // chưa phát hành
        }
        if (buf[ISO7816.OFFSET_P1] == (byte) 0x01) {
            state = STATE_LOCKED;
        } else if (buf[ISO7816.OFFSET_P1] == (byte) 0x00) {
            puk.resetAndUnblock();
            state = STATE_ACTIVE;
        } else {
            ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        }
    }

    // =====================================================================
    // Lệnh 0x40 - ghi đối tượng đã mã hóa. P1 = mã đối tượng, P2 = số thứ tự khối
    // Data: bản rõ đã đệm (ISO 9797-1 M2) ở máy tính, độ dài bội của 16, <= 240
    // Khối 0 bắt đầu ghi lại từ đầu; các khối sau phải nối tiếp.
    // =====================================================================
    private void writeObj(APDU apdu) {
        requireState(STATE_ACTIVE);
        requireSession();
        byte[] buf = apdu.getBuffer();
        byte obj = buf[ISO7816.OFFSET_P1];
        byte[] store = storage(obj);
        if (obj != OBJ_CONTACT) {
            requireAdmin();
        }
        short chunk = (short) (buf[ISO7816.OFFSET_P2] & 0x00FF);
        short len = apdu.setIncomingAndReceive();
        if (len <= 0 || len > CHUNK || (short) (len & 0x000F) != 0) {
            ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        }
        short off = (short) (chunk * CHUNK);
        if (chunk == 0) {
            objLen[obj] = 0;
            rng.generateData(tmp, OFF_IV, (short) 16);
            Util.arrayCopy(tmp, OFF_IV, objIv, (short) (obj * 16), (short) 16);
        } else if (off != objLen[obj]) {
            ISOException.throwIt(ISO7816.SW_WRONG_P1P2); // khối phải nối tiếp
        }
        if ((short) (off + len) > (short) store.length) {
            ISOException.throwIt(ISO7816.SW_WRONG_LENGTH); // vượt dung lượng ô nhớ
        }
        makeIv(obj, (byte) chunk);
        aesCbc.init(dek, Cipher.MODE_ENCRYPT, tmp, OFF_IV, (short) 16);
        aesCbc.doFinal(buf, ISO7816.OFFSET_CDATA, len, buf, ISO7816.OFFSET_CDATA);
        Util.arrayCopy(buf, ISO7816.OFFSET_CDATA, store, off, len); // arrayCopy vào mảng bền là nguyên tử
        objLen[obj] = (short) (off + len);                         // cập nhật độ dài SAU khi dữ liệu đã ghi
    }

    // =====================================================================
    // Lệnh 0x41 - đọc đối tượng, giải mã trên thẻ. P1 = mã đối tượng, P2 = số khối
    // =====================================================================
    private void readObj(APDU apdu) {
        requireState(STATE_ACTIVE);
        requireSession();
        byte[] buf = apdu.getBuffer();
        byte obj = buf[ISO7816.OFFSET_P1];
        byte[] store = storage(obj);
        short chunk = (short) (buf[ISO7816.OFFSET_P2] & 0x00FF);
        short off = (short) (chunk * CHUNK);
        if (off >= objLen[obj]) {
            ISOException.throwIt(ISO7816.SW_WRONG_P1P2); // hết dữ liệu
        }
        short len = (short) (objLen[obj] - off);
        if (len > CHUNK) {
            len = CHUNK;
        }
        makeIv(obj, (byte) chunk);
        aesCbc.init(dek, Cipher.MODE_DECRYPT, tmp, OFF_IV, (short) 16);
        aesCbc.doFinal(store, off, len, buf, (short) 0);
        apdu.setOutgoingAndSend((short) 0, len);
    }

    // =====================================================================
    // Lệnh 0x50 - số dư: [balance(2)][txCounter(2)][logCount(1)]
    // =====================================================================
    private void getBalance(APDU apdu) {
        requireState(STATE_ACTIVE);
        requireSession();
        byte[] buf = apdu.getBuffer();
        Util.setShort(buf, (short) 0, balance);
        Util.setShort(buf, (short) 2, txCounter);
        buf[4] = logCount;
        apdu.setOutgoingAndSend((short) 0, (short) 5);
    }

    // =====================================================================
    // Lệnh 0x51 nạp tiền / 0x52 thanh toán
    // Data: [Lpin][PIN][số tiền(2)][thời gian(4)][nonce(8)]
    // Trả : [số dư mới(2)][bộ đếm(2)][chữ ký RSA]
    // =====================================================================
    private void transfer(APDU apdu, byte type) {
        requireState(STATE_ACTIVE);
        requireActivated();
        byte[] buf = apdu.getBuffer();
        short end = (short) (ISO7816.OFFSET_CDATA + apdu.setIncomingAndReceive());
        short pinOff = lvValue(buf, ISO7816.OFFSET_CDATA, end);
        byte pinLen = buf[(short) (pinOff - 1)];
        short p = (short) (pinOff + pinLen);
        if ((short) (p + 14) != end) {
            ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        }
        // Mỗi giao dịch đều phải nhập PIN (yêu cầu đề tài)
        if (!checkSecret(pin, ROLE_PIN, buf, pinOff, pinLen)) {
            throwWrongSecret(pin);
        }
        wipeDk();   // chỉ cần biết PIN đúng, không mở khóa dữ liệu ở lệnh này
        short amount = Util.getShort(buf, p);
        if (amount <= 0 || amount > MAX_BALANCE) {
            ISOException.throwIt(SW_INVALID_AMOUNT);
        }
        short newBal;
        if (type == TX_TOPUP) {
            if (balance > (short) (MAX_BALANCE - amount)) {
                ISOException.throwIt(SW_EXCEED_MAX_BALANCE);
            }
            newBal = (short) (balance + amount);
        } else {
            if (amount > balance) {
                ISOException.throwIt(SW_NOT_ENOUGH_BALANCE);
            }
            newBal = (short) (balance - amount);
        }

        // TH3: số dư + bộ đếm + nhật ký cùng thành công hoặc cùng hủy
        JCSystem.beginTransaction();
        balance = newBal;
        txCounter = (short) (txCounter + 1);
        appendLog(type, amount, buf, (short) (p + 2));
        JCSystem.commitTransaction();

        signReceipt(apdu, type, amount, buf, (short) (p + 2));
    }

    // =====================================================================
    // Lệnh 0x60 - điểm danh / quẹt thẻ (không cần PIN, thẻ ký để chống điểm danh hộ)
    // Data: [mã phòng(2)][thời gian(4)][nonce(8)]
    // =====================================================================
    private void checkIn(APDU apdu) {
        requireState(STATE_ACTIVE);
        requireActivated();
        byte[] buf = apdu.getBuffer();
        short len = apdu.setIncomingAndReceive();
        if (len != 14) {
            ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        }
        short room = Util.getShort(buf, ISO7816.OFFSET_CDATA);
        JCSystem.beginTransaction();
        txCounter = (short) (txCounter + 1);
        appendLog(TX_CHECKIN, room, buf, (short) (ISO7816.OFFSET_CDATA + 2));
        JCSystem.commitTransaction();
        signReceipt(apdu, TX_CHECKIN, room, buf, (short) (ISO7816.OFFSET_CDATA + 2));
    }

    // =====================================================================
    // Lệnh 0x53 - nhật ký (mới nhất trước), mỗi bản ghi 12 byte:
    // [loại][00][giá trị(2)][số dư sau(2)][bộ đếm(2)][thời gian(4)]
    // =====================================================================
    private void getLog(APDU apdu) {
        requireState(STATE_ACTIVE);
        requireSession();
        byte[] buf = apdu.getBuffer();
        short out = 0;
        byte idx = logHead;
        for (byte i = 0; i < logCount; i++) {
            idx--;
            if (idx < 0) {
                idx = (byte) (LOG_SIZE - 1);
            }
            out = Util.arrayCopyNonAtomic(log, (short) (idx * LOG_REC), buf, out, LOG_REC);
        }
        apdu.setOutgoingAndSend((short) 0, out);
    }

    // ============================ Hàm phụ ============================

    /** Ghi 1 bản ghi nhật ký vào bộ đệm vòng. Gọi bên trong giao dịch. */
    private void appendLog(byte type, short value, byte[] src, short timeOff) {
        short off = (short) (logHead * LOG_REC);
        log[off] = type;
        log[(short) (off + 1)] = 0;
        Util.setShort(log, (short) (off + 2), value);
        Util.setShort(log, (short) (off + 4), balance);
        Util.setShort(log, (short) (off + 6), txCounter);
        Util.arrayCopy(src, timeOff, log, (short) (off + 8), (short) 4);
        logHead++;
        if (logHead == LOG_SIZE) {
            logHead = 0;
        }
        if (logCount < LOG_SIZE) {
            logCount++;
        }
    }

    /**
     * Ký biên nhận: [loại][Lid][mã SV][giá trị(2)][số dư(2)][bộ đếm(2)][thời gian(4)][nonce(8)]
     * Trả về: [số dư(2)][bộ đếm(2)][chữ ký]
     */
    private void signReceipt(APDU apdu, byte type, short value, byte[] src, short timeOff) {
        byte[] buf = apdu.getBuffer();
        short p = OFF_S;
        tmp[p++] = type;
        tmp[p++] = cardIdLen;
        p = Util.arrayCopyNonAtomic(cardId, (short) 0, tmp, p, cardIdLen);
        p = Util.setShort(tmp, p, value);
        p = Util.setShort(tmp, p, balance);
        p = Util.setShort(tmp, p, txCounter);
        p = Util.arrayCopyNonAtomic(src, timeOff, tmp, p, (short) 12); // thời gian + nonce
        rsaSig.init(rsaPair.getPrivate(), Signature.MODE_SIGN);
        short sigLen = rsaSig.sign(tmp, OFF_S, (short) (p - OFF_S), buf, (short) 4);
        Util.setShort(buf, (short) 0, balance);
        Util.setShort(buf, (short) 2, txCounter);
        apdu.setOutgoingAndSend((short) 0, (short) (4 + sigLen));
    }

    // ====================== Hàm dẫn xuất khóa PBKDF2-HMAC-SHA256 ======================

    /**
     * HMAC(khóa = các miếng đệm đã nạp sẵn ở kdf[KD_IPAD], kdf[KD_OPAD]; thông điệp = kdf[inOff..+inLen]) -> kdf[outOff..].
     * HMAC(K, m) = H( (K⊕opad) ‖ H( (K⊕ipad) ‖ m ) ). Khóa (PIN/PUK) ngắn hơn khối 64 byte nên không cần băm khóa trước.
     */
    private void hmac(short inOff, short inLen, short outOff) {
        md.reset();
        md.update(kdf, KD_IPAD, (short) 64);
        md.doFinal(kdf, inOff, inLen, kdf, KD_MID);
        md.reset();
        md.update(kdf, KD_OPAD, (short) 64);
        md.doFinal(kdf, KD_MID, hashLen, kdf, outOff);
    }

    /**
     * DK = PBKDF2-HMAC-SHA256(mật khẩu = src[off..+len], salt = salt_thẻ ‖ role, số vòng = kdfIter), 1 khối.
     *   U1 = HMAC(P, salt‖role‖00000001) ; Ui = HMAC(P, U(i-1)) ; DK = U1 ⊕ U2 ⊕ ... ⊕ U(kdfIter)
     * Kết quả (hashLen byte) ở tmp[OFF_DK]. Người gọi PHẢI gọi wipeDk() khi dùng xong.
     */
    private void deriveDk(byte role, byte[] src, short off, byte len) {
        Util.arrayFillNonAtomic(kdf, KD_IPAD, (short) 64, (byte) 0x36);
        Util.arrayFillNonAtomic(kdf, KD_OPAD, (short) 64, (byte) 0x5C);
        for (short i = 0; i < len; i++) {
            kdf[(short) (KD_IPAD + i)] ^= src[(short) (off + i)];
            kdf[(short) (KD_OPAD + i)] ^= src[(short) (off + i)];
        }
        Util.arrayCopyNonAtomic(salt, (short) 0, kdf, KD_IN, SALT_LEN);
        kdf[(short) (KD_IN + SALT_LEN)] = role;
        kdf[(short) (KD_IN + SALT_LEN + 1)] = 0;
        kdf[(short) (KD_IN + SALT_LEN + 2)] = 0;
        kdf[(short) (KD_IN + SALT_LEN + 3)] = 0;
        kdf[(short) (KD_IN + SALT_LEN + 4)] = 1;       // INT(1): khối đầu tiên
        hmac(KD_IN, (short) (SALT_LEN + 5), KD_U);
        Util.arrayCopyNonAtomic(kdf, KD_U, kdf, KD_T, hashLen);
        for (short j = 1; j < kdfIter; j++) {
            hmac(KD_U, hashLen, KD_U);
            for (short k = 0; k < hashLen; k++) {
                kdf[(short) (KD_T + k)] ^= kdf[(short) (KD_U + k)];
            }
        }
        Util.arrayCopyNonAtomic(kdf, KD_T, tmp, OFF_DK, hashLen);
        Util.arrayFillNonAtomic(kdf, (short) 0, KD_LEN, (byte) 0);
    }

    private void wipeDk() {
        Util.arrayFillNonAtomic(tmp, OFF_DK, (short) 32, (byte) 0);
    }

    /** H(domain ‖ DK) -> tmp[outOff..+hashLen]. Dùng OFF_IN làm vùng đệm đầu vào, xóa ngay sau khi băm. */
    private void hashOfDk(byte domain, short outOff) {
        tmp[OFF_IN] = domain;
        Util.arrayCopyNonAtomic(tmp, OFF_DK, tmp, (short) (OFF_IN + 1), hashLen);
        md.reset();
        md.doFinal(tmp, OFF_IN, (short) (1 + hashLen), tmp, outOff);
        Util.arrayFillNonAtomic(tmp, OFF_IN, (short) (1 + hashLen), (byte) 0);
    }

    /** Giá trị kiểm tra PIN = H('P' ‖ DK) -> tmp[outOff..]. Đây là thứ OwnerPIN giữ, KHÁC với KEK. */
    private void dkToVerifier(short outOff) {
        hashOfDk(DOM_VERIFY, outOff);
    }

    /** KEK = 16 byte đầu của H('K' ‖ DK) nạp vào khóa AES tạm kek. */
    private void dkToKek() {
        hashOfDk(DOM_KEK, OFF_H1);
        kek.setKey(tmp, OFF_H1);
        Util.arrayFillNonAtomic(tmp, OFF_H1, (short) 32, (byte) 0);
    }

    /** H('E' ‖ khóa khôi phục 16 byte) -> tmp[outOff..]: thẻ chỉ giữ giá trị này, không giữ khóa. */
    private void escrowCheckValue(byte[] src, short off, short outOff) {
        tmp[OFF_IN] = DOM_ESCROW;
        Util.arrayCopyNonAtomic(src, off, tmp, (short) (OFF_IN + 1), ESCROW_KEY_LEN);
        md.reset();
        md.doFinal(tmp, OFF_IN, (short) (1 + ESCROW_KEY_LEN), tmp, outOff);
        Util.arrayFillNonAtomic(tmp, OFF_IN, (short) (1 + ESCROW_KEY_LEN), (byte) 0);
    }

    /** Lưu bí mật dưới dạng giá trị kiểm tra (không lưu PIN rõ). */
    private void setSecret(OwnerPIN target, byte role, byte[] src, short off, byte len) {
        deriveDk(role, src, off, len);
        dkToVerifier(OFF_H1);
        wipeDk();
        target.update(tmp, OFF_H1, hashLen);
        Util.arrayFillNonAtomic(tmp, OFF_H1, (short) 32, (byte) 0);
    }

    /**
     * Kiểm một bí mật. Đúng: trả true và GIỮ DK ở tmp[OFF_DK] để người gọi lấy KEK (rồi gọi wipeDk()).
     * Sai: xóa DK, trả false (OwnerPIN tự trừ lượt).
     */
    private boolean checkSecret(OwnerPIN target, byte role, byte[] src, short off, byte len) {
        if (target.getTriesRemaining() == 0) {
            ISOException.throwIt(SW_SECRET_BLOCKED);
        }
        deriveDk(role, src, off, len);
        dkToVerifier(OFF_H1);
        boolean ok = target.check(tmp, OFF_H1, hashLen);
        Util.arrayFillNonAtomic(tmp, OFF_H1, (short) 32, (byte) 0);
        if (!ok) {
            wipeDk();
        }
        return ok;
    }

    private void throwWrongSecret(OwnerPIN target) {
        byte left = target.getTriesRemaining();
        if (left == 0) {
            ISOException.throwIt(SW_SECRET_BLOCKED);
        }
        ISOException.throwIt((short) (SW_WRONG_SECRET_BASE | left));
    }

    private void wrapDekInto(byte[] dest, short destOff) {
        dek.getKey(tmp, OFF_K);
        aesEcb.init(kek, Cipher.MODE_ENCRYPT);
        aesEcb.doFinal(tmp, OFF_K, KEY_LEN, tmp, OFF_K);
        Util.arrayCopy(tmp, OFF_K, dest, destOff, KEY_LEN);
        kek.clearKey();
    }

    private void unwrapDek(byte[] wrapped) {
        aesEcb.init(kek, Cipher.MODE_DECRYPT);
        aesEcb.doFinal(wrapped, (short) 0, KEY_LEN, tmp, OFF_K);
        dek.setKey(tmp, OFF_K);
        Util.arrayFillNonAtomic(tmp, OFF_K, KEY_LEN, (byte) 0);
        kek.clearKey();
    }

    /** IV của khối = IV gốc của đối tượng, byte cuối XOR số thứ tự khối */
    private void makeIv(byte obj, byte chunk) {
        Util.arrayCopyNonAtomic(objIv, (short) (obj * 16), tmp, OFF_IV, (short) 16);
        tmp[(short) (OFF_IV + 15)] ^= chunk;
    }

    private byte[] storage(byte obj) {
        if (obj == OBJ_INFO) {
            return infoData;
        }
        if (obj == OBJ_CONTACT) {
            return contactData;
        }
        if (obj == OBJ_PHOTO) {
            return photoData;
        }
        ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        return null;
    }

    /** Đọc trường [L][giá trị] của PIN/PUK (4..16 byte): kiểm tra biên, trả về vị trí của giá trị. */
    private short lvValue(byte[] buf, short off, short end) {
        return lvValueRange(buf, off, end, SECRET_MIN, SECRET_MAX);
    }

    /** Như lvValue nhưng cho khoảng độ dài tùy ý (số thẻ 4..24, khóa khôi phục đúng 16). */
    private short lvValueRange(byte[] buf, short off, short end, byte min, byte max) {
        if (off >= end) {
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
        byte l = buf[off];
        if (l < min || l > max || (short) (off + 1 + l) > end) {
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
        return (short) (off + 1);
    }

    private void checkLen(short len, short min, short max) {
        if (len < min || len > max) {
            ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        }
    }

    private void requireState(byte expected) {
        if (state != expected) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        }
    }

    private void requireAdmin() {
        if (!admin.isValidated()) {
            ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
        }
    }

    private void requireSession() {
        if (!pin.isValidated() || !dek.isInitialized()) {
            ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
        }
        // Thẻ chưa đổi PIN ban đầu: chỉ phiên có PIN quản trị (lúc phát hành ghi dữ liệu) mới đọc/ghi được
        if (pinMustChange && !admin.isValidated()) {
            ISOException.throwIt(SW_PIN_MUST_CHANGE);
        }
    }

    /** Chức năng thường (ví, điểm danh) chỉ dùng được sau khi sinh viên đã đổi PIN ban đầu. */
    private void requireActivated() {
        if (pinMustChange) {
            ISOException.throwIt(SW_PIN_MUST_CHANGE);
        }
    }
}
