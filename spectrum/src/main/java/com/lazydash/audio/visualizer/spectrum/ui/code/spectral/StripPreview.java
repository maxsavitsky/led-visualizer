package com.lazydash.audio.visualizer.spectrum.ui.code.spectral;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.strip.StripFrame;
import com.lazydash.audio.visualizer.spectrum.core.strip.StripLayout;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;

public final class StripPreview extends Canvas {
    private static final Color UNLIT = Color.web("#252532");
    public void draw(StripFrame frame, double sceneHeight) {
        boolean room = CoreConfig.roomPreview;
        double height = room ? Math.min(256, sceneHeight * .42) : 34;
        if (height != getHeight()) setHeight(height);
        double width = getWidth();
        if (width <= 0 || height <= 0) return;
        var gc = getGraphicsContext2D();
        gc.setFill(Color.web("#101014"));
        gc.fillRect(0, 0, width, height);
        var path = new StripLayout(Math.max(0, width-20), Math.max(0, height-20), room);
        double pitch = path.pitch();
        double w = room ? Math.max(1, pitch * .96) : Math.max(1, pitch);
        double h = room ? w : 14;
        for (int i = 0; i < CoreConfig.MAX_LED_COUNT; i++) {
            int rgb = frame == null ? 0 : frame.color(i);
            gc.setFill(rgb == 0 ? UNLIT : color(rgb));
            gc.fillRect(10 + path.x(i) - w/2, 10 + path.y(i) - h/2, w, h);
        }
    }

    static Color color(int rgb) {
        return Color.rgb(rgb >> 16, (rgb >> 8) & 255, rgb & 255);
    }
}
