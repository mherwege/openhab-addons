/*
 * Copyright (c) 2010-2026 Contributors to the openHAB project
 *
 * See the NOTICE file(s) distributed with this work for additional
 * information.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package org.openhab.binding.volumio.internal;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.json.JSONObject;
import org.openhab.binding.volumio.internal.action.VolumioActions;
import org.openhab.binding.volumio.internal.mapping.VolumioEntry;
import org.openhab.binding.volumio.internal.mapping.VolumioEvents;
import org.openhab.binding.volumio.internal.mapping.VolumioServiceTypes;
import org.openhab.binding.volumio.internal.mapping.VolumioState;
import org.openhab.core.io.net.http.HttpUtil;
import org.openhab.core.library.types.DecimalType;
import org.openhab.core.library.types.IncreaseDecreaseType;
import org.openhab.core.library.types.NextPreviousType;
import org.openhab.core.library.types.OnOffType;
import org.openhab.core.library.types.PercentType;
import org.openhab.core.library.types.PlayPauseType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.library.types.RawType;
import org.openhab.core.library.types.RewindFastforwardType;
import org.openhab.core.library.types.StringType;
import org.openhab.core.library.unit.Units;
import org.openhab.core.thing.Channel;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.thing.binding.BaseThingHandler;
import org.openhab.core.thing.binding.ThingHandlerService;
import org.openhab.core.types.Command;
import org.openhab.core.types.RefreshType;
import org.openhab.core.types.State;
import org.openhab.core.types.StateOption;
import org.openhab.core.types.UnDefType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.socket.client.Socket;

/**
 * The {@link VolumioHandler} is responsible for handling commands, which are
 * sent to one of the channels.
 *
 * @author Patrick Sernetz - Initial Contribution
 * @author Chris Wohlbrecht - Adaption for openHAB 3
 * @author Michael Loercher - Adaption for openHAB 3
 */
@NonNullByDefault
public class VolumioHandler extends BaseThingHandler {

    /** Limits on the download of the cover */
    private static final long MAX_ALBUM_ART_BYTES = 8 * 1024 * 1024;
    private static final int ALBUM_ART_TIMEOUT_MS = 10_000;

    private final Logger logger = LoggerFactory.getLogger(VolumioHandler.class);

    /**
     * Guards all state below, and is held while updating the channels: events of Volumio, commands and the framework
     * all use their own threads, and an update must not overtake a newer one.
     */
    private final Object lock = new Object();

    /** The current connection, null when disposed. Events from any other connection are ignored. */
    private volatile @Nullable VolumioService volumio;

    /** The last state received */
    private @Nullable VolumioState state;

    /** The state last sent to each channel */
    private final Map<String, State> channelStates = new HashMap<>();

    /** Updates the position in the track while playing, null when not playing */
    private @Nullable ScheduledFuture<?> positionJob;

    /** The URL of Volumio, for relative cover URLs */
    private String baseUrl = "";

    /** The URL of the cover that was last looked up, null if there was no lookup */
    private @Nullable String albumArtUrl;

    /**
     * Identifies the last lookup of a cover, so the late result of an earlier one is discarded, even if it is for the
     * same URL. Changes with every lookup and on dispose, never goes back to an earlier value.
     */
    private long albumArtLookup;

    private final VolumioDynamicStateDescriptionProvider stateDescriptionProvider;

    /** How often to get the playlists and radio stations, Volumio doesn't report changes */
    private static final int OPTIONS_REFRESH_MINUTES = 10;

    /** Gets the playlists and radio stations, null when not connected */
    private @Nullable ScheduledFuture<?> optionsJob;

    /** The radio stations to select from by their URI */
    private Map<String, VolumioEntry> radioStations = Map.of();

    /** The position in the music library */
    private VolumioBrowser browser = new VolumioBrowser();

    /**
     * The commands on the music library still to be executed. These are done one after the other, so a rule can play
     * the result of browsing without waiting for it.
     */
    private final Deque<Runnable> browseJobs = new ArrayDeque<>();
    private boolean isBrowsing;

    public VolumioHandler(Thing thing, VolumioDynamicStateDescriptionProvider stateDescriptionProvider) {
        super(thing);
        this.stateDescriptionProvider = stateDescriptionProvider;
    }

