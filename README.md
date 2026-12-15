# LCPlayer

**LCPlayer** is a lightweight Android music player built with Java and Android Studio. It supports local music playback, folder browsing, playlists, favourites, Google Drive streaming, background playback, and a customizable Now Playing experience.

## Project Information

| Item | Details |
|---|---|
| Application Name | LCPlayer |
| Package Name | `com.lcplayer.music` |
| Language | Java |
| IDE | Android Studio |
| Minimum Target Device | Motorola Moto G53 5G |
| Android Version | Android 14+ |
| Playback Engine | AndroidX Media3 ExoPlayer |
| Architecture | Modular Android application |

## Features

### 1. Local Music Library
- Scan music files stored on the device.
- Browse songs by folder.
- Display song information.
- Play music through the Media3 playback engine.

### 2. Music Playback
- Play and pause music.
- Next and previous track controls.
- Seek through the current track.
- Shuffle playback.
- Repeat playback.
- Persistent background playback.

### 3. Now Playing
- Dedicated Now Playing interface.
- Current song information.
- Playback controls.
- Seek bar.
- Sleep timer controls.
- Three-dot menu for navigation to the relevant music source.

### 4. Background Playback
- Playback continues when the application is minimized.
- Media notification controls.
- Lock-screen playback controls.
- MediaSession integration.

### 5. Favourites
- Add songs to favourites.
- Remove songs from favourites.
- Persistent favourite list using SharedPreferences.

### 6. Custom Playlists
- Create custom playlists.
- View playlist contents.
- Add songs to playlists.
- Remove songs from playlists.
- Prevent duplicate song entries.

### 7. Folder Management
- Browse local music folders.
- Hide folders.
- Restore hidden folders.
- Manage music through folder-based navigation.

### 8. Google Drive Integration
- Save Google Drive folder links.
- Assign labels to saved links.
- Browse Drive folders.
- Navigate nested folders.
- Stream supported audio files.
- Hide and restore saved Drive links.
- Protect permanent preset links.
- Open the exact source folder from Now Playing.

### 9. Sleep Timer
- 30-minute preset.
- 45-minute preset.
- 1-hour preset.
- Custom hours and minutes.
- Live countdown display.
- Cancel or replace an active timer.
- Pause playback automatically when the timer expires.
- Timer continues when Now Playing is closed or the screen is off.

### 10. Navigation
- MainActivity acts as the main navigation root.
- Now Playing can be opened directly from Drive playback.
- DriveActivity is removed from the back stack when Now Playing opens.
- Both the Now Playing back button and Android system Back return to MainActivity.
- Returning to MainActivity clears intermediate activities.
- The playback service continues independently of screen navigation.

## Technology Stack

- Java
- Android SDK
- AndroidX AppCompat
- AndroidX Media3 ExoPlayer
- AndroidX Media3 Session
- RecyclerView
- Material Components
- SharedPreferences
- Android MediaStore
- Google Drive API integration

## Project Structure

```text
app/
└── src/
    └── main/
        ├── java/
        │   └── com/lcplayer/music/
        │       ├── MainActivity.java
        │       ├── data/
        │       │   └── remote/
        │       │       └── drive/
        │       ├── playback/
        │       ├── ui/
        │       │   ├── drive/
        │       │   ├── player/
        │       │   ├── playlist/
        │       │   └── ...
        │       └── ...
        ├── res/
        │   ├── drawable/
        │   ├── layout/
        │   ├── mipmap/
        │   ├── values/
        │   └── ...
        └── AndroidManifest.xml
```

*The structure above is a high-level overview; individual package and class names may evolve as development continues.*

## Build and Run

1. Install Android Studio.
2. Open the LCPlayer project.
3. Allow Gradle synchronization to complete.
4. Connect an Android device or start an emulator.
5. Build the project.
6. Run the application.

## Development Goals

- Maintain a modular and loosely coupled codebase.
- Keep playback independent from Activity lifecycle.
- Ensure reliable background playback.
- Provide simple and consistent navigation.
- Support Android 14 and newer.
- Keep the interface responsive on mobile devices.
- Improve stability and performance as new features are added.

## Development Status

LCPlayer is under active development. Core music playback, local library browsing, playlists, favourites, Google Drive streaming, background playback, sleep timer, and navigation features have been implemented and tested.

## License

All rights reserved unless a separate license is provided.
