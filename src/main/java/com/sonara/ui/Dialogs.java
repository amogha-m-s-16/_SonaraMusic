package com.sonara.ui;

import com.sonara.audio.AudioEngine;
import com.sonara.model.Track;
import com.sonara.service.TagEditorService;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

public final class Dialogs {
    private static final String[] EQ_LABELS = {"32", "64", "125", "250", "500", "1K", "2K", "4K", "8K", "16K"};
    private static final Map<String, double[]> EQ_PRESETS = new LinkedHashMap<>();

    static {
        EQ_PRESETS.put("Flat",       new double[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0});
        EQ_PRESETS.put("Rock",       new double[]{4, 3, 2, 0, -1, -1, 1, 2, 3, 4});
        EQ_PRESETS.put("Pop",        new double[]{-1, 1, 3, 4, 3, 0, -1, -1, 1, 2});
        EQ_PRESETS.put("Jazz",       new double[]{3, 2, 1, 2, -1, -1, 0, 1, 2, 3});
        EQ_PRESETS.put("Classical",  new double[]{4, 3, 2, 1, -1, -1, 0, 2, 3, 4});
        EQ_PRESETS.put("Electronic", new double[]{5, 4, 2, 0, -2, 0, 1, 3, 4, 5});
        EQ_PRESETS.put("Vocal",      new double[]{-2, -2, -1, 1, 4, 4, 3, 1, 0, -1});
    }

    private Dialogs() {}

    public static Optional<String> promptText(Stage owner, String title, String labelText, String initialValue) {
        Stage dialog = createModal(owner, title, 360, 170);
        VBox root = new VBox(12);
        root.setPadding(new Insets(16));
        root.setStyle("-fx-background-color: #0E0E10;");

        Label lbl = new Label(labelText);
        TextField tf = new TextField(initialValue != null ? initialValue : "");
        tf.selectAll();

        HBox buttons = new HBox(8);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        Button cancel = new Button("Cancel");
        cancel.getStyleClass().add("secondary-button");
        Button ok = new Button("Save");
        ok.getStyleClass().add("primary-button");

        final String[] result = new String[1];
        cancel.setOnAction(e -> dialog.close());
        ok.setOnAction(e -> {
            String v = tf.getText() != null ? tf.getText().trim() : "";
            if (!v.isEmpty()) {
                result[0] = v;
                dialog.close();
            }
        });
        tf.setOnAction(e -> ok.fire());

        buttons.getChildren().addAll(cancel, ok);
        root.getChildren().addAll(lbl, tf, buttons);

        showModal(dialog, owner, root);
        return Optional.ofNullable(result[0]);
    }

