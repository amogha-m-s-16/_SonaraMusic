package com.sonara.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Playlist {
    private String id;
    private String name;
    private List<String> trackPaths = new ArrayList<>();

    public Playlist() {
        this.id = UUID.randomUUID().toString();
    }

    public Playlist(String name) {
        this.id = UUID.randomUUID().toString();
        this.name = name;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public List<String> getTrackPaths() { return trackPaths; }
    public void setTrackPaths(List<String> trackPaths) {
        this.trackPaths = trackPaths != null ? trackPaths : new ArrayList<>();
    }
}
