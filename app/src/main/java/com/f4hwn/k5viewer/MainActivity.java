package com.f4hwn.k5viewer;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.Menu;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity implements UsbCdcLink.Listener, K5ViewerProtocol.Listener {

    /** False when onCreate handed over to the crash report. */
    private boolean started;
    private static final String ACTION_USB_PERMISSION = "com.f4hwn.k5viewer.USB_PERMISSION";
    private static final int RADIO_VENDOR_ID = 0x36b7;
    // The firmware drops the stream after ~15 screen updates without a keepalive
    private static final long KEEPALIVE_MS = 250;
    private static final String PREF_SKIN = "skin";
    /** Arrow-key print: "auto" (from the radio's SET_NAV), "k1" (◀ ▶) or "k5" (▲ ▼). */
    private static final String PREF_ARROWS = "arrows";
    private static final String[] ARROW_CHOICES = {"auto", "k1", "k5"};
    private static final String[] ARROW_TITLES = {"Auto (from radio)", "UV-K1  \u25C0 \u25B6", "UV-K5  \u25B2 \u25BC"};
    private String arrowsPref = "auto";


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
    /** Firmware version reported by the radio (null until it answers). */
    private volatile String firmwareVersion;
    /** Arrow-key layout reported by the radio for this connection (null until it answers). */
    private volatile Boolean navLeftRight;
    /** Session timestamp sent with 0x0514; the radio only answers reads that repeat it. */
    private volatile int sessionTs;
    /** Arrow keys printed left / right (UV-K1); in auto, kept between connections to avoid flicker. */
    private boolean arrowsHorizontal;
    private ScheduledFuture<?> versionQuery;
    private static final long VERSION_RETRY_MS = 2000;
    private static final int VERSION_TRIES = 5;

    private LcdView lcd;
    private TextView status;
    private View ledRed;
    private View ledGreen;
    private static final int LED_RED = 0xFFFF3B30;
    private static final int LED_GREEN = 0xFF34C759;
    private int ledFlags;
    /** Stencil labels above the LCD and the keypad (skins with placards, landscape). */
    private TextView lcdPlacard;
    private TextView keypadPlacard;
    // Built once and re-arranged on rotation, so the LCD keeps its frame
    // (the radio only sends changed chunks) and the USB link stays open
    private FrameLayout root;
    private LinearLayout body;
    private LinearLayout header;
    /** LEDs + connection text: in the status row, or atop the speaker panel. */
    private LinearLayout statusGroup;
    /** Desk landscape: speaker grille and connectors left of the LCD. */
    private LinearLayout speakerPanel;
    /** Speaker slots under the keypad ({@link Skin#speakerSlots}). */
    private View speakerSlots;
    private SpeakerGrille grille;
    private LinearLayout brand;
    private TextView brandName;
    private TextView model;
    private TextView caption;
    private TextView lcdCaption;
    /** Desk landscape: firmware version plate in the brand row, once the radio reports it. */
    private TextView firmware;
    /** Firmware version in the top banner (skins with {@link Skin#topBanner}). */
    private TextView bannerVersion;
    private final List<View> brandScrews = new ArrayList<>();
    private View brandSpacer;
    /** What the brand row was last fitted for (mode, skin, width, captions). */
    private String brandFitKey;
    private Groove groove;
    private View bezel;
    private View sideKeys;
    private View keypad;
    private ImageView gear;
    private ImageView help;
    private final List<KeyButton> keys = new ArrayList<>();
    private Skin skin;

    private enum Mode { PORTRAIT, LANDSCAPE, LCD_ONLY }
    private Mode mode;

    // A direct 90° <-> 270° flip keeps the same orientation and size, so it never
    // reaches onConfigurationChanged: watch the display rotation instead
    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int displayId) {}
        @Override public void onDisplayRemoved(int displayId) {}
        @Override public void onDisplayChanged(int displayId) {
            if (displayId == Display.DEFAULT_DISPLAY) arrange(currentMode());
        }
    };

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
        CrashReport.install(this);
        super.onCreate(savedInstanceState);
        // The last run crashed: show its report first (the app may crash again right away)
        if (CrashReport.pending(this) != null) {
            startActivity(new Intent(this, CrashReport.ReportActivity.class));
            finish();
            return;
        }
        started = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        usbManager = (UsbManager) getSystemService(USB_SERVICE);
        skin = Skin.byId(prefs().getString(PREF_SKIN, Skin.UV_K1.id));
        arrowsPref = prefs().getString(PREF_ARROWS, "auto");
        arrowsHorizontal = "k1".equals(arrowsPref);
        setContentView(buildUi());
        // not again when the activity is recreated (rotation, dark mode, ...)
        if (savedInstanceState == null && animationsEnabled()) {
            lcd.playBoot(skin.bootAnimation, forModel("UV-K5"));
        }

        IntentFilter filter = new IntentFilter();
        filter.addAction(ACTION_USB_PERMISSION);
        filter.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED);
        filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(usbReceiver, filter, RECEIVER_NOT_EXPORTED);
        else registerReceiver(usbReceiver, filter);

        ((DisplayManager) getSystemService(DISPLAY_SERVICE)).registerDisplayListener(displayListener, null);

        findAndConnect(getIntent().getParcelableExtra(UsbManager.EXTRA_DEVICE));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (!started) return;
        findAndConnect(intent.getParcelableExtra(UsbManager.EXTRA_DEVICE));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (started && link == null) findAndConnect(null);
    }

    @Override
    protected void onDestroy() {
        if (!started) {
            super.onDestroy();
            return;
        }
        unregisterReceiver(usbReceiver);
        ((DisplayManager) getSystemService(DISPLAY_SERVICE)).unregisterDisplayListener(displayListener);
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
            lcd.clear("NO RADIO", true);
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
                    // Once the stream is up, ask for the version, then (same session timestamp)
                    // the arrow-key layout; again if an answer gets lost
                    int ts = (int) System.currentTimeMillis();
                    sessionTs = ts;
                    navLeftRight = null;
                    int[] tries = {0, 0};
                    versionQuery = io.scheduleWithFixedDelay(() -> {
                        if (!receivedFrame) return;
                        if (firmwareVersion == null && tries[0] < VERSION_TRIES) {
                            tries[0]++;
                            l.write(K5ViewerProtocol.versionRequest(ts));
                        } else if (firmwareVersion != null && navLeftRight == null && tries[1] < VERSION_TRIES
                                && "auto".equals(arrowsPref)) {
                            tries[1]++;
                            l.write(K5ViewerProtocol.navLayoutRequest(ts));
                        } else {
                            throw new RuntimeException("done");
                        }
                    }, VERSION_RETRY_MS / 2, VERSION_RETRY_MS, TimeUnit.MILLISECONDS);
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
        if (versionQuery != null) versionQuery.cancel(false);
        versionQuery = null;
        UsbCdcLink l = link;
        link = null;
        if (l != null) io.execute(l::close);
        setStatus("Disconnected");
        setLeds(0);
        setFirmwareVersion(null);
        if (lcd != null) lcd.clear("NO RADIO", true);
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

    @Override
    public void onVersion(String version) {
        runOnUiThread(() -> {
            setFirmwareVersion(version);
            // the layout read is only accepted once the radio has latched our timestamp
            ScheduledFuture<?> q = versionQuery;
            UsbCdcLink l = link;
            if (q != null && !q.isDone() && navLeftRight == null && l != null && "auto".equals(arrowsPref)) {
                // don't wait for the next retry tick
                io.execute(() -> { if (versionQuery == q) l.write(K5ViewerProtocol.navLayoutRequest(sessionTs)); });
            }
        });
    }

    @Override
    public void onNavLayout(boolean leftRight) {
        navLeftRight = leftRight;
        runOnUiThread(this::updateArrows);
    }

    /**
     * UV-K1: UP / DOWN keys printed as left / right arrows, "UV-K1" on the model labels.
     * UV-K5: up / down, as before. Manual choice first, else the radio's answer, else
     * the last one (▲ ▼ until a radio has answered). Only the print changes: the keys
     * still send KEY_UP / KEY_DOWN and the firmware applies SET_NAV itself.
     */
    private void updateArrows() {
        Boolean fromRadio = navLeftRight;
        if ("k1".equals(arrowsPref)) arrowsHorizontal = true;
        else if ("k5".equals(arrowsPref)) arrowsHorizontal = false;
        else if (fromRadio != null) arrowsHorizontal = fromRadio;
        for (KeyButton k : keys) k.setHorizontal(arrowsHorizontal);
        updateModelLabels();
    }

    /** False when the user turned animations off (developer options / accessibility). */
    private boolean animationsEnabled() {
        return android.provider.Settings.Global.getFloat(getContentResolver(),
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f;
    }

    /** Skin text naming the radio, with the model the arrows are printed for. */
    private String forModel(String text) {
        return text == null || !arrowsHorizontal ? text : text.replace("UV-K5", "UV-K1");
    }

    private void updateModelLabels() {
        if (model == null) return;
        model.setText(forModel(skin.model));
        lcdPlacard.setText(forModel(skin.lcdPlacard));
    }

    private void setFirmwareVersion(String version) {
        firmwareVersion = version;
        if (firmware != null) {
            updateFirmware();
            fitBrandRow();
        }
    }

    /**
     * Brand row text at full size, shrunk together (down to 70 %) when the row is too
     * narrow for it (360 dp phones, large system font), the model name dropped last.
     */
    private void fitBrandRow() {
        if (mode == null || mode == Mode.LCD_ONLY) return;
        // the room the parent gives (the row itself may wrap its content)
        if (!(brand.getParent() instanceof View)) return;
        View parent = (View) brand.getParent();
        ViewGroup.MarginLayoutParams blp = (ViewGroup.MarginLayoutParams) brand.getLayoutParams();
        int avail = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight()
                - blp.leftMargin - blp.rightMargin - brand.getPaddingLeft() - brand.getPaddingRight();
        if (avail <= 0) return; // not laid out yet: the layout listener calls back
        String key = mode + " " + skin.id + " " + avail + " " + caption.getText() + " " + firmware.getText()
                + " " + model.getText();
        if (key.equals(brandFitKey)) return;
        brandFitKey = key;
        boolean merged = mode == Mode.LANDSCAPE && skin.mergedRowLandscape;
        // merged row: the model name is on the LCD placard instead
        boolean showModel = skin.model != null && !skin.modelHidden && !merged;
        // a smaller brand plate leaves room for the status in the merged row
        float brandSp = merged ? 15 : 18;
        model.setVisibility(showModel ? View.VISIBLE : View.GONE);
        setBrandScale(brandSp, 1f);
        int need = brandRowWidth();
        if (need <= avail) return;
        // the plate paddings don't shrink with the text: step down until it fits
        for (float scale = 0.95f; scale >= 0.69f; scale -= 0.05f) {
            setBrandScale(brandSp, scale);
            if (brandRowWidth() <= avail) return;
        }
        if (showModel) model.setVisibility(View.GONE);
    }

    private void setBrandScale(float brandSp, float scale) {
        brandName.setTextSize(TypedValue.COMPLEX_UNIT_SP, brandSp * scale);
        model.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16 * scale);
        caption.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10 * scale);
        firmware.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10 * scale);
    }

    /** Natural width of the brand row, without the parts that stretch or shrink (spacer, merged status). */
    private int brandRowWidth() {
        int w = 0;
        int unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        for (int i = 0; i < brand.getChildCount(); i++) {
            View c = brand.getChildAt(i);
            if (c.getVisibility() == View.GONE || c == brandSpacer || c == statusGroup) continue;
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) c.getLayoutParams();
            if (lp.width > 0) {
                w += lp.width;
            } else {
                c.measure(unspecified, unspecified);
                w += c.getMeasuredWidth();
            }
            w += lp.leftMargin + lp.rightMargin;
        }
        return w;
    }

    /**
     * While the radio has reported its version: in the top banner, or (desk skin) its own
     * plate in the landscape brand row; other skins, in place of the brand-row caption plate.
     */
    private void updateFirmware() {
        String v = firmwareVersion;
        bannerVersion.setVisibility(skin.topBanner && v != null ? View.VISIBLE : View.GONE);
        bannerVersion.setText(v);
        if (skin.topBanner) return;
        boolean own = skin.speakerPanel;
        firmware.setVisibility(own && v != null && mode == Mode.LANDSCAPE ? View.VISIBLE : View.GONE);
        if (v != null) firmware.setText(v.toUpperCase(java.util.Locale.ROOT));
        if (own) return;
        if (skin.lcdCaption != null) lcdCaption.setText(v != null ? v : skin.lcdCaption);
        else if (skin.caption != null) caption.setText(v != null ? v.toUpperCase(java.util.Locale.ROOT) : skin.caption);
    }

    private String statusMessage = "";

    private void setStatus(String text) {
        statusMessage = text;
        // the masking tape label is written in capitals
        if (status != null) status.setText(skin.statusTape ? text.toUpperCase(java.util.Locale.ROOT) : text);
    }

    private void setLeds(int flags) {
        ledFlags = flags;
        styleLed(ledRed, LED_RED, (flags & K5ViewerProtocol.FLAG_LED_RED) != 0);
        styleLed(ledGreen, LED_GREEN, (flags & K5ViewerProtocol.FLAG_LED_GREEN) != 0);
    }

    /** Off LEDs fade out, or (ringed) stay in their black ring with a dark lens. */
    private void styleLed(View led, int color, boolean on) {
        GradientDrawable d = (GradientDrawable) led.getBackground();
        if (skin.ledRings) {
            led.setAlpha(1f);
            d.setColor(on ? color : (color & 0x00FFFFFF) | 0x50000000);
            d.setStroke(dp(3), 0xFF0D0E0F);
        } else {
            led.setAlpha(on ? 1f : 0.18f);
            d.setColor(color);
            d.setStroke(dp(1), 0xFF2B323A);
        }
    }

    // ---- UI ----

    private View buildUi() {
        root = new FrameLayout(this);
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
        body.setPadding(dp(16), dp(12), dp(16), dp(16));
        // the caption band reaches into the padding, out to the panel edges
        body.setClipToPadding(false);
        FrameLayout.LayoutParams bodyLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        bodyLp.setMargins(dp(10), dp(8), dp(10), dp(8));
        root.addView(body, bodyLp);

        // Status row: LEDs + connection state
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        statusGroup = new LinearLayout(this);
        statusGroup.setGravity(Gravity.CENTER_VERTICAL);
        ledRed = led(LED_RED);
        ledGreen = led(LED_GREEN);
        LinearLayout ledRow = new LinearLayout(this);
        ledRow.setGravity(Gravity.CENTER_VERTICAL);
        ledRow.addView(ledRed);
        ledRow.addView(ledGreen);
        statusGroup.addView(ledRow);
        status = new TextView(this);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        status.setPadding(dp(8), 0, 0, 0);
        statusGroup.addView(status);
        headerRow.addView(statusGroup);
        headerRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        bannerVersion = new TextView(this);
        bannerVersion.setSingleLine(true);
        bannerVersion.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        bannerVersion.setLetterSpacing(0.06f);
        bannerVersion.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        headerRow.addView(bannerVersion, wrap());
        headerRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        gear = new ImageView(this);
        gear.setImageResource(R.drawable.ic_gear);
        gear.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        gear.setPadding(dp(6), dp(6), dp(6), dp(6));
        gear.setContentDescription("Settings");
        TypedValue ripple = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true);
        gear.setBackgroundResource(ripple.resourceId);
        gear.setOnClickListener(this::showSettings);
        help = new ImageView(this);
        help.setImageResource(R.drawable.ic_info);
        help.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        help.setPadding(dp(6), dp(6), dp(6), dp(6));
        help.setContentDescription("Help");
        help.setBackgroundResource(ripple.resourceId);
        help.setOnClickListener(v -> showHelp());
        header = headerRow;

        speakerSlots = new View(this);
        speakerSlots.setBackground(new PocketArt.Speaker(getResources().getDisplayMetrics().density));
        speakerPanel = new LinearLayout(this);
        speakerPanel.setOrientation(LinearLayout.VERTICAL);
        grille = new SpeakerGrille(this);
        LinearLayout.LayoutParams grilleLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        grilleLp.setMargins(0, dp(14), 0, 0);
        speakerPanel.addView(grille, grilleLp);

        // Brand row: name, then (desk skin) the model and a caption plate
        brand = new LinearLayout(this);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brandName = new TextView(this);
        brandName.setText("QUANSHENG");
        brandName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        brandName.setLetterSpacing(0.08f);
        brandName.setGravity(Gravity.CENTER);
        // Brand plate between two screws (shown by skins that want them)
        for (int i = 0; i < 2; i++) {
            View screw = new View(this);
            screw.setBackground(Screws.single(dp(6), true, i == 0 ? 0 : 2));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(16), dp(16));
            lp.setMargins(i == 0 ? 0 : dp(28), 0, i == 0 ? dp(28) : 0, 0);
            brand.addView(screw, lp);
            brandScrews.add(screw);
        }
        brand.addView(brandName, 1);
        model = new TextView(this);
        model.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        model.setLetterSpacing(0.12f);
        model.setTypeface(Typeface.create("sans-serif-medium", Typeface.ITALIC));
        model.setPadding(dp(12), 0, 0, 0);
        brand.addView(model);
        brandSpacer = new View(this);
        brand.addView(brandSpacer, new LinearLayout.LayoutParams(0, 1, 1f));
        caption = new TextView(this);
        caption.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        caption.setLetterSpacing(0.1f);
        caption.setPadding(dp(10), dp(3), dp(10), dp(3));
        // Firmware plate just before the caption plate, styled like it
        firmware = new TextView(this);
        firmware.setSingleLine(true);
        firmware.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        firmware.setLetterSpacing(0.1f);
        firmware.setPadding(dp(10), dp(3), dp(10), dp(3));
        LinearLayout.LayoutParams fwLp = wrap();
        fwLp.setMargins(0, 0, dp(8), 0);
        brand.addView(firmware, fwLp);
        brand.addView(caption);
        // refit after each layout; fitBrandRow() only acts when something changed
        brand.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> v.post(this::fitBrandRow));

        lcdCaption = new TextView(this);
        lcdCaption.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        lcdCaption.setGravity(Gravity.END);
        lcdCaption.setTypeface(Typeface.create(Typeface.SERIF, Typeface.NORMAL));
        lcdPlacard = placard();
        keypadPlacard = placard();
        groove = new Groove(this);

        // LCD inside a dark bezel
        FrameLayout bezel = new FrameLayout(this);
        bezel.setPadding(dp(10), dp(10), dp(10), dp(10));
        lcd = new LcdView(this);
        bezel.addView(lcd);
        this.bezel = bezel;

        // Side keys (PTT is intentionally absent: the firmware refuses it over serial)
        LinearLayout side = row();
        for (Object[] k : new Object[][]{{K5ViewerProtocol.KEY_SIDE1, "SIDE 1"}, {K5ViewerProtocol.KEY_SIDE2, "SIDE 2"}}) {
            KeyButton b = key((Integer) k[0], (String) k[1], null, null);
            b.setLabelScale(1.45f);
            side.addView(b, weight());
        }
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

        applySkin();
        arrange(currentMode());
        setLeds(0);
        return root;
    }

    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        if (started) arrange(currentMode());
    }

    /**
     * Rotated counter-clockwise (90°): landscape with keypad. Rotated clockwise (270°):
     * LCD only, fullscreen. Otherwise follow the configuration orientation.
     */
    private Mode currentMode() {
        Display display = Build.VERSION.SDK_INT >= 30 ? getDisplay() : getWindowManager().getDefaultDisplay();
        if (display != null && display.getRotation() == Surface.ROTATION_270) return Mode.LCD_ONLY;
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE
                ? Mode.LANDSCAPE : Mode.PORTRAIT;
    }

    /** Portrait: everything stacked. Landscape: screen and side keys left, keypad right. LCD only: just the screen. */
    private void arrange(Mode newMode) {
        if (newMode == mode) return;
        mode = newMode;
        for (View v : new View[]{header, brand, bezel, lcdCaption, sideKeys, groove, keypad, speakerPanel, speakerSlots, statusGroup, help, gear, lcdPlacard, keypadPlacard}) {
            if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
        }
        body.removeAllViews();
        setSystemBarsHidden(mode == Mode.LCD_ONLY);

        if (mode == Mode.LCD_ONLY) {
            body.setVisibility(View.GONE);
            root.addView(bezel, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            return;
        }
        body.setVisibility(View.VISIBLE);
        boolean landscape = mode == Mode.LANDSCAPE;
        boolean speaker = landscape && skin.speakerPanel;
        boolean merged = landscape && skin.mergedRowLandscape;
        if (merged) {
            // LEDs and status lead the brand row
            statusGroup.setOrientation(LinearLayout.HORIZONTAL);
            statusGroup.setGravity(Gravity.CENTER_VERTICAL);
            status.setPadding(dp(8), 0, dp(12), 0);
            // the status takes the free width, and shrinks (ellipsized) before the plates and the gear do
            status.setSingleLine(true);
            status.setEllipsize(TextUtils.TruncateAt.END);
            brand.addView(statusGroup, 0, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        } else if (speaker) {
            // LEDs over the grille, status text wrapping under them if it must
            statusGroup.setOrientation(LinearLayout.VERTICAL);
            statusGroup.setGravity(Gravity.START);
            status.setPadding(0, dp(6), 0, 0);
            status.setSingleLine(false);
            status.setEllipsize(null);
            speakerPanel.addView(statusGroup, 0, wrap());
        } else {
            statusGroup.setOrientation(LinearLayout.HORIZONTAL);
            statusGroup.setGravity(Gravity.CENTER_VERTICAL);
            status.setPadding(dp(8), 0, 0, 0);
            status.setSingleLine(false);
            status.setEllipsize(null);
            header.addView(statusGroup, 0, wrap());
        }
        if (skin.statusTape) {
            // the tape is stuck a little away from the LEDs, the text written inside it
            status.setPadding(dp(12), dp(4), dp(12), dp(5));
            ((LinearLayout.LayoutParams) status.getLayoutParams()).leftMargin = dp(6);
        } else {
            ((LinearLayout.LayoutParams) status.getLayoutParams()).leftMargin = 0;
        }
        // Desk landscape: the brand row spans the LCD and the keypad, with the gear at its end
        if (speaker || merged) {
            brand.addView(help, new LinearLayout.LayoutParams(dp(32), dp(32)));
            ((LinearLayout.LayoutParams) help.getLayoutParams()).setMargins(dp(10), 0, 0, 0);
            brand.addView(gear, new LinearLayout.LayoutParams(dp(32), dp(32)));
            ((LinearLayout.LayoutParams) gear.getLayoutParams()).setMargins(dp(4), 0, 0, 0);
        } else {
            header.addView(help, new LinearLayout.LayoutParams(dp(32), dp(32)));
            header.addView(gear, new LinearLayout.LayoutParams(dp(32), dp(32)));
            ((LinearLayout.LayoutParams) gear.getLayoutParams()).setMargins(dp(4), 0, 0, 0);
        }
        brandSpacer.setVisibility(skin.model != null && !merged ? View.VISIBLE : View.GONE);
        updateFirmware();
        // full-size defaults, then shrunk by fitBrandRow() if the row turns out too narrow
        model.setVisibility(skin.model != null && !skin.modelHidden && !merged ? View.VISIBLE : View.GONE);
        brandName.setTextSize(TypedValue.COMPLEX_UNIT_SP, merged ? 15 : 18);
        brandFitKey = null;
        fitBrandRow();
        lcdPlacard.setText(forModel(skin.lcdPlacard));
        keypadPlacard.setText(skin.keypadPlacard);
        lcdPlacard.setTextColor(skin.statusText);
        keypadPlacard.setTextColor(skin.statusText);
        for (KeyButton k : keys) k.setWide(landscape && skin.keyLandscapeWide);

        boolean desk = skin.model != null;
        LinearLayout.LayoutParams brandLp = desk ? matchWidth() : wrap();
        brandLp.gravity = Gravity.CENTER_HORIZONTAL;
        brandLp.setMargins(desk ? dp(4) : 0, dp(8), desk ? dp(4) : 0, dp(10));
        groove.setVisibility(skin.grooves ? View.VISIBLE : View.GONE);
        LinearLayout.LayoutParams sideLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        sideLp.setMargins(0, dp(10), 0, landscape ? 0 : dp(4));

        LinearLayout.LayoutParams headerLp = matchWidth();
        if (skin.topBanner) {
            // out to the inner panel's edges, like the caption band
            int out = dp(16) - dp(skin.panelInsetX);
            headerLp.setMargins(-out, 0, -out, dp(landscape ? 10 : 4));
        }

        if (!landscape) {
            body.setOrientation(LinearLayout.VERTICAL);
            body.addView(header, headerLp);
            body.addView(brand, brandLp);
            body.addView(bezel, matchWidth());
            body.addView(lcdCaption, captionLp(false));
            body.addView(sideKeys, sideLp);
            LinearLayout.LayoutParams grooveLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2));
            grooveLp.setMargins(0, dp(8), 0, dp(6));
            body.addView(groove, grooveLp);
            if (skin.speakerSlots && tablet()) {
                // tablets have room to spare: the keys keep to the top left, leaving an empty
                // column on the right and a blank band at the bottom, the console's speaker in
                // the corner where they meet
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                // a narrower margin on the left too, so the keys stay near the middle
                row.addView(new View(this), new LinearLayout.LayoutParams(dp(PocketArt.SPEAKER_DP * 0.5f), LinearLayout.LayoutParams.MATCH_PARENT));
                row.addView(keypad, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
                row.addView(new View(this), new LinearLayout.LayoutParams(dp(PocketArt.SPEAKER_DP * 0.5f), LinearLayout.LayoutParams.MATCH_PARENT));
                body.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
                body.addView(speakerSlots, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(PocketArt.SPEAKER_BAND_DP)));
            } else {
                body.addView(keypad, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            }
            return;
        }

        body.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout row = body;
        if (skin.topBanner) {
            // the banner spans the LCD column and the keypad
            body.setOrientation(LinearLayout.VERTICAL);
            body.addView(header, headerLp);
            row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            body.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        if (speaker) {
            body.addView(speakerPanel, new LinearLayout.LayoutParams(dp(92), LinearLayout.LayoutParams.MATCH_PARENT));
            Groove g = new Groove(this);
            LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(dp(2), LinearLayout.LayoutParams.MATCH_PARENT);
            gl.setMargins(dp(12), dp(4), dp(12), dp(4));
            body.addView(g, gl);
        }
        // row: LCD column | groove | keypad; under the brand row when it spans both
        if (speaker) {
            LinearLayout main = new LinearLayout(this);
            main.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams topLp = matchWidth();
            topLp.setMargins(dp(4), 0, 0, dp(10));
            main.addView(brand, topLp);
            row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            main.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            body.addView(main, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        }
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        if (merged) {
            LinearLayout.LayoutParams topLp = matchWidth();
            topLp.setMargins(0, 0, 0, dp(6));
            left.addView(brand, topLp);
        } else if (!speaker) {
            if (!skin.topBanner) left.addView(header);
            if (!skin.brandHiddenLandscape) left.addView(brand, brandLp);
        }
        if (merged && skin.lcdPlacard != null) left.addView(lcdPlacard, matchWidth());
        // The LCD takes whatever height is left and keeps its 2:1 aspect inside it
        FrameLayout lcdSlot = new FrameLayout(this);
        lcdSlot.addView(bezel, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        left.addView(lcdSlot, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        left.addView(lcdCaption, captionLp(true));
        left.addView(sideKeys, sideLp);
        row.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.15f));

        LinearLayout.LayoutParams grooveLp = new LinearLayout.LayoutParams(dp(2), LinearLayout.LayoutParams.MATCH_PARENT);
        grooveLp.setMargins(dp(10), dp(4), 0, dp(4));
        row.addView(groove, grooveLp);
        LinearLayout.LayoutParams padLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT,
                skin.keyLandscapeWide ? 0.8f : 1f);
        padLp.setMargins(skin.grooves ? dp(10) : dp(16), 0, 0, 0);
        if (skin.speakerSlots && tablet()) {
            // the full height of a tablet makes huge keys: keep them to a smaller grid in the middle
            padLp.setMargins(dp(56), dp(56), dp(40), dp(56));
        }
        if (merged && skin.keypadPlacard != null) {
            LinearLayout padCol = new LinearLayout(this);
            padCol.setOrientation(LinearLayout.VERTICAL);
            padCol.addView(keypadPlacard, matchWidth());
            padCol.addView(keypad, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            row.addView(padCol, padLp);
        } else {
            row.addView(keypad, padLp);
        }
    }

    /** Smallest width of 600 dp or more: a tablet, with room for the theme's extras. */
    private boolean tablet() {
        return getResources().getConfiguration().smallestScreenWidthDp >= 600;
    }

    private void setSystemBarsHidden(boolean hidden) {
        if (Build.VERSION.SDK_INT >= 30) {
            // Android 11 throws in getInsetsController() until the decor view exists (before setContentView)
            getWindow().getDecorView();
            WindowInsetsController c = getWindow().getInsetsController();
            if (c == null) return;
            if (hidden) {
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                c.hide(WindowInsets.Type.systemBars());
            } else {
                c.show(WindowInsets.Type.systemBars());
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(hidden
                    ? View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                      | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                      | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    : 0);
        }
    }

    private KeyButton key(int code, String label, String sub, String badge) {
        boolean repeat = code == K5ViewerProtocol.KEY_UP || code == K5ViewerProtocol.KEY_DOWN;
        KeyButton k = new KeyButton(this, code, label, sub, badge, repeat, this::sendKey);
        k.setHorizontal(arrowsHorizontal);
        keys.add(k);
        return k;
    }

    // ---- Skins ----

    private SharedPreferences prefs() {
        return getSharedPreferences("k5viewer", MODE_PRIVATE);
    }

    private void setArrowsPref(String choice) {
        arrowsPref = choice;
        prefs().edit().putString(PREF_ARROWS, choice).apply();
        updateArrows();
        // back to auto during a session: ask the radio if it has not answered yet
        UsbCdcLink l = link;
        if ("auto".equals(choice) && navLeftRight == null && l != null && firmwareVersion != null) {
            io.execute(() -> l.write(K5ViewerProtocol.navLayoutRequest(sessionTs)));
        }
    }

    /** The settings dialog: theme and arrow keys, applied as soon as they change. */
    private void showSettings(View anchor) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(24), dp(8), dp(24), dp(8));

        // arrow keys first: the short section stays visible above the long theme list
        content.addView(settingsHeader("Arrow keys"));
        RadioGroup arrows = new RadioGroup(this);
        for (int i = 0; i < ARROW_CHOICES.length; i++) {
            arrows.addView(settingsRadio(i, ARROW_TITLES[i], ARROW_CHOICES[i].equals(arrowsPref)));
        }
        arrows.setOnCheckedChangeListener((g, id) -> setArrowsPref(ARROW_CHOICES[id]));
        content.addView(arrows);

        content.addView(settingsHeader("Theme"));
        RadioGroup themes = new RadioGroup(this);
        for (int i = 0; i < Skin.ALL.length; i++) {
            themes.addView(settingsRadio(i, Skin.ALL[i].title, Skin.ALL[i] == skin));
        }
        themes.setOnCheckedChangeListener((g, id) -> setSkin(Skin.ALL[id]));
        content.addView(themes);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        Skin before = skin;
        new AlertDialog.Builder(this)
                .setTitle("Settings")
                .setView(scroll)
                .setPositiveButton("Done", null)
                // the new theme's start-up animation, once the dialog no longer hides the LCD
                .setOnDismissListener(d -> {
                    if (skin != before && animationsEnabled()) lcd.playBoot(skin.bootAnimation, forModel("UV-K5"));
                })
                .show();
    }

    private static final String FIRMWARE_URL = "https://github.com/armel/uv-k1-k5v3-firmware-custom";

    /** How to use the app, and the custom firmware it needs. */
    private void showHelp() {
        String html = "<p>K5 Viewer mirrors the screen of a Quansheng UV-K1 / UV-K5 V3 over USB "
                + "and drives the radio from the virtual keypad.</p>"
                + "<h5>Requirements</h5>"
                + "<p>The radio must run the <b>F4HWN custom firmware by Armel</b>, built with "
                + "K5Viewer and USB support (every preset except Custom):<br>"
                + "<a href=\"" + FIRMWARE_URL + "\">" + FIRMWARE_URL + "</a></p>"
                + "<p>Connect it with a <b>USB-C to USB-A OTG adapter</b> and a USB-A to USB-C data cable. "
                + "A direct USB-C to USB-C cable does not work.</p>"
                + "<h5>Getting started</h5>"
                + "<p>1. Turn the radio on and plug it into the phone.<br>"
                + "2. Allow K5 Viewer to open the device (tick \u201Calways\u201D).<br>"
                + "3. The radio's screen appears within a second. The two dots at the top mirror its red and green LEDs.</p>"
                + "<h5>Using the keypad</h5>"
                + "<p>\u2022 Tap a key: short press<br>"
                + "\u2022 Hold a key 0.5 s: long press (hold F to lock)<br>"
                + "\u2022 Hold an arrow key: repeated presses<br>"
                + "\u2022 Tap the screen: change the backlight color</p>"
                + "<h5>Layouts</h5>"
                + "<p>\u2022 Rotate left: screen and keypad side by side<br>"
                + "\u2022 Rotate right: screen only, fullscreen<br>"
                + "Turn the phone's auto-rotate on to switch layouts.</p>"
                + "<p>Themes and arrow keys are in Settings (gear icon). "
                + "PTT is not available: the firmware refuses it over USB for safety.</p>";
        TextView text = new TextView(this);
        text.setText(android.text.Html.fromHtml(html, android.text.Html.FROM_HTML_MODE_COMPACT));
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        text.setLineSpacing(0, 1.15f);
        text.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        text.setPadding(dp(24), dp(8), dp(24), dp(8));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(text);
        String version = "";
        try {
            version = " " + getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            // our own package: always there
        }
        new AlertDialog.Builder(this)
                .setTitle("K5 Viewer" + version)
                .setView(scroll)
                .setNeutralButton("Firmware page", (d, w) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(FIRMWARE_URL)));
                    } catch (android.content.ActivityNotFoundException ignored) {
                        // no browser
                    }
                })
                .setPositiveButton("Close", null)
                .show();
    }

    private TextView settingsHeader(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setAllCaps(true);
        t.setTextColor(0xFF80CBC4);
        t.setPadding(0, dp(16), 0, dp(4));
        if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        return t;
    }

    private RadioButton settingsRadio(int id, String text, boolean checked) {
        RadioButton r = new RadioButton(this);
        r.setId(id);
        r.setText(text);
        r.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        r.setMinHeight(dp(48));
        r.setChecked(checked);
        return r;
    }

    private void setSkin(Skin s) {
        if (s == skin) return;
        skin = s;
        prefs().edit().putString(PREF_SKIN, skin.id).apply();
        applySkin();
        mode = null; // the brand row and grooves depend on the skin
        arrange(currentMode());
    }

    private void applySkin() {
        GradientDrawable bodyBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, skin.bodyGradient);
        if (skin.bodyCornersDp != null) {
            float[] radii = new float[8];
            for (int i = 0; i < 4; i++) radii[2 * i] = radii[2 * i + 1] = dp(skin.bodyCornersDp[i]);
            bodyBg.setCornerRadii(radii);
        } else {
            bodyBg.setCornerRadius(dp(skin.bodyRadiusDp));
        }
        // Room for the big screws under the keypad, and for the power switch strip
        body.setPadding(dp(16), dp(12) + (skin.powerStrip ? dp(PocketArt.STRIP_DP) : 0),
                dp(16), dp(skin.hexScrews ? 34 : 16));
        if (skin.panelGradient == null) {
            bodyBg.setStroke(dp(3), skin.bodyStroke);
            body.setBackground(skin.powerStrip
                    ? new LayerDrawable(new Drawable[]{bodyBg, new PocketArt.PowerStrip(getResources().getDisplayMetrics().density)})
                    : bodyBg);
        } else {
            // Lighter outer frame around a darker inner panel
            bodyBg.setStroke(dp(1), skin.bodyStroke);
            GradientDrawable panel = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, skin.panelGradient);
            panel.setCornerRadius(dp(skin.bodyRadiusDp - 4));
            panel.setStroke(dp(1), 0xFF0E0F10);
            java.util.List<Drawable> layers = new java.util.ArrayList<>();
            layers.add(bodyBg);
            layers.add(panel);
            if (skin.weathered) layers.add(new Weathering(getResources().getDisplayMetrics().density));
            if (skin.screws) layers.add(skin.hexScrews
                    // UV-K1: just the two at the bottom; the brand plate has its own
                    ? new Screws(0, dp(5.5f), true).bottomOnly(dp(26), dp(15))
                    : new Screws(dp(7), dp(3)));
            LayerDrawable face = new LayerDrawable(layers.toArray(new Drawable[0]));
            int ix = dp(skin.panelInsetX), iy = dp(skin.panelInsetY);
            for (int i = 1; i < face.getNumberOfLayers(); i++) face.setLayerInset(i, ix, iy, ix, iy);
            body.setBackground(face);
        }

        status.setTextColor(skin.statusText);
        status.setBackground(skin.statusTape ? new Tape(getResources().getDisplayMetrics().density) : null);
        setStatus(statusMessage);
        status.setTypeface(skin.statusTape ? Typeface.create("sans-serif-condensed", Typeface.BOLD) : Typeface.DEFAULT);
        if (ledRed != null) setLeds(ledFlags);
        bannerVersion.setTextColor(skin.brandText);
        if (skin.topBanner) {
            GradientDrawable plate = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xFF17181A, skin.brandBg});
            plate.setCornerRadius(dp(6));
            plate.setStroke(dp(1), skin.brandStroke);
            header.setBackground(plate);
            header.setPadding(dp(12), dp(2), dp(4), dp(2));
        } else {
            header.setBackground(null);
            header.setPadding(0, 0, 0, 0);
        }
        grille.setPrintColor(skin.statusText);
        gear.setImageTintList(ColorStateList.valueOf(skin.icon));
        help.setImageTintList(ColorStateList.valueOf(skin.icon));

        brandName.setTextColor(skin.brandText);
        brandName.setTypeface(Typeface.create(Typeface.SANS_SERIF, skin.brandItalic ? Typeface.BOLD_ITALIC : Typeface.BOLD));
        if (skin.brandBg != 0) {
            GradientDrawable brandBg = new GradientDrawable();
            brandBg.setColor(skin.brandBg);
            brandBg.setCornerRadius(dp(6));
            if (skin.brandStroke != 0) brandBg.setStroke(dp(1), skin.brandStroke);
            brandName.setBackground(brandBg);
            brandName.setPadding(dp(16), dp(2), dp(16), dp(2));
        } else {
            brandName.setBackground(null);
            brandName.setPadding(0, 0, 0, 0);
        }
        // A weighted spacer would stretch the row to the full width
        brandSpacer.setVisibility(skin.model != null && !(mode == Mode.LANDSCAPE && skin.mergedRowLandscape) ? View.VISIBLE : View.GONE);
        for (View screw : brandScrews) screw.setVisibility(skin.brandScrews ? View.VISIBLE : View.GONE);
        model.setText(forModel(skin.model));
        model.setTextColor(skin.statusText);
        caption.setVisibility(skin.caption != null ? View.VISIBLE : View.GONE);
        caption.setText(skin.caption);
        caption.setTextColor(skin.statusText);
        GradientDrawable plate = skin.captionPlate != null
                ? new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, skin.captionPlate)
                : skin.brandBg != 0
                ? new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{skin.brandBg, skin.brandBg})
                : new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF2C2E32, 0xFF242629});
        plate.setCornerRadius(dp(3));
        plate.setStroke(dp(1), skin.captionPlate != null ? 0xFF4A5155
                : skin.brandStroke != 0 ? skin.brandStroke : 0xFF0E0F10);
        if (skin.brandBg != 0) caption.setTextColor(skin.brandText);
        if (skin.captionText != 0) caption.setTextColor(skin.captionText);
        caption.setBackground(skin.captionPlain ? null : plate);
        firmware.setTypeface(caption.getTypeface());
        firmware.setTextColor(caption.getCurrentTextColor());
        firmware.setBackground(skin.captionPlain ? null : plate.getConstantState().newDrawable().mutate());

        GradientDrawable bezelBg = new GradientDrawable();
        bezelBg.setColor(skin.bezelBg);
        if (skin.pocketBezel) {
            bezel.setBackground(new PocketArt.Bezel(getResources().getDisplayMetrics().density, skin.bezelBg));
            bezel.setPadding(dp(PocketArt.Bezel.SIDE_DP), dp(PocketArt.Bezel.TOP_DP),
                    dp(PocketArt.Bezel.SIDE_DP), dp(PocketArt.Bezel.BOTTOM_DP));
        } else if (skin.panelGradient == null) {
            bezelBg.setCornerRadius(dp(12));
            if (skin.bezelStroke != 0) bezelBg.setStroke(dp(2), skin.bezelStroke);
            bezel.setBackground(bezelBg);
            bezel.setPadding(dp(10), dp(10), dp(10), dp(10));
        } else if (skin.bezelCrt) {
            // Thick rounded rubber surround, a dark gasket, and the CRT glass rounded inside it
            int pad = dp(20);
            GradientDrawable rubber = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xFF3A3D2A, skin.bezelBg, 0xFF1C1E14});
            rubber.setCornerRadius(dp(28));
            rubber.setStroke(dp(1), skin.bezelStroke);
            GradientDrawable gasket = new GradientDrawable();
            gasket.setCornerRadius(dp(18));
            gasket.setColor(0xFF0A0B06);
            gasket.setStroke(dp(1), 0xFF4A4D3A);
            LayerDrawable frame = new LayerDrawable(new Drawable[]{rubber, gasket, new Screws(dp(10), dp(3))});
            frame.setLayerInset(1, pad - dp(6), pad - dp(6), pad - dp(6), pad - dp(6));
            bezel.setBackground(frame);
            bezel.setPadding(pad, pad, pad, pad);
        } else if (skin.bezelChrome) {
            // A plate of the panel color with screws, a worn chrome ring, a dark lip at the glass
            int pad = dp(18);
            bezelBg.setCornerRadius(dp(6));
            bezelBg.setStroke(dp(1), skin.bezelStroke);
            GradientDrawable chrome = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFFD9DEDE, 0xFF8E9696, 0xFFB8BFBF, 0xFF6C7474});
            chrome.setCornerRadius(dp(12));
            chrome.setStroke(dp(1), 0xFF1A1E1E);
            GradientDrawable lip = new GradientDrawable();
            lip.setCornerRadius(dp(8));
            lip.setColor(0xFF050607);
            lip.setStroke(dp(1), 0xFF3C4242);
            LayerDrawable frame = new LayerDrawable(new Drawable[]{bezelBg, chrome, lip, new Screws(dp(7), dp(3))});
            frame.setLayerInset(1, dp(10), dp(10), dp(10), dp(10));
            frame.setLayerInset(2, pad - dp(2), pad - dp(2), pad - dp(2), pad - dp(2));
            bezel.setBackground(frame);
            bezel.setPadding(pad, pad, pad, pad);
        } else {
            // Thick black bezel with a grey rim, and a dark ring around the glass
            int pad = skin.bezelScrews ? dp(16) : dp(12);
            bezelBg.setCornerRadius(skin.bezelScrews ? dp(6) : dp(14));
            bezelBg.setStroke(dp(1), skin.bezelStroke);
            GradientDrawable glassRing = new GradientDrawable();
            glassRing.setCornerRadius(dp(4));
            glassRing.setStroke(dp(2), 0xFF2A2C30);
            LayerDrawable frame = skin.bezelScrews
                    ? new LayerDrawable(new Drawable[]{bezelBg, glassRing, new Screws(dp(8), dp(3))})
                    : new LayerDrawable(new Drawable[]{bezelBg, glassRing});
            int ring = pad - dp(3);
            frame.setLayerInset(1, ring, ring, ring, ring);
            bezel.setBackground(frame);
            bezel.setPadding(pad, pad, pad, pad);
        }
        if (skin.lcdTheme >= 0) lcd.setTheme(skin.lcdTheme);
        // a CRT's glass has rounded corners
        if (skin.bezelCrt || skin.roundGlass) {
            int r = dp(skin.bezelCrt ? 14 : 10);
            lcd.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View v, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r);
                }
            });
            lcd.setClipToOutline(true);
        } else {
            lcd.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
            lcd.setClipToOutline(false);
        }
        lcdCaption.setVisibility(skin.lcdCaption != null ? View.VISIBLE : View.GONE);
        lcdCaption.setText(skin.lcdCaption);
        lcdCaption.setTextColor(skin.statusText);
        if (skin.lcdCaptionBand) {
            lcdCaption.setBackground(captionBand());
            lcdCaption.setPadding(0, dp(5), dp(10), dp(6));
        } else {
            lcdCaption.setBackground(null);
            lcdCaption.setPadding(0, dp(4), dp(4), 0);
        }

        // Key modules: black avionics-style boxes around the side keys and the keypad
        for (View m : new View[]{sideKeys, keypad}) {
            if (skin.keyGrid) {
                // engraved lines between the cells: 4 x 4 keypad, the two side keys
                m.setBackground(m == keypad ? new KeyGrid(4, 4, dp(1)) : new KeyGrid(2, 1, dp(1)));
                m.setPadding(0, 0, 0, 0);
                continue;
            }
            if (skin.moduleBg == 0) {
                m.setBackground(null);
                m.setPadding(0, 0, 0, 0);
                continue;
            }
            GradientDrawable box = new GradientDrawable();
            box.setColor(skin.moduleBg);
            box.setCornerRadius(dp(5));
            box.setStroke(dp(1), skin.moduleStroke != 0 ? skin.moduleStroke : skin.bezelStroke);
            int pad = m == keypad ? dp(14) : dp(5);
            m.setBackground(m == keypad
                    ? new LayerDrawable(new Drawable[]{box, new Screws(dp(7), dp(2.5f))}) : box);
            m.setPadding(pad, m == keypad ? dp(10) : dp(3), pad, m == keypad ? dp(10) : dp(3));
        }

        for (KeyButton k : keys) k.setSkin(skin);
    }

    /**
     * The caption row. On a band it reaches the inner panel's edges (the body padding
     * minus the frame width), except on the right in landscape where the keypad follows.
     */
    private LinearLayout.LayoutParams captionLp(boolean landscape) {
        LinearLayout.LayoutParams lp = matchWidth();
        if (skin.lcdCaptionBand) {
            int out = dp(16) - dp(skin.panelInsetX);
            lp.setMargins(-out, dp(8), landscape ? 0 : -out, 0);
        }
        return lp;
    }

    /**
     * A step in the faceplate: the raised upper part ends in a lit edge, slopes down
     * across the band, and casts a shadow onto the lower part.
     */
    private Drawable captionBand() {
        GradientDrawable slope = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF8E8C86, 0xFF75736D, 0xFF5E5C57});
        GradientDrawable edge = new GradientDrawable();
        edge.setColor(0x66FFFFFF);
        GradientDrawable shadow = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xB0000000, 0x00000000});
        GradientDrawable topShade = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x50000000, 0x00000000});
        LayerDrawable band = new LayerDrawable(new Drawable[]{slope, topShade, edge, shadow});
        // a soft shade just under the LCD bezel, then the lit edge of the step
        band.setLayerGravity(1, Gravity.TOP | Gravity.FILL_HORIZONTAL);
        band.setLayerHeight(1, dp(3));
        band.setLayerGravity(2, Gravity.TOP | Gravity.FILL_HORIZONTAL);
        band.setLayerHeight(2, dp(1));
        band.setLayerInsetTop(2, dp(3));
        // the shadow cast on the lower plate, just below the band
        band.setLayerGravity(3, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL);
        band.setLayerHeight(3, dp(3));
        return band;
    }

    /** Engraved lines between the cells of a grid of equal columns and rows (not around it). */
    private static final class KeyGrid extends Drawable {
        private final int cols, rows;
        private final float line;
        private final Paint paint = new Paint();

        KeyGrid(int cols, int rows, float line) {
            this.cols = cols;
            this.rows = rows;
            this.line = line;
        }

        @Override
        public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float inset = line * 4;
            for (int i = 1; i < cols; i++) {
                float x = b.left + b.width() * i / (float) cols;
                paint.setColor(0x50000000);
                canvas.drawRect(x - line, b.top + inset, x, b.bottom - inset, paint);
                paint.setColor(0x80E8EEF0);
                canvas.drawRect(x, b.top + inset, x + line, b.bottom - inset, paint);
            }
            for (int j = 1; j < rows; j++) {
                float y = b.top + b.height() * j / (float) rows;
                paint.setColor(0x50000000);
                canvas.drawRect(b.left + inset, y - line, b.right - inset, y, paint);
                paint.setColor(0x80E8EEF0);
                canvas.drawRect(b.left + inset, y, b.right - inset, y + line, paint);
            }
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(android.graphics.ColorFilter cf) {}
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /**
     * A strip of masking tape: cream paper, slightly tilted, with torn ends and a little
     * shading where it lifts off the panel.
     */
    private static final class Tape extends Drawable {
        private final float density;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path = new android.graphics.Path();

        Tape(float density) {
            this.density = density;
        }

        @Override
        public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float w = b.width(), h = b.height(), tear = density * 2.5f;
            canvas.save();
            canvas.rotate(-1.2f, b.exactCenterX(), b.exactCenterY());
            path.reset();
            path.moveTo(b.left + tear * 0.4f, b.top);
            path.lineTo(b.right - tear * 0.6f, b.top + density);
            // torn right end
            for (int k = 1; k <= 4; k++) {
                path.lineTo(b.right - (k % 2 == 0 ? tear : 0), b.top + h * k / 4f);
            }
            path.lineTo(b.left + tear * 0.5f, b.bottom - density * 0.5f);
            // torn left end
            for (int k = 3; k >= 1; k--) {
                path.lineTo(b.left + (k % 2 == 0 ? tear : 0), b.top + h * k / 4f);
            }
            path.close();
            paint.setShader(null);
            paint.setColor(0x40000000);
            canvas.save();
            canvas.translate(density * 0.8f, density * 1.2f);
            canvas.drawPath(path, paint);
            canvas.restore();
            paint.setShader(new android.graphics.LinearGradient(b.left, b.top, b.left, b.bottom,
                    0xFFEFE8D2, 0xFFDCD2B6, android.graphics.Shader.TileMode.CLAMP));
            canvas.drawPath(path, paint);
            // the ends, where it lifts a little, are darker
            paint.setShader(new android.graphics.LinearGradient(b.left, 0, b.left + w * 0.12f, 0,
                    0x22000000, 0, android.graphics.Shader.TileMode.CLAMP));
            canvas.drawPath(path, paint);
            paint.setShader(new android.graphics.LinearGradient(b.right, 0, b.right - w * 0.12f, 0,
                    0x22000000, 0, android.graphics.Shader.TileMode.CLAMP));
            canvas.drawPath(path, paint);
            canvas.restore();
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(android.graphics.ColorFilter cf) {}
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** An engraved line: dark on one side, light on the other, along its longer side. */
    private static final class Groove extends View {
        private final Paint paint = new Paint();

        Groove(Context context) {
            super(context);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            boolean horizontal = w >= h;
            int half = (horizontal ? h : w) / 2;
            paint.setColor(0xFF0B0C0D);
            if (horizontal) canvas.drawRect(0, 0, w, half, paint);
            else canvas.drawRect(0, 0, half, h, paint);
            paint.setColor(0xFF34373B);
            if (horizontal) canvas.drawRect(0, half, w, h, paint);
            else canvas.drawRect(half, 0, w, h, paint);
        }
    }

    private TextView placard() {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        t.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        t.setLetterSpacing(0.3f);
        t.setPadding(dp(4), 0, 0, dp(4));
        return t;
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
