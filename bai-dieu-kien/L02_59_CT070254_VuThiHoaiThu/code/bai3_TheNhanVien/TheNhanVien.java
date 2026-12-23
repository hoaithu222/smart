package bai3_TheNhanVien;

import javacard.framework.*;

/**
 * Bai 3: luu thong tin nhan vien, in ra theo menu.
 *
 * Tham so cai dat mac dinh:
 *   AID cua Applet:   'E','M','P','C','A','R','D','0','1' = 45 4D 50 43 41 52 44 30 31
 *   ID cua nhan vien: "CT070254"                          = 43 54 30 37 30 32 35 34
 *   (bo trong tham so cai dat thi applet tu dung ID mac dinh CT070254)
 *
 *   80 01 00 00 Lc <maNV|hoTen|phongBan|ngayVaoLam>   nhap thong tin
 *   80 02 P1 00 00                                    in thong tin, P1 la muc trong menu:
 *        P1 = 1: in ma nhan vien      P1 = 2: in ho ten
 *        P1 = 3: in phong ban         P1 = 4: in toan bo thong tin
 *
 * Loi: 67 00 sai do dai, 6A 80 sai dinh dang, 69 85 chua nhap, 6A 86 sai muc menu.
 */
public class TheNhanVien extends Applet {

    private static final byte CLA_NV = (byte) 0x80;
    private static final byte INS_NHAP = (byte) 0x01;
    private static final byte INS_IN = (byte) 0x02;

    private static final short MA_NV_TOI_DA = (short) 16;
    private static final short HO_TEN_TOI_DA = (short) 48;
    private static final short PHONG_BAN_TOI_DA = (short) 32;
    private static final short NGAY_TOI_DA = (short) 10;
    private static final short CHUOI_TOI_DA = (short) (MA_NV_TOI_DA + HO_TEN_TOI_DA
            + PHONG_BAN_TOI_DA + NGAY_TOI_DA + 3);

    private static final short SO_TRUONG = (short) 4;
    private static final byte DAU_CACH = (byte) '|';

    private static final byte[] ID_MAC_DINH = {
        'C', 'T', '0', '7', '0', '2', '5', '4'
    };

    // Du lieu ben (EEPROM), con nguyen khi rut the. Moi mang: byte 0 = do dai, tu byte 1 = noi dung
    private byte[] maNV;
    private byte[] hoTen;
    private byte[] phongBan;
    private byte[] ngayVaoLam;

