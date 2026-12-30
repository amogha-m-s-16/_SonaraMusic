package com.sonara.service;

import com.sonara.model.Track;
import javafx.scene.image.Image;
import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.audio.AudioHeader;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;
import org.jaudiotagger.tag.images.Artwork;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LibraryScanner {
    private static final Set<String> SUPPORTED_EXT = Set.of(
            ".mp3", ".m4a", ".aac", ".wav", ".aiff", ".aif", ".flac"
    );

    static {
        Logger.getLogger("org.jaudiotagger").setLevel(Level.OFF);
    }

    private final Map<String, Image> coverCache = new ConcurrentHashMap<>();

    public static boolean isSupportedAudio(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        return dot >= 0 && SUPPORTED_EXT.contains(name.substring(dot));
    }

    public List<Track> scanFolders(List<String> folderPaths, Map<String, Track> existingByPath,
                                   Consumer<Integer> progressCallback) {
        List<Path> audioFiles = new ArrayList<>();
        for (String folder : folderPaths) {
            Path root = Path.of(folder);
            if (!Files.isDirectory(root)) continue;
            try {
                Files.walkFileTree(root, new SimpleFileVisitor<>() {
                    @Override
                    public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                        if (attrs.isRegularFile() && isSupportedAudio(file)) {
                            audioFiles.add(file);
                        }
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult visitFileFailed(Path file, IOException exc) {
                        return FileVisitResult.CONTINUE;
                    }
                });
            } catch (IOException ignored) {
            }
        }

        List<Track> result = new ArrayList<>(audioFiles.size());
        int count = 0;
        for (Path file : audioFiles) {
            String abs = file.toAbsolutePath().toString();
            Track existing = existingByPath != null ? existingByPath.get(abs) : null;
            Track track;
            if (existing != null) {
                track = existing;
                if (track.getCoverArtData() == null && !coverCache.containsKey(track.getAlbumKey())) {
                    readArtOnly(file.toFile(), track);
                }
            } else {
                track = readTrack(file);
            }
            if (track != null) {
                result.add(track);
                cacheCoverArt(track);
            }
            count++;
            if (progressCallback != null && (count % 25 == 0 || count == audioFiles.size())) {
                progressCallback.accept(count);
            }
        }
        return result;
    }

    public Track readTrack(Path file) {
        Track track = new Track(file);
        try {
            AudioFile af = AudioFileIO.read(file.toFile());
            AudioHeader header = af.getAudioHeader();
            if (header != null) {
                track.setDurationSeconds(header.getTrackLength());
            }
            Tag tag = af.getTag();
            if (tag != null) {
                String title = safeTag(tag, FieldKey.TITLE);
                if (!title.isBlank()) track.setTitle(title);

                String artist = safeTag(tag, FieldKey.ARTIST);
                if (!artist.isBlank()) track.setArtist(artist);

                String album = safeTag(tag, FieldKey.ALBUM);
                if (!album.isBlank()) track.setAlbum(album);

                track.setAlbumArtist(safeTag(tag, FieldKey.ALBUM_ARTIST));
                track.setGenre(safeTag(tag, FieldKey.GENRE));
                track.setYear(safeTag(tag, FieldKey.YEAR));
                track.setLyrics(safeTag(tag, FieldKey.LYRICS));

                String trk = safeTag(tag, FieldKey.TRACK);
                if (!trk.isBlank()) {
                    try {
                        String num = trk.split("/")[0].trim();
                        track.setTrackNumber(Integer.parseInt(num));
                    } catch (NumberFormatException ignored) {}
                }

                Artwork art = tag.getFirstArtwork();
                if (art != null && art.getBinaryData() != null) {
                    track.setCoverArtData(art.getBinaryData());
                }
            }
            return track;
        } catch (Exception e) {
            // Skip unreadable or corrupt files without crashing
            return null;
        }
    }

    private void readArtOnly(File file, Track track) {
        try {
            AudioFile af = AudioFileIO.read(file);
            Tag tag = af.getTag();
            if (tag != null) {
                Artwork art = tag.getFirstArtwork();
                if (art != null && art.getBinaryData() != null) {
                    track.setCoverArtData(art.getBinaryData());
                }
            }
        } catch (Exception ignored) {}
    }

    private void cacheCoverArt(Track track) {
        if (track.getCoverArtData() == null) return;
        String key = track.getAlbumKey();
        if (!coverCache.containsKey(key)) {
            try {
                Image img = new Image(new ByteArrayInputStream(track.getCoverArtData()), 160, 160, true, true);
                if (!img.isError()) {
                    coverCache.put(key, img);
                }
            } catch (Exception ignored) {}
        }
        // Release raw bytes once cached to keep memory low for large libraries
        track.setCoverArtData(null);
    }

    public Image getCoverThumbnail(Track track) {
        if (track == null) return null;
        return coverCache.get(track.getAlbumKey());
    }

    public Image getFullCoverArt(Track track) {
        if (track == null || track.getPath() == null) return null;
        try {
            AudioFile af = AudioFileIO.read(new File(track.getPath()));
            Tag tag = af.getTag();
            if (tag != null) {
                Artwork art = tag.getFirstArtwork();
                if (art != null && art.getBinaryData() != null) {
                    Image img = new Image(new ByteArrayInputStream(art.getBinaryData()));
                    if (!img.isError()) return img;
                }
            }
        } catch (Exception ignored) {}
        return getCoverThumbnail(track);
    }

    private static String safeTag(Tag tag, FieldKey key) {
        try {
            String val = tag.getFirst(key);
            return val != null ? val.trim() : "";
        } catch (Exception e) {
            return "";
        }
    }
}
