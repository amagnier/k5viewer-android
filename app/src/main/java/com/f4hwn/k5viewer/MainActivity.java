package com.f4hwn.k5viewer;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity implements UsbCdcLink.Listener, K5ViewerProtocol.Listener {

    private static final String ACTION_USB_PERMISSION = "com.f4hwn.k5viewer.USB_PERMISSION";
    private static final int RADIO_VENDOR_ID = 0x36b7;
    // The firmware drops the stream after ~15 screen updates without a keepalive
    private static final long KEEPALIVE_MS = 250;


    private UsbManager usbManager;
    // Single thread: serializes USB open, keepalives and key packets
    private final ScheduledExecutorService io = Executors.newSingleThreadScheduledExecutor();
    private final K5ViewerProtocol protocol = new K5ViewerProtocol(this);

    private UsbCdcLink link;
    private ScheduledFuture<?> keepalive;
    private boolean permissionRequested;
    private boolean connecting;
    private volatile boolean receivedFrame;
    private volatile int lastFlags = -1;

    private LcdView lcd;
    private TextView status;
    private View ledRed;
    private View ledGreen;
    // Built once and re-arranged on rotation, so the LCD keeps its frame
    // (the radio only sends changed chunks) and the USB link stays open
    private LinearLayout body;
    private View header;
    private View brand;
    private View bezel;
    private View sideKeys;
    private View keypad;

    private final BroadcastReceiver usbReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            UsbDevice device = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
            String action = intent.getAction();
            if (ACTION_USB_PERMISSION.equals(action)) {
                permissionRequested = false;
                if (device != null && usbManager.hasPermission(device)) connect(device);
                else setStatus("USB permission denied");
            } else if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(action)) {
                if (link != null && device != null && device.equals(link.getDevice())) disconnect();
            } else if (UsbManager.ACTION_USB_DEVICE_ATTACHED.equals(action)) {
                findAndConnect(device);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        usbManager = (UsbManager) getSystemService(USB_SERVICE);
        setContentView(buildUi());

        IntentFilter filter = new IntentFilter();
        filter.addAction(ACTION_USB_PERMISSION);
        filter.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED);
        filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(usbReceiver, filter, RECEIVER_NOT_EXPORTED);
        else registerReceiver(usbReceiver, filter);

        findAndConnect(getIntent().getParcelableExtra(UsbManager.EXTRA_DEVICE));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        findAndConnect(intent.getParcelableExtra(UsbManager.EXTRA_DEVICE));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (link == null) findAndConnect(null);
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(usbReceiver);
        disconnect();
        io.shutdown();
        super.onDestroy();
    }

    // ---- USB connection ----

    private void findAndConnect(UsbDevice candidate) {
        if (link != null || connecting) return;
        UsbDevice device = candidate;
        if (device == null || device.getVendorId() != RADIO_VENDOR_ID) {
            device = null;
            for (UsbDevice d : usbManager.getDeviceList().values()) {
                if (d.getVendorId() == RADIO_VENDOR_ID) {
                    device = d;
                    break;
                }
            }
        }
        if (device == null) {
            setStatus("Plug the radio into USB");
            lcd.clear("NO RADIO");
            return;
        }
        if (usbManager.hasPermission(device)) {
            connect(device);
        } else if (!permissionRequested) {
            permissionRequested = true;
            Intent intent = new Intent(ACTION_USB_PERMISSION).setPackage(getPackageName());
            int flags = Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
            usbManager.requestPermission(device, PendingIntent.getBroadcast(this, 0, intent, flags));
            setStatus("Waiting for USB permission…");
        }
    }

    private void connect(UsbDevice device) {
        if (link != null || connecting) return;
        connecting = true;
        setStatus("Connecting…");
        receivedFrame = false;
        lastFlags = -1;
        io.execute(() -> {
            try {
                UsbCdcLink l = new UsbCdcLink(usbManager, device, this);
                runOnUiThread(() -> {
                    connecting = false;
                    link = l;
                    setStatus("Waiting for screen data…");
                    lcd.clear("WAITING…");
                    keepalive = io.scheduleWithFixedDelay(
                            () -> l.write(K5ViewerProtocol.KEEPALIVE), 0, KEEPALIVE_MS, TimeUnit.MILLISECONDS);
                });
            } catch (IOException e) {
                runOnUiThread(() -> {
                    connecting = false;
                    setStatus("USB error: " + e.getMessage());
                });
            }
        });
    }

    private void disconnect() {
        if (keepalive != null) keepalive.cancel(false);
        keepalive = null;
        UsbCdcLink l = link;
        link = null;
        if (l != null) io.execute(l::close);
        setStatus("Disconnected");
        setLeds(0);
        if (lcd != null) lcd.clear("NO RADIO");
    }

    private void sendKey(int key, boolean longPress) {
        UsbCdcLink l = link;
        if (l != null) io.execute(() -> l.write(K5ViewerProtocol.keyPacket(key, longPress)));
    }

    @Override
    public void onData(byte[] buf, int len) {
        protocol.feed(buf, len);
    }

    @Override
    public void onDisconnected() {
        runOnUiThread(this::disconnect);
    }

    @Override
    public void onFrame(byte[] frame, int flags) {
        lcd.setFrame(frame);
        if (!receivedFrame || flags != lastFlags) {
            receivedFrame = true;
            lastFlags = flags;
            runOnUiThread(() -> {
                setLeds(flags);
                setStatus((flags & K5ViewerProtocol.FLAG_DEEP_SLEEP) != 0 ? "Connected · radio asleep" : "Connected");
            });
        }
    }

    private void setStatus(String text) {
        if (status != null) status.setText(text);
    }

    private void setLeds(int flags) {
        ledRed.setAlpha((flags & K5ViewerProtocol.FLAG_LED_RED) != 0 ? 1f : 0.18f);
        ledGreen.setAlpha((flags & K5ViewerProtocol.FLAG_LED_GREEN) != 0 ? 1f : 0.18f);
    }

    // ---- UI ----

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            } else {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });

        body = new LinearLayout(this);
        GradientDrawable bodyBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF34383D, 0xFF25282C, 0xFF1A1C1F});
        bodyBg.setCornerRadius(dp(28));
        bodyBg.setStroke(dp(3), 0xFF4A5057);
        body.setBackground(bodyBg);
        body.setPadding(dp(16), dp(12), dp(16), dp(16));
        FrameLayout.LayoutParams bodyLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        bodyLp.setMargins(dp(10), dp(8), dp(10), dp(8));
        root.addView(body, bodyLp);

        // Status row: LEDs + connection state
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        ledRed = led(0xFFFF3B30);
        ledGreen = led(0xFF34C759);
        headerRow.addView(ledRed);
        headerRow.addView(ledGreen);
        status = new TextView(this);
        status.setTextColor(0xFFAEB8C2);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        status.setPadding(dp(8), 0, 0, 0);
        headerRow.addView(status);
        header = headerRow;

        TextView brand = new TextView(this);
        brand.setText("QUANSHENG");
        brand.setTextColor(0xFFC9CED4);
        brand.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC));
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        brand.setLetterSpacing(0.08f);
        brand.setGravity(Gravity.CENTER);
        GradientDrawable brandBg = new GradientDrawable();
        brandBg.setColor(0xFF111315);
        brandBg.setCornerRadius(dp(6));
        brand.setBackground(brandBg);
        brand.setPadding(dp(16), dp(2), dp(16), dp(2));
        this.brand = brand;

        // LCD inside a dark bezel
        FrameLayout bezel = new FrameLayout(this);
        GradientDrawable bezelBg = new GradientDrawable();
        bezelBg.setColor(0xFF15191D);
        bezelBg.setCornerRadius(dp(12));
        bezel.setBackground(bezelBg);
        bezel.setPadding(dp(10), dp(10), dp(10), dp(10));
        lcd = new LcdView(this);
        bezel.addView(lcd);
        this.bezel = bezel;

        // Side keys (PTT is intentionally absent: the firmware refuses it over serial)
        LinearLayout side = row();
        side.addView(key(K5ViewerProtocol.KEY_SIDE1, "SIDE 1", null, null), weight());
        side.addView(key(K5ViewerProtocol.KEY_SIDE2, "SIDE 2", null, null), weight());
        sideKeys = side;

        // Keypad, laid out like the radio's
        LinearLayout pad = new LinearLayout(this);
        pad.setOrientation(LinearLayout.VERTICAL);
        // {code, label, sub-label ("\n" = two lines), badge}, as printed on the K1 / K5 V3
        Object[][][] rows = {
                {{K5ViewerProtocol.KEY_MENU, "M", null, "A"}, {K5ViewerProtocol.KEY_UP, KeyButton.GLYPH_UP, null, "B"},
                        {K5ViewerProtocol.KEY_DOWN, KeyButton.GLYPH_DOWN, null, "C"}, {K5ViewerProtocol.KEY_EXIT, "EXIT", null, "D"}},
                {{1, "1", "Band", null}, {2, "2", "A/B", null},
                        {3, "3", "VFO\nMR", null}, {K5ViewerProtocol.KEY_STAR, "*", "Scan", null}},
                {{4, "4", "FC", null}, {5, "5", "NO\nAA", null},
                        {6, "6", "H/\nM/L", null}, {K5ViewerProtocol.KEY_0, "0", "FM", null}},
                {{7, "7", "VOX", null}, {8, "8", "R", null},
                        {9, "9", "Call", null}, {K5ViewerProtocol.KEY_F, "F", KeyButton.SUB_LOCK, null}},
        };
        for (Object[][] keys : rows) {
            LinearLayout r = row();
            for (Object[] k : keys) {
                r.addView(key((Integer) k[0], (String) k[1], (String) k[2], (String) k[3]), weight());
            }
            pad.addView(r, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        keypad = pad;

        arrange(getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE);
        setLeds(0);
        return root;
    }

    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        arrange(config.orientation == Configuration.ORIENTATION_LANDSCAPE);
    }

    /** Portrait: everything stacked. Landscape: screen and side keys left, keypad right. */
    private void arrange(boolean landscape) {
        for (View v : new View[]{header, brand, bezel, sideKeys, keypad}) {
            if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
        }
        body.removeAllViews();

        LinearLayout.LayoutParams brandLp = wrap();
        brandLp.gravity = Gravity.CENTER_HORIZONTAL;
        brandLp.setMargins(0, dp(8), 0, dp(10));
        LinearLayout.LayoutParams sideLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        sideLp.setMargins(0, dp(10), 0, landscape ? 0 : dp(4));

        if (!landscape) {
            body.setOrientation(LinearLayout.VERTICAL);
            body.addView(header);
            body.addView(brand, brandLp);
            body.addView(bezel, matchWidth());
            body.addView(sideKeys, sideLp);
            body.addView(keypad, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            return;
        }

        body.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.addView(header);
        left.addView(brand, brandLp);
        // The LCD takes whatever height is left and keeps its 2:1 aspect inside it
        FrameLayout lcdSlot = new FrameLayout(this);
        lcdSlot.addView(bezel, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        left.addView(lcdSlot, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        left.addView(sideKeys, sideLp);
        body.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.15f));

        LinearLayout.LayoutParams padLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        padLp.setMargins(dp(16), 0, 0, 0);
        body.addView(keypad, padLp);
    }

    private KeyButton key(int code, String label, String sub, String badge) {
        boolean repeat = code == K5ViewerProtocol.KEY_UP || code == K5ViewerProtocol.KEY_DOWN;
        return new KeyButton(this, code, label, sub, badge, repeat, this::sendKey);
    }

    private View led(int color) {
        View v = new View(this);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        d.setStroke(dp(1), 0xFF2B323A);
        v.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(12), dp(12));
        lp.setMargins(0, 0, dp(6), 0);
        v.setLayoutParams(lp);
        return v;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        return r;
    }

    private static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
    }

    private static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private static LinearLayout.LayoutParams matchWidth() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
