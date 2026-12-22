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

import static org.junit.jupiter.api.Assertions.*;
import static org.openhab.binding.volumio.internal.VolumioBindingConstants.*;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.openhab.core.library.types.OnOffType;
import org.openhab.core.library.types.PercentType;
import org.openhab.core.library.types.PlayPauseType;
import org.openhab.core.library.types.QuantityType;
import org.openhab.core.library.types.StringType;
import org.openhab.core.library.unit.Units;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;

/**
 * Tests the conversion of the state of Volumio to the states of the channels
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class VolumioStateTest {

    private static final String BASE_URL = "http://volumio.local:3000";
    private static final long NOW = 1_000_000_000_000L;

    private static final String TRACK = """
            {"status": "play", "title": "So What", "artist": "Miles Davis", "album": null, "trackType": "flac",
             "albumart": "/albumart?web=Miles", "uri": "music-library/a.flac", "service": "mpd",
             "samplerate": "44.1 kHz", "bitdepth": "16 bit", "volume": 30, "mute": true, "random": false, "repeat": null, "seek": 60500,
             "duration": 200}
            """;

    private static VolumioState state(String json) {
        return VolumioState.from(new JSONObject(json), BASE_URL, NOW);
    }

    private static long after(long seconds) {
        return NOW + TimeUnit.SECONDS.toNanos(seconds);
    }

    private static void assertPosition(int seconds, int percent, Map<String, State> states) {
        assertEquals(new QuantityType<>(seconds, Units.SECOND), states.get(CHANNEL_TRACK_POSITION));
        assertEquals(new PercentType(percent), states.get(CHANNEL_TRACK_PROGRESS));
    }

    @Test
    public void trackIsConverted() {
        final Map<String, State> states = state(TRACK).getChannelStates();

        assertEquals(new StringType("So What"), states.get(CHANNEL_TITLE));
        assertEquals(new StringType(""), states.get(CHANNEL_ALBUM));
        assertEquals(new StringType("flac"), states.get(CHANNEL_TRACK_TYPE));
        assertEquals(new StringType("mpd"), states.get(CHANNEL_TRACK_SERVICE));
        assertEquals(new StringType(BASE_URL + "/albumart?web=Miles"), states.get(CHANNEL_ALBUM_ART_URL));
        assertEquals(new QuantityType<>(200, Units.SECOND), states.get(CHANNEL_TRACK_DURATION));
        assertEquals(new PercentType(30), states.get(CHANNEL_VOLUME));
        assertEquals(OnOffType.ON, states.get(CHANNEL_MUTE));
        assertEquals(OnOffType.OFF, states.get(CHANNEL_PLAY_REPEAT));
        assertEquals(PlayPauseType.PLAY, states.get(CHANNEL_PLAYER));
        assertEquals(OnOffType.OFF, states.get(CHANNEL_STOP));
    }

    @Test
    public void emptyStateIsConverted() {
        final Map<String, State> states = state("{\"status\": \"stop\"}").getChannelStates();

        assertEquals(new StringType(""), states.get(CHANNEL_TITLE));
        assertEquals(UnDefType.UNDEF, states.get(CHANNEL_ALBUM_ART_URL));
        assertEquals(UnDefType.UNDEF, states.get(CHANNEL_TRACK_DURATION));
        assertEquals(PlayPauseType.PAUSE, states.get(CHANNEL_PLAYER));
        assertEquals(OnOffType.ON, states.get(CHANNEL_STOP));
    }

    @Test
    public void absoluteCoverUrlIsKept() {
        final VolumioState state = state("{\"albumart\": \"https://host/cover.jpg\"}");

        assertEquals(new StringType("https://host/cover.jpg"), state.getChannelStates().get(CHANNEL_ALBUM_ART_URL));
    }

    @Test
    public void positionAdvancesWhilePlayingUntilTheEnd() {
        final VolumioState state = state(TRACK);

        assertPosition(60, 30, state.getPositionStates(NOW));
        assertPosition(100, 50, state.getPositionStates(after(40)));
        assertPosition(200, 100, state.getPositionStates(after(1000)));
        assertPosition(20, 10, state.withPosition(10, after(50)).getPositionStates(after(60)));
    }

    @Test
    public void positionStaysWhilePaused() {
        final VolumioState state = state(TRACK.replace("\"play\"", "\"pause\""));

        assertPosition(60, 30, state.getPositionStates(after(40)));
    }

    @Test
    public void radioStationHasNoProgress() {
        final VolumioState state = state("{\"status\": \"play\", \"seek\": 0, \"duration\": 0}");

        assertPosition(40, 0, state.getPositionStates(after(40)));
    }
}
