package com.f4hwn.k5viewer;

/** Colors and shapes of the radio chrome around the LCD. */
final class Skin {

    final String id;
    final String title;

    // Body
    final int[] bodyGradient;
    final int bodyStroke;
    final float bodyRadiusDp;
    // Status row
    final int statusText;
    final int icon;
    // Brand plate
    final int brandText;
    final int brandBg;
    final int brandStroke;
    final boolean brandItalic;
    // LCD bezel
    final int bezelBg;
    final int bezelStroke;
    // Keys
    final int keyCap;
    final int keyCapTop;
    final int keyCapPressed;
    final int keyRim;
    final int keyEdge;
    final int keyPrint;
    final int keySubPrint;
    /** Corner radius relative to the key height. */
    final float keyRadius;
    final boolean keyItalic;
    /** Sub-label printed under the main label instead of right of it. */
    final boolean keyStacked;
    /** Flat panel keys: a dark ring around the key instead of a drop shadow below. */
    boolean keyFlat;
    /**
     * Annunciator push-buttons: a thick black frame around a smoked glass window
     * with a glowing legend; the window lights up while pressed.
     */
    boolean keyAnnunciator;
    /** Glow behind the window of a pressed annunciator key. */
    int keyLit;
    /** In landscape, a narrower keypad column (larger LCD) with keys filling their cell width. */
    boolean keyLandscapeWide;
    /** In landscape, a speaker grille with MIC / PHONES sockets left of the LCD. */
    boolean speakerPanel;
    /** Keep the brand-row layout of a model, but don't print the model name. */
    boolean modelHidden;
    /** Bold print instead of the medium-weight stacked print. */
    boolean keyBoldPrint;
    /** Stacked sub-labels printed in capitals ("BAND" instead of "Band"). */
    boolean keySubCaps;
    /** Light reflection along the top edge of the cap (0 = none). */
    int keyHighlight;
    /** Print size relative to the stacked layout default. */
    float keyPrintScale = 1f;
    /** Darker inner panel inset in the body, leaving a lighter frame around it (null = none). */
    int[] panelGradient;
    /** Model name printed next to the brand, and a small caption plate (null = none). */
    String model;
    String caption;
    /** Print of the caption plate (0 = the status text, or the brand text on a brand plate). */
    int captionText;
    /**
     * Own cap colors for the lettered keys (M / up / down / EXIT): {cap, capTop, capPressed}
     * for A, then B, C, D (null = all keys alike).
     */
    int[] badgeCaps;
    /** Letters printed for the badges A, B, C, D (null entry = no badge; null = as printed on the radio). */
    String[] badgeLabels;
    /**
     * Badges as large letters outside the cap's top-right corner, in this color, set in a
     * notch of the body color cut into the cap (0 = boxed letters on the cap).
     */
    int badgeOutside;
    /** Body corner radii in dp: top-left, top-right, bottom-right, bottom-left (null = bodyRadiusDp). */
    float[] bodyCornersDp;
    /** Power switch strip across the top of the body ({@link PocketArt.PowerStrip}). */
    boolean powerStrip;
    /** Slate screen surround with the striped title and the battery LED ({@link PocketArt.Bezel}). */
    boolean pocketBezel;
    /** Keys as circles, centered in their cells, instead of filling them. */
    boolean keyRound;
    /** Side keys as slim tilted pills with their name printed under them, in this color ({@link #sidePillPrint}). */
    boolean sidePills;
    int sidePillPrint;
    /** Backlight to switch to when the skin is applied (-1 = keep). */
    int lcdTheme = -1;
    /** Engraved lines between the faceplate sections. */
    boolean grooves;
    /** Screw heads in the corners of the panel, the LCD bezel and the key modules. */
    boolean screws;
    /** Hex socket screws instead of slotted ones. */
    boolean hexScrews;
    /** Screws on the LCD bezel and the keypad module too. */
    boolean bezelScrews;
    /** Width of the outer frame around the inner panel (sides, top and bottom). */
    float panelInsetX = 5, panelInsetY = 5;
    /** Small print under the LCD, right-aligned (null = none). */
    String lcdCaption;
    /** Screws on both sides of the brand plate. */
    boolean brandScrews;
    /** In landscape, drop the brand row (and its screws) to give the LCD more height. */
    boolean brandHiddenLandscape;
    /**
     * The status row is a full-width plate across the top of the panel: LEDs and
     * connection state, the firmware version, then the gear.
     */
    boolean topBanner;
    /**
     * In landscape, LEDs, status, brand, version and gear share one row, and the model
     * name moves to a stencil placard above the LCD (with another above the keypad).
     */
    boolean mergedRowLandscape;
    String lcdPlacard;
    String keypadPlacard;
    /** LEDs set in black rings, dimmed in their ring when off. */
    boolean ledRings;
    /** The LCD caption sits on a horizontal step in the faceplate. */
    boolean lcdCaptionBand;
    /** Background of the black boxes the side keys and the keypad sit in (0 = none). */
    int moduleBg;
    /** Outline of the key module boxes (0 = the bezel stroke). */
    int moduleStroke;
    /** Chipped paint, scratches and grime on the panel and the key frames ({@link Weathering}). */
    boolean weathered;
    /** A chrome ring around the LCD glass, on a plate of the panel color. */
    boolean bezelChrome;
    /** Caption and firmware version printed straight on the panel instead of on small plates. */
    boolean captionPlain;
    /** Side key annunciators behind colored glass: {glass top, glass bottom, lit glass, print} (null = like the keypad). */
    int[] sideGlass;
    /** Key print glows like the screen. */
    boolean keyGlow;
    /** Side keys as round orange lamps in chrome rings, their name printed on the body beside them. */
    boolean sideLamps;
    /** A thick rounded rubber surround with a rounded CRT glass inside. */
    boolean bezelCrt;
    /** Start-up animation on the LCD ({@link BootAnimation}). */
    int bootAnimation = BootAnimation.NONE;
    /** The connection status written on a strip of masking tape stuck on the panel. */
    boolean statusTape;
    /** Caption plate as a light metal tag: {top, bottom} (null = dark plate). */
    int[] captionPlate;
    /** Chrome guard rails on both sides of each side key lamp ({@link #sideLamps}). */
    boolean lampGuards;
    /** Each key on a square metal mount screwed to the panel, its badge on a tab at the mount's corner. */
    boolean keyMounts;
    /** Engraved lines between the keypad's cells and between the side keys. */
    boolean keyGrid;
    /** LCD glass with rounded corners. */
    boolean roundGlass;
    /** On tablets in portrait, the console's slanted speaker slots under the keypad, in the bottom-right corner. */
    boolean speakerSlots;

