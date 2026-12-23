package bai4_MayChu;

import javacard.framework.*;

/**
 * Bai 4 - Applet MAY CHU: giu danh sach diem danh cua nhan vien va
 * cung cap phuong thuc xemLuong(maNV) cho applet khach qua giao dien chia se.
 *
 *   80 01 00 00 00   in danh sach diem danh, moi nhan vien 3 byte:
 *                    [ma NV][so ngay cong][muc luong - trieu dong]
 */
public class MayChuApplet extends Applet implements LuongInterface {

    private static final byte CLA_NV = (byte) 0x80;
    private static final byte INS_IN_DANH_SACH = (byte) 0x01;

    private static final short MOT_DONG = (short) 3;
    private static final short COT_LUONG = (short) 2;

    private byte[] danhSach;

    private MayChuApplet() {
        // ma NV | so ngay cong | muc luong. Ma 54 = hai so cuoi cua CT070254
        danhSach = new byte[] {
            (byte) 0x01, (byte) 22, (byte) 10,
            (byte) 0x02, (byte) 20, (byte) 12,
            (byte) 0x03, (byte) 24, (byte) 15,
            (byte) 0x54, (byte) 26, (byte) 20
        };
    }

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        new MayChuApplet().register(bArray, (short) (bOffset + 1), bArray[bOffset]);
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
        case INS_IN_DANH_SACH:
            apdu.setOutgoing();
            apdu.setOutgoingLength((short) danhSach.length);
            apdu.sendBytesLong(danhSach, (short) 0, (short) danhSach.length);
            return;
        default:
            ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
    }

    /** JCRE goi ham nay khi applet khach xin doi tuong chia se. */
    public Shareable getShareableInterfaceObject(AID clientAID, byte parameter) {
        if (parameter != (byte) 0x00) {
            return null;
        }
        return this;
    }

    public byte xemLuong(byte maNV) {
        for (short i = 0; i < (short) danhSach.length; i += MOT_DONG) {
            if (danhSach[i] == maNV) {
                return danhSach[(short) (i + COT_LUONG)];
            }
        }
        return KHONG_TON_TAI;
    }
}
