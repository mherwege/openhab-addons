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
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.openhab.binding.volumio.internal.mapping.VolumioCommands;
import org.openhab.binding.volumio.internal.mapping.VolumioEntry;
import org.openhab.core.io.net.http.HttpUtil;
import org.openhab.core.library.types.PercentType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.socket.client.IO;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/**
 * @author Patrick Sernetz - Initial Contribution
 * @author Chris Wohlbrecht - Adaption for openHAB 3
 * @author Michael Loercher - Adaption for openHAB 3
 */
@NonNullByDefault
public class VolumioService {

    private final Logger logger = LoggerFactory.getLogger(VolumioService.class);

    /** Browsing online services can be slow */
    private static final int REST_TIMEOUT_MS = 15_000;

    private final Socket socket;

    private final String baseUrl;

    private volatile boolean connected;

    public VolumioService(String protocol, String hostname, int port, int timeout)
            throws URISyntaxException, UnknownHostException {
        String uriString = String.format("%s://%s:%d", protocol, hostname, port);

        URI destUri = new URI(uriString);
        baseUrl = uriString;

        IO.Options opts = new IO.Options();
        opts.reconnection = true;
        opts.reconnectionDelay = 1000 * 30;
        opts.reconnectionDelayMax = 1000 * 60;
        opts.timeout = timeout;

        // Connection to mdns endpoint is only available after fetching ip.
        InetAddress ipaddress = InetAddress.getByName(hostname);
        logger.debug("Resolving {} to IP {}", hostname, ipaddress.getHostAddress());

        socket = IO.socket(destUri, opts);

        bindDefaultEvents(hostname);
    }

    private void bindDefaultEvents(String hostname) {
        socket.on(Socket.EVENT_CONNECTING, arg0 -> logger.debug("Trying to connect to Volumio on {}", hostname));

        socket.on(Socket.EVENT_RECONNECTING, arg0 -> logger.debug("Trying to reconnect to Volumio on {}", hostname));

        socket.on(Socket.EVENT_CONNECT_ERROR, arg0 -> logger.error("Could not connect to Volumio on {}", hostname));

        socket.on(Socket.EVENT_CONNECT_TIMEOUT,
                arg0 -> logger.error("Timedout while conntecting to Volumio on {}", hostname));

        socket.on(Socket.EVENT_CONNECT, arg0 -> {
            logger.info("Connected to Volumio on {}", hostname);
            setConnected(true);

        }).on(Socket.EVENT_DISCONNECT, arg0 -> {
            logger.warn("Disconnected from Volumio on {}", hostname);
            setConnected(false);
        });
    }

    public void connect() throws InterruptedException {
        socket.connect();
    }

    /**
     * Disconnect and stop sending events. The service can't be used anymore after this.
     */
    public void close() {
        socket.off();
        socket.close();
    }

    public void on(String eventName, Emitter.Listener listener) {
        socket.on(eventName, listener);
    }

    public void once(String eventName, Emitter.Listener listener) {
        socket.once(eventName, listener);
    }

    public void getState() {
        socket.emit(VolumioCommands.GET_STATE);
    }

    public void play() {
        socket.emit(VolumioCommands.PLAY);
    }

    public void pause() {
        socket.emit(VolumioCommands.PAUSE);
    }

    public void stop() {
        socket.emit(VolumioCommands.STOP);
    }

    public void play(int index) {
        emit(VolumioCommands.PLAY, Map.of("value", index));
    }

    public void next() {
        socket.emit(VolumioCommands.NEXT);
    }

    public void previous() {
        socket.emit(VolumioCommands.PREVIOUS);
    }

    public void setVolume(PercentType level) {
        socket.emit(VolumioCommands.VOLUME, level.intValue());
    }

    /**
     * Change the volume with the step set in Volumio
     *
     * @param increase true to increase, false to decrease
     */
    public void stepVolume(boolean increase) {
        socket.emit(VolumioCommands.VOLUME, increase ? "+" : "-");
    }

    public void setMute(boolean mute) {
        socket.emit(mute ? VolumioCommands.MUTE : VolumioCommands.UNMUTE);
    }