    @Override
    public void handleCommand(ChannelUID channelUID, Command command) {
        if (command instanceof RefreshType) {
            refreshChannel(channelUID.getId());
            return;
        }

        VolumioService volumioLocal = volumio;

        if (volumioLocal == null) {
            if (ThingStatus.ONLINE.equals(getThing().getStatus())) {
                updateStatus(ThingStatusDetail.COMMUNICATION_ERROR,
                        "Volumio service was not yet initialized, cannot handle command.");
            }
            return;
        }

        // the item may have taken over the command already, so always confirm or correct it with the next state
        synchronized (lock) {
            channelStates.remove(channelUID.getId());
        }

        try {
            switch (channelUID.getId()) {
                case VolumioBindingConstants.CHANNEL_PLAYER:
                    handlePlaybackCommands(command);
                    break;
                case VolumioBindingConstants.CHANNEL_VOLUME:
                    handleVolumeCommand(command);
                    break;

                case VolumioBindingConstants.CHANNEL_ARTIST:
                case VolumioBindingConstants.CHANNEL_ALBUM:
                case VolumioBindingConstants.CHANNEL_ALBUM_ART:
                case VolumioBindingConstants.CHANNEL_ALBUM_ART_URL:
                case VolumioBindingConstants.CHANNEL_TRACK_TYPE:
                case VolumioBindingConstants.CHANNEL_TRACK_URI:
                case VolumioBindingConstants.CHANNEL_TRACK_SERVICE:
                case VolumioBindingConstants.CHANNEL_TRACK_DURATION:
                case VolumioBindingConstants.CHANNEL_SAMPLE_RATE:
                case VolumioBindingConstants.CHANNEL_BIT_DEPTH:
                case VolumioBindingConstants.CHANNEL_TITLE:
                    break;

                case VolumioBindingConstants.CHANNEL_PLAY_RADIO_STREAM:
                    if (command instanceof StringType) {
                        final String uri = command.toFullString();
                        final VolumioEntry station;
                        synchronized (lock) {
                            station = radioStations.get(uri);
                        }
                        if (station != null) {
                            play(volumioLocal, station);
                        } else {
                            volumioLocal.replacePlay(uri, "Radio", VolumioServiceTypes.WEBRADIO);
                        }
                    }

                    break;

                case VolumioBindingConstants.CHANNEL_PLAY_URI:
                    if (command instanceof StringType && !command.toString().isBlank()) {
                        playUri(volumioLocal, command.toString());
                    }

                    break;

                case VolumioBindingConstants.CHANNEL_PLAY_FILE:
                    if (command instanceof StringType) {
                        final String uri = command.toFullString();
                        volumioLocal.replacePlay(uri, "", VolumioServiceTypes.MPD);
                    }

                    break;

                case VolumioBindingConstants.CHANNEL_PLAY_PLAYLIST:
                    if (command instanceof StringType) {
                        final String playlistName = command.toFullString();
                        volumioLocal.playPlaylist(playlistName);
                    }

                    break;
                case VolumioBindingConstants.CHANNEL_CLEAR_QUEUE:
                    if ((command instanceof OnOffType) && (command == OnOffType.ON)) {
                        volumioLocal.clearQueue();
                        // Make it feel like a toggle button ...
                        updateState(channelUID, OnOffType.OFF);
                    }
                    break;
                case VolumioBindingConstants.CHANNEL_PLAY_RANDOM:
                    if (command instanceof OnOffType) {
                        boolean enableRandom = command == OnOffType.ON;
                        volumioLocal.setRandom(enableRandom);
                    }
                    break;
                case VolumioBindingConstants.CHANNEL_PLAY_REPEAT:
                    if (command instanceof OnOffType) {
                        boolean enableRepeat = command == OnOffType.ON;
                        volumioLocal.setRepeat(enableRepeat);
                    }
                    break;
                case VolumioBindingConstants.CHANNEL_SYSTEM_COMMAND:
                    if (command instanceof StringType) {
                        sendSystemCommand(command);
                    }
                    break;
                case VolumioBindingConstants.CHANNEL_STOP_COMMAND:
                    if (command instanceof StringType) {
                        handleStopCommand(command);
                    }
                    break;
                case VolumioBindingConstants.CHANNEL_STOP:
                    if (command == OnOffType.ON) {
                        volumioLocal.stop();
                    }
                    break;
                case VolumioBindingConstants.CHANNEL_MUTE:
                    if (command instanceof OnOffType) {
                        volumioLocal.setMute(command == OnOffType.ON);
                    }
                    break;
                case VolumioBindingConstants.CHANNEL_TRACK_POSITION:
                case VolumioBindingConstants.CHANNEL_TRACK_PROGRESS:
                    handleSeekCommand(volumioLocal, command);
                    break;
                case VolumioBindingConstants.CHANNEL_BROWSE:
                    if (command instanceof StringType && !command.toString().isBlank()) {
                        addBrowseJob(() -> browse(volumioLocal, command.toString()));
                    }
                    break;
                case VolumioBindingConstants.CHANNEL_SEARCH:
                    if (command instanceof StringType && !command.toString().isBlank()) {
                        addBrowseJob(() -> search(volumioLocal, command.toString()));
                    }
                    break;
                case VolumioBindingConstants.CHANNEL_BROWSE_ACTION:
                    addBrowseJob(() -> executeBrowseAction(volumioLocal, command.toString()));
                    break;
                case VolumioBindingConstants.CHANNEL_BROWSE_TITLE:
                    break;
                default:
                    logger.error("Unknown channel: {}", channelUID.getId());
            }
        } catch (Exception e) {
            updateStatus(ThingStatusDetail.COMMUNICATION_ERROR, e.getMessage());
        }
    }

