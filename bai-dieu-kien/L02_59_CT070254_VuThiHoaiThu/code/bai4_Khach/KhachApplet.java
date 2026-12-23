package bai4_Khach;

import javacard.framework.*;
import bai4_MayChu.LuongInterface;

/**
 * Bai 4 - Applet KHACH: in muc luong cua nhan vien co ma nhap qua P1,
 * bang cach goi xemLuong() cua applet may chu.
 *
 *   CLA = 80, INS = 10, P1 = ma nhan vien, P2 = 00, Le = 01
 *   80 10 54 00 01   -> 14 90 00  (nhan vien 54, luong 14h = 20 trieu dong)
 *
 * Loi: 6A 83 ma nhan vien khong ton tai, 6A 86 P2 khac 00,
 *      6A 82 chua cai applet may chu, 69 85 may chu tu choi chia se.
 */
public class KhachApplet extends Applet {

    private static final byte CLA_NV = (byte) 0x80;
    private static final byte INS_XEM_LUONG = (byte) 0x10;

    // AID cua applet may chu: phai trung voi AID dat trong JCIDE
    private static final byte[] AID_MAY_CHU = {
        0x11, 0x22, 0x33, 0x44, 0x55, 0x04, 0x00, 0x00
    };

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        new KhachApplet().register(bArray, (short) (bOffset + 1), bArray[bOffset]);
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
        case INS_XEM_LUONG:
            inLuong(apdu);
            return;
        default:
            ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
    }

    private void inLuong(APDU apdu) {
        byte[] buf = apdu.getBuffer();
        if (buf[ISO7816.OFFSET_P2] != (byte) 0x00) {
            ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
        }
        byte maNV = buf[ISO7816.OFFSET_P1];
        byte luong = layMayChu().xemLuong(maNV);
        if (luong == LuongInterface.KHONG_TON_TAI) {
            ISOException.throwIt(ISO7816.SW_RECORD_NOT_FOUND);
        }
        buf[0] = luong;
        apdu.setOutgoingAndSend((short) 0, (short) 1);
    }

    /** Xin doi tuong chia se cua applet may chu. */
    private LuongInterface layMayChu() {
        AID aid = JCSystem.lookupAID(AID_MAY_CHU, (short) 0, (byte) AID_MAY_CHU.length);
        if (aid == null) {
            ISOException.throwIt(ISO7816.SW_FILE_NOT_FOUND);
        }
        LuongInterface mayChu = (LuongInterface)
                JCSystem.getAppletShareableInterfaceObject(aid, (byte) 0x00);
        if (mayChu == null) {
            ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
        }
        return mayChu;
    }
}
