<p align="center"><img src="assets/banner.svg" alt="SONARA banner" width="100%"></p>

<p align="center">
<img src="https://img.shields.io/badge/Java-21-7C3AED?style=for-the-badge&labelColor=000000" alt="Java 21">
<img src="https://img.shields.io/badge/JavaFX-21-7C3AED?style=for-the-badge&labelColor=000000" alt="JavaFX 21">
<img src="https://img.shields.io/badge/Build-Maven-7C3AED?style=for-the-badge&labelColor=000000" alt="Maven">
<img src="https://img.shields.io/badge/Database-None-7C3AED?style=for-the-badge&labelColor=000000" alt="No database">
</p>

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

## How It Works

```mermaid
%%{init: {'theme':'base','themeVariables':{'primaryColor':'#000000','primaryTextColor':'#F4F4F5','primaryBorderColor':'#7C3AED','lineColor':'#8B5CF6'}}}%%
flowchart LR
    A[Music folders] --> B[Library scanner]
    B --> C[Tags and cover art]
    C --> D[JavaFX interface]
    D --> E{FLAC?}
    E -- Yes --> F[Decode to WAV]
    E -- No --> G[MediaPlayer]
    F --> G
    G --> H[Equalizer]
    H --> I((Speakers))
    D <--> J[(JSON file)]
```

## Playback States

```mermaid
%%{init: {'theme':'base','themeVariables':{'primaryColor':'#000000','primaryTextColor':'#F4F4F5','primaryBorderColor':'#7C3AED','lineColor':'#8B5CF6'}}}%%
stateDiagram-v2
    [*] --> Stopped
    Stopped --> Playing: play
    Playing --> Paused: pause
    Paused --> Playing: resume
    Playing --> Stopped: queue ends
```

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
