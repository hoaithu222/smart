package sinhvien.ui;

import java.awt.Color;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.security.PublicKey;
import sinhvien.host.ApduChannel;
import sinhvien.host.AppConfig;
import sinhvien.host.CardCheck;
import sinhvien.host.CardClient;
import sinhvien.host.CardRepository;
import sinhvien.host.LoggingChannel;
import sinhvien.host.PcscChannel;
import sinhvien.host.SimCardChannel;

/**
 * Trạng thái thẻ dùng chung cho mọi màn hình (giống một store):
 * đã cắm chưa, mã SV, thẻ thật hay giả, đã nhập PIN chưa. Đổi gì thì báo cho các màn hình đang nghe.
 *
 * Chuỗi chặn khi cắm thẻ: SELECT -> GET_STATUS -> tra khóa công khai trong CSDL -> AUTH_CARD (RSA).
 */
public class CardSession {

    public static final String PROP = "card";
    /** Câu hướng dẫn dùng chung khi thẻ bị khóa / không hợp lệ. */
    public static final String CONTACT_ADMIN = "Liên hệ phòng Đào tạo / quản trị viên.";

    private final AppConfig cfg;
    private final CardRepository repo;
    private final PcscChannel pcsc;
    private final SimCardChannel sim;
    private final LoggingChannel log;
    public final CardClient client;
    private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);

    private boolean connected;
    private boolean genuine;
    private boolean pinVerified;
    private CardClient.CardStatus status;
    private String dbStatus;
    private CardCheck.Result condition;
    private boolean lockedOnSelect;   // lệnh SELECT lúc cắm trả 6400
    private int connectionSeq;        // tăng mỗi lần cắm thẻ (để hộp thoại cảnh báo chỉ tự bật một lần)

    public CardSession(AppConfig cfg, CardRepository repo) {
        this.cfg = cfg;
        this.repo = repo;
        ApduChannel base;
        if ("jcardsim".equals(cfg.cardMode())) {
            sim = new SimCardChannel(cfg.appletAid(), cfg.simAdminPin(), cfg.simAdminPuk(), cfg.simKdfIter());
            pcsc = null;
            base = sim;
        } else {
            pcsc = new PcscChannel(cfg.protocol(), cfg.readerName());
            sim = null;
            base = pcsc;
        }
        log = new LoggingChannel(base, cfg.logApdu());
        client = new CardClient(log);
    }

    public LoggingChannel log() {
        return log;
    }

    public boolean isSimulator() {
        return sim != null;
    }

    public String modeLabel() {
        return sim != null ? "Giả lập jCardSim" : "PC/SC · " + (cfg.readerName().isEmpty() ? "tự chọn" : cfg.readerName());
    }

    public void addListener(PropertyChangeListener l) {
        pcs.addPropertyChangeListener(PROP, l);
    }

    private void fire() {
        pcs.firePropertyChange(PROP, null, this);
    }

    // ------------------------------------------------------------ cắm / rút

    public synchronized void connect() throws Exception {
        int sw;
        if (sim != null) {
            sw = sim.insert();
        } else {
            PcscChannel.SelectResult r = pcsc.connect(cfg.appletAid());
            sw = r == PcscChannel.SelectResult.OK ? 0x9000 : r == PcscChannel.SelectResult.CARD_LOCKED ? 0x6400 : 0x6A82;
            if (sw == 0x6A82) {
                pcsc.disconnect();
                throw new Task.UserError("Thẻ không có applet thẻ sinh viên (SELECT trả 6A82).\n"
                        + "Kiểm tra JCIDE đã Run và AID trong app.properties trùng Instance AID.");
            }
        }
        connected = true;
        connectionSeq++;
        lockedOnSelect = sw == 0x6400;
        pinVerified = false;
        genuine = false;
        status = null;
        dbStatus = null;
        condition = null;
        refresh();
    }

    /** Chế độ giả lập: bỏ thẻ hiện tại, lấy một thẻ trắng khác (chưa cắm). */
    public synchronized void newBlankSimCard() {
        if (sim == null) {
            throw new IllegalStateException("Chỉ dùng ở chế độ giả lập jCardSim");
        }
        disconnect();
        sim.replaceWithBlankCard();
    }

    public synchronized void disconnect() {
        if (sim != null) {
            sim.remove();
        } else {
            pcsc.disconnect();
        }
        connected = false;
        genuine = false;
        pinVerified = false;
        status = null;
        dbStatus = null;
        condition = null;
        lockedOnSelect = false;
        fire();
    }

    /** Đọc lại trạng thái + xác thực RSA + phân loại tình trạng. Gọi sau mọi thao tác làm đổi thẻ. */
    public synchronized void refresh() throws Exception {
        status = readStatus();   // lỗi đọc thẻ thì giữ nguyên cảnh báo đang hiện
        condition = null;
        genuine = false;
        dbStatus = null;
        if (status.state == 1 && !status.cardId.isEmpty()) {
            dbStatus = repo.cardStatus(status.cardId);
            PublicKey key = repo.activePublicKey(status.cardId);
            genuine = key != null && client.authenticate(key, status.cardId);
        }
        if (!status.pinVerified) {
            pinVerified = false;
        }
        condition = CardCheck.inspect(client, repo, status, genuine);
        fire();
    }

    /** Thẻ khóa vẫn trả GET_STATUS; phòng khi đầu đọc từ chối cả lệnh này sau SELECT 6400 thì vẫn báo "bị khóa". */
    private CardClient.CardStatus readStatus() throws Exception {
        try {
            return client.status();
        } catch (CardClient.CardSwException e) {
            if (!lockedOnSelect) {
                throw e;
            }
            CardClient.CardStatus s = new CardClient.CardStatus();
            s.state = 2;
            s.pinTries = -1;
            s.pukTries = -1;
            s.cardId = "";
            return s;
        }
    }

    /** Tình trạng cần cảnh báo (thẻ khóa / thu hồi / không hợp lệ / khóa PIN), null nếu không có gì. */
    public CardCheck.Result notice() {
        CardCheck.Result c = condition;
        return connected && c != null && c.state.isProblem() ? c : null;
    }

    public int connectionSeq() {
        return connectionSeq;
    }

    /** Làm mới nhưng nuốt lỗi (dùng sau thao tác đã báo lỗi riêng). */
    public void refreshQuietly() {
        try {
            if (connected) {
                refresh();
            }
        } catch (Exception ignored) {
            fire();
        }
    }

    // ------------------------------------------------------------ PIN

    public void verifyPin(String pin) throws Exception {
        try {
            client.verifyPin(pin);
            pinVerified = true;
        } catch (CardClient.CardSwException e) {
            pinVerified = false;
            refreshQuietly();
            throw e;
        }
        refreshQuietly();
    }

    /**
     * Đổi PIN. Nếu thẻ đang ở trạng thái "chưa đổi PIN" (PIN ban đầu/mặc định) thì đây chính là lần kích hoạt:
     * thẻ mở khóa các chức năng, CSDL ghi ngày kích hoạt.
     */
    public void changePin(String oldPin, String newPin) throws Exception {
        boolean first = status != null && status.pinMustChange;
        String id = status == null ? null : status.cardId;
        client.changePin(oldPin, newPin);
        pinVerified = true;
        if (first && id != null && !id.isEmpty()) {
            try {
                repo.markActivated(id);
            } catch (java.sql.SQLException ignored) {
                // sổ CSDL chỉ ghi vết, thẻ đã đổi PIN xong
            }
        }
        refreshQuietly();
    }

    /**
     * Quên PIN: mở khóa bằng PUK và đặt PIN mới. PIN mới do sinh viên tự đặt nên thẻ coi như đã kích hoạt:
     * nếu trước đó thẻ còn cờ "chưa đổi PIN" thì CSDL ghi ngày kích hoạt (giống {@link #changePin}).
     */
    public void unblockPin(String puk, String newPin) throws Exception {
        boolean first = status != null && status.pinMustChange;
        String id = status == null ? null : status.cardId;
        client.unblockPin(puk, newPin);
        markPinLost();
        if (first && id != null && !id.isEmpty()) {
            try {
                repo.markActivated(id);
            } catch (java.sql.SQLException ignored) {
                // sổ CSDL chỉ ghi vết, thẻ đã mở khóa xong
            }
        }
        refreshQuietly();
    }

    /** true: thẻ còn PIN ban đầu, chưa đổi lần đầu - chưa dùng được chức năng nào. */
    public boolean mustChangePin() {
        return connected && status != null && status.state == 1 && status.pinMustChange;
    }

    /** Thẻ báo 6982 (phiên PIN đã mất). */
    public void markPinLost() {
        pinVerified = false;
        fire();
    }

    public boolean isPinVerified() {
        return pinVerified;
    }

    // ------------------------------------------------------------ điều kiện cho từng màn hình

    public void requireConnected() {
        if (!connected) {
            throw new Task.UserError("Chưa kết nối thẻ. Bấm \"Kết nối thẻ\" ở góc trên.");
        }
    }

    /** Thẻ đã phát hành, không khóa, xác thực RSA thành công. */
    public void requireGenuine() {
        requireConnected();
        if (status == null || status.state == 0) {
            throw new Task.UserError("Thẻ trắng – cần phát hành trước (màn \"Phát hành thẻ\").");
        }
        if (status.state == 2) {
            throw new Task.UserError("Thẻ đã bị khóa. " + CONTACT_ADMIN);
        }
        if (conditionIs(CardCheck.State.REVOKED)) {
            throw new Task.UserError("Thẻ cũ của " + status.cardId + " đã bị thu hồi (đã cấp thẻ mới). " + CONTACT_ADMIN);
        }
        if ("LOCKED".equals(dbStatus)) {
            throw new Task.UserError("Thẻ " + status.cardId + " đã bị báo mất / khóa trong CSDL. " + CONTACT_ADMIN);
        }
        if (!genuine) {
            throw new Task.UserError("Không xác thực được thẻ bằng RSA: thẻ giả, hoặc thẻ chưa đăng ký / đã thu hồi trong CSDL. "
                    + CONTACT_ADMIN);
        }
    }

    private boolean conditionIs(CardCheck.State s) {
        return condition != null && condition.state == s;
    }

    // ------------------------------------------------------------ đọc trạng thái

    public boolean isConnected() {
        return connected;
    }

    public boolean isGenuine() {
        return genuine;
    }

    public CardClient.CardStatus status() {
        return status;
    }

    public String cardId() {
        return status == null ? null : status.cardId;
    }

    public String chipText() {
        if (!connected) {
            return "Chưa kết nối thẻ";
        }
        if (status == null) {
            return "Đang đọc thẻ…";
        }
        if (status.state == 0) {
            return "Thẻ trắng – chưa phát hành";
        }
        if (status.state == 2) {
            return status.cardId + " · Thẻ bị khóa";
        }
        if (conditionIs(CardCheck.State.REVOKED)) {
            return status.cardId + " · Thẻ cũ đã thu hồi";
        }
        if ("LOCKED".equals(dbStatus)) {
            return status.cardId + " · Đã báo mất";
        }
        if (conditionIs(CardCheck.State.PIN_BLOCKED)) {
            return status.cardId + " · PIN bị khóa";
        }
        if (!genuine) {
            return status.cardId + " · Không xác thực được";
        }
        if (status.pinMustChange) {
            return status.cardId + " · Thẻ thật · Chưa đổi PIN lần đầu";
        }
        return status.cardId + " · Thẻ thật" + (pinVerified ? " · Đã nhập PIN" : "");
    }

    public Color chipColor() {
        if (!connected || status == null) {
            return Theme.muted();
        }
        if (status.state == 0 || conditionIs(CardCheck.State.PIN_BLOCKED)) {
            return Theme.WARNING;
        }
        if (status.state == 2 || "LOCKED".equals(dbStatus) || !genuine) {
            return Theme.DANGER;
        }
        return status.pinMustChange ? Theme.WARNING : Theme.SUCCESS;
    }
}