    private Skin(String id, String title, int[] bodyGradient, int bodyStroke, float bodyRadiusDp,
                 int statusText, int icon,
                 int brandText, int brandBg, int brandStroke, boolean brandItalic,
                 int bezelBg, int bezelStroke,
                 int keyCap, int keyCapTop, int keyCapPressed, int keyRim, int keyEdge,
                 int keyPrint, int keySubPrint, float keyRadius, boolean keyItalic, boolean keyStacked) {
        this.id = id;
        this.title = title;
        this.bodyGradient = bodyGradient;
        this.bodyStroke = bodyStroke;
        this.bodyRadiusDp = bodyRadiusDp;
        this.statusText = statusText;
        this.icon = icon;
        this.brandText = brandText;
        this.brandBg = brandBg;
        this.brandStroke = brandStroke;
        this.brandItalic = brandItalic;
        this.bezelBg = bezelBg;
        this.bezelStroke = bezelStroke;
        this.keyCap = keyCap;
        this.keyCapTop = keyCapTop;
        this.keyCapPressed = keyCapPressed;
        this.keyRim = keyRim;
        this.keyEdge = keyEdge;
        this.keyPrint = keyPrint;
        this.keySubPrint = keySubPrint;
        this.keyRadius = keyRadius;
        this.keyItalic = keyItalic;
        this.keyStacked = keyStacked;
    }

    /** The UV-K1 / K5 V3 handheld: gunmetal faceplate between rubber grips, glossy black keys, white print. */
    static final Skin UV_K1 = new Skin("uvk1", "UV-K1",
            new int[]{0xFF2A2B2D, 0xFF1D1E20, 0xFF151617}, 0xFF0A0A0B, 28,
            0xFFE4E3DF, 0xFFE4E3DF,
            0xFFF6F6F4, 0xFF0C0D0E, 0xFF2E3032, true,
            0xFF070808, 0xFF3A3B3D,
            0xFF111214, 0xFF2C2E31, 0xFF26282B, 0xFF040405, 0xFF3C3E41,
            0xFFF6F6F4, 0xFFF6F6F4, 0.30f, false, false);