    public static void showEqualizer(Stage owner, AudioEngine engine, double currentBassBoost,
                                     Consumer<Double> onBassBoostChanged) {
        Stage dialog = createModal(owner, "10-Band Equalizer", 640, 380);
        VBox root = new VBox(14);
        root.setPadding(new Insets(16));
        root.setStyle("-fx-background-color: #0E0E10;");

        HBox topRow = new HBox(12);
        topRow.setAlignment(Pos.CENTER_LEFT);

        CheckBox enableCb = new CheckBox("Enable Equalizer");
        enableCb.setSelected(engine.eqEnabledProperty().get());
        enableCb.setStyle("-fx-text-fill: #F4F4F5;");
        enableCb.selectedProperty().bindBidirectional(engine.eqEnabledProperty());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label presetLbl = new Label("Preset:");
        presetLbl.getStyleClass().add("secondary-text");
        ComboBox<String> presetBox = new ComboBox<>(FXCollections.observableArrayList(EQ_PRESETS.keySet()));
        presetBox.setPromptText("Custom");

        Button resetBtn = new Button("Reset");
        resetBtn.getStyleClass().add("secondary-button");

        topRow.getChildren().addAll(enableCb, spacer, presetLbl, presetBox, resetBtn);

        HBox bandsBox = new HBox(12);
        bandsBox.setAlignment(Pos.CENTER);
        VBox.setVgrow(bandsBox, Priority.ALWAYS);

        Slider[] sliders = new Slider[10];
        double[] gains = engine.getEqGains();
        final boolean[] updating = {false};

        for (int i = 0; i < 10; i++) {
            final int idx = i;
            VBox col = new VBox(6);
            col.setAlignment(Pos.CENTER);
            HBox.setHgrow(col, Priority.ALWAYS);

            Label valLbl = new Label(String.format("%+.0f", gains[i]));
            valLbl.getStyleClass().add("secondary-text");

            Slider s = new Slider(-12, 12, gains[i]);
            s.setOrientation(Orientation.VERTICAL);
            s.setPrefHeight(170);
            s.valueProperty().addListener((obs, oldV, newV) -> {
                double val = Math.round(newV.doubleValue() * 2.0) / 2.0;
                valLbl.setText(String.format("%+.1f", val));
                if (!updating[0]) {
                    engine.setEqBandGain(idx, val);
                }
            });
            sliders[i] = s;

            Label freqLbl = new Label(EQ_LABELS[i]);
            freqLbl.getStyleClass().add("secondary-text");

            col.getChildren().addAll(valLbl, s, freqLbl);
            bandsBox.getChildren().add(col);
        }

        presetBox.setOnAction(e -> {
            String key = presetBox.getValue();
            if (key != null && EQ_PRESETS.containsKey(key)) {
                double[] p = EQ_PRESETS.get(key);
                updating[0] = true;
                for (int i = 0; i < 10; i++) {
                    sliders[i].setValue(p[i]);
                }
                updating[0] = false;
                engine.setEqGains(p);
            }
        });

        HBox bassRow = new HBox(10);
        bassRow.setAlignment(Pos.CENTER_LEFT);
        Label bassLbl = new Label("Bass Boost");
        Slider bassSlider = new Slider(0, 12, currentBassBoost);
        bassSlider.setPrefWidth(200);
        Label bassVal = new Label(String.format("+%.0f dB", currentBassBoost));
        bassVal.getStyleClass().add("secondary-text");
        bassSlider.valueProperty().addListener((obs, oldV, newV) -> {
            double boost = Math.round(newV.doubleValue());
            bassVal.setText(String.format("+%.0f dB", boost));
            if (onBassBoostChanged != null) onBassBoostChanged.accept(boost);
            // Apply bass boost across sub-bass/bass bands (32, 64, 125 Hz)
            double[] weights = {1.0, 0.75, 0.4};
            updating[0] = true;
            for (int i = 0; i < 3; i++) {
                double g = Math.min(12.0, boost * weights[i]);
                sliders[i].setValue(g);
                engine.setEqBandGain(i, g);
            }
            updating[0] = false;
        });

        resetBtn.setOnAction(e -> {
            presetBox.setValue("Flat");
            bassSlider.setValue(0);
        });

        Region bSpacer = new Region();
        HBox.setHgrow(bSpacer, Priority.ALWAYS);
        Button closeBtn = new Button("Done");
        closeBtn.getStyleClass().add("primary-button");
        closeBtn.setOnAction(e -> dialog.close());

        bassRow.getChildren().addAll(bassLbl, bassSlider, bassVal, bSpacer, closeBtn);
        root.getChildren().addAll(topRow, bandsBox, bassRow);
        showModal(dialog, owner, root);
    }

    public static void showTagEditor(Stage owner, Track track, Runnable onSaved) {
        if (track == null) return;
        Stage dialog = createModal(owner, "Edit Tags", 480, 520);
        VBox root = new VBox(10);
        root.setPadding(new Insets(16));
        root.setStyle("-fx-background-color: #0E0E10;");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);

        TextField titleF = new TextField(track.getTitle());
        TextField artistF = new TextField(track.getArtist());
        TextField albumF = new TextField(track.getAlbum());
        TextField albumArtistF = new TextField(track.getAlbumArtist());
        TextField genreF = new TextField(track.getGenre());
        TextField yearF = new TextField(track.getYear());
        TextField trackNumF = new TextField(track.getTrackNumber() > 0 ? String.valueOf(track.getTrackNumber()) : "");
        TextArea lyricsArea = new TextArea(track.getLyrics());
        lyricsArea.setPrefRowCount(6);
        lyricsArea.setWrapText(true);

        addRow(grid, 0, "Title", titleF);
        addRow(grid, 1, "Artist", artistF);
        addRow(grid, 2, "Album", albumF);
        addRow(grid, 3, "Album Artist", albumArtistF);
        addRow(grid, 4, "Genre", genreF);
        addRow(grid, 5, "Year", yearF);
        addRow(grid, 6, "Track #", trackNumF);

        ColumnConstraints c1 = new ColumnConstraints(95);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(c1, c2);

        Label lyrLbl = new Label("Lyrics");
        lyrLbl.getStyleClass().add("secondary-text");

