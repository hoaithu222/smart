package sinhvien.host;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Hàng đợi cấp thẻ nhiều sinh viên. Đầu đọc mỗi lúc chỉ có một thẻ và chỉ thẻ trắng mới cấp được, nên mỗi sinh viên
 * đi qua: chờ thẻ trắng → đang cấp → chờ rút thẻ → người kế tiếp. Lớp này chỉ giữ trạng thái (không gửi APDU, không
 * có giao diện) để kiểm thử được mọi nhánh. Gọi từ một luồng duy nhất.
 */
public final class IssueQueue {

    public enum ItemState {
        PENDING("Chờ cấp"), ISSUING("Đang cấp"), DONE("Đã cấp"), FAILED("Lỗi"), SKIPPED("Bỏ qua"), CANCELLED("Đã hủy");

        public final String label;

        ItemState(String label) {
            this.label = label;
        }
    }

    public enum Phase { WAIT_BLANK, ISSUING, WAIT_REMOVE, FINISHED, CANCELLED }

    public static final class Item {
        public final String maSv, hoTen, lop;
        /** Trạng thái thẻ trong CSDL lúc lập hàng đợi (ACTIVE / LOCKED / REVOKED / null). */
        public final String existingCard;
        /** Quản trị đã đồng ý cấp lại (thẻ cũ sẽ bị thu hồi). */
        public boolean reissueApproved;
        private ItemState state = ItemState.PENDING;
        private String note = "";
        private long time;          // mili giây, lúc có kết quả
        private boolean needsConsent;

        public Item(String maSv, String hoTen, String lop, String existingCard) {
            this.maSv = maSv;
            this.hoTen = hoTen;
            this.lop = lop;
            this.existingCard = existingCard;
        }

        public ItemState state() {
            return state;
        }

        public String note() {
            return note;
        }

        public long time() {
            return time;
        }

        private void set(ItemState s, String n) {
            state = s;
            note = n == null ? "" : n;
            time = System.currentTimeMillis();
        }
    }

    private static final String NO_CONSENT = "Đang có thẻ, không chọn cấp lại";

    private final List<Item> items = new ArrayList<Item>();
    private Phase phase = Phase.WAIT_BLANK;
    private int current = -1;
    private boolean paused;
    private boolean cancelRequested;

    /** Mỗi mã sinh viên chỉ vào hàng đợi một lần. Người đang có thẻ mà không được đồng ý cấp lại thì bỏ qua ngay. */
    public IssueQueue(List<Item> source) {
        Map<String, Item> unique = new LinkedHashMap<String, Item>();
        for (Item i : source) {
            String key = i.maSv.toUpperCase(java.util.Locale.ROOT);
            if (!unique.containsKey(key)) {
                unique.put(key, i);
            }
        }
        for (Item i : unique.values()) {
            if (CardIssuer.hasCard(i.existingCard) && !i.reissueApproved) {
                i.set(ItemState.SKIPPED, NO_CONSENT);
                i.needsConsent = true;
            }
            items.add(i);
        }
        advance();
    }

    // ------------------------------------------------------------ đọc

    public List<Item> items() {
        return Collections.unmodifiableList(items);
    }

    public Phase phase() {
        return phase;
    }

    public boolean isPaused() {
        return paused;
    }

    /** Sinh viên đang tới lượt, null nếu hàng đợi đã xong / đã hủy. */
    public Item current() {
        return current < 0 ? null : items.get(current);
    }

    public int currentIndex() {
        return current;
    }

    public int count(ItemState s) {
        int n = 0;
        for (Item i : items) {
            if (i.state == s) {
                n++;
            }
        }
        return n;
    }

    public boolean isOver() {
        return phase == Phase.FINISHED || phase == Phase.CANCELLED;
    }

    // ------------------------------------------------------------ trước khi cấp

    /** Hồ sơ không ghi được lên thẻ: đánh dấu lỗi ngay, không tốn thẻ trắng. */
    public void markInvalid(String maSv, String why) {
        requirePhase(Phase.WAIT_BLANK, Phase.FINISHED);
        for (Item i : items) {
            if (i.maSv.equals(maSv) && i.state == ItemState.PENDING) {
                i.set(ItemState.FAILED, why);
            }
        }
        advance();
    }

    // ------------------------------------------------------------ cấp

    /** Bắt đầu cấp cho người đang tới lượt (kể cả thử lại người vừa lỗi). */
    public Item begin() {
        requirePhase(Phase.WAIT_BLANK);
        if (paused) {
            throw new IllegalStateException("Hàng đợi đang tạm dừng");
        }
        Item i = current();
        i.set(ItemState.ISSUING, "");
        phase = Phase.ISSUING;
        return i;
    }

