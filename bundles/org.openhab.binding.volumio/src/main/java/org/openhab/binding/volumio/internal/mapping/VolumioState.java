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

import static java.util.Map.entry;
import static org.openhab.binding.volumio.internal.VolumioBindingConstants.*;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.json.JSONObject;
import org.openhab.core.library.types.OnOffType;
import org.openhab.core.library.types.PercentType;
import org.openhab.core.library.types.PlayPauseType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.library.types.StringType;
import org.openhab.core.library.unit.Units;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;

/**
 * The state of Volumio as received in one {@link VolumioEvents#PUSH_STATE} event. It is immutable, so it can be shared
 * between threads.
 *
 * @author Mark Herwege - Initial contribution
 * @param albumArtUrl the full URL of the cover, empty if there is none
 * @param position the position in the track in ms, at the time of {@code positionTime}
 * @param positionTime the {@link System#nanoTime()} at which the position was received
 * @param duration the duration of the track in seconds, 0 if it has none, e.g. for a radio station
 */
@NonNullByDefault
public record VolumioState(String status, String title, String artist, String album, String trackType, String uri,
        String service, String albumArtUrl, String sampleRate, String bitDepth, int volume, boolean mute,
        boolean random, boolean repeat, long position, long positionTime, int duration) {

    /**
     * Creates the state from the data of the event. Volumio leaves out properties or sets them to null, depending on
     * the source of the music.
     *
     * @param json the data of the event
     * @param baseUrl the URL of Volumio, for a cover with a relative URL
     * @param now the {@link System#nanoTime()} at which the event was received
     * @return the state
     */
    public static VolumioState from(JSONObject json, String baseUrl, long now) {
        return new VolumioState(getString(json, "status"), getString(json, "title"), getString(json, "artist"),
                getString(json, "album"), getString(json, "trackType"), getString(json, "uri"),
                getString(json, "service"), getAlbumArtUrl(getString(json, "albumart"), baseUrl),
                getString(json, "samplerate"), getString(json, "bitdepth"), json.optInt("volume", 0), json.optBoolean("mute", false),
                json.optBoolean("random", false), json.optBoolean("repeat", false),
                Math.max(0, json.optLong("seek", 0)), now, Math.max(0, json.optInt("duration", 0)));
    }

    private static String getAlbumArtUrl(String albumArt, String baseUrl) {
        if (albumArt.isEmpty() || albumArt.startsWith("http")) {
            return albumArt;
        }
        return baseUrl + (albumArt.startsWith("/") ? "" : "/") + albumArt;
    }

    private static String getString(JSONObject json, String key) {
        // optString returns the text "null" for a null value
        return json.isNull(key) ? "" : json.optString(key, "");
    }

    public boolean isPlaying() {
        return "play".equals(status);
    }

    /**
     * This state at another position in the track
     *
     * @param newPosition the position in seconds
     * @param now the {@link System#nanoTime()} of that position
     * @return the new state
     */
    public VolumioState withPosition(int newPosition, long now) {
        return new VolumioState(status, title, artist, album, trackType, uri, service, albumArtUrl, sampleRate,
                bitDepth, volume, mute, random, repeat, TimeUnit.SECONDS.toMillis(newPosition), now, duration);
    }

    /**
     * The state of the channels that change while playing. Volumio only sends the position when something else changes,
     * so calculate it from the time passed.
     *
     * @param now the current {@link System#nanoTime()}
     * @return the states by channel id
     */
    public Map<String, State> getPositionStates(long now) {
        long millis = isPlaying() ? position + TimeUnit.NANOSECONDS.toMillis(now - positionTime) : position;
        long seconds = TimeUnit.MILLISECONDS.toSeconds(millis);
        if (duration > 0) {
            seconds = Math.min(seconds, duration);
        }
        return Map.of( //
                CHANNEL_TRACK_POSITION, new QuantityType<>(seconds, Units.SECOND), //
                CHANNEL_TRACK_PROGRESS,
                duration > 0 ? new PercentType((int) (100 * seconds / duration)) : PercentType.ZERO);
    }

    /**
     * The state of all other channels that follow from this state
     *
     * @return the states by channel id
     */
    public Map<String, State> getChannelStates() {
        return Map.ofEntries( //
                entry(CHANNEL_TITLE, new StringType(title)), //
                entry(CHANNEL_ARTIST, new StringType(artist)), //
                entry(CHANNEL_ALBUM, new StringType(album)), //
                entry(CHANNEL_ALBUM_ART_URL, albumArtUrl.isEmpty() ? UnDefType.UNDEF : new StringType(albumArtUrl)), //
                entry(CHANNEL_TRACK_TYPE, new StringType(trackType)), //
                entry(CHANNEL_TRACK_URI, new StringType(uri)), //
                entry(CHANNEL_TRACK_SERVICE, new StringType(service)), //
                entry(CHANNEL_TRACK_DURATION,
                        duration > 0 ? new QuantityType<>(duration, Units.SECOND) : UnDefType.UNDEF), //
                entry(CHANNEL_SAMPLE_RATE, new StringType(sampleRate)), //
                entry(CHANNEL_BIT_DEPTH, new StringType(bitDepth)), //
                entry(CHANNEL_VOLUME, new PercentType(Math.max(0, Math.min(100, volume)))), //
                entry(CHANNEL_MUTE, OnOffType.from(mute)), //
                entry(CHANNEL_PLAYER, isPlaying() ? PlayPauseType.PLAY : PlayPauseType.PAUSE), //
                entry(CHANNEL_STOP, OnOffType.from("stop".equals(status))), //
                entry(CHANNEL_PLAY_RANDOM, OnOffType.from(random)), //
                entry(CHANNEL_PLAY_REPEAT, OnOffType.from(repeat)));
    }
}
