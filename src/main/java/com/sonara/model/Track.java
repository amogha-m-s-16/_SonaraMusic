package com.sonara.model;

import java.nio.file.Path;
import java.util.Objects;

public class Track {
    private String path;
    private String title;
    private String artist;
    private String album;
    private String albumArtist;
    private String genre;
    private String year;
    private int trackNumber;
    private double durationSeconds;
    private long addedAt;
    private long lastPlayedAt;
    private int playCount;
    private boolean favorite;
    private String lyrics;
    private transient byte[] coverArtData;

    public Track() {
    }

    public Track(Path filePath) {
        this.path = filePath.toAbsolutePath().toString();
        String name = filePath.getFileName().toString();
        int dot = name.lastIndexOf('.');
        this.title = dot > 0 ? name.substring(0, dot) : name;
        this.artist = "Unknown Artist";
        this.album = "Unknown Album";
        this.albumArtist = "";
        this.genre = "";
        this.year = "";
        this.addedAt = System.currentTimeMillis();
    }

    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }

    public String getTitle() { return title != null && !title.isBlank() ? title : fileNameWithoutExt(); }
    public void setTitle(String title) { this.title = title; }

    public String getArtist() { return artist != null && !artist.isBlank() ? artist : "Unknown Artist"; }
    public void setArtist(String artist) { this.artist = artist; }

    public String getAlbum() { return album != null && !album.isBlank() ? album : "Unknown Album"; }
    public void setAlbum(String album) { this.album = album; }

    public String getAlbumArtist() { return albumArtist != null ? albumArtist : ""; }
    public void setAlbumArtist(String albumArtist) { this.albumArtist = albumArtist; }

    public String getGenre() { return genre != null ? genre : ""; }
    public void setGenre(String genre) { this.genre = genre; }

    public String getYear() { return year != null ? year : ""; }
    public void setYear(String year) { this.year = year; }

    public int getTrackNumber() { return trackNumber; }
    public void setTrackNumber(int trackNumber) { this.trackNumber = trackNumber; }

    public double getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(double durationSeconds) { this.durationSeconds = durationSeconds; }

    public long getAddedAt() { return addedAt; }
    public void setAddedAt(long addedAt) { this.addedAt = addedAt; }

    public long getLastPlayedAt() { return lastPlayedAt; }
    public void setLastPlayedAt(long lastPlayedAt) { this.lastPlayedAt = lastPlayedAt; }

    public int getPlayCount() { return playCount; }
    public void setPlayCount(int playCount) { this.playCount = playCount; }
    public void incrementPlayCount() {
        this.playCount++;
        this.lastPlayedAt = System.currentTimeMillis();
    }

    public boolean isFavorite() { return favorite; }
    public void setFavorite(boolean favorite) { this.favorite = favorite; }

    public String getLyrics() { return lyrics != null ? lyrics : ""; }
    public void setLyrics(String lyrics) { this.lyrics = lyrics; }

    public byte[] getCoverArtData() { return coverArtData; }
    public void setCoverArtData(byte[] coverArtData) { this.coverArtData = coverArtData; }

    public String getAlbumKey() {
        return getAlbum().toLowerCase() + "||" + (getAlbumArtist().isBlank() ? getArtist() : getAlbumArtist()).toLowerCase();
    }

    public String getFolderPath() {
        Path p = Path.of(path).getParent();
        return p != null ? p.toString() : "";
    }

    public String getFormattedDuration() {
        return formatTime(durationSeconds);
    }

    public static String formatTime(double seconds) {
        if (seconds < 0 || Double.isNaN(seconds) || Double.isInfinite(seconds)) return "0:00";
        int total = (int) Math.floor(seconds);
        int mins = total / 60;
        int secs = total % 60;
        int hrs = mins / 60;
        mins = mins % 60;
        if (hrs > 0) {
            return String.format("%d:%02d:%02d", hrs, mins, secs);
        }
        return String.format("%d:%02d", mins, secs);
    }

    private String fileNameWithoutExt() {
        if (path == null) return "Unknown";
        String name = Path.of(path).getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Track track)) return false;
        return Objects.equals(path, track.path);
    }

    @Override
    public int hashCode() {
        return Objects.hash(path);
    }
}
