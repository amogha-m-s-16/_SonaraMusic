package com.sonara.service;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.sonara.model.AppState;
import com.sonara.model.Track;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public class StateStore {
    private static final Path STATE_DIR = Path.of(System.getProperty("user.home"), ".sonara");
    private static final Path STATE_FILE = STATE_DIR.resolve("sonara.json");
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public AppState load() {
        try {
            if (!Files.exists(STATE_FILE)) {
                return new AppState();
            }
            String json = Files.readString(STATE_FILE, StandardCharsets.UTF_8);
            AppState state = gson.fromJson(json, AppState.class);
            return state != null ? state : new AppState();
        } catch (Exception e) {
            return new AppState();
        }
    }

    public void save(AppState state) {
        try {
            Files.createDirectories(STATE_DIR);
            String json = gson.toJson(state);
            Files.writeString(STATE_FILE, json, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    public void applyStatsToTracks(AppState state, List<Track> tracks) {
        Map<String, AppState.TrackStats> map = state.getTrackStats();
        for (Track t : tracks) {
            AppState.TrackStats st = map.get(t.getPath());
            if (st != null) {
                t.setPlayCount(st.playCount);
                t.setLastPlayedAt(st.lastPlayedAt);
                t.setFavorite(st.favorite);
                if (st.addedAt > 0) t.setAddedAt(st.addedAt);
            }
        }
    }

    public void captureTrackStats(AppState state, List<Track> tracks) {
        Map<String, AppState.TrackStats> map = state.getTrackStats();
        for (Track t : tracks) {
            if (t.getPlayCount() > 0 || t.isFavorite() || t.getLastPlayedAt() > 0 || t.getAddedAt() > 0) {
                map.put(t.getPath(), new AppState.TrackStats(
                        t.getPlayCount(),
                        t.getLastPlayedAt(),
                        t.isFavorite(),
                        t.getAddedAt()
                ));
            }
        }
    }
}
