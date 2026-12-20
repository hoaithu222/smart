package bai1_APDU;

import javacard.framework.*;

/**
 * Bai 3: dien tich hinh vuong, hinh chu nhat (ket qua 2 byte, khong dau).
 * 00 01 canh 00 02: hinh vuong    00 02 dai rong 02: hinh chu nhat
 */
public class Applet3 extends Applet {

    private static final byte INS_HINH_VUONG = (byte) 0x01;
    private static final byte INS_HINH_CHU_NHAT = (byte) 0x02;

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        new Applet3().register(bArray, (short) (bOffset + 1), bArray[bOffset]);
    }

    public void process(APDU apdu) {
        if (selectingApplet()) {
            return;
        }
        byte[] buf = apdu.getBuffer();
        // & 0x00FF: byte cua Java co dau, phai bo dau truoc khi tinh
        short a = (short) (buf[ISO7816.OFFSET_P1] & 0x00FF);
        short b = (short) (buf[ISO7816.OFFSET_P2] & 0x00FF);
        short dienTich = 0;
        switch (buf[ISO7816.OFFSET_INS]) {
        case INS_HINH_VUONG:
            dienTich = (short) (a * a);
            break;
        case INS_HINH_CHU_NHAT:
            dienTich = (short) (a * b);
            break;
        default:
            ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
        Util.setShort(buf, (short) 0, dienTich);
        apdu.setOutgoingAndSend((short) 0, (short) 2);
    }
}
