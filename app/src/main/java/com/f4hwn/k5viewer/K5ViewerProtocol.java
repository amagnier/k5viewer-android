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

    static final byte[] KEEPALIVE = {0x55, (byte) 0xAA, 0x00, 0x00};

    static byte[] keyPacket(int key, boolean longPress) {
        return new byte[]{(byte) 0xAA, 0x55, (byte) (longPress ? 0x04 : 0x03), (byte) key};
    }

    interface Listener {
        /** Called on the reader thread with the full, up-to-date frame. */
        void onFrame(byte[] frame, int flags);
    }

    private enum State { IDLE, SYNC, TYPE, LEN_HI, LEN_LO, PAYLOAD }

    private final Listener listener;
    private final byte[] frame = new byte[FRAME_SIZE];
    private final byte[] payload = new byte[MAX_PAYLOAD];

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
                }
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