    /**
     * Removes an entry from the queue
     *
     * @param index the index of the entry in the queue, starting from 0
     */
    public void removeFromQueue(int index) {
        VolumioService volumioLocal = getConnectedService();
        if (volumioLocal != null) {
            volumioLocal.removeFromQueue(index);
        }
    }

    /**
     * Saves the queue to a new or existing playlist
     *
     * @param playlistName the name of the playlist
     */
    public void saveQueueToPlaylist(String playlistName) {
        VolumioService volumioLocal = getConnectedService();
        if (volumioLocal != null) {
            volumioLocal.saveQueueToPlaylist(playlistName);
            updateOptionsLater(volumioLocal);
        }
    }

    /**
     * Deletes a playlist
     *
     * @param playlistName the name of the playlist
     */
    public void deletePlaylist(String playlistName) {
        VolumioService volumioLocal = getConnectedService();
        if (volumioLocal != null) {
            volumioLocal.deletePlaylist(playlistName);
            updateOptionsLater(volumioLocal);
        }
    }

    /**
     * Plays an entry of the queue
     *
     * @param index the index of the entry in the queue, starting from 0
     */
    public void playFromQueue(int index) {
        VolumioService volumioLocal = getConnectedService();
        if (volumioLocal != null) {
            volumioLocal.play(index);
        }
    }

    /**
     * Moves an entry of the queue
     *
     * @param from the index of the entry in the queue, starting from 0
     * @param to the new index of the entry
     */
    public void moveInQueue(int from, int to) {
        VolumioService volumioLocal = getConnectedService();
        if (volumioLocal != null) {
            volumioLocal.moveInQueue(from, to);
        }
    }

    /**
     * Adds a track, album or stream at the end of the queue
     *
     * @param uri the URI of the track, album or stream
     * @param title the title of the entry
     * @param service the service of the URI, e.g. mpd, webradio or spop
     */
    public void addToQueue(String uri, String title, String service) {
        VolumioService volumioLocal = getConnectedService();
        if (volumioLocal != null) {
            volumioLocal.addToQueue(uri, title, service);
        }
    }

    /**
     * Adds a track, album or stream to the queue after the current track
     *
     * @param uri the URI of the track, album or stream
     * @param title the title of the entry
     * @param service the service of the URI, e.g. mpd, webradio or spop
     */
    public void playNext(String uri, String title, String service) {
        VolumioService volumioLocal = getConnectedService();
        if (volumioLocal != null) {
            volumioLocal.playNext(uri, title, service);
        }
    }

    /**
     * Adds all tracks of a playlist at the end of the queue
     *
     * @param name the name of the playlist
     */
    public void addPlaylistToQueue(String name) {
        VolumioService volumioLocal = getConnectedService();
        if (volumioLocal != null) {
            volumioLocal.addPlaylistToQueue(name);
        }
    }

    /**
     * Creates an empty playlist
     *
     * @param name the name of the playlist
     */
    public void createPlaylist(String name) {
        VolumioService volumioLocal = getConnectedService();
        if (volumioLocal != null) {
            volumioLocal.createPlaylist(name);
            updateOptionsLater(volumioLocal);
        }
    }

    /**
     * Adds a track, album or stream to a playlist
     *
     * @param name the name of the playlist
     * @param uri the URI of the track, album or stream
     * @param service the service of the URI, e.g. mpd, webradio or spop
     */
    public void addToPlaylist(String name, String uri, String service) {
        VolumioService volumioLocal = getConnectedService();
        if (volumioLocal != null) {
            volumioLocal.addToPlaylist(name, uri, service);
        }
    }

    /**
     * Removes a track or stream from a playlist
     *
     * @param name the name of the playlist
     * @param uri the URI of the track, album or stream
     * @param service the service of the URI, e.g. mpd, webradio or spop
     */
    public void removeFromPlaylist(String name, String uri, String service) {
        VolumioService volumioLocal = getConnectedService();
        if (volumioLocal != null) {
            volumioLocal.removeFromPlaylist(name, uri, service);
        }
    }

