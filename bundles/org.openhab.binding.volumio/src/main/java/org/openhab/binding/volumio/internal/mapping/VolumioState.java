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

import static org.openhab.binding.volumio.internal.VolumioBindingConstants.*;

import java.util.Map;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.json.JSONObject;
import org.openhab.core.library.types.OnOffType;
import org.openhab.core.library.types.PercentType;
import org.openhab.core.library.types.PlayPauseType;
import org.openhab.core.library.types.StringType;
import org.openhab.core.types.State;

/**
 * The state of Volumio as received in one {@link VolumioEvents#PUSH_STATE} event. It is immutable, so it can be shared
 * between threads.
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public record VolumioState(String status, String title, String artist, String album, String trackType, int volume,
        boolean random, boolean repeat) {

    /**
     * Creates the state from the data of the event. Volumio leaves out properties or sets them to null, depending on
     * the source of the music.
     *
     * @param json the data of the event
     * @return the state
     */
    public static VolumioState from(JSONObject json) {
        return new VolumioState(getString(json, "status"), getString(json, "title"), getString(json, "artist"),
                getString(json, "album"), getString(json, "trackType"), json.optInt("volume", 0),
                json.optBoolean("random", false), json.optBoolean("repeat", false));
    }

    private static String getString(JSONObject json, String key) {
        // optString returns the text "null" for a null value
        return json.isNull(key) ? "" : json.optString(key, "");
    }

    /**
     * The state of all channels that follow from this state
     *
     * @return the states by channel id
     */
    public Map<String, State> getChannelStates() {
        return Map.of( //
                CHANNEL_TITLE, new StringType(title), //
                CHANNEL_ARTIST, new StringType(artist), //
                CHANNEL_ALBUM, new StringType(album), //
                CHANNEL_TRACK_TYPE, new StringType(trackType), //
                CHANNEL_VOLUME, new PercentType(Math.max(0, Math.min(100, volume))), //
                CHANNEL_PLAYER, "play".equals(status) ? PlayPauseType.PLAY : PlayPauseType.PAUSE, //
                CHANNEL_PLAY_RANDOM, OnOffType.from(random), //
                CHANNEL_PLAY_REPEAT, OnOffType.from(repeat));
    }
}
