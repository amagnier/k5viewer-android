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
    static final Skin HANDHELD = new Skin("handheld", "Handheld",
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
        HANDHELD.keyPrintScale = 0.85f;
        HANDHELD.keyHighlight = 0x26FFFFFF;
        HANDHELD.panelGradient = new int[]{0xFF7C7A75, 0xFF67655F, 0xFF57554F};
        HANDHELD.panelInsetX = 10;
        HANDHELD.screws = true;
        HANDHELD.hexScrews = true;
        HANDHELD.lcdTheme = 0; // white backlight
        HANDHELD.brandScrews = true;
        HANDHELD.brandHiddenLandscape = true;
        HANDHELD.topBanner = true;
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
        DESK.grooves = true;
    }

    /** An aircraft instrument panel: cockpit green, black avionics boxes, amber annunciator keys. */
    static final Skin COCKPIT = new Skin("cockpit", "Cockpit",
            new int[]{0xFF2C333B, 0xFF1C2127, 0xFF14171B}, 0xFF07080A, 22,
            0xFF16201B, 0xFF16201B,
            0xFFF2F2F0, 0xFF0D0E0F, 0xFF3A3D40, false,
            0xFF0B0C0D, 0xFF2E3135,
            0xFF1A1816, 0xFF221F1C, 0xFF2A1A0A, 0xFF050505, 0xFF3A3C3F,
            0xFFFFA43A, 0xFFE8892A, 0.06f, false, true);

    static {
        COCKPIT.keyFlat = true;
        COCKPIT.keyAnnunciator = true;
        COCKPIT.keyLit = 0xFFB8641A;
        COCKPIT.keyHighlight = 0x1CFFFFFF;
        COCKPIT.keyPrintScale = 1.0f;
        COCKPIT.mergedRowLandscape = true;
        COCKPIT.lcdPlacard = "COM \u00B7 UV-K5";
        COCKPIT.keypadPlacard = "KEYPAD";
        COCKPIT.ledRings = true;
        COCKPIT.panelGradient = new int[]{0xFF7AA28E, 0xFF678F7B, 0xFF587E6B};
        COCKPIT.model = "UV-K5";
        COCKPIT.caption = "VHF/UHF COMM";
        COCKPIT.lcdTheme = LcdView.THEME_DARK;
        COCKPIT.screws = true;
        COCKPIT.bezelScrews = true;
        COCKPIT.moduleBg = 0xFF0F1011;
    }

    static final Skin[] ALL = {HANDHELD, DESK, COCKPIT};

    static Skin byId(String id) {
        for (Skin s : ALL) if (s.id.equals(id)) return s;
        return HANDHELD;
    }
}