    /**
     * Adds a track or stream to the favourites
     *
     * @param uri the URI of the track, album or stream
     * @param title the title of the entry
     * @param service the service of the URI, e.g. mpd, webradio or spop
     */
    public void addToFavourites(String uri, String title, String service) {
        VolumioService volumioLocal = getConnectedService();
        if (volumioLocal != null) {
            volumioLocal.addToFavourites(uri, title, service);
        }
    }

    /**
     * Removes a track or stream from the favourites
     *
     * @param uri the URI of the track, album or stream
     * @param service the service of the URI, e.g. mpd, webradio or spop
     */
    public void removeFromFavourites(String uri, String service) {
        VolumioService volumioLocal = getConnectedService();
        if (volumioLocal != null) {
            volumioLocal.removeFromFavourites(uri, service);
        }
    }

    private @Nullable VolumioService getConnectedService() {
        VolumioService volumioLocal = volumio;
        if (volumioLocal == null || !volumioLocal.isConnected()) {
            logger.warn("Not connected to Volumio, the action is ignored");
            return null;
        }
        return volumioLocal;
    }

    @Override
    public Collection<Class<? extends ThingHandlerService>> getServices() {
        return List.of(VolumioActions.class);
    }

    private void sendSystemCommand(Command command) {
        VolumioService volumioLocal = volumio;

        if (volumioLocal == null) {
            if (ThingStatus.ONLINE.equals(getThing().getStatus())) {
                updateStatus(ThingStatusDetail.COMMUNICATION_ERROR,
                        "Volumio service was not yet initialized, cannot handle send system command.");
            }
            return;
        }

        if (command instanceof StringType) {
            volumioLocal.sendSystemCommand(command.toString());
            updateState(VolumioBindingConstants.CHANNEL_SYSTEM_COMMAND, UnDefType.UNDEF);
        }
    }

    /**
     * Set all channel of thing to UNDEF during connection.
     */
    private void clearChannels() {
        for (Channel channel : getThing().getChannels()) {
            updateState(channel.getUID(), UnDefType.UNDEF);
        }
    }

    private void handleVolumeCommand(Command command) {
        VolumioService volumioLocal = volumio;

        if (volumioLocal == null) {
            if (ThingStatus.ONLINE.equals(getThing().getStatus())) {
                updateStatus(ThingStatusDetail.COMMUNICATION_ERROR,
                        "Volumio service was not yet initialized, cannot handle volume command.");
            }
            return;
        }

        if (command instanceof PercentType commandAsPercentType) {
            volumioLocal.setVolume(commandAsPercentType);
        } else if (command instanceof IncreaseDecreaseType) {
            volumioLocal.stepVolume(command == IncreaseDecreaseType.INCREASE);
        } else {
            logger.error("Command is not handled");
        }
    }

    private void handleStopCommand(Command command) {
        VolumioService volumioLocal = volumio;

        if (volumioLocal == null) {
            if (ThingStatus.ONLINE.equals(getThing().getStatus())) {
                updateStatus(ThingStatusDetail.COMMUNICATION_ERROR,
                        "Volumio service was not yet initialized, cannot handle stop command.");
            }
            return;
        }

        if (command instanceof StringType) {
            volumioLocal.stop();
            updateState(VolumioBindingConstants.CHANNEL_STOP_COMMAND, UnDefType.UNDEF);
        }
    }

    /**
     * Go to a position in the track, either a percentage of the track or a time
     */
    private void handleSeekCommand(VolumioService service, Command command) {
        synchronized (lock) {
            VolumioState currentState = state;
            if (currentState == null) {
                return;
            }
            int duration = currentState.duration();
            Integer seconds = duration > 0 ? toSeconds(command, duration) : null;
            if (seconds == null) {
                logger.debug("Cannot go to position {} in a track of {} s", command, duration);
            } else {
                // don't let the timer go on from the old position until Volumio confirms the new one
                currentState = currentState.withPosition(Math.max(0, Math.min(duration, seconds)), System.nanoTime());
                state = currentState;
                service.seek((int) TimeUnit.MILLISECONDS.toSeconds(currentState.position()));
            }
            updateChannels(currentState.getPositionStates(System.nanoTime()));
        }
    }

    private static @Nullable Integer toSeconds(Command command, int duration) {
        if (command instanceof PercentType percent) {
            return Math.round(percent.floatValue() * duration / 100);
        } else if (command instanceof QuantityType<?> quantity) {
            QuantityType<?> time = quantity.toUnit(Units.SECOND);
            return time == null ? null : time.intValue();
        } else if (command instanceof DecimalType number) {
            return number.intValue();
        }
        return null;
    }