    /**
     * Go to a position in the current track
     *
     * @param position the position in seconds
     */
    public void seek(int position) {
        socket.emit(VolumioCommands.SEEK, position);
    }

    public void shutdown() {
        socket.emit(VolumioCommands.SHUTDOWN);
    }

    public void reboot() {
        socket.emit(VolumioCommands.REBOOT);
    }

    public void playPlaylist(String playlistName) {
        JSONObject item = new JSONObject();

        try {
            item.put("name", playlistName);

            socket.emit(VolumioCommands.PLAY_PLAYLIST, item);
        } catch (JSONException e) {
            logger.error("The following error occurred {}", e.getMessage());
        }
    }

    public void clearQueue() {
        socket.emit(VolumioCommands.CLEAR_QUEUE);
    }

    public void setRandom(boolean val) {
        JSONObject item = new JSONObject();

        try {
            item.put("value", val);

            socket.emit(VolumioCommands.RANDOM, item);
        } catch (JSONException e) {
            logger.error("The following error occurred {}", e.getMessage());
        }
    }

    public void setRepeat(boolean val) {
        JSONObject item = new JSONObject();

        try {
            item.put("value", val);

            socket.emit(VolumioCommands.REPEAT, item);
        } catch (JSONException e) {
            logger.error("The following error occurred {}", e.getMessage());
        }
    }

    public void playFavorites(String favoriteName) {
        JSONObject item = new JSONObject();

        try {
            item.put("name", favoriteName);

            socket.emit(VolumioCommands.PLAY_FAVOURITES, item);
        } catch (JSONException e) {
            logger.error("The following error occurred {}", e.getMessage());
        }
    }

    /**
     * Play a radio station from volumio´s Radio Favourites identifed by
     * its index.
     */
    public void playRadioFavourite(final Integer index) {
        logger.debug("socket.emit({})", VolumioCommands.PLAY_RADIO_FAVOURITES);

        socket.once("pushPlayRadioFavourites", arg -> play(index));

        socket.emit(VolumioCommands.PLAY_RADIO_FAVOURITES);
    }

    public void playURI(String uri) {
        JSONObject item = new JSONObject();
        logger.debug("PlayURI: {}", uri);
        try {
            item.put("uri", uri);

            socket.emit(VolumioCommands.PLAY, uri);
        } catch (JSONException e) {
            logger.error("The following error occurred {}", e.getMessage());
        }
    }

    public void addPlay(String uri, String title, String serviceType) {
        JSONObject item = new JSONObject();

        try {
            item.put("uri", uri);
            item.put("title", title);
            item.put("service", serviceType);

            socket.emit(VolumioCommands.ADD_PLAY, item);
        } catch (JSONException e) {
            logger.error("The following error occurred {}", e.getMessage());
        }
    }

    public void replacePlay(String uri, String title, String serviceType) {
        JSONObject item = new JSONObject();

        try {
            item.put("uri", uri);
            item.put("title", title);
            item.put("service", serviceType);

            socket.emit(VolumioCommands.REPLACE_AND_PLAY, item);
        } catch (JSONException e) {
            logger.error("The following error occurred {}", e.getMessage());
        }
    }

    public void removeFromQueue(int index) {
        emit(VolumioCommands.REMOVE_FROM_QUEUE, Map.of("value", index));
    }

    public void saveQueueToPlaylist(String playlistName) {
        emit(VolumioCommands.SAVE_QUEUE_TO_PLAYLIST, Map.of("name", playlistName));
    }

    public void deletePlaylist(String playlistName) {
        emit(VolumioCommands.DELETE_PLAYLIST, Map.of("name", playlistName));
    }

    public void moveInQueue(int from, int to) {
        emit(VolumioCommands.MOVE_QUEUE, Map.of("from", from, "to", to));
    }

    public void addToQueue(String uri, String title, String serviceType) {
        emit(VolumioCommands.ADD_TO_QUEUE, Map.of("uri", uri, "title", title, "service", serviceType));
    }

    public void playNext(String uri, String title, String serviceType) {
        emit(VolumioCommands.PLAY_NEXT, Map.of("uri", uri, "title", title, "service", serviceType));
    }

    public void addPlaylistToQueue(String playlistName) {
        emit(VolumioCommands.ENQUEUE, Map.of("name", playlistName));
    }

