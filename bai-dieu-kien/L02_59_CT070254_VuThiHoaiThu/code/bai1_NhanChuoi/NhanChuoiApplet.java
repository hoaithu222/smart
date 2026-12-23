package bai1_NhanChuoi;

import javacard.framework.*;

/**
 * Bai 1: nhan chuoi "maNV|hoTen|phongBan|ngayVaoLam" tu may chu, gui tra lai dung chuoi do.
 *
 *   80 01 00 00 Lc <chuoi> 00   nhan chuoi va gui tra lai nguyen chuoi
 *   80 02 P1 00 00              gui rieng mot thong tin
 *                               P1 = 1 ma NV, 2 ho ten, 3 phong ban, 4 ngay vao lam
 *
 * Loi: 67 00 sai do dai, 6A 80 khong du 4 thong tin, 69 85 chua nhan chuoi, 6A 86 sai P1.
 */
public class NhanChuoiApplet extends Applet {

    private static final byte CLA_NV = (byte) 0x80;
    private static final byte INS_GUI_LAI = (byte) 0x01;
    private static final byte INS_LAY_RIENG = (byte) 0x02;

    private static final short TOI_DA = (short) 120;
    private static final short SO_TRUONG = (short) 4;
    private static final byte DAU_CACH = (byte) '|';

    // chuoi vua nhan, nam trong RAM: byte 0 = do dai, tu byte 1 = noi dung
    private byte[] chuoi;

    private NhanChuoiApplet() {
        chuoi = JCSystem.makeTransientByteArray((short) (TOI_DA + 1), JCSystem.CLEAR_ON_DESELECT);
    }

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        new NhanChuoiApplet().register(bArray, (short) (bOffset + 1), bArray[bOffset]);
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
        case INS_GUI_LAI:
            nhanVaGuiLai(apdu);
            return;
        case INS_LAY_RIENG:
            layRieng(apdu);
            return;
        default:
            ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
    }

    private void nhanVaGuiLai(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short lc = (short) (buf[ISO7816.OFFSET_LC] & 0x00FF);
        if (lc == 0 || lc > TOI_DA) {
            ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        }
        short daNhan = apdu.setIncomingAndReceive();
        while (daNhan < lc) {
            daNhan += apdu.receiveBytes((short) (ISO7816.OFFSET_CDATA + daNhan));
        }
        kiemTraChuoi(buf, ISO7816.OFFSET_CDATA, lc);

        // luu vao RAM roi gui tra lai dung chuoi vua nhan
        chuoi[0] = (byte) lc;
        Util.arrayCopyNonAtomic(buf, ISO7816.OFFSET_CDATA, chuoi, (short) 1, lc);
        apdu.setOutgoing();
        apdu.setOutgoingLength(lc);
        apdu.sendBytesLong(chuoi, (short) 1, lc);
    }

    /** Chuoi hop le: dung 4 thong tin cach nhau bang '|', khong thong tin nao rong. */
    private void kiemTraChuoi(byte[] b, short dau, short doDai) {
        short soTruong = 1;
        short doDaiTruong = 0;
        for (short i = 0; i < doDai; i++) {
            if (b[(short) (dau + i)] != DAU_CACH) {
                doDaiTruong++;
                continue;
            }
            if (doDaiTruong == 0) {
                ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            }
            soTruong++;
            doDaiTruong = 0;
        }
        if (soTruong != SO_TRUONG || doDaiTruong == 0) {
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
    }

    private void layRieng(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short truong = (short) (buf[ISO7816.OFFSET_P1] & 0x00FF);
        if (truong < 1 || truong > SO_TRUONG) {
            ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        }
        short het = (short) (chuoi[0] + 1);
        if (het == 1) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        }
        // bo qua (truong - 1) dau '|' de toi dau thong tin can lay
        short dau = 1;
        for (short thu = 1; thu < truong; dau++) {
            if (chuoi[dau] == DAU_CACH) {
                thu++;
            }
        }
        short cuoi = dau;
        while (cuoi < het && chuoi[cuoi] != DAU_CACH) {
            cuoi++;
        }
        short doDai = (short) (cuoi - dau);
        Util.arrayCopyNonAtomic(chuoi, dau, buf, (short) 0, doDai);
        apdu.setOutgoingAndSend((short) 0, doDai);
    }
}
