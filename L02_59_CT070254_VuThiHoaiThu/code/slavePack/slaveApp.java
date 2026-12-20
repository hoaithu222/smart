package slavePack;

import javacard.framework.*;
import masterPack.masterInterface;

/**
 * Applet khach: lay mang cua applet chu qua bo dem APDU.
 */
public class slaveApp extends Applet {

    final static byte[] serverAID = new byte[] {
        0x11, 0x22, 0x33, 0x44, 0x55, 0x05, 0x00, 0x00
    };

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        new slaveApp().register(bArray, (short) (bOffset + 1), bArray[bOffset]);
    }

    public void process(APDU apdu) {
        if (selectingApplet()) {
            return;
        }

        byte[] buf = apdu.getBuffer();
        switch (buf[ISO7816.OFFSET_INS]) {
        case (byte) 0x00:
            AID masterAID = JCSystem.lookupAID(serverAID, (short) 0, (byte) serverAID.length);
            if (masterAID == null) {
                ISOException.throwIt(ISO7816.SW_FILE_NOT_FOUND);
            }
            masterInterface sio = (masterInterface) (JCSystem.getAppletShareableInterfaceObject(masterAID, (byte) 0x00));
            if (sio == null) {
                ISOException.throwIt(ISO7816.SW_CONDITIONS_NOT_SATISFIED);
            }
            short len = sio.getArray(buf);
            apdu.setOutgoingAndSend((short) 0, len);
            break;
        default:
            ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
    }
}
