package com.sonara.ui;

import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;

public final class Icons {
    private Icons() {}

    public static final String PLAY = "M6 4l14 8-14 8V4z";
    public static final String PAUSE = "M6 4h4v16H6V4zm8 0h4v16h-4V4z";
    public static final String NEXT = "M5 4l10 8-10 8V4zm12 0h2v16h-2V4z";
    public static final String PREV = "M19 20L9 12l10-8v16zM5 4h2v16H5V4z";
    public static final String SHUFFLE = "M16 3h5v5M4 20L21 3M21 16v5h-5M15 15l6 6M4 4l5 5";
    public static final String REPEAT = "M17 1l4 4-4 4M3 11V9a4 4 0 0 1 4-4h14M7 23l-4-4 4-4M21 13v2a4 4 0 0 1-4 4H3";
    public static final String VOLUME = "M11 5L6 9H2v6h4l5 4V5zm4.54 3.46a5 5 0 0 1 0 7.07m2.83-9.9a9 9 0 0 1 0 12.73";
    public static final String MUTE = "M11 5L6 9H2v6h4l5 4V5zm12 4l-6 6m0-6l6 6";
    public static final String SEARCH = "M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16zm10 2l-4.35-4.35";
    public static final String FOLDER = "M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z";
    public static final String MUSIC = "M9 18V5l12-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zm12-2a3 3 0 1 1-6 0 3 3 0 0 1 6 0z";
    public static final String DISC = "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20zm0-7a3 3 0 1 0 0-6 3 3 0 0 0 0 6z";
    public static final String USER = "M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z";
    public static final String PLUS = "M12 5v14M5 12h14";
    public static final String HEART = "M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z";
    public static final String LIST = "M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01";
    public static final String CLOCK = "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20zm0-16v6l4 2";
    public static final String SLIDERS = "M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6";
    public static final String EDIT = "M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z";
    public static final String LYRICS = "M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8zM14 2v6h6M16 13H8M16 17H8M10 9H8";
    public static final String MAXIMIZE = "M15 3h6v6M9 21H3v-6M21 3l-7 7M3 21l7-7";
    public static final String QUEUE = "M3 6h18M3 12h12M3 18h12M19 15v6M16 18h6";
    public static final String STAR = "M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z";
    public static final String TRASH = "M3 6h18M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2";

    public static Node icon(String pathData, double size, boolean filled) {
        SVGPath svg = new SVGPath();
        svg.setContent(pathData);
        if (filled) {
            svg.setFill(Color.web("#F4F4F5"));
            svg.setStroke(Color.TRANSPARENT);
        } else {
            svg.setFill(Color.TRANSPARENT);
            svg.setStroke(Color.web("#F4F4F5"));
            svg.setStrokeWidth(1.8);
            svg.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
            svg.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        }
        double scale = size / 24.0;
        svg.setScaleX(scale);
        svg.setScaleY(scale);
        StackPane box = new StackPane(svg);
        box.setPrefSize(size, size);
        box.setMinSize(size, size);
        box.setMaxSize(size, size);
        box.getStyleClass().add("icon-box");
        return box;
    }

    public static Node icon(String pathData, double size) {
        return icon(pathData, size, false);
    }
}
