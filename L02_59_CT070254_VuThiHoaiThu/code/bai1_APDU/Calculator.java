package bai1_APDU;

import javacard.framework.*;

/**
 * May tinh bo tui: P1 = a, P2 = b (0..255).
 * 00 01 cong, 00 02 tru, 00 03 nhan, 00 04 chia (byte 1 thuong, byte 2 du).
 */
public class Calculator extends Applet {

    private static final byte INS_CONG = (byte) 0x01;
    private static final byte INS_TRU = (byte) 0x02;
    private static final byte INS_NHAN = (byte) 0x03;
    private static final byte INS_CHIA = (byte) 0x04;

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        new Calculator().register(bArray, (short) (bOffset + 1), bArray[bOffset]);
    }

    public void process(APDU apdu) {
        if (selectingApplet()) {
            return;
        }
        byte[] buf = apdu.getBuffer();
        short a = (short) (buf[ISO7816.OFFSET_P1] & 0x00FF);
        short b = (short) (buf[ISO7816.OFFSET_P2] & 0x00FF);
        short ketQua = 0;
        switch (buf[ISO7816.OFFSET_INS]) {
        case INS_CONG:
            ketQua = (short) (a + b);
            break;
        case INS_TRU:
            ketQua = (short) (a - b);
            break;
        case INS_NHAN:
            ketQua = (short) (a * b);
            break;
        case INS_CHIA:
            if (b == 0) {
                ISOException.throwIt(ISO7816.SW_INCORRECT_P1P2);
            }
            ketQua = (short) ((short) ((short) (a / b) << 8) | (short) (a % b));
            break;
        default:
            ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
        Util.setShort(buf, (short) 0, ketQua);
        apdu.setOutgoingAndSend((short) 0, (short) 2);
    }
}