    private void handlePlaybackCommands(Command command) {
        VolumioService volumioLocal = volumio;

        if (volumioLocal == null) {
            if (ThingStatus.ONLINE.equals(getThing().getStatus())) {
                updateStatus(ThingStatusDetail.COMMUNICATION_ERROR,
                        "Volumio service was not yet initialized, cannot handle playback command.");
            }
            return;
        }
        if (command instanceof PlayPauseType playPauseCmd) {
            switch (playPauseCmd) {
                case PLAY:
                    volumioLocal.play();
                    break;
                case PAUSE:
                    volumioLocal.pause();
                    break;
            }
        } else if (command instanceof NextPreviousType nextPreviousType) {
            switch (nextPreviousType) {
                case PREVIOUS:
                    volumioLocal.previous();
                    break;
                case NEXT:
                    volumioLocal.next();
                    break;
            }
        } else if (command instanceof RewindFastforwardType fastForwardType) {
            switch (fastForwardType) {
                case FASTFORWARD:
                case REWIND:
                    logger.warn("Not implemented yet");
                    break;
            }
        } else {
            logger.error("Command is not handled: {}", command);
        }
    }

    /**
     * Bind default listeners to volumio session.
     * - EVENT_CONNECT - Connection to volumio was established
     * - EVENT_DISCONNECT - Connection was disconnected
     * - PUSH.STATE -
     */
    private void bindDefaultListener(VolumioService service) {
        service.on(Socket.EVENT_CONNECT, arg -> onConnect(service));
        service.on(Socket.EVENT_DISCONNECT, arg -> onDisconnect(service));
        service.on(VolumioEvents.PUSH_STATE, data -> onPushState(service, data));
    }

    /**
     * Read the configuration and connect to volumio device. The Volumio impl. is
     * async so it should not block the process in any way.
     */
    @Override
    public void initialize() {
        String hostname = (String) getThing().getConfiguration().get(VolumioBindingConstants.CONFIG_PROPERTY_HOSTNAME);
        int port = ((BigDecimal) getThing().getConfiguration().get(VolumioBindingConstants.CONFIG_PROPERTY_PORT))
                .intValueExact();
        String protocol = (String) getThing().getConfiguration().get(VolumioBindingConstants.CONFIG_PROPERTY_PROTOCOL);
        int timeout = ((BigDecimal) getThing().getConfiguration().get(VolumioBindingConstants.CONFIG_PROPERTY_TIMEOUT))
                .intValueExact();

        if (hostname == null) {
            updateStatus(ThingStatusDetail.CONFIGURATION_ERROR, "Configuration incomplete, missing hostname");
        } else if (protocol == null) {
            updateStatus(ThingStatusDetail.CONFIGURATION_ERROR, "Configuration incomplete, missing protocol");
        } else {
            logger.debug("Trying to connect to Volumio on {}://{}:{}", protocol, hostname, port);
            try {
                VolumioService volumioLocal = new VolumioService(protocol, hostname, port, timeout);
                synchronized (lock) {
                    volumio = volumioLocal;
                    baseUrl = "%s://%s:%d".formatted(protocol, hostname, port);
                    state = null;
                    channelStates.clear();
                    resetAlbumArt();
                    browser = new VolumioBrowser();
                    clearChannels();
                    updateStatus(ThingStatus.OFFLINE);
                }
                bindDefaultListener(volumioLocal);
                volumioLocal.connect();
            } catch (Exception e) {
                updateStatus(ThingStatusDetail.COMMUNICATION_ERROR, e.getMessage());
            }
        }
    }

    @Override
    public void dispose() {
        VolumioService volumioLocal;
        synchronized (lock) {
            volumioLocal = volumio;
            volumio = null;
            updatePositionJob(false);
            updateOptionsJob(null);
            resetAlbumArt();
            browseJobs.clear();
        }
        if (volumioLocal != null) {
            volumioLocal.close();
        }
    }

    private void onConnect(VolumioService service) {
        scheduler.execute(() -> goOnline(service));
        service.getState();
    }

    private void goOnline(VolumioService service) {
        String uuid = "";
        try {
            uuid = service.getUuid();
        } catch (IOException e) {
            logger.debug("Could not get the UUID: {}", e.getMessage());
        }
        synchronized (lock) {
            if (!service.equals(volumio) || !service.isConnected()) {
                return;
            }
            // before going online, that is when the inbox ignores the entry with the same UUID
            if (!uuid.isEmpty()) {
                updateProperty(VolumioBindingConstants.PROPERTY_UUID, uuid);
            }
            updateStatus(ThingStatus.ONLINE);
            if (isLinked(VolumioBindingConstants.CHANNEL_BROWSE)) {
                refreshBrowser(service);
            }
            updateOptionsJob(service);
        }
    }