    public void createPlaylist(String playlistName) {
        emit(VolumioCommands.CREATE_PLAYLIST, Map.of("name", playlistName));
    }

    public void addToPlaylist(String playlistName, String uri, String serviceType) {
        emit(VolumioCommands.ADD_TO_PLAYLIST, Map.of("name", playlistName, "uri", uri, "service", serviceType));
    }

    public void removeFromPlaylist(String playlistName, String uri, String serviceType) {
        emit(VolumioCommands.REMOVE_FROM_PLAYLIST, Map.of("name", playlistName, "uri", uri, "service", serviceType));
    }

    public void addToFavourites(String uri, String title, String serviceType) {
        emit(VolumioCommands.ADD_TO_FAVOURITES, Map.of("uri", uri, "title", title, "service", serviceType));
    }

    public void removeFromFavourites(String uri, String serviceType) {
        emit(VolumioCommands.REMOVE_FROM_FAVOURITES, Map.of("uri", uri, "service", serviceType));
    }

    private void emit(String command, Map<String, Object> data) {
        socket.emit(command, new JSONObject(data));
    }

    /**
     * Gets the entries of a container. This waits for the result.
     *
     * @param uri the URI of the container
     * @return the result
     * @throws IOException if there is no valid result
     */
    public JSONObject browse(String uri) throws IOException {
        return get("browse?uri=" + encode(uri));
    }

    /**
     * Searches in all music services. This waits for the result.
     *
     * @param query the text to search
     * @return the result
     * @throws IOException if there is no valid result
     */
    public JSONObject search(String query) throws IOException {
        return get("search?query=" + encode(query));
    }

    /**
     * Gets the UUID that identifies the player in the network. It changes when Volumio is installed again. This waits
     * for the result.
     *
     * @return the UUID, empty if there is none
     * @throws IOException if there is no valid result
     */
    public String getUuid() throws IOException {
        return get("getSystemInfo").optString("id", "");
    }

    private JSONObject get(String path) throws IOException {
        // the WebSocket API offers this as well, but there a result can't be matched with its request
        String response = HttpUtil.executeUrl("GET", baseUrl + "/api/v1/" + path, REST_TIMEOUT_MS);
        try {
            JSONObject result = new JSONObject(response);
            if (result.has("error")) {
                throw new IOException(result.optString("error"));
            }
            return result;
        } catch (JSONException e) {
            throw new IOException("Invalid response: " + e.getMessage(), e);
        }
    }

    private static String encode(String parameter) {
        // Volumio decodes parameters twice
        return encodeOnce(encodeOnce(parameter));
    }

    private static String encodeOnce(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public void replaceAndPlay(VolumioEntry entry) {
        socket.emit(VolumioCommands.REPLACE_AND_PLAY, entry.toJson());
    }

    /**
     * Replaces the queue with a list of tracks
     *
     * @param tracks the tracks
     * @param index the index of the track to start with
     */
    public void playList(List<VolumioEntry> tracks, int index) {
        JSONObject data = new JSONObject();
        data.put("item", tracks.get(index).toJson());
        data.put("list", toJson(tracks));
        data.put("index", index);
        socket.emit(VolumioCommands.PLAY_ITEMS_LIST, data);
    }

    public void addToQueue(List<VolumioEntry> entries) {
        socket.emit(VolumioCommands.ADD_TO_QUEUE, toJson(entries));
    }

    public void playNext(List<VolumioEntry> entries) {
        socket.emit(VolumioCommands.PLAY_NEXT, toJson(entries));
    }

    private static JSONArray toJson(List<VolumioEntry> entries) {
        JSONArray json = new JSONArray();
        entries.forEach(entry -> json.put(entry.toJson()));
        return json;
    }

    public boolean isConnected() {
        return this.connected;
    }

    public void setConnected(boolean status) {
        this.connected = status;
    }

    public void sendSystemCommand(String string) {
        logger.warn("Jukebox Command: {}", string);
        switch (string) {
            case VolumioCommands.SHUTDOWN:
                shutdown();
                break;
            case VolumioCommands.REBOOT:
                reboot();
                break;
            default:
                break;
        }
    }
}
