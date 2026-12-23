package bai5_KySo;

import javacard.framework.*;
import javacard.security.KeyBuilder;
import javacard.security.KeyPair;
import javacard.security.RSAPublicKey;
import javacard.security.Signature;

/**
 * Bai 5: xac thuc PIN, ky so RSA trong the, xuat khoa cong khai de host kiem tra chu ky.
 *
 *   80 20 00 00 04 <PIN>       xac thuc PIN (4 chu so ASCII, mac dinh 1234 = 31 32 33 34)
 *   80 21 00 00 01             xem so lan thu con lai
 *   80 30 00 00 Lc <du lieu> 00   ky du lieu -> chu ky 128 byte (RSA 1024, SHA-1, PKCS#1 v1.5)
 *   80 31 00 00 80             lay khoa cong khai: modulus n (128 byte)
 *   80 31 01 00 03             lay khoa cong khai: so mu e (01 00 01)
 *
 * Loi: 63 Cx sai PIN, con x lan thu    69 83 the da khoa    69 82 chua xac thuc PIN
 *      67 00 sai do dai                6A 80 PIN co ky tu khong phai chu so
 *
 * Khong co lenh nao doc khoa rieng. Cap khoa chi sinh trong ham tao (luc cai dat).
 */
public class KySoApplet extends Applet {

    private static final byte CLA_KS = (byte) 0x80;
    private static final byte INS_XAC_THUC_PIN = (byte) 0x20;
    private static final byte INS_SO_LAN_THU = (byte) 0x21;
    private static final byte INS_KY = (byte) 0x30;
    private static final byte INS_KHOA_CONG_KHAI = (byte) 0x31;

    private static final byte SO_LAN_SAI_TOI_DA = (byte) 3;
    private static final byte DO_DAI_PIN = (byte) 4;
    private static final short DO_DAI_RSA = (short) 128;    // 1024 bit

    private static final short SW_PIN_SAI = (short) 0x63C0;
    private static final short SW_THE_DA_KHOA = (short) 0x6983;

    private static final byte[] PIN_MAC_DINH = { '1', '2', '3', '4' };

    private OwnerPIN pin;
    private KeyPair capKhoa;
    private Signature chuKy;
    private byte[] tam;

    private KySoApplet() {
        pin = new OwnerPIN(SO_LAN_SAI_TOI_DA, DO_DAI_PIN);
        pin.update(PIN_MAC_DINH, (short) 0, DO_DAI_PIN);

        // Sinh cap khoa MOT lan duy nhat: ham tao chi chay khi install().
        // Khoa nam trong EEPROM nen reset the khong mat va khong sinh lai.
        capKhoa = new KeyPair(KeyPair.ALG_RSA, KeyBuilder.LENGTH_RSA_1024);
        capKhoa.genKeyPair();

        chuKy = Signature.getInstance(Signature.ALG_RSA_SHA_PKCS1, false);
        tam = JCSystem.makeTransientByteArray((short) (DO_DAI_RSA + 8), JCSystem.CLEAR_ON_DESELECT);
    }

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        new KySoApplet().register(bArray, (short) (bOffset + 1), bArray[bOffset]);
    }

    /** Roi khoi applet thi phai xac thuc PIN lai (so lan sai van giu nguyen). */
    public void deselect() {
        pin.reset();
    }

    public void process(APDU apdu) {
        if (selectingApplet()) {
            return;
        }
        byte[] buf = apdu.getBuffer();
        if (buf[ISO7816.OFFSET_CLA] != CLA_KS) {
            ISOException.throwIt(ISO7816.SW_CLA_NOT_SUPPORTED);
        }
        byte ins = buf[ISO7816.OFFSET_INS];
        // the da khoa: chi con xem duoc so lan thu (= 0)
        if (pin.getTriesRemaining() == 0 && ins != INS_SO_LAN_THU) {
            ISOException.throwIt(SW_THE_DA_KHOA);
        }
        switch (ins) {
        case INS_XAC_THUC_PIN:
            xacThucPin(apdu);
            return;
        case INS_SO_LAN_THU:
            buf[0] = pin.getTriesRemaining();
            apdu.setOutgoingAndSend((short) 0, (short) 1);
            return;
        case INS_KY:
            ky(apdu);
            return;
        case INS_KHOA_CONG_KHAI:
            khoaCongKhai(apdu);
            return;
        default:
            ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
    }

    private short nhanDuLieu(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short lc = (short) (buf[ISO7816.OFFSET_LC] & 0x00FF);
        if (lc == 0) {
            ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        }
        short daNhan = apdu.setIncomingAndReceive();
        while (daNhan < lc) {
            daNhan += apdu.receiveBytes((short) (ISO7816.OFFSET_CDATA + daNhan));
        }
        return lc;
    }

    private void xacThucPin(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        if (nhanDuLieu(apdu) != DO_DAI_PIN) {
            ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        }
        for (short i = 0; i < DO_DAI_PIN; i++) {
            byte so = buf[(short) (ISO7816.OFFSET_CDATA + i)];
            if (so < (byte) '0' || so > (byte) '9') {
                ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            }
        }
        // check() tu giam so lan thu truoc khi so sanh, dung PIN thi dat lai ve 3
        if (!pin.check(buf, ISO7816.OFFSET_CDATA, DO_DAI_PIN)) {
            ISOException.throwIt((short) (SW_PIN_SAI + pin.getTriesRemaining()));
        }
    }

    private void ky(APDU apdu) {
        if (!pin.isValidated()) {
            ISOException.throwIt(ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED);
        }
        short lc = nhanDuLieu(apdu);
        byte[] buf = apdu.getBuffer();
        chuKy.init(capKhoa.getPrivate(), Signature.MODE_SIGN);
        short n = chuKy.sign(buf, ISO7816.OFFSET_CDATA, lc, tam, (short) 0);
        Util.arrayCopyNonAtomic(tam, (short) 0, buf, (short) 0, n);
        apdu.setOutgoingAndSend((short) 0, n);
    }

    private void khoaCongKhai(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        RSAPublicKey khoa = (RSAPublicKey) capKhoa.getPublic();
        short dau = 0;
        short n = 0;
        switch (buf[ISO7816.OFFSET_P1]) {
        case 0:
            n = khoa.getModulus(tam, (short) 0);
            // mot so the gia lap them byte 00 o dau modulus: chi lay 128 byte cuoi
            dau = (short) (n - DO_DAI_RSA);
            n = DO_DAI_RSA;
            break;
        case 1:
            n = khoa.getExponent(tam, (short) 0);
            break;
        default:
            ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        }
        Util.arrayCopyNonAtomic(tam, dau, buf, (short) 0, n);
        apdu.setOutgoingAndSend((short) 0, n);
    }
}
