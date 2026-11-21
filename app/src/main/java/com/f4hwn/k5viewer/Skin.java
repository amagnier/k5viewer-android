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

    /** The UV-K1 / K5 V3 handheld: rounded grey body, black caps, cyan print. */
    static final Skin HANDHELD = new Skin("handheld", "Handheld",
            new int[]{0xFF34383D, 0xFF25282C, 0xFF1A1C1F}, 0xFF4A5057, 28,
            0xFFAEB8C2, 0xFF8E99A4,
            0xFFC9CED4, 0xFF111315, 0, true,
            0xFF15191D, 0,
            0xFF16181B, 0xFF16181B, 0xFF2B3036, 0xFF050607, 0,
            0xFF3BB8F0, 0xFF3BB8F0, 0.34f, true, false);

    /** A base-station transceiver: matte black faceplate, flat square keys, white print. */
    static final Skin DESK = new Skin("desk", "Desk transceiver",
            new int[]{0xFF4A4D52, 0xFF35373B, 0xFF282A2D}, 0xFF0C0D0E, 14,
            0xFFB4B8BD, 0xFFB4B8BD,
            0xFFF2F3F4, 0, 0, false,
            0xFF060707, 0xFF55595F,
            0xFF222428, 0xFF3B3E43, 0xFF1B1D20, 0xFF08090A, 0xFF686C72,
            0xFFF4F5F6, 0xFFF4F5F6, 0.20f, false, true);

    static {
        HANDHELD.keyPrintScale = 0.85f;
        DESK.keyFlat = true;
        DESK.keyHighlight = 0x30FFFFFF;
        DESK.keyPrintScale = 0.78f;
        DESK.panelGradient = new int[]{0xFF232528, 0xFF1D1F21, 0xFF18191B};
        DESK.model = "UV-K5";
        DESK.caption = "VHF/UHF TRANSCEIVER";
        DESK.lcdTheme = LcdView.THEME_AMBER;
        DESK.grooves = true;
    }

    /** An aircraft instrument panel: cockpit green, black avionics boxes, white and amber print. */
    static final Skin COCKPIT = new Skin("cockpit", "Cockpit",
            new int[]{0xFF2C333B, 0xFF1C2127, 0xFF14171B}, 0xFF07080A, 22,
            0xFF16201B, 0xFF16201B,
            0xFFF2F2F0, 0xFF0D0E0F, 0xFF3A3D40, false,
            0xFF0B0C0D, 0xFF2E3135,
            0xFF151618, 0xFF2C2E31, 0xFF0D0E0F, 0xFF040404, 0xFF46494D,
            0xFFF4F4F2, 0xFFF2C14E, 0.12f, false, true);

    static {
        COCKPIT.keyFlat = true;
        COCKPIT.keyHighlight = 0x22FFFFFF;
        COCKPIT.keyPrintScale = 0.78f;
        COCKPIT.panelGradient = new int[]{0xFF7AA28E, 0xFF678F7B, 0xFF587E6B};
        COCKPIT.model = "UV-K5";
        COCKPIT.caption = "VHF/UHF COMM";
        COCKPIT.lcdTheme = LcdView.THEME_DARK;
        COCKPIT.screws = true;
        COCKPIT.moduleBg = 0xFF0F1011;
    }

    static final Skin[] ALL = {HANDHELD, DESK, COCKPIT};

    static Skin byId(String id) {
        for (Skin s : ALL) if (s.id.equals(id)) return s;
        return HANDHELD;
    }
}