    /** A base-station transceiver: matte black faceplate, rounded charcoal keys with a light edge, bold white print. */
    static final Skin DESK = new Skin("desk", "Desk transceiver",
            new int[]{0xFF4A4D52, 0xFF35373B, 0xFF282A2D}, 0xFF0C0D0E, 14,
            0xFFB4B8BD, 0xFFB4B8BD,
            0xFFF2F3F4, 0, 0, false,
            0xFF060707, 0xFF55595F,
            0xFF1C1E21, 0xFF34373B, 0xFF16181A, 0xFF050606, 0xFF5E6268,
            0xFFF6F7F8, 0xFFD2D5D9, 0.26f, false, true);

    static {
        UV_K1.keyPrintScale = 0.85f;
        UV_K1.keyHighlight = 0x26FFFFFF;
        UV_K1.panelGradient = new int[]{0xFF7C7A75, 0xFF67655F, 0xFF57554F};
        UV_K1.panelInsetX = 10;
        UV_K1.screws = true;
        UV_K1.hexScrews = true;
        UV_K1.lcdTheme = 0; // white backlight
        UV_K1.bootAnimation = BootAnimation.CAT;
        UV_K1.brandScrews = true;
        UV_K1.brandHiddenLandscape = true;
        UV_K1.topBanner = true;
        DESK.keyFlat = true;
        DESK.keyHighlight = 0x18FFFFFF;
        DESK.keyPrintScale = 0.84f;
        DESK.keyBoldPrint = true;
        DESK.keySubCaps = true;
        DESK.keyLandscapeWide = true;
        DESK.speakerPanel = true;
        DESK.panelGradient = new int[]{0xFF232528, 0xFF1D1F21, 0xFF18191B};
        DESK.model = "UV-K5";
        DESK.caption = "TRANSCEIVER";
        DESK.modelHidden = true;
        DESK.lcdTheme = LcdView.THEME_AMBER;
        DESK.bootAnimation = BootAnimation.SURFACE;
        DESK.grooves = true;
    }

    /**
     * A weathered military field set: chipped teal paint, cream stencil lettering, a chrome
     * LCD bezel, worn black keys with amber print and copper glass side keys.
     */
    static final Skin COCKPIT = new Skin("cockpit", "Cockpit",
            new int[]{0xFF2F625B, 0xFF26524C, 0xFF1D413C}, 0xFF0B1513, 22,
            0xFFE0D4AE, 0xFFE0D4AE,
            0xFFE6DAB4, 0, 0, false,
            0x24000000, 0xFF14201E,
            0xFF121212, 0xFF262625, 0xFF2A1A0A, 0xFF070707, 0xFF55585A,
            0xFFF4A65A, 0xFFF0A055, 0.10f, false, true);

    static {
        COCKPIT.keyFlat = true;
        COCKPIT.keyAnnunciator = true;
        COCKPIT.keyLit = 0xFFB8641A;
        COCKPIT.keyHighlight = 0x14FFFFFF;
        COCKPIT.keyPrintScale = 1.0f;
        COCKPIT.mergedRowLandscape = true;
        COCKPIT.lcdPlacard = "COM \u00B7 UV-K5";
        COCKPIT.keypadPlacard = "KEYPAD";
        COCKPIT.ledRings = true;
        COCKPIT.panelGradient = new int[]{0xFF4A958B, 0xFF3F877D, 0xFF34756C};
        COCKPIT.model = "UV-K5";
        COCKPIT.caption = "VHF/UHF COMM";
        COCKPIT.captionPlain = true;
        COCKPIT.lcdTheme = LcdView.THEME_DARK;
        COCKPIT.bootAnimation = BootAnimation.RADAR;
        COCKPIT.screws = true;
        COCKPIT.bezelScrews = true;
        COCKPIT.bezelChrome = true;
        COCKPIT.moduleBg = 0x1E000000;
        COCKPIT.moduleStroke = 0x40000000;
        COCKPIT.weathered = true;
        COCKPIT.sideGlass = new int[]{0xFFC98A58, 0xFF9A5A32, 0xFFE8A060, 0xFFF6E2C4};
    }

    /**
     * A late-90s desktop media player (Winamp-inspired): dark slate window frame, gold
     * title plate, sunken black display with green print, bevelled grey buttons.
     */
    static final Skin PLAYER = new Skin("player", "Quansheng-amp",
            new int[]{0xFF3C3C54, 0xFF2C2C40, 0xFF20202F}, 0xFF08080E, 6,
            0xFF00D418, 0xFFD9C27A,
            0xFFE9D38C, 0xFF14141F, 0xFFB09A55, false,
            0xFF000000, 0xFF6A6A86,
            0xFFA3A4B4, 0xFFD4D5E0, 0xFF7E7F92, 0xFF101018, 0xFFEDEEF6,
            0xFF16161F, 0xFF34345A, 0.08f, false, true);

