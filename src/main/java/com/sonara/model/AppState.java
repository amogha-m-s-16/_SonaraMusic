package com.sonara.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AppState {
    private List<String> musicFolders = new ArrayList<>();
    private double volume = 0.75;
    private boolean shuffle = false;
    private RepeatMode repeatMode = RepeatMode.OFF;
    private double playbackRate = 1.0;
    private boolean eqEnabled = false;
    private double[] eqGains = new double[10];
    private double bassBoostDb = 0.0;
    private String lastTrackPath;
    private double lastPositionSeconds = 0.0;
    private List<Playlist> playlists = new ArrayList<>();
    private Map<String, TrackStats> trackStats = new HashMap<>();

    public static class TrackStats {
        public int playCount;
        public long lastPlayedAt;
        public boolean favorite;
        public long addedAt;

        public TrackStats() {}

        public TrackStats(int playCount, long lastPlayedAt, boolean favorite, long addedAt) {
            this.playCount = playCount;
            this.lastPlayedAt = lastPlayedAt;
            this.favorite = favorite;
            this.addedAt = addedAt;
        }
    }

    public List<String> getMusicFolders() { return musicFolders; }
    public void setMusicFolders(List<String> musicFolders) {
        this.musicFolders = musicFolders != null ? musicFolders : new ArrayList<>();
    }

    public double getVolume() { return volume; }
    public void setVolume(double volume) { this.volume = volume; }

    public boolean isShuffle() { return shuffle; }
    public void setShuffle(boolean shuffle) { this.shuffle = shuffle; }

    public RepeatMode getRepeatMode() { return repeatMode != null ? repeatMode : RepeatMode.OFF; }
    public void setRepeatMode(RepeatMode repeatMode) { this.repeatMode = repeatMode; }

    public double getPlaybackRate() { return playbackRate > 0 ? playbackRate : 1.0; }
    public void setPlaybackRate(double playbackRate) { this.playbackRate = playbackRate; }

    public boolean isEqEnabled() { return eqEnabled; }
    public void setEqEnabled(boolean eqEnabled) { this.eqEnabled = eqEnabled; }

    public double[] getEqGains() {
        if (eqGains == null || eqGains.length != 10) eqGains = new double[10];
        return eqGains;
    }
    public void setEqGains(double[] eqGains) { this.eqGains = eqGains; }

    public double getBassBoostDb() { return bassBoostDb; }
    public void setBassBoostDb(double bassBoostDb) { this.bassBoostDb = bassBoostDb; }

    public String getLastTrackPath() { return lastTrackPath; }
    public void setLastTrackPath(String lastTrackPath) { this.lastTrackPath = lastTrackPath; }

    public double getLastPositionSeconds() { return lastPositionSeconds; }
    public void setLastPositionSeconds(double lastPositionSeconds) { this.lastPositionSeconds = lastPositionSeconds; }

    public List<Playlist> getPlaylists() { return playlists; }
    public void setPlaylists(List<Playlist> playlists) {
        this.playlists = playlists != null ? playlists : new ArrayList<>();
    }

    public Map<String, TrackStats> getTrackStats() { return trackStats; }
    public void setTrackStats(Map<String, TrackStats> trackStats) {
        this.trackStats = trackStats != null ? trackStats : new HashMap<>();
    }
}
