package com.f4hwn.k5viewer;

/**
 * K5Viewer serial protocol, as implemented by the firmware in
 * App/k5viewer.c (radio -> host) and App/driver/keyboard.c (host -> radio).
 *
 * Host -> radio:
 *   55 AA 00 00     keepalive, must be repeated or the radio stops streaming
 *   AA 55 03 key    short key press
 *   AA 55 04 key    long key press
 *
 * Radio -> host:
 *   [F0|flags] AA 55 type lenH lenL payload[len] 0A
 *   type 0x02 payload = n x (chunkIndex, 8 bytes): a diff of the 1024-byte
 *   screen. Chunk i covers frame bytes i*8 .. i*8+7, and the frame is a
 *   row-major 128x64 bitmap (16 bytes per row, bit 0 = leftmost pixel,
 *   1 = dark pixel). Other types (RF log) are skipped by length.
 *
 * Firmware version, through the radio's standard serial protocol (App/app/uart.c):
 *   AB CD lenL lenH body[len] crcL crcH DC BA, body and CRC XORed with OBFUSCATION.
 *   Host sends 0x0514 (session timestamp), radio answers 0x0515 whose first
 *   16 bytes are the NUL-padded version string, e.g. "F4HWN v6.2.0".
 *
 * Arrow-key layout, through the same protocol: host sends 0x051B (read offset, size,
 *   and the timestamp of the 0x0514 handshake), radio answers 0x051C (offset, size,
 *   data). Settings byte 0xA004 bit 6 is SET_NAV (App/settings.c): 0 = UV-K1, whose
 *   UP / DOWN keys are printed as left / right arrows, 1 = UV-K5.
 */
final class K5ViewerProtocol {

    static final int WIDTH = 128;
    static final int HEIGHT = 64;
    static final int FRAME_SIZE = WIDTH * HEIGHT / 8;

    static final int FLAG_DEEP_SLEEP = 1 << 0;
    static final int FLAG_LED_RED = 1 << 1;
    static final int FLAG_LED_GREEN = 1 << 2;

    // Key codes from App/driver/keyboard.h (KEY_Code_e)
    static final int KEY_0 = 0;
    static final int KEY_MENU = 10;
    static final int KEY_UP = 11;
    static final int KEY_DOWN = 12;
    static final int KEY_EXIT = 13;
    static final int KEY_STAR = 14;
    static final int KEY_F = 15;
    static final int KEY_SIDE2 = 17;
    static final int KEY_SIDE1 = 18;

    private static final int TYPE_DIFF = 0x02;
    private static final int MAX_PAYLOAD = 4096;

    private static final int CMD_VERSION = 0x0514;
    private static final int REPLY_VERSION = 0x0515;
    private static final int VERSION_LEN = 16;
    private static final int CMD_READ = 0x051B;
    private static final int REPLY_READ = 0x051C;
    private static final int SETTINGS_ADDR = 0xA000;
    private static final int SETTINGS_LEN = 8;
    private static final int NAV_BYTE = 4;
    private static final int NAV_BIT = 0x40;
    private static final int MAX_REPLY = 256;
    private static final byte[] OBFUSCATION = {
            0x16, 0x6C, 0x14, (byte) 0xE6, 0x2E, (byte) 0x91, 0x0D, 0x40,
            0x21, 0x35, (byte) 0xD5, 0x40, 0x13, 0x03, (byte) 0xE9, (byte) 0x80};

    static final byte[] KEEPALIVE = {0x55, (byte) 0xAA, 0x00, 0x00};

    static byte[] keyPacket(int key, boolean longPress) {
        return new byte[]{(byte) 0xAA, 0x55, (byte) (longPress ? 0x04 : 0x03), (byte) key};
    }

    /**
     * Asks the radio for its firmware version (answered through {@link Listener#onVersion}).
     * The timestamp opens the session: later reads must carry the same one.
     */
    static byte[] versionRequest(int timestamp) {
        return command(CMD_VERSION, new byte[]{
                (byte) timestamp, (byte) (timestamp >> 8), (byte) (timestamp >> 16), (byte) (timestamp >> 24)});
    }

    /** Asks for the arrow-key layout (answered through {@link Listener#onNavLayout}), after {@link #versionRequest}. */
    static byte[] navLayoutRequest(int timestamp) {
        return command(CMD_READ, new byte[]{
                (byte) SETTINGS_ADDR, (byte) (SETTINGS_ADDR >> 8), SETTINGS_LEN, 0,
                (byte) timestamp, (byte) (timestamp >> 8), (byte) (timestamp >> 16), (byte) (timestamp >> 24)});
    }

    private static byte[] command(int id, byte[] data) {
        byte[] body = new byte[4 + data.length];
        body[0] = (byte) id;
        body[1] = (byte) (id >> 8);
        body[2] = (byte) data.length;
        body[3] = (byte) (data.length >> 8);
        System.arraycopy(data, 0, body, 4, data.length);
        int crc = crc16(body, body.length);
        byte[] out = new byte[4 + body.length + 4];
        out[0] = (byte) 0xAB;
        out[1] = (byte) 0xCD;
        out[2] = (byte) body.length;
        out[3] = (byte) (body.length >> 8);
        for (int i = 0; i < body.length + 2; i++) {
            int b = i < body.length ? body[i] : i == body.length ? crc : crc >> 8;
            out[4 + i] = (byte) (b ^ OBFUSCATION[i % 16]);
        }
        out[out.length - 2] = (byte) 0xDC;
        out[out.length - 1] = (byte) 0xBA;
        return out;
    }

