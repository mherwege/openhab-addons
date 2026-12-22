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
package org.openhab.io.neeo.internal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.Test;
import org.openhab.core.items.Item;
import org.openhab.core.items.ItemNotFoundException;
import org.openhab.core.items.ItemRegistry;
import org.openhab.core.transform.TransformationException;
import org.openhab.core.types.CommandDescription;
import org.openhab.core.types.CommandOption;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;
import org.openhab.io.neeo.internal.NeeoDirectories.OptionsSnapshot;
import org.openhab.io.neeo.internal.NeeoDirectories.Selection;
import org.openhab.io.neeo.internal.models.ItemSubType;
import org.openhab.io.neeo.internal.models.ListUiAction;
import org.openhab.io.neeo.internal.models.NeeoCapabilityType;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannelDirectory;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannelDirectoryListItem;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannelKind;
import org.openhab.io.neeo.internal.models.NeeoDirectoryListSource;
import org.openhab.io.neeo.internal.models.NeeoDirectoryRequest;
import org.openhab.io.neeo.internal.models.NeeoDirectoryResult;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Tests the lists that are sent to the brain, for each of the sources of the entries
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoDirectoriesTest {

    private static final String SCRIPT = "JS(list.js)";

    private final ItemRegistry itemRegistry = mock(ItemRegistry.class);
    private final List<String> requests = new ArrayList<>();

    private @Nullable String response;

    private final NeeoDirectories directories = new NeeoDirectories(itemRegistry, (transformation, input) -> {
        assertEquals(SCRIPT, transformation);
        requests.add(input);
        return response;
    });

    private static NeeoDeviceChannelDirectory channel(NeeoDirectoryListSource source,
            NeeoDeviceChannelDirectoryListItem... items) {
        return new NeeoDeviceChannelDirectory(NeeoDeviceChannelKind.ITEM, "Item", 1, NeeoCapabilityType.DIRECTORY,
                ItemSubType.NONE, "My list", null, null, items, source, ListUiAction.RELOAD, SCRIPT);
    }

    /** The page as it is sent to the brain */
    private JsonObject page(NeeoDeviceChannelDirectory channel, int offset, int limit, @Nullable String browse)
            throws TransformationException {
        final NeeoDirectoryRequest request = new NeeoDirectoryRequest(offset, limit, browse);
        return JsonParser
                .parseString(new Gson().toJson(new NeeoDirectoryResult(request, directories.getList(channel, request))))
                .getAsJsonObject();
    }

    private static JsonObject item(JsonObject page, int index) {
        return page.getAsJsonArray("items").get(index).getAsJsonObject();
    }

    private static String entries(int count) {
        final JsonArray items = new JsonArray();
        IntStream.range(0, count).forEach(i -> {
            final JsonObject item = new JsonObject();
            item.addProperty("title", "Entry " + i);
            item.addProperty("browse", "id" + i);
            items.add(item);
        });
        return items.toString();
    }

    @Test
    public void fixedEntriesSendTheirUiAction() throws TransformationException {
        final NeeoDeviceChannelDirectoryListItem entry = new NeeoDeviceChannelDirectoryListItem("1", "One", null,
                ListUiAction.GOBACK, null);

        final JsonObject page = page(channel(NeeoDirectoryListSource.ITEMS, entry), 0, 64, null);

        assertEquals("My list", page.get("title").getAsString());
        assertEquals("One", item(page, 0).get("title").getAsString());
        assertEquals("1", item(page, 0).get("actionIdentifier").getAsString());
        assertEquals("goBack", item(page, 0).get("uiAction").getAsString());
    }

    @Test
    public void optionsOfTheItemAreEntries() throws TransformationException, ItemNotFoundException {
        final CommandDescription description = mock(CommandDescription.class);
        when(description.getCommandOptions())
                .thenReturn(List.of(new CommandOption("101", "Eén"), new CommandOption("102", null)));
        final Item item = mock(Item.class);
        when(item.getCommandDescription()).thenReturn(description);
        when(itemRegistry.getItem("Item")).thenReturn(item);

        final JsonObject page = page(channel(NeeoDirectoryListSource.OPTIONS), 0, 64, null);

        assertEquals("Eén", item(page, 0).get("title").getAsString());
        assertEquals("101", item(page, 0).get("actionIdentifier").getAsString());
        assertEquals("102", item(page, 1).get("title").getAsString());
    }

    private Item mockItem(State state, String... options) throws ItemNotFoundException {
        final CommandDescription description = mock(CommandDescription.class);
        when(description.getCommandOptions())
                .thenReturn(Stream.of(options).map(option -> new CommandOption(option, null)).toList());
        final Item item = mock(Item.class);
        when(item.getCommandDescription()).thenReturn(description);
        when(item.getState()).thenReturn(state);
        when(itemRegistry.getItem("Item")).thenReturn(item);
        return item;
    }

    @Test
    public void tableEntriesAreShownBeforeTheOptions() throws TransformationException, ItemNotFoundException {
        mockItem(UnDefType.UNDEF, "artists");
        final NeeoDeviceChannelDirectory channel = channel(NeeoDirectoryListSource.OPTIONS,
                new NeeoDeviceChannelDirectoryListItem("PLAY", "Play", null, ListUiAction.CLOSE, "Action"),
                new NeeoDeviceChannelDirectoryListItem("ADD", "Add", null, ListUiAction.STAY, "Action"));

        final JsonObject page = page(channel, 0, 64, null);

        assertEquals(3, page.getAsJsonArray("items").size());
        assertEquals("close", item(page, 0).get("uiAction").getAsString());
        assertFalse(item(page, 1).has("uiAction"));
        assertEquals("reload", item(page, 2).get("uiAction").getAsString());

        assertEquals(new Selection("Action", "PLAY", ListUiAction.CLOSE),
                directories.getSelection(channel, item(page, 0).get("actionIdentifier").getAsString()));
        assertEquals(new Selection("Item", "artists", ListUiAction.RELOAD),
                directories.getSelection(channel, item(page, 2).get("actionIdentifier").getAsString()));
    }

    private long awaitOptions(Runnable change) {
        final OptionsSnapshot before = directories.getSnapshot("Item");
        final long start = System.nanoTime();
        change.run();
        directories.awaitOptions(before, Duration.ofMillis(1500), Duration.ofMillis(300));
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    }

    private void change(State state, String... options) {
        try {
            mockItem(state, options);
        } catch (ItemNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    public void reloadWaitsForOtherOptions() {
        change(UnDefType.UNDEF, "a");

        assertTrue(awaitOptions(() -> change(UnDefType.UNDEF, "b")) < 300);
        // the state changed but the options stay the same
        final long onlyState = awaitOptions(() -> change(UnDefType.NULL, "b"));
        assertTrue(onlyState >= 300 && onlyState < 1500);
        assertTrue(awaitOptions(() -> {
        }) >= 1500);
    }

    @Test
    public void transformationEntriesAreConverted() throws TransformationException {
        response = """
                {"title": "Albums", "items": [
                  {"tile": true, "image": "http://host/cover.jpg"},
                  {"title": "Play", "label": "Now", "action": "p", "uiAction": "close"},
                  {"title": "Open", "browse": "{\\"a\\":1}"}]}
                """;

        final JsonObject page = page(channel(NeeoDirectoryListSource.TRANSFORMATION), 0, 64, "id");

        assertEquals(List.of("{\"browse\":\"id\"}"), requests);
        assertEquals("Albums", page.get("title").getAsString());
        final JsonObject tile = item(page, 0).getAsJsonArray("tiles").get(0).getAsJsonObject();
        assertTrue(tile.get("isTile").getAsBoolean());
        assertEquals("http://host/cover.jpg", tile.get("thumbnailUri").getAsString());
        assertFalse(item(page, 0).has("title"));
        assertEquals("Now", item(page, 1).get("label").getAsString());
        assertEquals("p", item(page, 1).get("actionIdentifier").getAsString());
        assertEquals("close", item(page, 1).get("uiAction").getAsString());
        assertEquals("{\"a\":1}", item(page, 2).get("browseIdentifier").getAsString());
        assertFalse(item(page, 2).has("uiAction"));
        // the tile is not counted
        assertEquals(2, page.getAsJsonObject("_meta").get("totalMatchingItems").getAsInt());
    }

    @Test
    public void pagesCoverAllEntriesOnceFromOneTransformation() throws TransformationException {
        response = "{\"items\": " + entries(150).replaceFirst("\\[", "[{\"tile\":true,\"image\":\"http://h/i\"},")
                + "}";
        final NeeoDeviceChannelDirectory channel = channel(NeeoDirectoryListSource.TRANSFORMATION);

        final List<String> titles = new ArrayList<>();
        int offset = 0;
        int pages = 0;
        while (offset >= 0 && pages < 10) {
            final JsonObject page = page(channel, offset, 0, null);
            pages++;
            assertTrue(page.getAsJsonArray("items").size() <= 64);
            page.getAsJsonArray("items").forEach(item -> {
                if (item.getAsJsonObject().has("title")) {
                    titles.add(item.getAsJsonObject().get("title").getAsString());
                }
            });
            final JsonObject meta = page.getAsJsonObject("_meta");
            offset = meta.has("next") ? meta.getAsJsonObject("next").get("offset").getAsInt() : -1;
        }

        assertEquals(3, pages);
        assertEquals(IntStream.range(0, 150).mapToObj(i -> "Entry " + i).toList(), titles);
        assertEquals(List.of("{}"), requests);
    }

    @Test
    public void limitOfOneMovesOnPastATile() throws TransformationException {
        response = "{\"items\": [{\"tile\":true,\"image\":\"http://h/i\"},{\"title\":\"a\"},{\"title\":\"b\"}]}";

        final JsonObject page = page(channel(NeeoDirectoryListSource.TRANSFORMATION), 0, 1, null);

        assertEquals(1, page.getAsJsonObject("_meta").getAsJsonObject("next").get("offset").getAsInt());
    }

    @Test
    public void actionIsPassedToTheTransformationAndRefreshesTheList() throws TransformationException {
        response = "{\"items\": " + entries(70) + "}";
        final NeeoDeviceChannelDirectory channel = channel(NeeoDirectoryListSource.TRANSFORMATION);

        page(channel, 0, 64, null);
        directories.executeAction(channel, "do");
        page(channel, 64, 64, null);

        assertEquals(List.of("{}", "{\"action\":\"do\"}", "{}"), requests);
    }

    @Test
    public void wrongResultsOfATransformationAreReported() {
        final NeeoDeviceChannelDirectory channel = channel(NeeoDirectoryListSource.TRANSFORMATION);

        for (@Nullable
        String wrong : new @Nullable String[] { null, "", "text", "[]", "{}" }) {
            response = wrong;
            assertThrows(TransformationException.class, () -> page(channel, 0, 64, null), "for " + wrong);
        }
    }
}
