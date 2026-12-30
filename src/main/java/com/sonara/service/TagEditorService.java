package com.sonara.service;

import com.sonara.model.Track;
import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;

import java.io.File;

public final class TagEditorService {
    private TagEditorService() {}

    public static void saveTags(Track track, String title, String artist, String album,
                                String albumArtist, String genre, String year,
                                int trackNumber, String lyrics) throws Exception {
        File file = new File(track.getPath());
        AudioFile af = AudioFileIO.read(file);
        Tag tag = af.getTagOrCreateAndSetDefault();

        setField(tag, FieldKey.TITLE, title);
        setField(tag, FieldKey.ARTIST, artist);
        setField(tag, FieldKey.ALBUM, album);
        setField(tag, FieldKey.ALBUM_ARTIST, albumArtist);
        setField(tag, FieldKey.GENRE, genre);
        setField(tag, FieldKey.YEAR, year);
        setField(tag, FieldKey.LYRICS, lyrics);
        if (trackNumber > 0) {
            setField(tag, FieldKey.TRACK, String.valueOf(trackNumber));
        }

        af.commit();

        track.setTitle(title);
        track.setArtist(artist);
        track.setAlbum(album);
        track.setAlbumArtist(albumArtist);
        track.setGenre(genre);
        track.setYear(year);
        track.setTrackNumber(trackNumber);
        track.setLyrics(lyrics);
    }

    private static void setField(Tag tag, FieldKey key, String value) {
        try {
            if (value == null || value.isEmpty()) {
                tag.deleteField(key);
            } else {
                tag.setField(key, value);
            }
        } catch (Exception ignored) {}
    }
}