        Label errLbl = new Label("");
        errLbl.setStyle("-fx-text-fill: #EF4444;");

        HBox buttons = new HBox(8);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        Button cancel = new Button("Cancel");
        cancel.getStyleClass().add("secondary-button");
        cancel.setOnAction(e -> dialog.close());

        Button save = new Button("Save");
        save.getStyleClass().add("primary-button");
        save.setOnAction(e -> {
            int trk = 0;
            try {
                if (!trackNumF.getText().isBlank()) trk = Integer.parseInt(trackNumF.getText().trim());
            } catch (NumberFormatException ignored) {}
            try {
                TagEditorService.saveTags(
                        track,
                        titleF.getText().trim(),
                        artistF.getText().trim(),
                        albumF.getText().trim(),
                        albumArtistF.getText().trim(),
                        genreF.getText().trim(),
                        yearF.getText().trim(),
                        trk,
                        lyricsArea.getText()
                );
                if (onSaved != null) onSaved.run();
                dialog.close();
            } catch (Exception ex) {
                errLbl.setText("Failed to save tags: " + ex.getMessage());
            }
        });

        buttons.getChildren().addAll(cancel, save);
        root.getChildren().addAll(grid, lyrLbl, lyricsArea, errLbl, buttons);
        showModal(dialog, owner, root);
    }

    public static void showSpeedAndSleep(Stage owner, AudioEngine engine,
                                         String sleepStatusText,
                                         Consumer<Integer> onSetSleepMinutes,
                                         Runnable onSleepEndOfTrack) {
        Stage dialog = createModal(owner, "Playback & Sleep Timer", 380, 260);
        VBox root = new VBox(14);
        root.setPadding(new Insets(16));
        root.setStyle("-fx-background-color: #0E0E10;");

        Label speedLbl = new Label("Playback Speed");
        speedLbl.setStyle("-fx-font-weight: bold;");

        HBox speedRow = new HBox(8);
        double[] speeds = {0.5, 0.75, 1.0, 1.25, 1.5, 2.0};
        for (double sp : speeds) {
            Button b = new Button(sp + "x");
            b.getStyleClass().add(Math.abs(engine.playbackRateProperty().get() - sp) < 0.01
                    ? "primary-button" : "secondary-button");
            b.setOnAction(e -> {
                engine.playbackRateProperty().set(sp);
                dialog.close();
            });
            speedRow.getChildren().add(b);
        }

        Separator sep = new Separator();

        Label sleepLbl = new Label("Sleep Timer" + (sleepStatusText != null && !sleepStatusText.isEmpty() ? "  (" + sleepStatusText + ")" : ""));
        sleepLbl.setStyle("-fx-font-weight: bold;");

        FlowPane sleepBtns = new FlowPane(8, 8);
        int[] mins = {0, 15, 30, 45, 60};
        for (int m : mins) {
            Button b = new Button(m == 0 ? "Off" : m + " min");
            b.getStyleClass().add("secondary-button");
            b.setOnAction(e -> {
                if (onSetSleepMinutes != null) onSetSleepMinutes.accept(m);
                dialog.close();
            });
            sleepBtns.getChildren().add(b);
        }
        Button eotBtn = new Button("End of track");
        eotBtn.getStyleClass().add("secondary-button");
        eotBtn.setOnAction(e -> {
            if (onSleepEndOfTrack != null) onSleepEndOfTrack.run();
            dialog.close();
        });
        sleepBtns.getChildren().add(eotBtn);

        root.getChildren().addAll(speedLbl, speedRow, sep, sleepLbl, sleepBtns);
        showModal(dialog, owner, root);
    }

    private static void addRow(GridPane grid, int row, String label, Control field) {
        Label l = new Label(label);
        l.getStyleClass().add("secondary-text");
        grid.add(l, 0, row);
        grid.add(field, 1, row);
    }

    private static Stage createModal(Stage owner, String title, double w, double h) {
        Stage s = new Stage();
        s.initOwner(owner);
        s.initModality(Modality.APPLICATION_MODAL);
        s.setTitle(title);
        s.setMinWidth(w);
        s.setMinHeight(h);
        s.setResizable(false);
        return s;
    }

    private static void showModal(Stage dialog, Stage owner, Pane root) {
        Scene scene = new Scene(root);
        if (owner != null && owner.getScene() != null) {
            scene.getStylesheets().addAll(owner.getScene().getStylesheets());
        }
        dialog.setScene(scene);
        dialog.showAndWait();
    }
}