    private void onDisconnect(VolumioService service) {
        synchronized (lock) {
            if (service.equals(volumio)) {
                updatePositionJob(false);
                updateOptionsJob(null);
                updateStatus(ThingStatusDetail.COMMUNICATION_ERROR);
            }
        }
    }

    private void onPushState(VolumioService service, Object... data) {
        if (data.length == 0 || !(data[0] instanceof JSONObject json)) {
            logger.debug("Received a state without data");
            return;
        }
        logger.debug("{}", json);
        long now = System.nanoTime();
        synchronized (lock) {
            if (service.equals(volumio)) {
                VolumioState newState = VolumioState.from(json, baseUrl, now);
                state = newState;
                // this includes the URL of the cover, it doesn't wait for the download
                updateChannels(newState.getChannelStates());
                updateAlbumArt(newState.albumArtUrl());
                updateChannels(newState.getPositionStates(now));
                updatePositionJob(newState.isPlaying());
            }
        }
    }

    /**
     * Forgets the current cover and discards any download still running. Only call this while holding the lock.
     */
    private void resetAlbumArt() {
        albumArtUrl = null;
        albumArtLookup++;
        channelStates.remove(VolumioBindingConstants.CHANNEL_ALBUM_ART);
    }

    /**
     * Updates the cover if it has another URL. Only call this while holding the lock.
     *
     * @param url the URL, empty if there is no cover
     */
    private void updateAlbumArt(String url) {
        if (!isLinked(VolumioBindingConstants.CHANNEL_ALBUM_ART)) {
            // linking the channel does a refresh
            resetAlbumArt();
            return;
        }
        if (url.equals(albumArtUrl)) {
            return;
        }
        albumArtUrl = url;
        long lookup = ++albumArtLookup;
        if (url.isEmpty()) {
            updateChannels(Map.of(VolumioBindingConstants.CHANNEL_ALBUM_ART, UnDefType.UNDEF));
        } else {
            scheduler.execute(() -> downloadAlbumArt(lookup, url));
        }
    }

    private void downloadAlbumArt(long lookup, String url) {
        // not while holding the lock, this can take long
        RawType image = HttpUtil.downloadImage(url, true, MAX_ALBUM_ART_BYTES, ALBUM_ART_TIMEOUT_MS);
        if (image == null) {
            logger.debug("Could not download the cover from {}", url);
        }
        synchronized (lock) {
            if (lookup == albumArtLookup) {
                updateChannels(
                        Map.of(VolumioBindingConstants.CHANNEL_ALBUM_ART, image == null ? UnDefType.UNDEF : image));
            }
        }
    }

    /**
     * Updates the channels for the music library, and gets the top level the first time. Only call this while holding
     * the lock.
     */
    private void refreshBrowser(VolumioService service) {
        if (browser.isLoaded()) {
            updateBrowseChannels();
        } else {
            addBrowseJob(() -> {
                synchronized (lock) {
                    if (browser.isLoaded()) {
                        updateBrowseChannels();
                        return;
                    }
                }
                browse(service, VolumioEntry.ROOT.uri());
            });
        }
    }

    /**
     * Starts or stops getting the playlists and radio stations. Only call this while holding the lock.
     *
     * @param service the connection, null to stop
     */
    private void updateOptionsJob(@Nullable VolumioService service) {
        ScheduledFuture<?> job = optionsJob;
        if (job != null) {
            job.cancel(false);
        }
        optionsJob = service == null ? null
                : scheduler.scheduleWithFixedDelay(() -> addBrowseJob(() -> updateOptions(service)), 0,
                        OPTIONS_REFRESH_MINUTES, TimeUnit.MINUTES);
    }

    /**
     * Updates the options after a change to the playlists, when Volumio had the time to make that change
     */
    private void updateOptionsLater(VolumioService service) {
        scheduler.schedule(() -> addBrowseJob(() -> updateOptions(service)), 2, TimeUnit.SECONDS);
    }

    private void updateOptions(VolumioService service) {
        if (!service.equals(volumio)) {
            return;
        }
        if (isLinked(VolumioBindingConstants.CHANNEL_PLAY_PLAYLIST)) {
            List<VolumioEntry> playlists = getEntries(service, "playlists");
            if (playlists != null) {
                List<StateOption> options = new ArrayList<>();
                options.add(new StateOption("favourites", "Favourites"));
                playlists.stream().filter(VolumioEntry::isPlaylist)
                        .forEach(entry -> options.add(new StateOption(entry.getPlaylistName(), entry.title())));
                setOptions(service, VolumioBindingConstants.CHANNEL_PLAY_PLAYLIST, options);
            }
        }
        if (isLinked(VolumioBindingConstants.CHANNEL_PLAY_RADIO_STREAM)) {
            Map<String, VolumioEntry> stations = new LinkedHashMap<>();
            for (String uri : List.of("radio/favourites", "radio/myWebRadio")) {
                List<VolumioEntry> entries = getEntries(service, uri);
                if (entries == null) {
                    return;
                }
                entries.stream().filter(entry -> !entry.isContainer())
                        .forEach(entry -> stations.putIfAbsent(entry.uri(), entry));
            }
            synchronized (lock) {
                if (service.equals(volumio)) {
                    radioStations = stations;
                }
            }
            setOptions(service, VolumioBindingConstants.CHANNEL_PLAY_RADIO_STREAM,
                    stations.values().stream().map(entry -> new StateOption(entry.uri(), entry.title())).toList());
        }
    }

