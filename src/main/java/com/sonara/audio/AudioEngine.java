package com.sonara.audio;

import com.sonara.model.RepeatMode;
import com.sonara.model.Track;
import javafx.application.Platform;
import javafx.beans.property.*;
import javafx.scene.media.AudioEqualizer;
import javafx.scene.media.EqualizerBand;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;

import java.io.File;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public class AudioEngine {
    private final ObjectProperty<Track> currentTrack = new SimpleObjectProperty<>();
    private final BooleanProperty playing = new SimpleBooleanProperty(false);
    private final DoubleProperty currentTimeSeconds = new SimpleDoubleProperty(0);
    private final DoubleProperty totalDurationSeconds = new SimpleDoubleProperty(0);
    private final DoubleProperty volume = new SimpleDoubleProperty(0.75);
    private final BooleanProperty muted = new SimpleBooleanProperty(false);
    private final BooleanProperty shuffle = new SimpleBooleanProperty(false);
    private final ObjectProperty<RepeatMode> repeatMode = new SimpleObjectProperty<>(RepeatMode.OFF);
    private final DoubleProperty playbackRate = new SimpleDoubleProperty(1.0);
    private final BooleanProperty eqEnabled = new SimpleBooleanProperty(false);
    private final double[] eqGains = new double[10];

    private final List<Track> queue = new ArrayList<>();
    private final List<Integer> shuffleOrder = new ArrayList<>();
    private int currentIndex = -1;

    private MediaPlayer mediaPlayer;
    private File currentTempFile;
    private AtomicBoolean currentDecodeCancel;
    private final ExecutorService decodeExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "sonara-audio-loader");
        t.setDaemon(true);
        return t;
    });

    private Consumer<Track> onTrackStarted;
    private Runnable onQueueChanged;
    private Consumer<String> onError;

    public AudioEngine() {
        volume.addListener((obs, oldV, newV) -> {
            if (mediaPlayer != null && !muted.get()) {
                mediaPlayer.setVolume(newV.doubleValue());
            }
        });
        muted.addListener((obs, oldV, newV) -> {
            if (mediaPlayer != null) {
                mediaPlayer.setMute(newV);
            }
        });
        playbackRate.addListener((obs, oldV, newV) -> {
            if (mediaPlayer != null) {
                mediaPlayer.setRate(newV.doubleValue());
            }
        });
        eqEnabled.addListener((obs, oldV, newV) -> applyEqualizer());
    }

    public void setOnTrackStarted(Consumer<Track> onTrackStarted) { this.onTrackStarted = onTrackStarted; }
    public void setOnQueueChanged(Runnable onQueueChanged) { this.onQueueChanged = onQueueChanged; }
    public void setOnError(Consumer<String> onError) { this.onError = onError; }

    public void playContext(List<Track> tracks, int startIndex) {
        if (tracks == null || tracks.isEmpty() || startIndex < 0 || startIndex >= tracks.size()) return;
        queue.clear();
        queue.addAll(tracks);
        currentIndex = startIndex;
        rebuildShuffleOrder(startIndex);
        notifyQueueChanged();
        loadAndPlay(queue.get(currentIndex), 0, true);
    }

    public void playFromQueueIndex(int index) {
        if (index < 0 || index >= queue.size()) return;
        currentIndex = index;
        loadAndPlay(queue.get(currentIndex), 0, true);
    }

    public void playNext(Track track) {
        if (track == null) return;
        if (queue.isEmpty()) {
            playContext(List.of(track), 0);
            return;
        }
        int insertAt = Math.min(currentIndex + 1, queue.size());
        queue.add(insertAt, track);
        rebuildShuffleOrder(currentIndex);
        notifyQueueChanged();
    }

    public void addToQueue(Track track) {
        if (track == null) return;
        if (queue.isEmpty()) {
            playContext(List.of(track), 0);
            return;
        }
        queue.add(track);
        rebuildShuffleOrder(currentIndex);
        notifyQueueChanged();
    }

    public void removeFromQueue(int index) {
        if (index < 0 || index >= queue.size()) return;
        if (index == currentIndex) return;
        queue.remove(index);
        if (index < currentIndex) currentIndex--;
        rebuildShuffleOrder(currentIndex);
        notifyQueueChanged();
    }

    public void clearQueueExceptCurrent() {
        if (currentIndex >= 0 && currentIndex < queue.size()) {
            Track cur = queue.get(currentIndex);
            queue.clear();
            queue.add(cur);
            currentIndex = 0;
            rebuildShuffleOrder(0);
        } else {
            queue.clear();
            currentIndex = -1;
        }
        notifyQueueChanged();
    }

    public void restoreTrack(Track track, double positionSeconds) {
        if (track == null) return;
        File f = new File(track.getPath());
        if (!f.exists()) return;
        queue.clear();
        queue.add(track);
        currentIndex = 0;
        rebuildShuffleOrder(0);
        notifyQueueChanged();
        loadAndPlay(track, positionSeconds, false);
    }

    public void togglePlayPause() {
        if (mediaPlayer == null) {
            if (!queue.isEmpty() && currentIndex >= 0) {
                loadAndPlay(queue.get(currentIndex), 0, true);
            }
            return;
        }
        if (playing.get()) {
            mediaPlayer.pause();
            playing.set(false);
        } else {
            mediaPlayer.play();
            playing.set(true);
        }
    }

    public void pause() {
        if (mediaPlayer != null && playing.get()) {
            mediaPlayer.pause();
            playing.set(false);
        }
    }

    public void play() {
        if (mediaPlayer != null && !playing.get()) {
            mediaPlayer.play();
            playing.set(true);
        }
    }

    public void seek(double seconds) {
        if (mediaPlayer != null) {
            mediaPlayer.seek(Duration.seconds(Math.max(0, seconds)));
            currentTimeSeconds.set(Math.max(0, seconds));
        }
    }

    public void next() {
        if (queue.isEmpty()) return;
        if (repeatMode.get() == RepeatMode.ONE) {
            seek(0);
            play();
            return;
        }
        int nextIdx = findNextIndex();
        if (nextIdx >= 0) {
            currentIndex = nextIdx;
            loadAndPlay(queue.get(currentIndex), 0, true);
        } else {
            pause();
            seek(0);
        }
    }

    public void previous() {
        if (queue.isEmpty()) return;
        if (currentTimeSeconds.get() > 3.0) {
            seek(0);
            return;
        }
        int prevIdx = findPrevIndex();
        if (prevIdx >= 0) {
            currentIndex = prevIdx;
            loadAndPlay(queue.get(currentIndex), 0, true);
        } else {
            seek(0);
        }
    }

    private int findNextIndex() {
        if (queue.isEmpty()) return -1;
        if (shuffle.get() && !shuffleOrder.isEmpty()) {
            int pos = shuffleOrder.indexOf(currentIndex);
            if (pos + 1 < shuffleOrder.size()) {
                return shuffleOrder.get(pos + 1);
            }
            return repeatMode.get() == RepeatMode.ALL ? shuffleOrder.get(0) : -1;
        } else {
            if (currentIndex + 1 < queue.size()) {
                return currentIndex + 1;
            }
            return repeatMode.get() == RepeatMode.ALL ? 0 : -1;
        }
    }

    private int findPrevIndex() {
        if (queue.isEmpty()) return -1;
        if (shuffle.get() && !shuffleOrder.isEmpty()) {
            int pos = shuffleOrder.indexOf(currentIndex);
            if (pos - 1 >= 0) {
                return shuffleOrder.get(pos - 1);
            }
            return repeatMode.get() == RepeatMode.ALL ? shuffleOrder.get(shuffleOrder.size() - 1) : 0;
        } else {
            if (currentIndex - 1 >= 0) {
                return currentIndex - 1;
            }
            return repeatMode.get() == RepeatMode.ALL ? queue.size() - 1 : 0;
        }
    }

    private void rebuildShuffleOrder(int anchorIndex) {
        shuffleOrder.clear();
        for (int i = 0; i < queue.size(); i++) {
            if (i != anchorIndex) shuffleOrder.add(i);
        }
        Collections.shuffle(shuffleOrder);
        if (anchorIndex >= 0 && anchorIndex < queue.size()) {
            shuffleOrder.add(0, anchorIndex);
        }
    }

    private void loadAndPlay(Track track, double startSeconds, boolean autoPlay) {
        if (currentDecodeCancel != null) {
            currentDecodeCancel.set(true);
        }
        AtomicBoolean cancelFlag = new AtomicBoolean(false);
        currentDecodeCancel = cancelFlag;

        Platform.runLater(() -> {
            disposeMediaPlayer();
            currentTrack.set(track);
            currentTimeSeconds.set(startSeconds);
            totalDurationSeconds.set(track.getDurationSeconds());
            playing.set(false);
        });

        decodeExecutor.submit(() -> {
            if (cancelFlag.get()) return;
            File sourceFile = new File(track.getPath());
            if (!sourceFile.exists()) {
                Platform.runLater(() -> reportError("File not found: " + track.getTitle()));
                return;
            }

            File playableFile = sourceFile;
            File tempWav = null;
            if (sourceFile.getName().toLowerCase(Locale.ROOT).endsWith(".flac")) {
                try {
                    tempWav = FlacDecoder.decodeToTempWav(sourceFile, cancelFlag);
                    playableFile = tempWav;
                } catch (Exception e) {
                    if (!cancelFlag.get()) {
                        Platform.runLater(() -> reportError("Cannot decode FLAC: " + track.getTitle()));
                    }
                    return;
                }
            }

            if (cancelFlag.get()) {
                if (tempWav != null) tempWav.delete();
                return;
            }

            final File finalPlayable = playableFile;
            final File finalTemp = tempWav;
            Platform.runLater(() -> {
                if (cancelFlag.get()) {
                    if (finalTemp != null) finalTemp.delete();
                    return;
                }
                startMediaPlayer(track, finalPlayable, finalTemp, startSeconds, autoPlay);
            });
        });
    }

    private void startMediaPlayer(Track track, File playableFile, File tempFile, double startSeconds, boolean autoPlay) {
        disposeMediaPlayer();
        currentTempFile = tempFile;
        try {
            Media media = new Media(playableFile.toURI().toString());
            MediaPlayer mp = new MediaPlayer(media);
            mp.setVolume(volume.get());
            mp.setMute(muted.get());
            mp.setRate(playbackRate.get());

            mp.setOnReady(() -> {
                Duration d = media.getDuration();
                if (d != null && !d.isUnknown()) {
                    double secs = d.toSeconds();
                    totalDurationSeconds.set(secs);
                    if (track.getDurationSeconds() <= 0) {
                        track.setDurationSeconds(secs);
                    }
                }
                if (startSeconds > 0) {
                    mp.seek(Duration.seconds(startSeconds));
                }
                applyEqualizer();
                if (autoPlay) {
                    mp.play();
                    playing.set(true);
                    if (onTrackStarted != null) onTrackStarted.accept(track);
                }
            });

            mp.currentTimeProperty().addListener((obs, oldT, newT) -> {
                if (newT != null) {
                    currentTimeSeconds.set(newT.toSeconds());
                }
            });

            mp.setOnEndOfMedia(() -> {
                if (repeatMode.get() == RepeatMode.ONE) {
                    mp.seek(Duration.ZERO);
                    mp.play();
                } else {
                    next();
                }
            });

            mp.setOnError(() -> {
                String msg = mp.getError() != null ? mp.getError().getMessage() : "Playback error";
                reportError(msg);
                playing.set(false);
            });

            mediaPlayer = mp;
        } catch (Exception e) {
            reportError("Cannot play " + track.getTitle() + ": " + e.getMessage());
        }
    }

    private void applyEqualizer() {
        if (mediaPlayer == null) return;
        AudioEqualizer eq = mediaPlayer.getAudioEqualizer();
        if (eq == null) return;
        // Never process audio unless user enables EQ
        eq.setEnabled(eqEnabled.get());
        if (eqEnabled.get()) {
            List<EqualizerBand> bands = eq.getBands();
            for (int i = 0; i < Math.min(bands.size(), eqGains.length); i++) {
                bands.get(i).setGain(eqGains[i]);
            }
        }
    }

    public void setEqBandGain(int bandIndex, double gainDb) {
        if (bandIndex < 0 || bandIndex >= eqGains.length) return;
        eqGains[bandIndex] = Math.max(-12.0, Math.min(12.0, gainDb));
        if (mediaPlayer != null && eqEnabled.get()) {
            List<EqualizerBand> bands = mediaPlayer.getAudioEqualizer().getBands();
            if (bandIndex < bands.size()) {
                bands.get(bandIndex).setGain(eqGains[bandIndex]);
            }
        }
    }

    public double[] getEqGains() { return eqGains; }

    public void setEqGains(double[] gains) {
        if (gains == null) return;
        for (int i = 0; i < Math.min(gains.length, eqGains.length); i++) {
            eqGains[i] = Math.max(-12.0, Math.min(12.0, gains[i]));
        }
        applyEqualizer();
    }

    private void disposeMediaPlayer() {
        if (mediaPlayer != null) {
            try {
                mediaPlayer.stop();
                mediaPlayer.dispose();
            } catch (Exception ignored) {}
            mediaPlayer = null;
        }
        if (currentTempFile != null) {
            currentTempFile.delete();
            currentTempFile = null;
        }
    }

    private void notifyQueueChanged() {
        if (onQueueChanged != null) Platform.runLater(onQueueChanged);
    }

    private void reportError(String msg) {
        if (onError != null) onError.accept(msg);
    }

    public void shutdown() {
        if (currentDecodeCancel != null) currentDecodeCancel.set(true);
        disposeMediaPlayer();
        decodeExecutor.shutdownNow();
    }

    public List<Track> getQueue() { return Collections.unmodifiableList(queue); }
    public int getCurrentIndex() { return currentIndex; }

    public ObjectProperty<Track> currentTrackProperty() { return currentTrack; }
    public Track getCurrentTrack() { return currentTrack.get(); }
    public BooleanProperty playingProperty() { return playing; }
    public boolean isPlaying() { return playing.get(); }
    public DoubleProperty currentTimeSecondsProperty() { return currentTimeSeconds; }
    public DoubleProperty totalDurationSecondsProperty() { return totalDurationSeconds; }
    public DoubleProperty volumeProperty() { return volume; }
    public BooleanProperty mutedProperty() { return muted; }
    public BooleanProperty shuffleProperty() { return shuffle; }
    public ObjectProperty<RepeatMode> repeatModeProperty() { return repeatMode; }
    public DoubleProperty playbackRateProperty() { return playbackRate; }
    public BooleanProperty eqEnabledProperty() { return eqEnabled; }

    public void cycleRepeatMode() {
        RepeatMode cur = repeatMode.get();
        repeatMode.set(switch (cur) {
            case OFF -> RepeatMode.ALL;
            case ALL -> RepeatMode.ONE;
            case ONE -> RepeatMode.OFF;
        });
    }
}