    static {
        PLAYER.keyHighlight = 0x55FFFFFF;
        PLAYER.keyPrintScale = 0.82f;
        PLAYER.keyBoldPrint = true;
        PLAYER.keySubCaps = true;
        PLAYER.panelGradient = new int[]{0xFF2A2A3D, 0xFF232334, 0xFF1C1C2A};
        PLAYER.panelInsetX = 6;
        PLAYER.panelInsetY = 6;
        PLAYER.model = "UV-K5";
        PLAYER.caption = "STEREO \u00B7 128 KBPS";
        PLAYER.lcdTheme = LcdView.THEME_PLAYER;
        PLAYER.bootAnimation = BootAnimation.SPECTRUM;
        PLAYER.grooves = true;
        PLAYER.keyLandscapeWide = true;
    }

    /**
     * The original handheld game console (Game Boy-inspired): warm grey shell with a large
     * bottom-right corner and the power switch strip, slate screen surround with the battery
     * LED, olive dot-matrix screen, red / yellow / green / blue lettered keys, charcoal keys.
     */
    static final Skin POCKET = new Skin("pocket", "Quansheng Boy",
            new int[]{0xFFCFCCC4, 0xFFC6C3BA, 0xFFBBB8AF}, 0xFF8E8B82, 12,
            0xFF3A3A42, 0xFF3A3A42,
            0xFF2B2C33, 0, 0, true,
            0xFF5A5C68, 0,
            0xFF2A2B30, 0xFF46474D, 0xFF1A1B1E, 0xFF111216, 0xFF55565D,
            0xFFF4F4F6, 0xFFE4E4E8, 0.5f, false, true);

    static {
        POCKET.keyHighlight = 0x30FFFFFF;
        POCKET.keyPrintScale = 0.84f;
        POCKET.keyBoldPrint = true;
        POCKET.keySubCaps = true;
        // all four the magenta of the console's A / B buttons
        int[] magenta = {0xFFA3235C, 0xFFC4447C, 0xFF7C1A46};
        POCKET.badgeCaps = new int[12];
        for (int i = 0; i < 4; i++) System.arraycopy(magenta, 0, POCKET.badgeCaps, 3 * i, 3);
        // the console's A and B buttons: M and EXIT
        POCKET.badgeLabels = new String[]{"A", null, null, "B"};
        POCKET.badgeOutside = 0xFF8E8B83;
        POCKET.bodyCornersDp = new float[]{12, 12, 72, 12};
        POCKET.powerStrip = true;
        POCKET.pocketBezel = true;
        POCKET.keyRound = true;
        POCKET.sidePills = true;
        POCKET.sidePillPrint = 0xFF2E3080;
        POCKET.model = "UV-K5";
        POCKET.caption = "SUPER K5";
        POCKET.captionText = 0xFFE4E4EA;
        POCKET.lcdTheme = LcdView.THEME_DMG;
        POCKET.bootAnimation = BootAnimation.BOOT_SCROLL;
        POCKET.keyLandscapeWide = true;
        // landscape: no brand / model / caption row, the LCD takes its height
        POCKET.brandHiddenLandscape = true;
        POCKET.speakerSlots = true;
    }

    /**
     * A rugged wrist-worn field computer: olive-drab shell, a green phosphor CRT in a thick
     * rubber surround, rubber keys with glowing green print and round orange lamp side keys.
     */
    static final Skin WRIST = new Skin("wrist", "Quansheng-PIP",
            new int[]{0xFF5C6040, 0xFF4B4F33, 0xFF3B3E27}, 0xFF16170D, 26,
            0xFFE2DDC2, 0xFFE2DDC2,
            0xFFE8E2C6, 0, 0, true,
            0xFF2C2E20, 0xFF121309,
            0xFF2B2D22, 0xFF45483A, 0xFF1C1D15, 0xFF0E0F09, 0xFF5A5D47,
            0xFF4CFF84, 0xFF4CFF84, 0.22f, false, true);