    private @Nullable List<VolumioEntry> getEntries(VolumioService service, String uri) {
        try {
            return VolumioEntry.listFrom(service.browse(uri));
        } catch (IOException e) {
            logger.debug("Could not get the options from {}: {}", uri, e.getMessage());
            return null;
        }
    }

    private void setOptions(VolumioService service, String channelId, List<StateOption> options) {
        synchronized (lock) {
            if (service.equals(volumio)) {
                stateDescriptionProvider.setStateOptions(new ChannelUID(getThing().getUID(), channelId), options);
            }
        }
    }

    private void addBrowseJob(Runnable job) {
        synchronized (lock) {
            browseJobs.add(job);
            if (!isBrowsing) {
                isBrowsing = true;
                scheduler.execute(this::runBrowseJobs);
            }
        }
    }

    private void runBrowseJobs() {
        while (true) {
            Runnable job;
            synchronized (lock) {
                if (browseJobs.isEmpty()) {
                    isBrowsing = false;
                    return;
                }
                job = browseJobs.remove();
            }
            try {
                job.run();
            } catch (RuntimeException e) {
                logger.warn("Unexpected error while browsing: {}", e.getMessage(), e);
            }
        }
    }

    private void browse(VolumioService service, String target) {
        VolumioEntry entry;
        synchronized (lock) {
            if (!service.equals(volumio)) {
                return;
            }
            entry = browser.find(target);
            if (!entry.isContainer()) {
                browser.selectTrack(entry);
                updateBrowseChannels();
            }
        }
        if (!entry.isContainer()) {
            if (isPlayOnSelect()) {
                executeBrowseAction(service, VolumioBindingConstants.BROWSE_ACTION_PLAY);
            }
            return;
        }
        // not while holding the lock, this can take long
        JSONObject result = null;
        try {
            result = service.browse(entry.uri());
        } catch (IOException e) {
            logger.warn("Could not browse {}: {}", entry.uri(), e.getMessage());
        }
        synchronized (lock) {
            if (service.equals(volumio)) {
                if (result != null) {
                    browser.open(entry, result);
                } else {
                    browser.setFailed();
                }
                updateBrowseChannels();
            }
        }
    }

    private boolean isPlayOnSelect() {
        Channel channel = getThing().getChannel(VolumioBindingConstants.CHANNEL_BROWSE);
        if (channel == null) {
            return false;
        }
        Object value = channel.getConfiguration().get(VolumioBindingConstants.CONFIG_BROWSE_PLAY_ON_SELECT);
        return Boolean.TRUE.equals(value);
    }

    private void search(VolumioService service, String query) {
        JSONObject result;
        try {
            result = service.search(query);
        } catch (IOException e) {
            logger.warn("Could not search {}: {}", query, e.getMessage());
            synchronized (lock) {
                if (service.equals(volumio)) {
                    browser.setFailed();
                }
            }
            return;
        }
        synchronized (lock) {
            if (service.equals(volumio)) {
                browser.showSearchResult(result);
                updateBrowseChannels();
            }
        }
    }

    private void executeBrowseAction(VolumioService service, String action) {
        VolumioEntry entry = null;
        List<VolumioEntry> tracks;
        synchronized (lock) {
            entry = browser.getPlayable();
            tracks = browser.getTracks();
            if (!service.equals(volumio) || entry == null) {
                logger.debug("Nothing selected for {}", action);
                return;
            }
        }
        try {
            switch (action) {
                case VolumioBindingConstants.BROWSE_ACTION_PLAY -> {
                    int index = tracks.indexOf(entry);
                    if (index >= 0) {
                        service.playList(tracks, index);
                    } else {
                        play(service, entry);
                    }
                }
                case VolumioBindingConstants.BROWSE_ACTION_ADD -> service.addToQueue(getQueueEntries(service, entry));
                case VolumioBindingConstants.BROWSE_ACTION_PLAY_NEXT ->
                    service.playNext(getQueueEntries(service, entry));
                default -> logger.warn("Unknown browse action {}", action);
            }
        } catch (IOException e) {
            logger.warn("Could not get the tracks of {}: {}", entry.uri(), e.getMessage());
        }
    }

