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
package org.openhab.binding.volumio.internal.mapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * An entry in the music library of Volumio, either a container of other entries or something to play.
 *
 * @author Mark Herwege - Initial contribution
 * @param uri the URI, this identifies the entry
 * @param title the title
 * @param artist the artist, empty if there is none
 * @param album the album, empty if there is none
 * @param albumArt the URL of the cover as received, empty if there is none
 * @param service the music service, empty if unknown
 * @param type the type, empty if unknown
 */
@NonNullByDefault
public record VolumioEntry(String uri, String title, String artist, String album, String albumArt, String service,
        String type) {

    /** The top level of the library */
    public static final VolumioEntry ROOT = new VolumioEntry("/", "/", "", "", "", "", "");

    private static final String FAVOURITES = "favourites";
    private static final String PLAYLIST_PREFIX = "playlists/";

    /** The schemes of a stream, any other URI is in the music library */
    private static final Set<String> STREAM_SCHEMES = Set.of("http", "https", "mms", "mmsh", "rtmp", "rtp", "rtsp");

    private static final Set<String> RADIO_TYPES = Set.of("webradio", "mywebradio");

    /** The types that can't be browsed, all others are containers */
    private static final Set<String> TRACK_TYPES = Set.of("song", "track", "cuesong", "webradio", "mywebradio");

    /**
     * Creates an entry from a result of Volumio
     *
     * @param json the entry in the result
     * @return the entry, the URI is empty if it can't be selected
     */
    public static VolumioEntry from(JSONObject json) {
        String title = getString(json, "title");
        return new VolumioEntry(getString(json, "uri"), title.isEmpty() ? getString(json, "name") : title,
                getString(json, "artist"), getString(json, "album"), getString(json, "albumart"),
                getString(json, "service"), getString(json, "type"));
    }

    /**
     * Creates an entry when only the URI is known. The title is the last part of the URI, which is the name for a
     * playlist.
     *
     * @param uri the URI
     * @return the entry
     */
    public static VolumioEntry from(String uri) {
        return new VolumioEntry(uri, uri.substring(uri.lastIndexOf('/') + 1), "", "", "", "", "");
    }

    /**
     * Creates the entries from the result of browsing or searching
     *
     * @param result the result of Volumio
     * @return the entries that can be selected
     */
    public static List<VolumioEntry> listFrom(JSONObject result) {
        List<VolumioEntry> entries = new ArrayList<>();
        JSONObject navigation = result.optJSONObject("navigation");
        JSONArray lists = navigation == null ? null : navigation.optJSONArray("lists");
        for (int i = 0; lists != null && i < lists.length(); i++) {
            JSONObject list = lists.optJSONObject(i);
            if (list == null) {
                continue;
            }
            JSONArray items = list.optJSONArray("items");
            if (items == null) {
                // the top level is a list of containers
                entries.add(from(list));
            }
            for (int j = 0; items != null && j < items.length(); j++) {
                JSONObject item = items.optJSONObject(j);
                if (item != null) {
                    entries.add(from(item));
                }
            }
        }
        entries.removeIf(entry -> entry.uri().isEmpty());
        return entries;
    }

    /**
     * Whether the URI is the address of a stream, and not of an entry in the music library
     *
     * @param uri the URI
     * @return true if it is
     */
    public static boolean isStream(String uri) {
        int length = uri.indexOf("://");
        return length > 0 && STREAM_SCHEMES.contains(uri.substring(0, length).toLowerCase(Locale.ROOT));
    }

    static String getString(JSONObject json, String key) {
        // optString returns the text "null" for a null value
        return json.isNull(key) ? "" : json.optString(key, "");
    }

    public boolean isContainer() {
        return !TRACK_TYPES.contains(type);
    }

    public boolean isRadioStation() {
        return RADIO_TYPES.contains(type);
    }

    /**
     * Whether this is a playlist or the favourites. Volumio can't add these to the queue by their URI.
     *
     * @return true if it is
     */
    public boolean isPlaylist() {
        return FAVOURITES.equals(uri) || uri.startsWith(PLAYLIST_PREFIX);
    }

    /**
     * The name to play a playlist with, this is not the title for the favourites
     *
     * @return the name
     */
    public String getPlaylistName() {
        return uri.startsWith(PLAYLIST_PREFIX) ? uri.substring(PLAYLIST_PREFIX.length()) : uri;
    }

    /**
     * The data of a command to play this entry or to add it to the queue
     *
     * @return the data
     */
    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        put(json, "uri", uri);
        put(json, "title", title);
        put(json, "artist", artist);
        put(json, "album", album);
        put(json, "albumart", albumArt);
        put(json, "service", service);
        put(json, "type", type);
        return json;
    }

    private static void put(JSONObject json, String key, String value) {
        if (!value.isEmpty()) {
            json.put(key, value);
        }
    }
}
