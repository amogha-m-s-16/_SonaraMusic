package com.sonara.service;

import com.sonara.model.Track;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LyricsService {
    private static final Pattern LRC_LINE = Pattern.compile("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?\\](.*)");

    public record LyricLine(double timeSeconds, String text, boolean synced) {}

    private LyricsService() {}

    public static List<LyricLine> loadLyrics(Track track) {
        if (track == null) return List.of();
        String raw = track.getLyrics();

        // Check sidecar .lrc file first if embedded lyrics are empty, or prefer .lrc if present
        Path lrcPath = sidecarLrcPath(track.getPath());
        if (lrcPath != null && Files.isRegularFile(lrcPath)) {
            try {
                String lrcContent = Files.readString(lrcPath, StandardCharsets.UTF_8);
                if (!lrcContent.isBlank()) {
                    raw = lrcContent;
                }
            } catch (Exception ignored) {}
        }

        if (raw == null || raw.isBlank()) return List.of();

        List<LyricLine> syncedLines = new ArrayList<>();
        List<LyricLine> plainLines = new ArrayList<>();

        for (String line : raw.split("\\r?\\n")) {
            Matcher m = LRC_LINE.matcher(line);
            boolean foundTimestamp = false;
            String textPart = line;
            int lastEnd = 0;
            List<Double> times = new ArrayList<>();

            while (m.find()) {
                foundTimestamp = true;
                int min = Integer.parseInt(m.group(1));
                int sec = Integer.parseInt(m.group(2));
                String msStr = m.group(3);
                double frac = 0;
                if (msStr != null && !msStr.isEmpty()) {
                    frac = Double.parseDouble("0." + msStr);
                }
                times.add(min * 60.0 + sec + frac);
                lastEnd = m.end();
                textPart = m.group(4);
            }

            if (foundTimestamp) {
                String clean = textPart.trim();
                for (double t : times) {
                    syncedLines.add(new LyricLine(t, clean.isEmpty() ? "..." : clean, true));
                }
            } else {
                String trimmed = line.trim();
                // Skip LRC metadata tags like [ar:...], [ti:...]
                if (!(trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.contains(":"))) {
                    plainLines.add(new LyricLine(-1, trimmed, false));
                }
            }
        }

        if (!syncedLines.isEmpty()) {
            syncedLines.sort(Comparator.comparingDouble(LyricLine::timeSeconds));
            return syncedLines;
        }
        return plainLines;
    }

    private static Path sidecarLrcPath(String audioPath) {
        if (audioPath == null) return null;
        int dot = audioPath.lastIndexOf('.');
        if (dot <= 0) return null;
        return Path.of(audioPath.substring(0, dot) + ".lrc");
    }
}