    // Mang tam (RAM): moc[i] = vi tri bat dau thong tin thu i, moc[4] = vi tri sau chuoi + 1
    private short[] moc;

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        new TheNhanVien(bArray, bOffset, bLength);
    }

    private TheNhanVien(byte[] bArray, short bOffset, byte bLength) {
        maNV = new byte[(short) (MA_NV_TOI_DA + 1)];
        hoTen = new byte[(short) (HO_TEN_TOI_DA + 1)];
        phongBan = new byte[(short) (PHONG_BAN_TOI_DA + 1)];
        ngayVaoLam = new byte[(short) (NGAY_TOI_DA + 1)];
        moc = JCSystem.makeTransientShortArray((short) (SO_TRUONG + 1), JCSystem.CLEAR_ON_DESELECT);

        // bArray = [Li][AID] [Lc][thong tin dieu khien] [La][du lieu applet]
        short iLen = (short) (bArray[bOffset] & 0x00FF);
        short p = (short) (bOffset + iLen + 1);
        p = (short) (p + (bArray[p] & 0x00FF) + 1);
        short aLen = (short) (bArray[p] & 0x00FF);
        p++;

        if (aLen == 0) {
            ghi(ID_MAC_DINH, (short) 0, (short) ID_MAC_DINH.length, maNV);
        } else {
            if (aLen > MA_NV_TOI_DA) {
                ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            }
            ghi(bArray, p, aLen, maNV);
        }

        if (iLen == 0) {
            register();     // dung AID mac dinh trong CAP: EMPCARD01
        } else {
            register(bArray, (short) (bOffset + 1), (byte) iLen);
        }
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
        case INS_IN:
            in(apdu);
            return;
        default:
            ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
    }

    private void nhap(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short lc = (short) (buf[ISO7816.OFFSET_LC] & 0x00FF);
        if (lc == 0 || lc > CHUOI_TOI_DA) {
            ISOException.throwIt(ISO7816.SW_WRONG_LENGTH);
        }
        short daNhan = apdu.setIncomingAndReceive();
        while (daNhan < lc) {
            daNhan += apdu.receiveBytes((short) (ISO7816.OFFSET_CDATA + daNhan));
        }

        tachTruong(buf, lc);
        kiemTraDoDai((short) 0, MA_NV_TOI_DA);
        kiemTraDoDai((short) 1, HO_TEN_TOI_DA);
        kiemTraDoDai((short) 2, PHONG_BAN_TOI_DA);
        kiemTraDoDai((short) 3, NGAY_TOI_DA);

        // ca 4 thong tin cung doi, hoac khong doi gi neu mat dien giua chung
        JCSystem.beginTransaction();
        ghi(buf, moc[0], doDaiTruong((short) 0), maNV);
        ghi(buf, moc[1], doDaiTruong((short) 1), hoTen);
        ghi(buf, moc[2], doDaiTruong((short) 2), phongBan);
        ghi(buf, moc[3], doDaiTruong((short) 3), ngayVaoLam);
        JCSystem.commitTransaction();
    }

    /** Tim vi tri 4 thong tin trong chuoi vua nhan. */
    private void tachTruong(byte[] buf, short lc) {
        short het = (short) (ISO7816.OFFSET_CDATA + lc);
        short so = 1;
        moc[0] = ISO7816.OFFSET_CDATA;
        for (short i = ISO7816.OFFSET_CDATA; i < het; i++) {
            if (buf[i] == DAU_CACH) {
                if (so == SO_TRUONG) {
                    ISOException.throwIt(ISO7816.SW_WRONG_DATA);
                }
                moc[so] = (short) (i + 1);
                so++;
            }
        }
        if (so != SO_TRUONG) {
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
        moc[SO_TRUONG] = (short) (het + 1);
    }

    private short doDaiTruong(short i) {
        return (short) (moc[(short) (i + 1)] - moc[i] - 1);
    }

    private void kiemTraDoDai(short i, short toiDa) {
        short n = doDaiTruong(i);
        if (n < 1 || n > toiDa) {
            ISOException.throwIt(ISO7816.SW_WRONG_DATA);
        }
    }

    private void ghi(byte[] nguon, short dau, short doDai, byte[] dich) {
        Util.arrayCopy(nguon, dau, dich, (short) 1, doDai);
        dich[0] = (byte) doDai;
    }

    /** Menu in thong tin, muc menu nam o P1. */
    private void in(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        short n = 0;
        switch (buf[ISO7816.OFFSET_P1]) {
        case 1:     // in ma nhan vien
            n = chep(maNV, buf, n);
            break;
        case 2:     // in ho ten
            n = chep(hoTen, buf, n);
            break;
        case 3:     // in phong ban
            n = chep(phongBan, buf, n);
            break;
        case 4:     // in toan bo thong tin
            n = chep(maNV, buf, n);
            buf[n++] = DAU_CACH;
            n = chep(hoTen, buf, n);
            buf[n++] = DAU_CACH;
            n = chep(phongBan, buf, n);
            buf[n++] = DAU_CACH;
            n = chep(ngayVaoLam, buf, n);
            break;
        default:
            ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        }
        apdu.setOutgoingAndSend((short) 0, n);
    }

    /** Chep noi dung mot thong tin vao buf tai vi tri n, tra ve vi tri ke tiep. */
    private short chep(byte[] truong, byte[] buf, short n) {
        if (truong[0] == 0) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        }
        return Util.arrayCopyNonAtomic(truong, (short) 1, buf, n, truong[0]);
    }
}
