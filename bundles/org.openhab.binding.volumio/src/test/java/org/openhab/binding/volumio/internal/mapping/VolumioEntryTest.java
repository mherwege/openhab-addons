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

import java.util.List;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

/**
 * Tests the entries of the music library
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class VolumioEntryTest {

    @Test
    public void playlistsAreRecognized() {
        assertTrue(VolumioEntry.from("playlists/Dinner").isPlaylist());
        assertEquals("Dinner", VolumioEntry.from("playlists/Dinner").getPlaylistName());
        assertTrue(VolumioEntry.from("favourites").isPlaylist());
        assertEquals("favourites", VolumioEntry.from("favourites").getPlaylistName());

        assertFalse(VolumioEntry.from("playlists").isPlaylist());
        assertFalse(VolumioEntry.from("radio/favourites").isPlaylist());
        assertFalse(VolumioEntry.from("albums://AC%2FDC/Back").isPlaylist());
    }

    @Test
    public void streamsAreRecognized() {
        assertTrue(VolumioEntry.isStream("http://streams.example.com/radio.mp3"));
        assertTrue(VolumioEntry.isStream("HTTPS://streams.example.com/radio.mp3"));

        assertFalse(VolumioEntry.isStream("albums://AC%2FDC/Back"));
        assertFalse(VolumioEntry.isStream("music-library/USB/http://x"));
        assertFalse(VolumioEntry.isStream("playlists/Dinner"));
    }

    @Test
    public void listHasTheEntriesWithAUri() {
        final JSONObject result = new JSONObject("""
                {"navigation": {"lists": [{"name": "Artists", "uri": "artists://"},
                  {"items": [{"title": "Bells", "uri": "mnt/x.flac"}, {"title": "No URI"}]}]}}
                """);

        assertEquals(List.of("artists://", "mnt/x.flac"),
                VolumioEntry.listFrom(result).stream().map(VolumioEntry::uri).toList());
        assertEquals(List.of(), VolumioEntry.listFrom(new JSONObject()));
    }
}
