package bai2_BoDemTam;

import javacard.framework.*;

/**
 * Bai 2: nhan maNV, hoTenNV, phongBan, ngayVaoLam vao bo dem byte[] tempBuffer,
 * gui xong thi xoa du lieu trong bo dem.
 *
 *   80 01 P1 00 Lc <du lieu>   nhap mot thong tin
 *                              P1 = 1 maNV, 2 hoTenNV, 3 phongBan, 4 ngayVaoLam
 *   80 02 P1 00 00             doc lai mot thong tin
 *   80 03 00 00                da gui xong: xoa du lieu trong tempBuffer
 *   80 04 00 00 80             doc nguyen 128 byte tempBuffer (de thay da xoa ve 00)
 *
 * Loi: 67 00 sai do dai, 69 85 chua co du lieu (hoac da xoa), 6A 86 sai P1.
 */
public class BoDemApplet extends Applet {

    private static final byte CLA_NV = (byte) 0x80;
    private static final byte INS_NHAP = (byte) 0x01;
    private static final byte INS_DOC = (byte) 0x02;
    private static final byte INS_GUI_XONG = (byte) 0x03;
    private static final byte INS_XEM_BO_DEM = (byte) 0x04;

    private static final short SO_TRUONG = (short) 4;
    // moi thong tin mot ngan 32 byte: byte 0 = do dai, 31 byte con lai = noi dung
    private static final short NGAN = (short) 32;

    // Khai bao o muc lop, cap phat MOT lan trong ham tao, nam trong RAM
    private byte[] tempBuffer;

    private BoDemApplet() {
        tempBuffer = JCSystem.makeTransientByteArray((short) (SO_TRUONG * NGAN),
                JCSystem.CLEAR_ON_DESELECT);
    }

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        new BoDemApplet().register(bArray, (short) (bOffset + 1), bArray[bOffset]);
    }

    public void process(APDU apdu) {
        if (selectingApplet()) {
            return;
        }
        byte[] buf = apdu.getBuffer();
        if (buf[ISO7816.OFFSET_CLA] != CLA_NV) {
            ISOException.throwIt(ISO7816.SW_CLA_NOT_SUPPORTED);
        }
        switch (buf[ISO7816.OFFSET_INS]) {
        case INS_NHAP:
            nhap(apdu);
            return;
        case INS_DOC:
            doc(apdu);
            return;
        case INS_GUI_XONG:
            xoaBoDem();
            return;
        case INS_XEM_BO_DEM:
            Util.arrayCopyNonAtomic(tempBuffer, (short) 0, buf, (short) 0, (short) tempBuffer.length);
            apdu.setOutgoingAndSend((short) 0, (short) tempBuffer.length);
            return;
        default:
            ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
    }

    /** Cau a: xoa du lieu, ghi 00 len toan bo tempBuffer. */
    private void xoaBoDem() {
        Util.arrayFillNonAtomic(tempBuffer, (short) 0, (short) tempBuffer.length, (byte) 0x00);
    }

    /** Vi tri ngan nho cua thong tin so P1 trong tempBuffer. */
    private short viTriNgan(byte[] buf) {
        short p1 = (short) (buf[ISO7816.OFFSET_P1] & 0x00FF);
        if (p1 < 1 || p1 > SO_TRUONG) {
            ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        }
        return (short) ((short) (p1 - 1) * NGAN);
    }

    private void nhap(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short ngan = viTriNgan(buf);
        short lc = (short) (buf[ISO7816.OFFSET_LC] & 0x00FF);
        if (lc == 0 || lc >= NGAN) {
            ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        }
        short daNhan = apdu.setIncomingAndReceive();
        while (daNhan < lc) {
            daNhan += apdu.receiveBytes((short) (ISO7816.OFFSET_CDATA + daNhan));
        }
        // xoa noi dung cu cua ngan truoc khi ghi noi dung moi
        Util.arrayFillNonAtomic(tempBuffer, ngan, NGAN, (byte) 0x00);
        tempBuffer[ngan] = (byte) lc;
        Util.arrayCopyNonAtomic(buf, ISO7816.OFFSET_CDATA, tempBuffer, (short) (ngan + 1), lc);
    }

    private void doc(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short ngan = viTriNgan(buf);
        short doDai = tempBuffer[ngan];
        if (doDai == 0) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        }
        Util.arrayCopyNonAtomic(tempBuffer, (short) (ngan + 1), buf, (short) 0, doDai);
        apdu.setOutgoingAndSend((short) 0, doDai);
    }
}
