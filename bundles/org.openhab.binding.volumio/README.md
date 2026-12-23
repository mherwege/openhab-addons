# Volumio Binding

This binding integrates the open-source Music Player [Volumio](https://www.volumio.com).

## Supported Things

All available Volumio (playback) modes are supported by this binding.

## Discovery

The Volumio devices are discovered through mDNS in the local network and all devices are put in the Inbox.
A device that is already added as a Thing is ignored, also when Volumio was installed again.
The Thing has the UUID of the device as the property `uuid` for this, it is updated when the Thing connects.

When the device gets another hostname or IP address, the configuration of the Thing is updated when it is discovered again.
A hostname that is not announced by the device itself, such as a name in your own DNS server, is kept.
This doesn't apply to Things in a file.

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

| Channel          | Type        | Read/Write | Advanced | Description                                                                                                    |
|------------------|-------------|------------|----------|----------------------------------------------------------------------------------------------------------------|
| title            | String      | R          | no       | Title of the song currently playing.                                                                           |
| artist           | String      | R          | no       | Name of the artist currently playing.                                                                          |
| album            | String      | R          | no       | Name of the album currently playing.                                                                           |
| volume           | Dimmer      | RW         | no       | Set or get the master volume. INCREASE and DECREASE use the step set in Volumio.                               |
| mute             | Switch      | RW         | no       | Mute or unmute.                                                                                                |
| player           | Player      | RW         | no       | Control the state of the Volumio Player.                                                                       |
| stop             | Switch      | RW         | no       | Send ON to stop the player. The state is ON while the player is stopped.                                       |
| album-art        | Image       | R          | yes      | Cover Art for the currently played track.                                                                      |
| album-art-url    | String      | R          | yes      | URL `album-art` is downloaded from, for UIs that need a URL.                                                   |
| track-type       | String      | R          | yes      | Track type of the currently played track.                                                                      |
| sample-rate      | String      | R          | yes      | Sample rate of the currently played track.                                                                     |
| bit-depth        | String      | R          | yes      | Bit depth of the currently played track.                                                                       |
| track-uri        | String      | R          | yes      | URI of the currently played track or stream.                                                                   |
| track-service    | String      | R          | yes      | Music service of the currently played track, needed with the track URI in the [Thing actions](#thing-actions). |
| track-duration   | Number:Time | R          | no       | Duration of the current track, undefined for a radio station.                                                  |
| track-position   | Number:Time | RW         | no       | Position in the current track. Send a time to go to that position.                                             |
| track-progress   | Dimmer      | RW         | no       | Position as a percentage of the current track. Send a percentage to go to that position.                       |
| play-radiostream | String      | RW         | yes      | Play the given radio stream. The options are the favourite stations and your own stations.                     |
| play-playlist    | String      | RW         | yes      | Play a playlist identified by its name. The options are the favourites and the playlists.                      |
| clear-queue      | Switch      | RW         | yes      | Clear the current queue.                                                                                       |
| play-uri         | String      | RW         | yes      | Play a stream or anything in the music library, see [Play a URI](#play-a-uri).                                 |
| play-file        | String      | RW         | yes      | Play a file, located on your Volumio device at the given absolute path, e.g. "mnt/INTERNAL/song.mp3"           |
| random           | Switch      | RW         | yes      | Activate random mode.                                                                                          |
| repeat           | Switch      | RW         | yes      | Activate repeat mode.                                                                                          |
| browse           | String      | RW         | no       | URI of the selected container or track, see [Browse and Search](#browse-and-search).                           |
| browse-title     | String      | R          | no       | Title of the selected container or track.                                                                      |
| browse-action    | String      | W          | no       | `PLAY`, `ADD` or `PLAY_NEXT` the selected container or track.                                                  |
| search           | String      | W          | no       | Text to search in all music services.                                                                          |
| system-command   | String      | RW         | yes      | Sends a system command to shutdown or reboot the Volumio device. Use "shutdown" or "reboot" as string command. |
| stop-command     | String      | RW         | yes      | Sends a Stop command to stop the player. Use "stop" as string command. Prefer `stop`.                          |

The options of `play-playlist` and `play-radiostream` are updated every 10 minutes while the channel is linked.

## Browse and Search

The music library is available through the options of the channel `browse`.
Selecting a container, such as an artist, an album or a playlist, replaces the options with the entries of that container.
The option `..` goes up a level.
Selecting a track keeps the options, so another track can be selected.
You can also send the URI of any container directly, `/` is the top level.

The channel `search` replaces the options with the search results, and `..` returns to the container you came from.

Selecting something doesn't play it, unless you set the parameter `playOnSelect` of the channel `browse`: then a track or radio station is played immediately.
Use the channel `browse-action` for anything else, it does nothing if browsing failed or if no search result is selected yet:

- `PLAY`: replace the queue with the selected container and play it, or with all tracks in the list and start at the selected track
- `ADD`: add it at the end of the queue
- `PLAY_NEXT`: add it after the current track

A radio station or a track in a search result is played alone.

The commands are executed one after the other, so a rule doesn't have to wait for the result of browsing:

```java
Volumio_Browse.sendCommand("playlists/Dinner")
Volumio_BrowseAction.sendCommand("PLAY")
```

### Channel Configuration

The channel `browse` has one parameter:

| Parameter name | Type    | Description                                              | Default | Required | Advanced |
|----------------|---------|----------------------------------------------------------|---------|----------|----------|
| playOnSelect   | boolean | Play a track or radio station as soon as it is selected. | false   | no       | no       |

```java
Thing volumio:player:VolumioLivingRoom "Volumio" @ "Living Room" [hostname="volumio.local", protocol="http"] {
    Channels:
        Type browse : browse [playOnSelect=true]
}
```

With `playOnSelect`, selecting a track or radio station does the same as selecting it and sending `PLAY` to the channel `browse-action`.
Containers, such as an album or a playlist, are still only opened, so use `browse-action` to play them or to add them to the queue.
`ADD` and `PLAY_NEXT` are then only useful for containers, because a single track has already replaced the queue when it is selected.
Leave the parameter off if you want to add single tracks to the queue.

## Play a URI

The channel `play-uri` plays a stream, or anything in the music library with the URI used by the channel `browse`:

- `http://streams.example.com/radio.mp3`: a stream
- `music-library/USB/Album/01 Track.mp3`: a file or a folder
- `albums://Artist/Album` and `artists://Artist`: an album or an artist
- `playlists/Dinner`: a playlist
- `favourites`: the favourites

Entries of other music services can only be played if they are listed by the channel `browse`, because Volumio needs to know the service.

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
String  Volumio_Browse              "Browse [%s]"                                {channel="volumio:player:VolumioLivingRoom:browse"}
String  Volumio_BrowseAction        "Browse Action"                              {channel="volumio:player:VolumioLivingRoom:browse-action"}
String  Volumio_Search              "Search"                                     {channel="volumio:player:VolumioLivingRoom:search"}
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
