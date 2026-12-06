package sinhvien.host;

import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import javax.smartcardio.CardException;

/**
 * Phân loại tình trạng thẻ đang cắm (dùng cho header + hộp thoại "thẻ bị khóa").
 * Hai nguồn: byte trạng thái trên chip (GET_STATUS) và bảng the trong CSDL.
 * Thẻ cũ / thẻ giả được phân biệt bằng khóa RSA: chỉ coi là "đúng thẻ của dòng CSDL đó" khi thẻ ký được challenge
 * bằng khóa lưu ở dòng đó.
 */
public final class CardCheck {

    public enum State {
        /** Thẻ dùng được. */
        OK,
        /** Thẻ trắng, chưa phát hành (không phải lỗi). */
        BLANK,
        /** Chip ở trạng thái khóa: quản trị gửi SET_LOCK hoặc nhập sai PUK quá 5 lần. SELECT trả 6400. */
        LOCKED_ON_CARD,
        /** Chip còn hoạt động nhưng CSDL ghi LOCKED (báo mất). */
        LOCKED_IN_DB,
        /** Thẻ cũ đã thu hồi vì sinh viên được cấp thẻ mới. */
        REVOKED,
        /** CSDL không có dòng thẻ nào cho mã này. */
        NOT_REGISTERED,
        /** CSDL có thẻ của mã này nhưng thẻ đang cắm không ký được bằng khóa đã đăng ký. */
        NOT_GENUINE,
        /** Sai PIN 3 lần. Thẻ chưa bị khóa, còn mở được bằng PUK. */
        PIN_BLOCKED;

        /** Có cần cảnh báo trên header không. */
        public boolean isProblem() {
            return this != OK && this != BLANK;
        }
    }

    public static final class Result {
        public State state;
        public String cardId = "";
        public String hoTen;          // null nếu CSDL không có hồ sơ
        public String lop;
        public String dbStatus;       // trạng thái dòng thẻ MỚI NHẤT của mã này, null nếu chưa có
        public String dbReason;       // lý do khóa của dòng đó
        public int pinTries = -1;     // -1: không đọc được
        public int pukTries = -1;
    }

    private CardCheck() {
    }

    /**
     * Quy tắc phân loại (không gửi lệnh nào, dễ kiểm thử).
     *
     * @param cardState     byte trạng thái trên thẻ: 0 trắng, 1 hoạt động, 2 khóa
     * @param pinTries      số lượt PIN còn
     * @param anyRecord     CSDL có ít nhất một dòng thẻ cho mã này
     * @param matchedStatus trạng thái của dòng CSDL mà thẻ chứng minh được bằng chữ ký RSA, null nếu không dòng nào
     */
    public static State classify(int cardState, int pinTries, boolean anyRecord, String matchedStatus) {
        if (cardState == 0) {
            return State.BLANK;
        }
        if (cardState != 1) {
            return State.LOCKED_ON_CARD;
        }
        if (matchedStatus == null) {
            return anyRecord ? State.NOT_GENUINE : State.NOT_REGISTERED;
        }
        if ("REVOKED".equals(matchedStatus)) {
            return State.REVOKED;
        }
        if ("LOCKED".equals(matchedStatus)) {
            return State.LOCKED_IN_DB;
        }
        if (!"ACTIVE".equals(matchedStatus)) {
            return State.NOT_GENUINE;
        }
        return pinTries == 0 ? State.PIN_BLOCKED : State.OK;
    }

    /**
     * Đọc thêm CSDL (và khóa công khai trên thẻ khi cần) rồi phân loại.
     *
     * @param genuine thẻ đã ký đúng bằng khóa của dòng ACTIVE (CardSession đã kiểm) - khi đó không gửi thêm APDU nào
     */
    public static Result inspect(CardClient client, CardRepository repo, CardClient.CardStatus st, boolean genuine)
            throws SQLException, CardException, CardClient.CardSwException, GeneralSecurityException {
        Result r = new Result();
        r.cardId = st.cardId == null ? "" : st.cardId;
        r.pinTries = st.pinTries;
        r.pukTries = st.pukTries;
        if (st.state == 0) {
            r.state = State.BLANK;
            return r;
        }
        List<CardRepository.CardRow> rows = r.cardId.isEmpty() ? null : repo.cardsOf(r.cardId);
        boolean any = rows != null && !rows.isEmpty();
        if (any) {
            r.dbStatus = rows.get(0).trangThai;
            r.dbReason = rows.get(0).lyDoKhoa;
        }
        String matched = null;
        if (st.state == 1) {
            if (genuine) {
                matched = "ACTIVE";
            } else if (any) {
                matched = matchByKey(client, r.cardId, rows);
            }
        }
        r.state = classify(st.state, st.pinTries, any, matched);
        if (r.state.isProblem() && !r.cardId.isEmpty()) {
            Map<Integer, String> m = repo.findStudent(r.cardId);
            if (m != null) {
                r.hoTen = m.get(ProfileTlv.HO_TEN);
                r.lop = m.get(ProfileTlv.LOP);
            }
        }
        return r;
    }

    /** Trạng thái dòng CSDL có đúng khóa công khai của thẻ VÀ thẻ ký được challenge bằng khóa đó; null nếu không. */
    private static String matchByKey(CardClient client, String cardId, List<CardRepository.CardRow> rows)
            throws CardException, CardClient.CardSwException, GeneralSecurityException {
        byte[][] onCard = client.publicKeyParts();
        BigInteger mod = new BigInteger(1, onCard[0]);
        BigInteger exp = new BigInteger(1, onCard[1]);
        for (CardRepository.CardRow row : rows) {
            byte[] m = AppConfig.hex(row.modulusHex);
            byte[] e = AppConfig.hex(row.exponentHex);
            if (mod.equals(new BigInteger(1, m)) && exp.equals(new BigInteger(1, e))) {
                return client.authenticate(CardCrypto.rsaPublicKey(m, e), cardId) ? row.trangThai : null;
            }
        }
        return null;
    }
}
