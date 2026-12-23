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

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Objects;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.openhab.binding.volumio.internal.mapping.VolumioEntry;
import org.openhab.core.types.StateOption;

/**
 * Tests the navigation in the music library
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class VolumioBrowserTest {

    private static final String SOURCES = """
            {"navigation": {"lists": [{"name": "Artists", "uri": "artists://"}, {"name": "Radio", "uri": "radio"}]}}
            """;
    private static final String ARTISTS = """
            {"navigation": {"prev": {"uri": "/"}, "lists": [{"items": [
              {"title": "AC/DC", "uri": "artists://AC%2FDC", "type": "folder", "service": "mpd"}]}]}}
            """;
    private static final String ALBUMS = """
            {"navigation": {"prev": {"uri": "artists://"}, "lists": [
              {"items": [{"title": "Back", "uri": "albums://b", "type": "folder", "artist": "AC/DC"}]},
              {"items": [{"title": "Bells", "uri": "mnt/x.flac", "type": "song", "artist": "AC/DC", "service": "mpd"},
                {"title": "No URI"}]}]}}
            """;

    private final VolumioBrowser browser = new VolumioBrowser();

    private void open(String target, String result) {
        browser.open(browser.find(target), new JSONObject(result));
    }

    private List<String> options() {
        return browser.getOptions().stream().map(StateOption::getValue).toList();
    }

    private void openAlbums() {
        open("/", SOURCES);
        open("artists://", ARTISTS);
        open("artists://AC%2FDC", ALBUMS);
    }

    @Test
    public void browsingGoesDownAndUp() {
        assertFalse(browser.isLoaded());
        open("/", SOURCES);
        assertTrue(browser.isLoaded());
        assertEquals(List.of("artists://", "radio"), options());

        open("artists://", ARTISTS);
        assertEquals("Artists", browser.getSelected().title());
        open("artists://AC%2FDC", ALBUMS);
        assertEquals(List.of("..", "albums://b", "mnt/x.flac"), options());

        assertEquals("Artists", browser.find("..").title());
        open("..", ARTISTS);
        assertEquals(VolumioEntry.ROOT, browser.find(".."));
        open("..", SOURCES);
        assertEquals(List.of("artists://", "radio"), options());
    }

    @Test
    public void selectingTrackKeepsTheList() {
        openAlbums();
        final VolumioEntry track = browser.find("mnt/x.flac");
        assertFalse(track.isContainer());

        browser.selectTrack(track);

        assertEquals("Bells", browser.getSelected().title());
        assertEquals(List.of("..", "albums://b", "mnt/x.flac"), options());
        assertEquals("AC/DC", browser.find("..").title());
        assertEquals("mpd", track.toJson().optString("service"));
    }

    @Test
    public void searchReturnsToTheContainer() {
        open("/", SOURCES);
        open("artists://", ARTISTS);

        browser.showSearchResult(new JSONObject(ALBUMS));

        assertEquals("Back - AC/DC", browser.getOptions().get(1).getLabel());
        assertEquals("artists://", browser.find("..").uri());
        open("albums://b", ARTISTS);
        assertEquals("artists://", browser.find("..").uri());
    }

    @Test
    public void onlySelectedEntryIsPlayable() {
        open("/", SOURCES);
        assertNull(browser.getPlayable());
        openAlbums();
        assertEquals(browser.getSelected(), browser.getPlayable());

        browser.showSearchResult(new JSONObject(ALBUMS));
        assertNull(browser.getPlayable());
        browser.selectTrack(browser.find("mnt/x.flac"));
        assertEquals("mnt/x.flac", browser.getSelected().uri());
        assertNotNull(browser.getPlayable());

        browser.setFailed();
        assertNull(browser.getPlayable());
    }

    @Test
    public void unknownUriUsesTheParentOfVolumio() {
        openAlbums();

        open("playlists/Dinner", "{\"navigation\": {\"prev\": {\"uri\": \"playlists\"}, \"lists\": []}}");

        assertEquals("Dinner", browser.getSelected().title());
        assertEquals(List.of(".."), options());
        assertEquals("playlists", browser.find("..").uri());
    }

    @Test
    public void trackIsPlayedWithTheOtherTracksInTheList() {
        open("/", SOURCES);
        open("albums://b", """
                {"navigation": {"lists": [{"items": [{"title": "1", "uri": "a", "type": "song"},
                  {"title": "Radio", "uri": "r", "type": "webradio"}, {"title": "Folder", "uri": "f", "type": "folder"},
                  {"title": "2", "uri": "b", "type": "song"}]}]}}
                """);
        assertEquals(List.of(), browser.getTracks());

        browser.selectTrack(browser.find("b"));
        assertEquals(List.of("a", "b"), browser.getTracks().stream().map(VolumioEntry::uri).toList());

        browser.selectTrack(browser.find("r"));
        assertEquals(List.of(), browser.getTracks());

        browser.showSearchResult(new JSONObject(ALBUMS));
        browser.selectTrack(browser.find("mnt/x.flac"));
        assertEquals(List.of(), browser.getTracks());
    }

    @Test
    public void onlyReceivedEntriesAreKnown() {
        openAlbums();

        assertEquals("mpd", Objects.requireNonNull(browser.getKnown("mnt/x.flac")).service());
        assertEquals("Artists", Objects.requireNonNull(browser.getKnown("artists://")).title());
        assertNull(browser.getKnown("playlists/Dinner"));
    }

    @Test
    public void reloadingKeepsTheParent() {
        openAlbums();

        open("artists://AC%2FDC", ALBUMS);

        assertEquals("artists://", browser.find("..").uri());
    }
}
