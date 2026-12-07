package com.flint.skintool;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        SwingUtilities.invokeLater(() -> {
            App app = new App();
            List<Image> icons = new ArrayList<>();
            for (String n : new String[]{"icon16.png", "icon32.png", "icon48.png", "icon64.png", "icon256.png"}) {
                try (InputStream in = Main.class.getResourceAsStream("/" + n)) {
                    if (in != null) icons.add(ImageIO.read(in));
                } catch (Exception ignored) {
                }
            }
            if (!icons.isEmpty()) app.setIconImages(icons);
            app.setVisible(true);
        });
    }
}
