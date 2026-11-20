package com.f4hwn.k5viewer;

import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;

import java.io.IOException;

/**
 * Minimal USB CDC-ACM driver on top of the Android USB host API.
 * The radio's native USB port is a plain CDC-ACM device, so no
 * third-party serial library is needed.
 */
final class UsbCdcLink {

    interface Listener {
        void onData(byte[] buf, int len);

        void onDisconnected();
    }

    private static final int CDC_SET_LINE_CODING = 0x20;
    private static final int CDC_SET_CONTROL_LINE_STATE = 0x22;
    private static final int CDC_REQTYPE_OUT = 0x21; // class | interface | host-to-device
    private static final int CONTROL_DTR_RTS = 0x03;
    private static final int TIMEOUT_MS = 200;

    private final UsbDevice device;
    private final UsbDeviceConnection connection;
    private final UsbInterface controlIf;
    private final UsbInterface dataIf;
    private final UsbEndpoint inEp;
    private final UsbEndpoint outEp;
    private final Thread reader;
    private volatile boolean running = true;

    UsbCdcLink(UsbManager manager, UsbDevice device, Listener listener) throws IOException {
        this.device = device;

        UsbInterface ctrl = null;
        UsbInterface data = null;
        for (int i = 0; i < device.getInterfaceCount(); i++) {
            UsbInterface intf = device.getInterface(i);
            if (intf.getInterfaceClass() == UsbConstants.USB_CLASS_COMM && ctrl == null) ctrl = intf;
            if (intf.getInterfaceClass() == UsbConstants.USB_CLASS_CDC_DATA && data == null) data = intf;
        }
        if (data == null) throw new IOException("No CDC data interface");

        UsbEndpoint in = null;
        UsbEndpoint out = null;
        for (int i = 0; i < data.getEndpointCount(); i++) {
            UsbEndpoint ep = data.getEndpoint(i);
            if (ep.getType() != UsbConstants.USB_ENDPOINT_XFER_BULK) continue;
            if (ep.getDirection() == UsbConstants.USB_DIR_IN) in = ep;
            else out = ep;
        }
        if (in == null || out == null) throw new IOException("No bulk endpoints");

        UsbDeviceConnection conn = manager.openDevice(device);
        if (conn == null) throw new IOException("Cannot open USB device (permission?)");

        if ((ctrl != null && !conn.claimInterface(ctrl, true)) || !conn.claimInterface(data, true)) {
            conn.close();
            throw new IOException("Cannot claim USB interface");
        }

        controlIf = ctrl;
        dataIf = data;
        inEp = in;
        outEp = out;
        connection = conn;

        if (ctrl != null) {
            int index = ctrl.getId();
            // 38400 8N1: ignored by the radio's native USB, but some hosts expect it
            byte[] lineCoding = {0x00, (byte) 0x96, 0x00, 0x00, 0x00, 0x00, 0x08};
            conn.controlTransfer(CDC_REQTYPE_OUT, CDC_SET_LINE_CODING, 0, index,
                    lineCoding, lineCoding.length, TIMEOUT_MS);
            // The firmware only transmits while DTR is asserted (cdc_acm_data_send_with_dtr)
            conn.controlTransfer(CDC_REQTYPE_OUT, CDC_SET_CONTROL_LINE_STATE, CONTROL_DTR_RTS, index,
                    null, 0, TIMEOUT_MS);
        }

        reader = new Thread(() -> readLoop(listener), "k5-usb-reader");
        reader.start();
    }

    UsbDevice getDevice() {
        return device;
    }

    private void readLoop(Listener listener) {
        byte[] buf = new byte[Math.max(512, inEp.getMaxPacketSize())];
        int errors = 0;
        while (running) {
            int n = connection.bulkTransfer(inEp, buf, buf.length, TIMEOUT_MS);
            if (n > 0) {
                errors = 0;
                listener.onData(buf, n);
            } else if (n < 0) {
                // Timeouts also return -1; only a long streak means the device is gone
                if (++errors > 50 && running && !deviceStillAttached()) {
                    running = false;
                    listener.onDisconnected();
                }
            }
        }
    }

    private boolean deviceStillAttached() {
        return connection.getRawDescriptors() != null;
    }

    synchronized void write(byte[] data) {
        if (!running) return;
        connection.bulkTransfer(outEp, data, data.length, TIMEOUT_MS);
    }

    void close() {
        running = false;
        try {
            reader.join(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (controlIf != null) connection.releaseInterface(controlIf);
        connection.releaseInterface(dataIf);
        connection.close();
    }
}