    /**
     * Plays a stream or anything in the music library. The library also needs the service, but that is only known for
     * the entries received. Volumio uses its default service for the others.
     */
    private void playUri(VolumioService service, String uri) {
        VolumioEntry entry;
        synchronized (lock) {
            entry = browser.getKnown(uri);
            if (entry == null) {
                entry = radioStations.get(uri);
            }
        }
        if (entry != null) {
            play(service, entry);
        } else if (VolumioEntry.isStream(uri)) {
            service.replacePlay(uri, "URI", VolumioServiceTypes.WEBRADIO);
        } else {
            play(service, VolumioEntry.from(uri));
        }
    }

    private void play(VolumioService service, VolumioEntry entry) {
        if (entry.isPlaylist()) {
            service.playPlaylist(entry.getPlaylistName());
        } else {
            service.replaceAndPlay(entry);
        }
    }

    /**
     * Gets what to add to the queue for an entry. Volumio finds the tracks of an album or artist itself, but not those
     * of a playlist. This can wait for the result.
     */
    private List<VolumioEntry> getQueueEntries(VolumioService service, VolumioEntry entry) throws IOException {
        return entry.isPlaylist() ? VolumioEntry.listFrom(service.browse(entry.uri())) : List.of(entry);
    }

    /**
     * Updates the options, URI and title for the music library. Only call this while holding the lock.
     */
    private void updateBrowseChannels() {
        stateDescriptionProvider.setStateOptions(
                new ChannelUID(getThing().getUID(), VolumioBindingConstants.CHANNEL_BROWSE), browser.getOptions());
        VolumioEntry selected = browser.getSelected();
        updateChannels(Map.of( //
                VolumioBindingConstants.CHANNEL_BROWSE, new StringType(selected.uri()), //
                VolumioBindingConstants.CHANNEL_BROWSE_TITLE, new StringType(selected.title())));
    }

    /**
     * Starts or stops the updates of the position in the track. Only call this while holding the lock.
     *
     * @param isPlaying true if the position is changing
     */
    private void updatePositionJob(boolean isPlaying) {
        ScheduledFuture<?> job = positionJob;
        if (isPlaying && job == null) {
            positionJob = scheduler.scheduleWithFixedDelay(this::updatePosition, 1, 1, TimeUnit.SECONDS);
        } else if (!isPlaying && job != null) {
            job.cancel(false);
            positionJob = null;
        }
    }

    private void updatePosition() {
        synchronized (lock) {
            VolumioState currentState = state;
            // the job may have been waiting for the lock while it was cancelled
            if (currentState != null && positionJob != null) {
                updateChannels(currentState.getPositionStates(System.nanoTime()));
            }
        }
    }

    /**
     * Sends the last known state to a channel again
     *
     * @param channelId the channel
     */
    private void refreshChannel(String channelId) {
        synchronized (lock) {
            if (VolumioBindingConstants.CHANNEL_BROWSE.equals(channelId)
                    || VolumioBindingConstants.CHANNEL_BROWSE_TITLE.equals(channelId)) {
                VolumioService service = volumio;
                channelStates.remove(channelId);
                if (service != null && service.isConnected()) {
                    refreshBrowser(service);
                }
                return;
            }
            if (VolumioBindingConstants.CHANNEL_PLAY_PLAYLIST.equals(channelId)
                    || VolumioBindingConstants.CHANNEL_PLAY_RADIO_STREAM.equals(channelId)) {
                VolumioService service = volumio;
                if (service != null && service.isConnected()) {
                    addBrowseJob(() -> updateOptions(service));
                }
                return;
            }
            VolumioState currentState = state;
            if (currentState != null) {
                if (VolumioBindingConstants.CHANNEL_ALBUM_ART.equals(channelId)) {
                    resetAlbumArt();
                    updateAlbumArt(currentState.albumArtUrl());
                    return;
                }
                channelStates.remove(channelId);
                Map<String, State> states = new HashMap<>(currentState.getChannelStates());
                states.putAll(currentState.getPositionStates(System.nanoTime()));
                states.keySet().retainAll(Set.of(channelId));
                updateChannels(states);
            }
        }
    }

    /**
     * Updates the channels that have changed. Only call this while holding the lock.
     *
     * @param newStates the states by channel id
     */
    private void updateChannels(Map<String, State> newStates) {
        newStates.forEach((channelId, newState) -> {
            if (!newState.equals(channelStates.put(channelId, newState))) {
                updateState(channelId, newState);
            }
        });
    }
}
