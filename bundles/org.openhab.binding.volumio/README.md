# Volumio Binding

This binding integrates the open-source Music Player [Volumio](https://www.volumio.com).

## Supported Things

All available Volumio (playback) modes are supported by this binding.

## Discovery

The Volumio devices are discovered through mDNS in the local network and all devices are put in the Inbox.

## Thing Configuration

| Parameter name  | Type    | Description                           | Default | Required | Advanced |
|-----------------|---------|---------------------------------------|---------|----------|----------|
| hostname        | text    | The hostname of your Volumio device.  | N/A     | yes      | no       |
| port            | integer | The port of your Volumio device.      | 3000    | no       | no       |
| protocol        | text    | The protocol of your Volumio device.  | http    | no       | no       |
| timeout         | integer | Connection timeout in milliseconds.   | 5000    | no       | yes      |

### `sample` Thing Configuration

```java
Thing volumio:player:VolumioLivingRoom "Volumio" @ "Living Room" [hostname="volumio.local", protocol="http"]
```

## Channels

The devices support the following channels:

| Channel           | Type        | Read/Write | Description                                                                                                          |
|-------------------|-------------|------------|----------------------------------------------------------------------------------------------------------------------|
| title             | String      | R          | Title of the song currently playing.                                                                                 |
| artist            | String      | R          | Name of the artist currently playing.                                                                                |
| album             | String      | R          | Name of the album currently playing.                                                                                 |
| volume            | Dimmer      | RW         | Set or get the master volume.                                                                                        |
| mute              | Switch      | RW         | Mute or unmute.                                                                                                      |
| player            | Player      | RW         | Control the state of the Volumio Player.                                                                             |
| stop              | Switch      | RW         | Send ON to stop the player. The state is ON while the player is stopped.                                             |
| album-art         | Image       | R          | Cover Art for the currently played track.                                                                            |
| album-art-url     | String      | R          | URL `album-art` is downloaded from, for UIs that need a URL (advanced).                                              |
| track-type        | String      | R          | Track type of the currently played track.                                                                            |
| sample-rate       | String      | R          | Sample rate of the currently played track.                                                                           |
| bit-depth         | String      | R          | Bit depth of the currently played track.                                                                             |
| track-uri         | String      | R          | URI of the currently played track or stream.                                                                         |
| track-service     | String      | R          | Music service of the currently played track, needed with the track URI in the [Thing actions](#thing-actions).       |
| track-duration    | Number:Time | R          | Duration of the current track, undefined for a radio station.                                                        |
| track-position    | Number:Time | RW         | Position in the current track. Send a time to go to that position.                                                   |
| track-progress    | Dimmer      | RW         | Position as a percentage of the current track. Send a percentage to go to that position.                             |
| play-radiostream  | String      | RW         | Play the given radio stream.                                                                                         |
| play-playlist     | String      | RW         | Play a playlist identified by its name.                                                                              |
| clear-queue       | Switch      | RW         | Clear the current queue.                                                                                             |
| play-uri          | String      | RW         | Play the stream at given uri.                                                                                        |
| play-file         | String      | RW         | Play a file, located on your Volumio device at the given absolute path, e.g. "mnt/INTERNAL/song.mp3"                 |
| random            | Switch      | RW         | Activate random mode.                                                                                                |
| repeat            | Switch      | RW         | Activate repeat mode.                                                                                                |
| system-command    | String      | RW         | Sends a system command to shutdown or reboot the Volumio device. Use "shutdown" or "reboot" as string command.       |
| stop-command      | String      | RW         | Sends a Stop command to stop the player. Use "stop" as string command. Prefer `stop`.                                |

## Thing Actions

| Action                                   | Description                                                        |
|------------------------------------------|--------------------------------------------------------------------|
| `playFromQueue(index)`                   | Plays an entry of the queue                                        |
| `addToQueue(uri, title, service)`        | Adds a track, album or stream at the end of the queue              |
| `playNext(uri, title, service)`          | Adds a track, album or stream to the queue after the current track |
| `addPlaylistToQueue(name)`               | Adds all tracks of a playlist at the end of the queue              |
| `moveInQueue(from, to)`                  | Moves an entry of the queue                                        |
| `removeFromQueue(index)`                 | Removes an entry from the queue                                    |
| `saveQueueToPlaylist(name)`              | Saves the queue to a new or existing playlist                      |
| `createPlaylist(name)`                   | Creates an empty playlist                                          |
| `addToPlaylist(name, uri, service)`      | Adds a track, album or stream to a playlist                        |
| `removeFromPlaylist(name, uri, service)` | Removes a track or stream from a playlist                          |
| `deletePlaylist(name)`                   | Deletes a playlist                                                 |
| `addToFavourites(uri, title, service)`   | Adds a track or stream to the favourites                           |
| `removeFromFavourites(uri, service)`     | Removes a track or stream from the favourites                      |

An `index` is the position in the queue, starting from 0.
The `service` is the music service of the `uri`, e.g. `mpd` for the music library or `webradio`.
For the current track, both are available from the channels `track-uri` and `track-service`.

```java
val volumioActions = getActions("volumio", "volumio:player:VolumioLivingRoom")
volumioActions.removeFromQueue(1)
volumioActions.saveQueueToPlaylist("Dinner")
volumioActions.addToFavourites(Volumio_TrackUri.state.toString, Volumio_CurrentTitle.state.toString, Volumio_TrackService.state.toString)
```

## Full Example

demo.things:

```java
Thing volumio:player:VolumioLivingRoom "Volumio" @ "Living Room" [hostname="volumio.local", protocol="http"]
```

demo.items:

```java
String  Volumio_CurrentTitle        "Current Title [%s]"        <musicnote>      {channel="volumio:player:VolumioLivingRoom:title"}
String  Volumio_CurrentArtist       "Current Artist [%s]"                        {channel="volumio:player:VolumioLivingRoom:artist"}
String  Volumio_CurrentAlbum        "Current Album [%s]"                         {channel="volumio:player:VolumioLivingRoom:album"}
Dimmer  Volumio_CurrentVolume       "Current Volume [%.1f %%]"  <soundvolume>    {channel="volumio:player:VolumioLivingRoom:volume"}
Player  Volumio                     "Current Status [%s]"       <volumiologo>    {channel="volumio:player:VolumioLivingRoom:player"}
Switch  Volumio_Mute                "Mute"                      <soundvolume_mute> {channel="volumio:player:VolumioLivingRoom:mute"}
Switch  Volumio_Stop                "Stop"                                       {channel="volumio:player:VolumioLivingRoom:stop"}
String  Volumio_TrackUri            "Track URI [%s]"                             {channel="volumio:player:VolumioLivingRoom:track-uri"}
String  Volumio_TrackService        "Track Service [%s]"                         {channel="volumio:player:VolumioLivingRoom:track-service"}
Dimmer  Volumio_Progress            "Progress [%d %%]"                           {channel="volumio:player:VolumioLivingRoom:track-progress"}
String  Volumio_CoverUrl            "Cover URL [%s]"                             {channel="volumio:player:VolumioLivingRoom:album-art-url"}
String  Volumio_CurrentTrackType    "Current Track Type [%s]"   <musicnote>      {channel="volumio:player:VolumioLivingRoom:track-type"}
```

demo.sitemap:

```perl
sitemap demo label="Main Menu"
{
    Frame label="Volumio" {
        Slider item=Volumio_CurrentVolume
        Text item=Volumio
        Text item=Volumio_CurrentTitle
    }
}
```
