package bai4_InstallMethod;

import javacard.framework.*;

/**
 * Muc 4.4: doc tham so cai dat (ID sinh vien 4 byte, so mon thi 1 byte).
 * 00 00 01 02: in ID sinh vien va so mon thi
 */
public class Applet2 extends Applet {

    final static byte SV_ID_LENGTH = (byte) 0x04;

    private byte[] sinhVien;
    private byte soLuongMonThi;

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        new Applet2(bArray, bOffset, bLength);
    }

    private Applet2(byte[] bArray, short bOffset, byte bLength) {
        short dau = bOffset; // nho vi tri byte Li de register o cuoi
        // kiem tra du lieu den
        byte iLen = bArray[bOffset]; // do dai AID
        bOffset = (short) (bOffset + iLen + 1);
        byte cLen = bArray[bOffset]; // do dai thong tin dieu khien
        bOffset = (short) (bOffset + cLen + 1);
        byte aLen = bArray[bOffset]; // do dai du lieu Applet
        bOffset = (short) (bOffset + 1);
        // doc du lieu Applet
        if (aLen != 0) {
            if (aLen < (byte) (SV_ID_LENGTH + 1)) {
                ISOException.throwIt(ISO7816.SW_WRONG_DATA);
            }
            // gan ID cua sinh vien
            sinhVien = new byte[SV_ID_LENGTH];
            Util.arrayCopy(bArray, bOffset, sinhVien, (short) 0, SV_ID_LENGTH);
            bOffset = (short) (bOffset + SV_ID_LENGTH);
            // gan so mon thi
            soLuongMonThi = bArray[bOffset];
        } else {
            sinhVien = new byte[] {'S', 'V', '0', '1'};
            soLuongMonThi = (byte) 0x08;
        }

        if (iLen == 0) {
            // dang ky Applet voi JCRE su dung AID mac dinh
            register();
        } else {
            // dang ky Applet voi AID duoc chi dinh trong tham so cai dat
            register(bArray, (short) (dau + 1), iLen);
        }
    }

    public void process(APDU apdu) {
        if (selectingApplet()) {
            return;
        }
        byte[] buf = apdu.getBuffer();
        switch (buf[ISO7816.OFFSET_INS]) {
        case (byte) 0x00:
            // in ra ID cua sinh vien va so luong mon thi
            apdu.setOutgoing();
            apdu.setOutgoingLength((short) 5);
            apdu.sendBytesLong(sinhVien, (short) 0, SV_ID_LENGTH);
            buf[0] = soLuongMonThi;
            apdu.sendBytes((short) 0, (short) 1);
            break;
        default:
            ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
    }
}