    public void succeeded(String note) {
        requirePhase(Phase.ISSUING);
        current().set(ItemState.DONE, note);
        if (cancelRequested) {
            cancelNow();
        } else if (nextPending() < 0) {
            current = -1;
            phase = Phase.FINISHED;
        } else {
            phase = Phase.WAIT_REMOVE;
        }
    }

    /** Chưa đụng gì tới thẻ vì lý do không phải của sinh viên này (thẻ không trắng, mất kết nối, sai PIN quản trị). */
    public void notStarted(String note) {
        requirePhase(Phase.ISSUING);
        current().set(ItemState.PENDING, note);
        phase = Phase.WAIT_BLANK;
        applyCancel();
    }

    /** Cấp lỗi. removeCard: thẻ đã bị ghi dở, phải rút ra trước khi làm tiếp. Người này vẫn đang tới lượt. */
    public void failed(String note, boolean removeCard) {
        requirePhase(Phase.ISSUING);
        current().set(ItemState.FAILED, note);
        phase = removeCard ? Phase.WAIT_REMOVE : Phase.WAIT_BLANK;
        applyCancel();
    }

    /** Hồ sơ không cấp được (mất hồ sơ, dữ liệu sai): ghi lỗi và sang người kế, thẻ trắng giữ nguyên. */
    public void rejected(String note) {
        requirePhase(Phase.ISSUING);
        current().set(ItemState.FAILED, note);
        moveOn();
    }

    /** Phát hiện lúc cấp là sinh viên đã có thẻ mà chưa được đồng ý cấp lại. */
    public void skippedNoConsent() {
        requirePhase(Phase.ISSUING);
        current().set(ItemState.SKIPPED, NO_CONSENT);
        current().needsConsent = true;
        moveOn();
    }

    /** Quản trị xác nhận đã rút thẻ. */
    public void cardRemoved() {
        requirePhase(Phase.WAIT_REMOVE);
        if (current().state == ItemState.DONE) {
            advance();
        } else {
            phase = Phase.WAIT_BLANK;   // thử lại đúng người này với thẻ trắng khác
        }
    }

    // ------------------------------------------------------------ điều khiển

    public void skip() {
        requirePhase(Phase.WAIT_BLANK);
        Item i = current();
        i.set(ItemState.SKIPPED, i.note.isEmpty() ? "Quản trị bỏ qua" : "Bỏ qua sau lỗi: " + i.note);
        advance();
    }

    public void pause() {
        if (!isOver()) {
            paused = true;
        }
    }

    public void resume() {
        paused = false;
    }

    /** Hủy phần còn lại; thẻ đã cấp giữ nguyên. Đang cấp dở thì chờ lệnh hiện tại xong rồi mới hủy. */
    public void cancel() {
        if (isOver()) {
            return;
        }
        if (phase == Phase.ISSUING) {
            cancelRequested = true;
        } else {
            cancelNow();
        }
    }

    /** Có mục lỗi / bỏ qua nào cho làm lại không (người không được đồng ý cấp lại thì không). */
    public boolean canRetry() {
        if (phase != Phase.FINISHED && phase != Phase.WAIT_BLANK) {
            return false;
        }
        for (int k = 0; k < items.size(); k++) {
            if (k != current && retryable(items.get(k))) {
                return true;
            }
        }
        return false;
    }

    public void retryUnfinished() {
        requirePhase(Phase.FINISHED, Phase.WAIT_BLANK);
        for (Item i : items) {
            if (retryable(i)) {
                i.set(ItemState.PENDING, "");
            }
        }
        advance();
    }

    private static boolean retryable(Item i) {
        return (i.state == ItemState.FAILED || i.state == ItemState.SKIPPED) && !i.needsConsent;
    }

    // ------------------------------------------------------------ nội bộ

    private void moveOn() {
        if (cancelRequested) {
            cancelNow();
        } else {
            advance();
        }
    }

    private void applyCancel() {
        if (cancelRequested) {
            cancelNow();
        }
    }

    private void cancelNow() {
        for (Item i : items) {
            if (i.state == ItemState.PENDING) {
                i.set(ItemState.CANCELLED, i.note);
            }
        }
        cancelRequested = false;
        paused = false;
        current = -1;
        phase = Phase.CANCELLED;
    }

    private int nextPending() {
        for (int k = 0; k < items.size(); k++) {
            if (items.get(k).state == ItemState.PENDING) {
                return k;
            }
        }
        return -1;
    }

    private void advance() {
        current = nextPending();
        if (current < 0) {
            phase = Phase.FINISHED;
            paused = false;
        } else {
            phase = Phase.WAIT_BLANK;
        }
    }

    private void requirePhase(Phase... allowed) {
        for (Phase p : allowed) {
            if (p == phase) {
                return;
            }
        }
        throw new IllegalStateException("Không làm được ở bước " + phase);
    }
}
