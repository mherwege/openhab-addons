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

import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;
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

    static String getString(JSONObject json, String key) {
        // optString returns the text "null" for a null value
        return json.isNull(key) ? "" : json.optString(key, "");
    }

    public boolean isContainer() {
        return !TRACK_TYPES.contains(type);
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
