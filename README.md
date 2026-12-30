# SONARA

A high-fidelity desktop music player built with Java and JavaFX. SONARA plays the music files already on your computer, fully offline, with no database.

## Features

- Plays MP3, M4A/AAC, WAV, AIFF and FLAC
- Library views for songs, albums, artists and folders
- Play, pause, seek, volume, shuffle and repeat
- Instant search and sorting
- Playlists, favorites and play queue
- Recently added, recently played and most played
- 10-band equalizer with presets and bass boost
- Sleep timer and playback speed
- Tag editor and lyrics (embedded or `.lrc`)
- Black and purple interface

## Tech Stack

| Part | Technology |
|---|---|
| Language | Java 21 |
| UI | JavaFX 21 |
| Build | Maven |
| Tags and cover art | jaudiotagger |
| FLAC decoding | JFLAC |
| Storage | JSON file in `~/.sonara` |

## Getting Started

### Requirements

- JDK 21 or newer
- Apache Maven

### Run

Clone this repository, open a terminal in the project folder (the one with `pom.xml`) and run:

```bash
mvn javafx:run
```

In IntelliJ IDEA, open the project and run **Maven → Plugins → javafx → javafx:run**.

## Usage

1. Click **Add music folder**.
2. Choose the folder that contains your songs.
3. Double-click a song to play it.

No music is included with this project.

## Keyboard Shortcuts

| Key | Action |
|---|---|
| Space | Play / pause |
| Arrow keys | Playback controls |
| Ctrl + F | Search |