    private static int crc16(byte[] data, int len) {
        int crc = 0;
        for (int i = 0; i < len; i++) {
            crc ^= (data[i] & 0xFF) << 8;
            for (int j = 0; j < 8; j++) crc = (crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1;
        }
        return crc & 0xFFFF;
    }

    interface Listener {
        /** Called on the reader thread with the full, up-to-date frame. */
        void onFrame(byte[] frame, int flags);

        /** Called on the reader thread with the radio's firmware version string. */
        void onVersion(String version);

        /** Called on the reader thread with the radio's arrow-key layout (true = UV-K1, left / right). */
        void onNavLayout(boolean leftRight);
    }

    private enum State { IDLE, SYNC, TYPE, LEN_HI, LEN_LO, PAYLOAD, CMD_SYNC, CMD_LEN_LO, CMD_LEN_HI, CMD_BODY }

    private final Listener listener;
    private final byte[] frame = new byte[FRAME_SIZE];
    private final byte[] payload = new byte[MAX_PAYLOAD];
    private final byte[] reply = new byte[MAX_REPLY + 4];

    private State state = State.IDLE;
    private int lastByte = -1;
    private int pendingFlags;
    private int flags;
    private int type;
    private int len;
    private int pos;

    K5ViewerProtocol(Listener listener) {
        this.listener = listener;
    }

    void feed(byte[] buf, int count) {
        for (int i = 0; i < count; i++) {
            feed(buf[i] & 0xFF);
        }
    }

    private void feed(int b) {
        switch (state) {
            case IDLE:
                if (b == 0xAA) {
                    // The marker byte right before the header carries the state flags
                    pendingFlags = (lastByte & 0xF8) == 0xF0 ? lastByte & 0x07 : flags;
                    state = State.SYNC;
                } else if (b == 0xAB) {
                    state = State.CMD_SYNC;
                }
                break;
            case CMD_SYNC:
                state = b == 0xCD ? State.CMD_LEN_LO : (b == 0xAB ? State.CMD_SYNC : State.IDLE);
                break;
            case CMD_LEN_LO:
                len = b;
                state = State.CMD_LEN_HI;
                break;
            case CMD_LEN_HI:
                len |= b << 8;
                pos = 0;
                // body, CRC and the DC BA footer
                state = len >= 4 && len <= MAX_REPLY ? State.CMD_BODY : State.IDLE;
                break;
            case CMD_BODY:
                reply[pos++] = (byte) b;
                if (pos == len + 4) finishReply();
                break;
            case SYNC:
                state = b == 0x55 ? State.TYPE : (b == 0xAA ? State.SYNC : State.IDLE);
                break;
            case TYPE:
                type = b;
                state = State.LEN_HI;
                break;
            case LEN_HI:
                len = b << 8;
                state = State.LEN_LO;
                break;
            case LEN_LO:
                len |= b;
                pos = 0;
                if (len > MAX_PAYLOAD) {
                    state = State.IDLE;
                } else if (len == 0) {
                    finishPacket();
                } else {
                    state = State.PAYLOAD;
                }
                break;
            case PAYLOAD:
                payload[pos++] = (byte) b;
                if (pos == len) finishPacket();
                break;
        }
        lastByte = b;
    }

    private void finishReply() {
        state = State.IDLE;
        if ((reply[len + 2] & 0xFF) != 0xDC || (reply[len + 3] & 0xFF) != 0xBA) return;
        for (int i = 0; i < len + 2; i++) reply[i] ^= OBFUSCATION[i % 16];
        int crc = (reply[len] & 0xFF) | (reply[len + 1] & 0xFF) << 8;
        // The firmware sends 0xFFFF in place of a CRC, so only check a real one
        if (crc != 0xFFFF && crc != crc16(reply, len)) return;
        int id = (reply[0] & 0xFF) | (reply[1] & 0xFF) << 8;
        if (id == REPLY_READ) {
            int offset = (reply[4] & 0xFF) | (reply[5] & 0xFF) << 8;
            int size = reply[6] & 0xFF;
            if (offset == SETTINGS_ADDR && size > NAV_BYTE && len >= 8 + size) {
                listener.onNavLayout((reply[8 + NAV_BYTE] & NAV_BIT) == 0);
            }
            return;
        }
        if (id != REPLY_VERSION || len < 4 + VERSION_LEN) return;
        int n = 0;
        while (n < VERSION_LEN && reply[4 + n] != 0) n++;
        String version = new String(reply, 4, n, java.nio.charset.StandardCharsets.US_ASCII).trim();
        if (!version.isEmpty()) listener.onVersion(version);
    }

    private void finishPacket() {
        state = State.IDLE;
        if (type != TYPE_DIFF) return;

        for (int i = 0; i + 9 <= len; i += 9) {
            int chunk = payload[i] & 0xFF;
            if (chunk >= FRAME_SIZE / 8) continue;
            System.arraycopy(payload, i + 1, frame, chunk * 8, 8);
        }
        flags = pendingFlags;
        listener.onFrame(frame, flags);
    }
}
