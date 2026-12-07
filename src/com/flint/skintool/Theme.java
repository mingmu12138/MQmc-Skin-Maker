package com.flint.skintool;

import javax.swing.*;
import java.awt.*;

final class Theme {
    static final Color BG = new Color(0x0F, 0x13, 0x19);
    static final Color PANEL = new Color(0x14, 0x19, 0x21);
    static final Color CARD = new Color(0x1B, 0x20, 0x29);
    static final Color TEXT = new Color(0xEA, 0xF2, 0xFF);
    static final Color DIM = new Color(0x8B, 0x97, 0xA8);
    static final Color ACCENT = new Color(0x4A, 0x9E, 0xFF);
    static final Color SELBG = new Color(0x21, 0x36, 0x5A);
    static final Color STROKE = new Color(0x2B, 0x30, 0x38);
    static final Color GREEN = new Color(0x7F, 0xD1, 0xC0);
    static final Color ORANGE = new Color(0xE8, 0xA3, 0x3C);

    private static String family = null;

    static synchronized String fontFamily() {
        if (family != null) return family;
        String[] want = {"Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC",
                "Noto Sans CJK SC", "Source Han Sans SC", "SansSerif"};
        String[] have = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames();
        outer:
        for (String w : want)
            for (String h : have)
                if (h.equalsIgnoreCase(w)) {
                    family = h;
                    break outer;
                }
        if (family == null) family = "SansSerif";
        return family;
    }

    static Font ui(int size) {
        return new Font(fontFamily(), Font.PLAIN, size);
    }

    static Font bold(int size) {
        return new Font(fontFamily(), Font.BOLD, size);
    }

    static void applyGlobal() {
        Font f = ui(13);
        UIManager.put("Label.font", f);
        UIManager.put("Button.font", f);
        UIManager.put("CheckBox.font", f);
        UIManager.put("OptionPane.messageFont", f);
        UIManager.put("OptionPane.buttonFont", f);
        UIManager.put("ToolTip.font", ui(12));
        UIManager.put("TextField.font", f);
        UIManager.put("ComboBox.font", f);
    }
}