    static {
        WRIST.keyHighlight = 0x22FFFFFF;
        WRIST.keyPrintScale = 0.86f;
        WRIST.keyBoldPrint = true;
        WRIST.keySubCaps = true;
        WRIST.keyGlow = true;
        WRIST.sideLamps = true;
        WRIST.bezelCrt = true;
        WRIST.panelGradient = new int[]{0xFF52563A, 0xFF474B31, 0xFF3D4029};
        WRIST.panelInsetX = 8;
        WRIST.panelInsetY = 8;
        WRIST.screws = true;
        WRIST.hexScrews = false;
        WRIST.grooves = true;
        WRIST.ledRings = true;
        WRIST.model = "UV-K5";
        WRIST.modelHidden = true;
        WRIST.caption = "MODEL K-5";
        WRIST.captionText = 0xFFE2DDC2;
        WRIST.lcdTheme = LcdView.THEME_TERMINAL;
        WRIST.bootAnimation = BootAnimation.SIGNAL_LOCK;
        WRIST.keyLandscapeWide = true;
        // landscape: no brand / caption row, the LCD takes its height
        WRIST.brandHiddenLandscape = true;
    }

    /**
     * Maximum legibility: pure black faceplate, pure white flat keys with bold black print
     * (21:1), a bright yellow pressed state, white outlines and a black-on-white LCD.
     */
    static final Skin HIGH_CONTRAST = new Skin("contrast", "High contrast",
            new int[]{0xFF000000, 0xFF000000, 0xFF000000}, 0xFFFFFFFF, 12,
            0xFFFFFFFF, 0xFFFFFFFF,
            0xFFFFFFFF, 0xFF000000, 0xFFFFFFFF, false,
            0xFF000000, 0xFFFFFFFF,
            0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFD600, 0xFF000000, 0,
            0xFF000000, 0xFF000000, 0.18f, false, true);

    static {
        HIGH_CONTRAST.keyFlat = true;
        HIGH_CONTRAST.keyBoldPrint = true;
        HIGH_CONTRAST.keySubCaps = true;
        HIGH_CONTRAST.keyPrintScale = 0.95f;
        HIGH_CONTRAST.keyLandscapeWide = true;
        HIGH_CONTRAST.lcdTheme = LcdView.THEME_HIGH_CONTRAST;
        HIGH_CONTRAST.bootAnimation = BootAnimation.PROGRESS;
    }

    /**
     * A lunar lander's control panel: worn light grey paint, a screwed gunmetal bezel around a
     * green scope CRT with a reticle, the status on masking tape, orange lamps between chrome
     * guards, charcoal keys with cream print on screwed metal mounts.
     */
    static final Skin LUNAR = new Skin("lunar", "Lunar Lander",
            new int[]{0xFF6F787C, 0xFF60696D, 0xFF51595D}, 0xFF181B1D, 22,
            0xFF1E2224, 0xFF1E2224,
            0xFF22262A, 0, 0, true,
            0xFF2F3437, 0xFF0D0F10,
            0xFF33373A, 0xFF4B5054, 0xFF222527, 0xFF0B0C0D, 0xFF5F6569,
            0xFFF2E7CB, 0xFFF2E7CB, 0.14f, false, true);

    static {
        LUNAR.keyHighlight = 0x1CFFFFFF;
        LUNAR.keyPrintScale = 0.84f;
        LUNAR.keyBoldPrint = true;
        LUNAR.keySubCaps = true;
        LUNAR.keyMounts = true;
        LUNAR.keyGrid = true;
        LUNAR.panelGradient = new int[]{0xFF9AA4A8, 0xFF8F999D, 0xFF838D91};
        LUNAR.panelInsetX = 6;
        LUNAR.panelInsetY = 6;
        LUNAR.weathered = true;
        LUNAR.screws = true;
        LUNAR.bezelScrews = true;
        LUNAR.roundGlass = true;
        LUNAR.grooves = true;
        LUNAR.ledRings = true;
        LUNAR.statusTape = true;
        LUNAR.sideLamps = true;
        LUNAR.lampGuards = true;
        LUNAR.model = "UV-K5";
        LUNAR.modelHidden = true;
        LUNAR.caption = "MODEL K-5";
        LUNAR.captionText = 0xFF1E2224;
        LUNAR.captionPlate = new int[]{0xFFDDE1E2, 0xFFB4BABD};
        LUNAR.lcdTheme = LcdView.THEME_SCOPE;
        LUNAR.bootAnimation = BootAnimation.LANDER;
        LUNAR.keyLandscapeWide = true;
        LUNAR.brandHiddenLandscape = true;
    }

    static final Skin[] ALL = {UV_K1, HIGH_CONTRAST, COCKPIT, PLAYER, POCKET, WRIST, LUNAR, DESK};

    static Skin byId(String id) {
        for (Skin s : ALL) if (s.id.equals(id)) return s;
        return UV_K1;
    }
}
