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
            new int[]{0xFF2B2D30, 0xFF1F2023, 0xFF161719}, 0xFF3E4146, 14,
            0xFFB4B8BD, 0xFFB4B8BD,
            0xFFE6E8EA, 0xFF232528, 0xFF3A3D42, false,
            0xFF0A0B0C, 0xFF3A3D42,
            0xFF1D1F22, 0xFF2C2F33, 0xFF34383D, 0xFF0B0C0D, 0xFF4A4E54,
            0xFFF2F3F4, 0xFFD5D8DB, 0.16f, false, true);

    static final Skin[] ALL = {HANDHELD, DESK};

    static Skin byId(String id) {
        for (Skin s : ALL) if (s.id.equals(id)) return s;
        return HANDHELD;
    }
}
