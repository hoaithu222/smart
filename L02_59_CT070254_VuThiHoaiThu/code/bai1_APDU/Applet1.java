package bai1_APDU;

import javacard.framework.*;

/**
 * Bai 1: in ra chu "Xin chao, KMA".
 * 00 00 00 00 0D
 */
public class Applet1 extends Applet {

    private static final byte INS_CHAO = (byte) 0x00;

    private static final byte[] LOI_CHAO = {
        'X', 'i', 'n', ' ', 'c', 'h', 'a', 'o', ',', ' ', 'K', 'M', 'A'
    };

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        new Applet1().register(bArray, (short) (bOffset + 1), bArray[bOffset]);
    }

    public void process(APDU apdu) {
        if (selectingApplet()) {
            return;
        }
        byte[] buf = apdu.getBuffer();
        switch (buf[ISO7816.OFFSET_INS]) {
        case INS_CHAO:
            apdu.setOutgoing();
            apdu.setOutgoingLength((short) LOI_CHAO.length);
            apdu.sendBytesLong(LOI_CHAO, (short) 0, (short) LOI_CHAO.length);
            return;
        default:
            ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
    }
}
