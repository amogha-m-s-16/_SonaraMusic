package com.sonara.ui;

import com.sonara.audio.AudioEngine;
import com.sonara.model.*;
import com.sonara.service.LibraryScanner;
import com.sonara.service.LyricsService;
import com.sonara.service.StateStore;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.File;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

public class SonaraApp extends Application {
    private final AudioEngine audioEngine = new AudioEngine();
    private final LibraryScanner scanner = new LibraryScanner();
    private final StateStore stateStore = new StateStore();
    private final ExecutorService bgExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "sonara-scanner");
        t.setDaemon(true);
        return t;
    });

    private AppState appState;
    private final ObservableList<Track> allTracks = FXCollections.observableArrayList();
    private final ObservableList<Track> viewTracks = FXCollections.observableArrayList();
    private final FilteredList<Track> filteredTracks = new FilteredList<>(viewTracks, t -> true);
    private final SortedList<Track> sortedTracks = new SortedList<>(filteredTracks);
    private final Map<String, Track> trackByPath = new HashMap<>();

    private Stage primaryStage;
    private ViewType currentView = ViewType.SONGS;
    private String selectedGroupFilter = null;
    private Playlist selectedPlaylist = null;

    private final Map<ViewType, Button> navButtons = new EnumMap<>(ViewType.class);
    private VBox playlistNavBox;
    private StackPane contentArea;
    private Label viewTitleLabel;
    private Label statusLabel;
    private TextField searchField;
    private ComboBox<String> sortCombo;
    private TableView<Track> songTable;

    // Player bar controls
    private ImageView playerCoverView;
    private StackPane playerCoverPlaceholder;
    private Label playerTitleLabel;
    private Label playerArtistLabel;
    private Button playerFavBtn;
    private Button playPauseBtn;
    private Button shuffleBtn;
    private Button repeatBtn;
    private Slider seekSlider;
    private boolean isSeeking = false;
    private Label currentTimeLabel;
    private Label totalTimeLabel;
    private Slider volumeSlider;
    private Button muteBtn;
    private Button speedSleepBtn;
    private Button eqBtn;

    // Sleep timer
    private Timeline sleepTimeline;
    private int sleepSecondsRemaining = 0;
    private boolean sleepEndOfTrack = false;

    // Now Playing lyrics state
    private List<LyricsService.LyricLine> currentLyrics = List.of();
    private ListView<LyricsService.LyricLine> lyricsListView;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        this.appState = stateStore.load();

        stage.setTitle("SONARA");
        stage.setMinWidth(1000);
        stage.setMinHeight(650);

        BorderPane root = new BorderPane();
        root.setLeft(buildSidebar());
        root.setCenter(buildMainArea());
        root.setBottom(buildPlayerBar());

        Scene scene = new Scene(root, 1220, 780);
        scene.getStylesheets().add(Objects.requireNonNull(
                getClass().getResource("/com/sonara/styles.css")).toExternalForm());

        applySavedAudioSettings();
        setupShortcuts(scene);
        wireAudioEngine();

        stage.setScene(scene);
        stage.setOnCloseRequest(e -> shutdown());
        stage.show();

        refreshPlaylistSidebar();
        switchView(ViewType.SONGS, null);

        if (!appState.getMusicFolders().isEmpty()) {
            rescanLibrary(true);
        }
    }

    private void applySavedAudioSettings() {
        audioEngine.volumeProperty().set(appState.getVolume());
        audioEngine.shuffleProperty().set(appState.isShuffle());
        audioEngine.repeatModeProperty().set(appState.getRepeatMode());
        audioEngine.playbackRateProperty().set(appState.getPlaybackRate());
        audioEngine.eqEnabledProperty().set(appState.isEqEnabled());
        audioEngine.setEqGains(appState.getEqGains());
        updateSpeedSleepButton();
    }

    private VBox buildSidebar() {
        VBox sidebar = new VBox(3);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(220);
        sidebar.setMinWidth(220);

        Label brand = new Label("SONARA");
        brand.getStyleClass().add("brand-label");

        Label libHeader = new Label("LIBRARY");
        libHeader.getStyleClass().add("section-header");

        Button songsBtn = createNavButton("Songs", Icons.MUSIC, ViewType.SONGS);
        Button albumsBtn = createNavButton("Albums", Icons.DISC, ViewType.ALBUMS);
        Button artistsBtn = createNavButton("Artists", Icons.USER, ViewType.ARTISTS);
        Button foldersBtn = createNavButton("Folders", Icons.FOLDER, ViewType.FOLDERS);

        Label colHeader = new Label("COLLECTION");
        colHeader.getStyleClass().add("section-header");

        Button favBtn = createNavButton("Favorites", Icons.HEART, ViewType.FAVORITES);
        Button recAddBtn = createNavButton("Recently Added", Icons.PLUS, ViewType.RECENTLY_ADDED);
        Button recPlayBtn = createNavButton("Recently Played", Icons.CLOCK, ViewType.RECENTLY_PLAYED);
        Button mostPlayBtn = createNavButton("Most Played", Icons.STAR, ViewType.MOST_PLAYED);
        Button queueBtn = createNavButton("Queue", Icons.QUEUE, ViewType.QUEUE);

        HBox plHeaderRow = new HBox();
        plHeaderRow.setAlignment(Pos.CENTER_LEFT);
        plHeaderRow.setPadding(new Insets(10, 4, 2, 8));
        Label plHeader = new Label("PLAYLISTS");
        plHeader.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #9F9FA9;");
        Region plSpacer = new Region();
        HBox.setHgrow(plSpacer, Priority.ALWAYS);
        Button newPlBtn = iconButton(Icons.PLUS, 14);
        newPlBtn.setTooltip(new Tooltip("New Playlist"));
        newPlBtn.setOnAction(e -> createPlaylist());
        plHeaderRow.getChildren().addAll(plHeader, plSpacer, newPlBtn);

        playlistNavBox = new VBox(2);
        ScrollPane plScroll = new ScrollPane(playlistNavBox);
        plScroll.setFitToWidth(true);
        plScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        VBox.setVgrow(plScroll, Priority.ALWAYS);

        Button addFolderBtn = new Button("Add music folder", Icons.icon(Icons.PLUS, 16));
        addFolderBtn.getStyleClass().add("secondary-button");
        addFolderBtn.setMaxWidth(Double.MAX_VALUE);
        addFolderBtn.setOnAction(e -> promptAddMusicFolder());

        statusLabel = new Label("");
        statusLabel.getStyleClass().add("secondary-text");
        statusLabel.setPadding(new Insets(4, 8, 2, 8));

        sidebar.getChildren().addAll(
                brand,
                libHeader, songsBtn, albumsBtn, artistsBtn, foldersBtn,
                colHeader, favBtn, recAddBtn, recPlayBtn, mostPlayBtn, queueBtn,
                plHeaderRow, plScroll,
                statusLabel, addFolderBtn
        );
        return sidebar;
    }

    private Button createNavButton(String text, String iconPath, ViewType type) {
        Button btn = new Button(text, Icons.icon(iconPath, 15));
        btn.getStyleClass().add("nav-button");
        btn.setOnAction(e -> switchView(type, null));
        navButtons.put(type, btn);
        return btn;
    }

    private BorderPane buildMainArea() {
        BorderPane main = new BorderPane();

        HBox topBar = new HBox(12);
        topBar.getStyleClass().add("top-bar");
        topBar.setAlignment(Pos.CENTER_LEFT);

        viewTitleLabel = new Label("Songs");
        viewTitleLabel.getStyleClass().add("view-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox searchBox = new HBox(6);
        searchBox.getStyleClass().add("search-box");
        searchBox.setAlignment(Pos.CENTER_LEFT);
        searchBox.setPrefWidth(260);
        searchField = new TextField();
        searchField.getStyleClass().add("search-field");
        searchField.setPromptText("Search songs, artists, albums");
        HBox.setHgrow(searchField, Priority.ALWAYS);
        searchField.textProperty().addListener((obs, oldV, newV) -> applyFilter());
        searchBox.getChildren().addAll(Icons.icon(Icons.SEARCH, 15), searchField);

        sortCombo = new ComboBox<>(FXCollections.observableArrayList(
                "Title (A-Z)", "Artist (A-Z)", "Album (A-Z)", "Duration"
        ));
        sortCombo.setValue("Title (A-Z)");
        sortCombo.setOnAction(e -> applySorting());

        topBar.getChildren().addAll(viewTitleLabel, spacer, searchBox, sortCombo);
        main.setTop(topBar);

        contentArea = new StackPane();
        main.setCenter(contentArea);

        buildSongTable();
        return main;
    }

    private void buildSongTable() {
        songTable = new TableView<>(sortedTracks);
        sortedTracks.comparatorProperty().bind(songTable.comparatorProperty());
        songTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<Track, String> favCol = new TableColumn<>("");
        favCol.setMinWidth(42);
        favCol.setMaxWidth(42);
        favCol.setSortable(false);
        favCol.setCellFactory(col -> new TableCell<>() {
            private final Button btn = iconButton(Icons.HEART, 14);
            {
                btn.setOnAction(e -> {
                    Track t = getTableRow().getItem();
                    if (t != null) {
                        toggleFavorite(t);
                        updateGraphic(t);
                    }
                });
            }
            private void updateGraphic(Track t) {
                Node icon = Icons.icon(Icons.HEART, 14, t.isFavorite());
                if (t.isFavorite() && icon instanceof StackPane sp && !sp.getChildren().isEmpty()
                        && sp.getChildren().get(0) instanceof javafx.scene.shape.SVGPath svg) {
                    svg.setFill(Color.web("#7C3AED"));
                }
                btn.setGraphic(icon);
            }
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                } else {
                    updateGraphic(getTableRow().getItem());
                    setGraphic(btn);
                }
            }
        });

        TableColumn<Track, String> titleCol = new TableColumn<>("Title");
        titleCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTitle()));
        titleCol.setMinWidth(200);

        TableColumn<Track, String> artistCol = new TableColumn<>("Artist");
        artistCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getArtist()));
        artistCol.setMinWidth(140);

        TableColumn<Track, String> albumCol = new TableColumn<>("Album");
        albumCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAlbum()));
        albumCol.setMinWidth(140);

        TableColumn<Track, String> durCol = new TableColumn<>("Duration");
        durCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFormattedDuration()));
        durCol.setMaxWidth(85);
        durCol.setMinWidth(70);

        songTable.getColumns().addAll(favCol, titleCol, artistCol, albumCol, durCol);

        songTable.setRowFactory(tv -> {
            TableRow<Track> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    playFromTable(row.getIndex());
                }
            });
            row.setOnContextMenuRequested(e -> {
                if (!row.isEmpty()) {
                    ContextMenu cm = buildTrackContextMenu(row.getItem(), row.getIndex());
                    cm.show(row, e.getScreenX(), e.getScreenY());
                }
            });
            return row;
        });
    }

    private ContextMenu buildTrackContextMenu(Track track, int rowIndex) {
        ContextMenu cm = new ContextMenu();

        MenuItem play = new MenuItem("Play");
        play.setOnAction(e -> playFromTable(rowIndex));

        MenuItem playNext = new MenuItem("Play Next");
        playNext.setOnAction(e -> audioEngine.playNext(track));

        MenuItem addQueue = new MenuItem("Add to Queue");
        addQueue.setOnAction(e -> audioEngine.addToQueue(track));

        Menu addToPl = new Menu("Add to Playlist");
        for (Playlist pl : appState.getPlaylists()) {
            MenuItem pli = new MenuItem(pl.getName());
            pli.setOnAction(e -> {
                pl.getTrackPaths().add(track.getPath());
                saveState();
            });
            addToPl.getItems().add(pli);
        }
        if (appState.getPlaylists().isEmpty()) {
            MenuItem empty = new MenuItem("(No playlists)");
            empty.setDisable(true);
            addToPl.getItems().add(empty);
        }

        MenuItem fav = new MenuItem(track.isFavorite() ? "Remove from Favorites" : "Add to Favorites");
        fav.setOnAction(e -> toggleFavorite(track));

        MenuItem editTags = new MenuItem("Edit Tags");
        editTags.setOnAction(e -> Dialogs.showTagEditor(primaryStage, track, () -> {
            songTable.refresh();
            if (track.equals(audioEngine.getCurrentTrack())) {
                updatePlayerBarTrackInfo(track);
                currentLyrics = LyricsService.loadLyrics(track);
                refreshLyricsView();
            }
        }));

        cm.getItems().addAll(play, playNext, addQueue, addToPl, new SeparatorMenuItem(), fav, editTags);

        if (currentView == ViewType.PLAYLISTS && selectedPlaylist != null) {
            int plIdx = selectedPlaylist.getTrackPaths().indexOf(track.getPath());
            MenuItem moveUp = new MenuItem("Move Up");
            moveUp.setDisable(plIdx <= 0);
            moveUp.setOnAction(e -> reorderPlaylist(selectedPlaylist, plIdx, plIdx - 1));

            MenuItem moveDown = new MenuItem("Move Down");
            moveDown.setDisable(plIdx < 0 || plIdx >= selectedPlaylist.getTrackPaths().size() - 1);
            moveDown.setOnAction(e -> reorderPlaylist(selectedPlaylist, plIdx, plIdx + 1));

            MenuItem removePl = new MenuItem("Remove from Playlist");
            removePl.setOnAction(e -> {
                if (plIdx >= 0) {
                    selectedPlaylist.getTrackPaths().remove(plIdx);
                    saveState();
                    refreshViewTracks();
                }
            });
            cm.getItems().addAll(new SeparatorMenuItem(), moveUp, moveDown, removePl);
        }

        return cm;
    }

    private HBox buildPlayerBar() {
        HBox bar = new HBox(14);
        bar.getStyleClass().add("player-bar");
        bar.setAlignment(Pos.CENTER);
        bar.setPrefHeight(78);

        // Left: Cover + Track info + Fav
        HBox trackInfo = new HBox(10);
        trackInfo.setAlignment(Pos.CENTER_LEFT);
        trackInfo.setPrefWidth(290);
        trackInfo.setMinWidth(230);

        playerCoverView = new ImageView();
        playerCoverView.setFitWidth(48);
        playerCoverView.setFitHeight(48);
        playerCoverView.setPreserveRatio(true);

        playerCoverPlaceholder = new StackPane(Icons.icon(Icons.MUSIC, 20));
        playerCoverPlaceholder.getStyleClass().add("cover-placeholder");
        playerCoverPlaceholder.setPrefSize(48, 48);
        playerCoverPlaceholder.setMinSize(48, 48);
        playerCoverPlaceholder.setMaxSize(48, 48);

        StackPane coverStack = new StackPane(playerCoverPlaceholder, playerCoverView);
        coverStack.setStyle("-fx-cursor: hand;");
        coverStack.setOnMouseClicked(e -> toggleNowPlaying());

        VBox labels = new VBox(2);
        labels.setAlignment(Pos.CENTER_LEFT);
        labels.setStyle("-fx-cursor: hand;");
        labels.setOnMouseClicked(e -> toggleNowPlaying());
        HBox.setHgrow(labels, Priority.ALWAYS);

        playerTitleLabel = new Label("No track loaded");
        playerTitleLabel.setStyle("-fx-font-weight: bold;");
        playerArtistLabel = new Label("");
        playerArtistLabel.getStyleClass().add("secondary-text");
        labels.getChildren().addAll(playerTitleLabel, playerArtistLabel);

        playerFavBtn = iconButton(Icons.HEART, 16);
        playerFavBtn.setTooltip(new Tooltip("Toggle Favorite"));
        playerFavBtn.setOnAction(e -> {
            Track t = audioEngine.getCurrentTrack();
            if (t != null) toggleFavorite(t);
        });

        trackInfo.getChildren().addAll(coverStack, labels, playerFavBtn);

        // Center: Transport + Seek
        VBox centerBox = new VBox(6);
        centerBox.setAlignment(Pos.CENTER);
        HBox.setHgrow(centerBox, Priority.ALWAYS);

        HBox transport = new HBox(10);
        transport.setAlignment(Pos.CENTER);

        shuffleBtn = iconButton(Icons.SHUFFLE, 16);
        shuffleBtn.setTooltip(new Tooltip("Shuffle"));
        shuffleBtn.setOnAction(e -> audioEngine.shuffleProperty().set(!audioEngine.shuffleProperty().get()));

        Button prevBtn = iconButton(Icons.PREV, 16);
        prevBtn.setTooltip(new Tooltip("Previous"));
        prevBtn.setOnAction(e -> audioEngine.previous());

        playPauseBtn = new Button("", Icons.icon(Icons.PLAY, 18, true));
        playPauseBtn.getStyleClass().add("play-button");
        playPauseBtn.setOnAction(e -> audioEngine.togglePlayPause());

        Button nextBtn = iconButton(Icons.NEXT, 16);
        nextBtn.setTooltip(new Tooltip("Next"));
        nextBtn.setOnAction(e -> audioEngine.next());

        repeatBtn = iconButton(Icons.REPEAT, 16);
        repeatBtn.setTooltip(new Tooltip("Repeat: Off"));
        repeatBtn.setOnAction(e -> audioEngine.cycleRepeatMode());

        transport.getChildren().addAll(shuffleBtn, prevBtn, playPauseBtn, nextBtn, repeatBtn);

        HBox seekRow = new HBox(8);
        seekRow.setAlignment(Pos.CENTER);
        seekRow.setMaxWidth(520);

        currentTimeLabel = new Label("0:00");
        currentTimeLabel.getStyleClass().add("secondary-text");
        currentTimeLabel.setMinWidth(38);

        seekSlider = new Slider(0, 100, 0);
        HBox.setHgrow(seekSlider, Priority.ALWAYS);
        seekSlider.setOnMousePressed(e -> isSeeking = true);
        seekSlider.setOnMouseReleased(e -> {
            isSeeking = false;
            audioEngine.seek(seekSlider.getValue());
        });

        totalTimeLabel = new Label("0:00");
        totalTimeLabel.getStyleClass().add("secondary-text");
        totalTimeLabel.setMinWidth(38);

        seekRow.getChildren().addAll(currentTimeLabel, seekSlider, totalTimeLabel);
        centerBox.getChildren().addAll(transport, seekRow);

        // Right: EQ, Speed/Sleep, Now Playing, Volume
        HBox rightBox = new HBox(6);
        rightBox.setAlignment(Pos.CENTER_RIGHT);
        rightBox.setPrefWidth(290);
        rightBox.setMinWidth(240);

        eqBtn = iconButton(Icons.SLIDERS, 16);
        eqBtn.setTooltip(new Tooltip("Equalizer"));
        eqBtn.setOnAction(e -> openEqualizer());

        speedSleepBtn = new Button("1x", Icons.icon(Icons.CLOCK, 15));
        speedSleepBtn.getStyleClass().add("icon-button");
        speedSleepBtn.setStyle("-fx-text-fill: #9F9FA9; -fx-font-size: 11px;");
        speedSleepBtn.setTooltip(new Tooltip("Playback Speed & Sleep Timer"));
        speedSleepBtn.setOnAction(e -> openSpeedAndSleep());

        Button nowPlayingBtn = iconButton(Icons.MAXIMIZE, 15);
        nowPlayingBtn.setTooltip(new Tooltip("Now Playing"));
        nowPlayingBtn.setOnAction(e -> toggleNowPlaying());

        muteBtn = iconButton(Icons.VOLUME, 16);
        muteBtn.setOnAction(e -> audioEngine.mutedProperty().set(!audioEngine.mutedProperty().get()));

        volumeSlider = new Slider(0, 1, 0.75);
        volumeSlider.setPrefWidth(95);
        volumeSlider.valueProperty().bindBidirectional(audioEngine.volumeProperty());

        rightBox.getChildren().addAll(eqBtn, speedSleepBtn, nowPlayingBtn, muteBtn, volumeSlider);

        bar.getChildren().addAll(trackInfo, centerBox, rightBox);
        return bar;
    }

    private Button iconButton(String pathData, double size) {
        Button b = new Button("", Icons.icon(pathData, size));
        b.getStyleClass().add("icon-button");
        return b;
    }

    private void wireAudioEngine() {
        audioEngine.currentTrackProperty().addListener((obs, oldT, newT) -> {
            if (sleepEndOfTrack && oldT != null && !oldT.equals(newT)) {
                sleepEndOfTrack = false;
                audioEngine.pause();
                updateSpeedSleepButton();
            }
            updatePlayerBarTrackInfo(newT);
            currentLyrics = LyricsService.loadLyrics(newT);
            if (currentView == ViewType.NOW_PLAYING) {
                refreshContentView();
            }
        });

        audioEngine.setOnTrackStarted(track -> {
            track.incrementPlayCount();
            saveState();
        });

        audioEngine.setOnQueueChanged(() -> {
            if (currentView == ViewType.QUEUE) {
                refreshContentView();
            }
        });

        audioEngine.playingProperty().addListener((obs, oldV, playing) ->
                playPauseBtn.setGraphic(Icons.icon(playing ? Icons.PAUSE : Icons.PLAY, 18, true)));

        audioEngine.totalDurationSecondsProperty().addListener((obs, oldV, newV) -> {
            double total = newV.doubleValue();
            seekSlider.setMax(total > 0 ? total : 100);
            totalTimeLabel.setText(Track.formatTime(total));
        });

        audioEngine.currentTimeSecondsProperty().addListener((obs, oldV, newV) -> {
            double cur = newV.doubleValue();
            if (!isSeeking) {
                seekSlider.setValue(cur);
            }
            currentTimeLabel.setText(Track.formatTime(cur));
            highlightCurrentLyric(cur);
        });

        audioEngine.shuffleProperty().addListener((obs, oldV, shuf) -> {
            shuffleBtn.getStyleClass().remove("active-toggle");
            if (shuf) shuffleBtn.getStyleClass().add("active-toggle");
        });

        audioEngine.repeatModeProperty().addListener((obs, oldV, mode) -> {
            repeatBtn.getStyleClass().remove("active-toggle");
            if (mode != RepeatMode.OFF) {
                repeatBtn.getStyleClass().add("active-toggle");
            }
            repeatBtn.setTooltip(new Tooltip("Repeat: " + mode.name()));
        });

        audioEngine.eqEnabledProperty().addListener((obs, oldV, en) -> {
            eqBtn.getStyleClass().remove("active-toggle");
            if (en) eqBtn.getStyleClass().add("active-toggle");
        });

        audioEngine.playbackRateProperty().addListener((obs, oldV, rate) -> updateSpeedSleepButton());
        audioEngine.mutedProperty().addListener((obs, oldV, muted) ->
                muteBtn.setGraphic(Icons.icon(muted ? Icons.MUTE : Icons.VOLUME, 16)));

        audioEngine.setOnError(msg -> statusLabel.setText(msg));
    }

    private void updatePlayerBarTrackInfo(Track track) {
        if (track == null) {
            playerTitleLabel.setText("No track loaded");
            playerArtistLabel.setText("");
            playerCoverView.setImage(null);
            playerCoverPlaceholder.setVisible(true);
            updateHeartButton(playerFavBtn, false);
        } else {
            playerTitleLabel.setText(track.getTitle());
            playerArtistLabel.setText(track.getArtist() + " — " + track.getAlbum());
            Image art = scanner.getFullCoverArt(track);
            playerCoverView.setImage(art);
            playerCoverPlaceholder.setVisible(art == null);
            updateHeartButton(playerFavBtn, track.isFavorite());
        }
    }

    private void updateHeartButton(Button btn, boolean fav) {
        Node icon = Icons.icon(Icons.HEART, 16, fav);
        if (fav && icon instanceof StackPane sp && !sp.getChildren().isEmpty()
                && sp.getChildren().get(0) instanceof javafx.scene.shape.SVGPath svg) {
            svg.setFill(Color.web("#7C3AED"));
        }
        btn.setGraphic(icon);
    }

    private void setupShortcuts(Scene scene) {
        scene.setOnKeyPressed(e -> {
            Node focus = scene.getFocusOwner();
            boolean inText = focus instanceof TextInputControl;
            if (new KeyCodeCombination(KeyCode.F, KeyCombination.CONTROL_DOWN).match(e)) {
                searchField.requestFocus();
                searchField.selectAll();
                e.consume();
                return;
            }
            if (inText) return;
            if (e.getCode() == KeyCode.SPACE) {
                audioEngine.togglePlayPause();
                e.consume();
            } else if (e.getCode() == KeyCode.RIGHT) {
                audioEngine.seek(audioEngine.currentTimeSecondsProperty().get() + 5);
                e.consume();
            } else if (e.getCode() == KeyCode.LEFT) {
                audioEngine.seek(audioEngine.currentTimeSecondsProperty().get() - 5);
                e.consume();
            }
        });
    }

    private void promptAddMusicFolder() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Add Music Folder");
        File dir = chooser.showDialog(primaryStage);
        if (dir != null && dir.isDirectory()) {
            String path = dir.getAbsolutePath();
            if (!appState.getMusicFolders().contains(path)) {
                appState.getMusicFolders().add(path);
                saveState();
            }
            rescanLibrary(false);
        }
    }

    private void rescanLibrary(boolean restoreLastTrack) {
        if (appState.getMusicFolders().isEmpty()) return;
        statusLabel.setText("Scanning...");
        Map<String, Track> existing = new HashMap<>(trackByPath);

        bgExecutor.submit(() -> {
            List<Track> scanned = scanner.scanFolders(appState.getMusicFolders(), existing,
                    count -> Platform.runLater(() -> statusLabel.setText("Scanned " + count + " files...")));
            stateStore.applyStatsToTracks(appState, scanned);
            Platform.runLater(() -> {
                allTracks.setAll(scanned);
                trackByPath.clear();
                for (Track t : scanned) trackByPath.put(t.getPath(), t);
                statusLabel.setText(scanned.size() + " tracks");
                applySorting();
                refreshViewTracks();
                refreshContentView();

                if (restoreLastTrack && appState.getLastTrackPath() != null) {
                    Track last = trackByPath.get(appState.getLastTrackPath());
                    if (last != null) {
                        audioEngine.restoreTrack(last, appState.getLastPositionSeconds());
                    }
                }
            });
        });
    }

    private void switchView(ViewType view, String groupFilter) {
        this.currentView = view;
        this.selectedGroupFilter = groupFilter;
        if (view != ViewType.PLAYLISTS) {
            this.selectedPlaylist = null;
        }
        updateSidebarActiveState();
        refreshViewTracks();
        applyFilter();
        refreshContentView();
    }

    private void openPlaylist(Playlist pl) {
        this.currentView = ViewType.PLAYLISTS;
        this.selectedGroupFilter = null;
        this.selectedPlaylist = pl;
        updateSidebarActiveState();
        refreshViewTracks();
        applyFilter();
        refreshContentView();
    }

    private void updateSidebarActiveState() {
        for (Map.Entry<ViewType, Button> entry : navButtons.entrySet()) {
            entry.getValue().getStyleClass().remove("active");
            if (entry.getKey() == currentView && selectedPlaylist == null) {
                entry.getValue().getStyleClass().add("active");
            }
        }
        for (Node n : playlistNavBox.getChildren()) {
            n.getStyleClass().remove("active");
            if (selectedPlaylist != null && selectedPlaylist.getId().equals(n.getUserData())) {
                n.getStyleClass().add("active");
            }
        }
    }

    private void refreshViewTracks() {
        switch (currentView) {
            case FAVORITES -> viewTracks.setAll(allTracks.stream().filter(Track::isFavorite).toList());
            case RECENTLY_ADDED -> viewTracks.setAll(allTracks.stream()
                    .sorted(Comparator.comparingLong(Track::getAddedAt).reversed())
                    .limit(100).toList());
            case RECENTLY_PLAYED -> viewTracks.setAll(allTracks.stream()
                    .filter(t -> t.getLastPlayedAt() > 0)
                    .sorted(Comparator.comparingLong(Track::getLastPlayedAt).reversed())
                    .limit(100).toList());
            case MOST_PLAYED -> viewTracks.setAll(allTracks.stream()
                    .filter(t -> t.getPlayCount() > 0)
                    .sorted(Comparator.comparingInt(Track::getPlayCount).reversed())
                    .limit(100).toList());
            case PLAYLISTS -> {
                if (selectedPlaylist != null) {
                    List<Track> list = new ArrayList<>();
                    for (String p : selectedPlaylist.getTrackPaths()) {
                        Track t = trackByPath.get(p);
                        if (t != null) list.add(t);
                    }
                    viewTracks.setAll(list);
                } else {
                    viewTracks.clear();
                }
            }
            default -> viewTracks.setAll(allTracks);
        }
    }

    private void applyFilter() {
        String q = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        filteredTracks.setPredicate(track -> {
            if (selectedGroupFilter != null) {
                boolean matchGroup = switch (currentView) {
                    case ALBUMS -> track.getAlbumKey().equals(selectedGroupFilter);
                    case ARTISTS -> track.getArtist().equalsIgnoreCase(selectedGroupFilter);
                    case FOLDERS -> track.getFolderPath().equals(selectedGroupFilter);
                    default -> true;
                };
                if (!matchGroup) return false;
            }
            if (q.isEmpty()) return true;
            return track.getTitle().toLowerCase(Locale.ROOT).contains(q)
                    || track.getArtist().toLowerCase(Locale.ROOT).contains(q)
                    || track.getAlbum().toLowerCase(Locale.ROOT).contains(q);
        });
    }

    private void applySorting() {
        String mode = sortCombo.getValue();
        if (mode == null) return;
        Comparator<Track> cmp = switch (mode) {
            case "Artist (A-Z)" -> Comparator.comparing(Track::getArtist, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Track::getAlbum, String.CASE_INSENSITIVE_ORDER)
                    .thenComparingInt(Track::getTrackNumber);
            case "Album (A-Z)" -> Comparator.comparing(Track::getAlbum, String.CASE_INSENSITIVE_ORDER)
                    .thenComparingInt(Track::getTrackNumber);
            case "Duration" -> Comparator.comparingDouble(Track::getDurationSeconds);
            default -> Comparator.comparing(Track::getTitle, String.CASE_INSENSITIVE_ORDER);
        };
        FXCollections.sort(allTracks, cmp);
        if (currentView == ViewType.SONGS || currentView == ViewType.ALBUMS
                || currentView == ViewType.ARTISTS || currentView == ViewType.FOLDERS
                || currentView == ViewType.FAVORITES) {
            refreshViewTracks();
        }
    }

    private void refreshContentView() {
        if (currentView == ViewType.NOW_PLAYING) {
            viewTitleLabel.setText("Now Playing");
            contentArea.getChildren().setAll(buildNowPlayingView());
            return;
        }
        if (currentView == ViewType.QUEUE) {
            viewTitleLabel.setText("Queue");
            contentArea.getChildren().setAll(buildQueueView());
            return;
        }
        if (allTracks.isEmpty() && appState.getMusicFolders().isEmpty()) {
            viewTitleLabel.setText("Library");
            contentArea.getChildren().setAll(buildEmptyState());
            return;
        }
        if (currentView == ViewType.PLAYLISTS && selectedPlaylist != null) {
            viewTitleLabel.setText(selectedPlaylist.getName());
            contentArea.getChildren().setAll(songTable);
            return;
        }
        if (selectedGroupFilter != null || currentView == ViewType.SONGS
                || currentView == ViewType.FAVORITES || currentView == ViewType.RECENTLY_ADDED
                || currentView == ViewType.RECENTLY_PLAYED || currentView == ViewType.MOST_PLAYED) {
            String title = switch (currentView) {
                case FAVORITES -> "Favorites";
                case RECENTLY_ADDED -> "Recently Added";
                case RECENTLY_PLAYED -> "Recently Played";
                case MOST_PLAYED -> "Most Played";
                default -> selectedGroupFilter != null ? groupDisplayTitle() : "Songs";
            };
            viewTitleLabel.setText(title);
            contentArea.getChildren().setAll(songTable);
            return;
        }

        switch (currentView) {
            case ALBUMS -> {
                viewTitleLabel.setText("Albums");
                contentArea.getChildren().setAll(buildAlbumsGrid());
            }
            case ARTISTS -> {
                viewTitleLabel.setText("Artists");
                contentArea.getChildren().setAll(buildSimpleGroupList(
                        allTracks.stream().collect(Collectors.groupingBy(Track::getArtist, TreeMap::new, Collectors.toList())),
                        ViewType.ARTISTS
                ));
            }
            case FOLDERS -> {
                viewTitleLabel.setText("Folders");
                contentArea.getChildren().setAll(buildSimpleGroupList(
                        allTracks.stream().collect(Collectors.groupingBy(Track::getFolderPath, TreeMap::new, Collectors.toList())),
                        ViewType.FOLDERS
                ));
            }
            default -> {
                viewTitleLabel.setText("Songs");
                contentArea.getChildren().setAll(songTable);
            }
        }
    }

    private Node buildQueueView() {
        VBox box = new VBox(8);
        box.setPadding(new Insets(12));

        HBox actions = new HBox(8);
        actions.setAlignment(Pos.CENTER_RIGHT);
        Button clearBtn = new Button("Clear Upcoming");
        clearBtn.getStyleClass().add("secondary-button");
        clearBtn.setOnAction(e -> audioEngine.clearQueueExceptCurrent());
        actions.getChildren().add(clearBtn);

        ListView<Track> qList = new ListView<>(FXCollections.observableArrayList(audioEngine.getQueue()));
        VBox.setVgrow(qList, Priority.ALWAYS);
        int curIdx = audioEngine.getCurrentIndex();

        qList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Track item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    int idx = getIndex();
                    String prefix = (idx == curIdx ? "▶  " : (idx + 1) + ".  ");
                    setText(prefix + item.getTitle() + "  —  " + item.getArtist() + "  (" + item.getFormattedDuration() + ")");
                    setStyle(idx == curIdx ? "-fx-text-fill: #8B5CF6; -fx-font-weight: bold;" : "");
                }
            }
        });

        qList.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                int idx = qList.getSelectionModel().getSelectedIndex();
                if (idx >= 0) audioEngine.playFromQueueIndex(idx);
            }
        });

        ContextMenu qMenu = new ContextMenu();
        MenuItem removeItem = new MenuItem("Remove from Queue");
        removeItem.setOnAction(e -> {
            int idx = qList.getSelectionModel().getSelectedIndex();
            if (idx >= 0) audioEngine.removeFromQueue(idx);
        });
        qMenu.getItems().add(removeItem);
        qList.setContextMenu(qMenu);

        box.getChildren().addAll(actions, qList);
        return box;
    }

    private Node buildNowPlayingView() {
        Track t = audioEngine.getCurrentTrack();
        HBox container = new HBox(28);
        container.setPadding(new Insets(24));
        container.setAlignment(Pos.CENTER);

        // Left: Cover + Info + Actions
        VBox left = new VBox(12);
        left.setAlignment(Pos.CENTER_LEFT);
        left.setPrefWidth(320);
        left.setMinWidth(280);

        StackPane coverBox = new StackPane();
        coverBox.getStyleClass().add("cover-placeholder");
        coverBox.setPrefSize(280, 280);
        coverBox.setMaxSize(280, 280);

        Image art = t != null ? scanner.getFullCoverArt(t) : null;
        if (art != null) {
            ImageView iv = new ImageView(art);
            iv.setFitWidth(280);
            iv.setFitHeight(280);
            iv.setPreserveRatio(true);
            coverBox.getChildren().add(iv);
        } else {
            coverBox.getChildren().add(Icons.icon(Icons.DISC, 64));
        }

        Label titleLbl = new Label(t != null ? t.getTitle() : "No track playing");
        titleLbl.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");
        titleLbl.setWrapText(true);

        Label artistLbl = new Label(t != null ? t.getArtist() + " — " + t.getAlbum() : "");
        artistLbl.getStyleClass().add("secondary-text");
        artistLbl.setWrapText(true);

        HBox actionRow = new HBox(8);
        Button favBtn = new Button(t != null && t.isFavorite() ? "Favorited" : "Favorite",
                Icons.icon(Icons.HEART, 14, t != null && t.isFavorite()));
        favBtn.getStyleClass().add("secondary-button");
        favBtn.setDisable(t == null);
        favBtn.setOnAction(e -> {
            if (t != null) {
                toggleFavorite(t);
                refreshContentView();
            }
        });

        Button tagBtn = new Button("Edit Tags", Icons.icon(Icons.EDIT, 14));
        tagBtn.getStyleClass().add("secondary-button");
        tagBtn.setDisable(t == null);
        tagBtn.setOnAction(e -> {
            if (t != null) {
                Dialogs.showTagEditor(primaryStage, t, () -> {
                    updatePlayerBarTrackInfo(t);
                    currentLyrics = LyricsService.loadLyrics(t);
                    refreshContentView();
                });
            }
        });

        Button eqOpenBtn = new Button("Equalizer", Icons.icon(Icons.SLIDERS, 14));
        eqOpenBtn.getStyleClass().add("secondary-button");
        eqOpenBtn.setOnAction(e -> openEqualizer());

        actionRow.getChildren().addAll(favBtn, tagBtn, eqOpenBtn);
        left.getChildren().addAll(coverBox, titleLbl, artistLbl, actionRow);

        // Right: Lyrics panel
        VBox right = new VBox(8);
        right.getStyleClass().add("panel-surface");
        HBox.setHgrow(right, Priority.ALWAYS);
        VBox.setVgrow(right, Priority.ALWAYS);

        Label lyrTitle = new Label("Lyrics");
        lyrTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        lyricsListView = new ListView<>();
        VBox.setVgrow(lyricsListView, Priority.ALWAYS);
        refreshLyricsView();

        right.getChildren().addAll(lyrTitle, lyricsListView);
        container.getChildren().addAll(left, right);
        return container;
    }

    private void refreshLyricsView() {
        if (lyricsListView == null) return;
        if (currentLyrics.isEmpty()) {
            lyricsListView.setItems(FXCollections.observableArrayList(
                    new LyricsService.LyricLine(-1, "No lyrics found (embedded tags or .lrc file).", false)
            ));
        } else {
            lyricsListView.setItems(FXCollections.observableArrayList(currentLyrics));
        }
        lyricsListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(LyricsService.LyricLine item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item.text());
                    setWrapText(true);
                    setStyle("-fx-font-size: 14px;");
                }
            }
        });
    }

    private void highlightCurrentLyric(double currentSec) {
        if (currentView != ViewType.NOW_PLAYING || lyricsListView == null || currentLyrics.isEmpty()) return;
        if (!currentLyrics.get(0).synced()) return;
        int active = -1;
        for (int i = 0; i < currentLyrics.size(); i++) {
            if (currentLyrics.get(i).timeSeconds() <= currentSec) {
                active = i;
            } else {
                break;
            }
        }
        if (active >= 0 && lyricsListView.getSelectionModel().getSelectedIndex() != active) {
            lyricsListView.getSelectionModel().select(active);
            lyricsListView.scrollTo(Math.max(0, active - 3));
        }
    }

    private void toggleNowPlaying() {
        if (currentView == ViewType.NOW_PLAYING) {
            switchView(ViewType.SONGS, null);
        } else {
            switchView(ViewType.NOW_PLAYING, null);
        }
    }

    private String groupDisplayTitle() {
        if (currentView == ViewType.ALBUMS && !filteredTracks.isEmpty()) {
            return filteredTracks.get(0).getAlbum();
        }
        return selectedGroupFilter != null ? selectedGroupFilter : "";
    }

    private Node buildEmptyState() {
        VBox box = new VBox(12);
        box.setAlignment(Pos.CENTER);
        Node icon = Icons.icon(Icons.FOLDER, 40);
        Label title = new Label("No music folders added");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        Button addBtn = new Button("Add music folder");
        addBtn.getStyleClass().add("primary-button");
        addBtn.setOnAction(e -> promptAddMusicFolder());
        box.getChildren().addAll(icon, title, addBtn);
        return box;
    }

    private Node buildAlbumsGrid() {
        Map<String, List<Track>> byAlbum = allTracks.stream()
                .collect(Collectors.groupingBy(Track::getAlbumKey, LinkedHashMap::new, Collectors.toList()));
        FlowPane grid = new FlowPane(12, 12);
        grid.setPadding(new Insets(16));

        for (Map.Entry<String, List<Track>> entry : byAlbum.entrySet()) {
            List<Track> tracks = entry.getValue();
            Track rep = tracks.get(0);
            VBox card = new VBox(8);
            card.getStyleClass().add("card-tile");
            card.setPrefWidth(164);

            Image thumb = scanner.getCoverThumbnail(rep);
            Node coverNode;
            if (thumb != null) {
                ImageView iv = new ImageView(thumb);
                iv.setFitWidth(144);
                iv.setFitHeight(144);
                iv.setPreserveRatio(true);
                coverNode = iv;
            } else {
                StackPane ph = new StackPane(Icons.icon(Icons.DISC, 32));
                ph.getStyleClass().add("cover-placeholder");
                ph.setPrefSize(144, 144);
                coverNode = ph;
            }

            Label albumLbl = new Label(rep.getAlbum());
            albumLbl.setStyle("-fx-font-weight: bold;");
            albumLbl.setMaxWidth(144);
            Label artistLbl = new Label(rep.getArtist() + " • " + tracks.size());
            artistLbl.getStyleClass().add("secondary-text");
            artistLbl.setMaxWidth(144);

            card.getChildren().addAll(coverNode, albumLbl, artistLbl);
            card.setOnMouseClicked(e -> switchView(ViewType.ALBUMS, entry.getKey()));
            grid.getChildren().add(card);
        }

        ScrollPane sp = new ScrollPane(grid);
        sp.setFitToWidth(true);
        return sp;
    }

    private Node buildSimpleGroupList(Map<String, List<Track>> groups, ViewType type) {
        ListView<String> listView = new ListView<>();
        Map<String, String> displayToKey = new LinkedHashMap<>();
        for (Map.Entry<String, List<Track>> entry : groups.entrySet()) {
            String key = entry.getKey();
            String label = key + "  (" + entry.getValue().size() + ")";
            displayToKey.put(label, key);
            listView.getItems().add(label);
        }
        listView.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                String sel = listView.getSelectionModel().getSelectedItem();
                if (sel != null) switchView(type, displayToKey.get(sel));
            }
        });
        return listView;
    }

    private void createPlaylist() {
        Dialogs.promptText(primaryStage, "New Playlist", "Playlist name", "").ifPresent(name -> {
            Playlist pl = new Playlist(name);
            appState.getPlaylists().add(pl);
            saveState();
            refreshPlaylistSidebar();
            openPlaylist(pl);
        });
    }

    private void refreshPlaylistSidebar() {
        playlistNavBox.getChildren().clear();
        for (Playlist pl : appState.getPlaylists()) {
            Button btn = new Button(pl.getName(), Icons.icon(Icons.LIST, 14));
            btn.getStyleClass().add("nav-button");
            btn.setUserData(pl.getId());
            btn.setOnAction(e -> openPlaylist(pl));

            ContextMenu cm = new ContextMenu();
            MenuItem rename = new MenuItem("Rename");
            rename.setOnAction(e -> Dialogs.promptText(primaryStage, "Rename Playlist", "New name", pl.getName())
                    .ifPresent(newName -> {
                        pl.setName(newName);
                        saveState();
                        refreshPlaylistSidebar();
                        if (selectedPlaylist == pl) viewTitleLabel.setText(newName);
                    }));
            MenuItem delete = new MenuItem("Delete");
            delete.setOnAction(e -> {
                appState.getPlaylists().remove(pl);
                saveState();
                refreshPlaylistSidebar();
                if (selectedPlaylist == pl) switchView(ViewType.SONGS, null);
            });
            cm.getItems().addAll(rename, delete);
            btn.setContextMenu(cm);
            playlistNavBox.getChildren().add(btn);
        }
        updateSidebarActiveState();
    }

    private void reorderPlaylist(Playlist pl, int fromIdx, int toIdx) {
        if (fromIdx < 0 || toIdx < 0 || fromIdx >= pl.getTrackPaths().size() || toIdx >= pl.getTrackPaths().size()) return;
        String item = pl.getTrackPaths().remove(fromIdx);
        pl.getTrackPaths().add(toIdx, item);
        saveState();
        refreshViewTracks();
    }

    private void toggleFavorite(Track track) {
        track.setFavorite(!track.isFavorite());
        saveState();
        songTable.refresh();
        if (track.equals(audioEngine.getCurrentTrack())) {
            updateHeartButton(playerFavBtn, track.isFavorite());
        }
        if (currentView == ViewType.FAVORITES) {
            refreshViewTracks();
        }
    }

    private void openEqualizer() {
        Dialogs.showEqualizer(primaryStage, audioEngine, appState.getBassBoostDb(), boost -> {
            appState.setBassBoostDb(boost);
            saveState();
        });
        saveState();
    }

    private void openSpeedAndSleep() {
        String sleepStatus = sleepEndOfTrack ? "End of track"
                : (sleepSecondsRemaining > 0 ? Track.formatTime(sleepSecondsRemaining) + " left" : "");
        Dialogs.showSpeedAndSleep(primaryStage, audioEngine, sleepStatus,
                mins -> setSleepTimerMinutes(mins),
                () -> {
                    cancelSleepTimer();
                    sleepEndOfTrack = true;
                    updateSpeedSleepButton();
                });
        saveState();
    }

    private void setSleepTimerMinutes(int minutes) {
        cancelSleepTimer();
        sleepEndOfTrack = false;
        if (minutes <= 0) {
            updateSpeedSleepButton();
            return;
        }
        sleepSecondsRemaining = minutes * 60;
        sleepTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            sleepSecondsRemaining--;
            updateSpeedSleepButton();
            if (sleepSecondsRemaining <= 0) {
                cancelSleepTimer();
                audioEngine.pause();
                updateSpeedSleepButton();
            }
        }));
        sleepTimeline.setCycleCount(sleepSecondsRemaining);
        sleepTimeline.play();
        updateSpeedSleepButton();
    }

    private void cancelSleepTimer() {
        if (sleepTimeline != null) {
            sleepTimeline.stop();
            sleepTimeline = null;
        }
        sleepSecondsRemaining = 0;
    }

    private void updateSpeedSleepButton() {
        double r = audioEngine.playbackRateProperty().get();
        String rateStr = (r == Math.floor(r)) ? ((int) r + "x") : (r + "x");
        if (sleepEndOfTrack) {
            speedSleepBtn.setText(rateStr + " • EOT");
        } else if (sleepSecondsRemaining > 0) {
            speedSleepBtn.setText(rateStr + " • " + Track.formatTime(sleepSecondsRemaining));
        } else {
            speedSleepBtn.setText(rateStr);
        }
    }

    private void playFromTable(int index) {
        List<Track> currentList = new ArrayList<>(sortedTracks);
        if (index >= 0 && index < currentList.size()) {
            audioEngine.playContext(currentList, index);
        }
    }

    private void saveState() {
        appState.setVolume(audioEngine.volumeProperty().get());
        appState.setShuffle(audioEngine.shuffleProperty().get());
        appState.setRepeatMode(audioEngine.repeatModeProperty().get());
        appState.setPlaybackRate(audioEngine.playbackRateProperty().get());
        appState.setEqEnabled(audioEngine.eqEnabledProperty().get());
        appState.setEqGains(audioEngine.getEqGains());
        Track cur = audioEngine.getCurrentTrack();
        if (cur != null) {
            appState.setLastTrackPath(cur.getPath());
            appState.setLastPositionSeconds(audioEngine.currentTimeSecondsProperty().get());
        }
        stateStore.captureTrackStats(appState, allTracks);
        stateStore.save(appState);
    }

    private void shutdown() {
        cancelSleepTimer();
        saveState();
        audioEngine.shutdown();
        bgExecutor.shutdownNow();
    }
}
