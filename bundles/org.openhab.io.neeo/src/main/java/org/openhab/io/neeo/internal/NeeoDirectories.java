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

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.items.ItemNotFoundException;
import org.openhab.core.items.ItemRegistry;
import org.openhab.core.transform.TransformationException;
import org.openhab.core.transform.TransformationHelper;
import org.openhab.core.types.CommandDescription;
import org.openhab.core.types.CommandOption;
import org.openhab.core.types.State;
import org.openhab.io.neeo.internal.models.ListUiAction;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannelDirectory;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannelDirectoryListItem;
import org.openhab.io.neeo.internal.models.NeeoDirectoryList;
import org.openhab.io.neeo.internal.models.NeeoDirectoryRequest;
import org.openhab.io.neeo.internal.models.NeeoDirectoryResultItem;
import org.openhab.io.neeo.internal.models.NeeoDirectoryResultTile;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

/**
 * Provides the entries of the directories, from any source. The README describes the requests and lists exchanged with
 * a transformation.
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoDirectories {

    /** How long the next pages of a list are taken from the result of its first page */
    private static final Duration MAX_AGE = Duration.ofMinutes(5);

    /** How long to wait for other options after a command, browsing an online service can be slow */
    private static final Duration OPTIONS_TIMEOUT = Duration.ofSeconds(10);

    /** How long to still wait for other options once the item has another state */
    private static final Duration OPTIONS_DELAY = Duration.ofSeconds(1);

    private static final int OPTIONS_POLL_MS = 50;

    /**
     * What to do when an entry is selected
     *
     * @param itemName the item to send the value to
     * @param value the value
     * @param uiAction what the remote does next
     */
    public record Selection(String itemName, String value, @Nullable ListUiAction uiAction) {
    }

    /**
     * The state and options of an item at some moment
     *
     * @param itemName the item
     * @param state the state, null if there is no such item
     * @param options the options
     */
    public record OptionsSnapshot(String itemName, @Nullable State state, List<CommandOption> options) {
    }

    /** Executes a transformation */
    @FunctionalInterface
    interface Transformer {
        @Nullable
        String transform(String transformation, String input) throws TransformationException;
    }

    /** A list returned by a transformation, kept to serve its next pages */
    private record CachedList(@Nullable String browseIdentifier, NeeoDirectoryList list, Instant created) {
    }

    /** The list as returned by a transformation */
    private static class ScriptList {
        private @Nullable String title;
        private @Nullable List<@Nullable ScriptItem> items;
    }

    /** An entry as returned by a transformation */
    private static class ScriptItem {
        private @Nullable String title;
        private @Nullable String label;
        private @Nullable String image;
        private @Nullable String browse;
        private @Nullable String action;
        private @Nullable String uiAction;
        private boolean tile;
    }

    private final Gson gson = new Gson();
    private final ItemRegistry itemRegistry;
    private final Transformer transformer;

    /** The last list of each transformation */
    private final Map<String, CachedList> cache = new ConcurrentHashMap<>();

    /**
     * Creates the directories
     *
     * @param itemRegistry the registry to find the options of an item
     */
    public NeeoDirectories(ItemRegistry itemRegistry) {
        this(itemRegistry, NeeoDirectories::transform);
    }

    NeeoDirectories(ItemRegistry itemRegistry, Transformer transformer) {
        this.itemRegistry = itemRegistry;
        this.transformer = transformer;
    }

    private static @Nullable String transform(String transformation, String input) throws TransformationException {
        // the format is part of the syntax in core, but there is nothing to format here
        final String pattern = transformation.endsWith(")") ? transformation + ":%s" : transformation;
        if (!TransformationHelper.isTransform(pattern)) {
            throw new TransformationException("'" + transformation + "' is not a transformation like JS(script.js)");
        }
        return TransformationHelper.transform(pattern, input);
    }

    /**
     * Gets all entries of the list that is asked for
     *
     * @param channel the directory
     * @param request the request of the brain
     * @return the list
     * @throws TransformationException if the transformation failed or did not return a list
     */
    public NeeoDirectoryList getList(NeeoDeviceChannelDirectory channel, NeeoDirectoryRequest request)
            throws TransformationException {
        return switch (channel.getListSource()) {
            case ITEMS -> new NeeoDirectoryList(channel.getLabel(),
                    Stream.of(channel.getListItems()).map(NeeoDirectories::convert).toList());
            case OPTIONS -> getOptionsList(channel);
            case TRANSFORMATION -> getTransformedList(channel, request);
        };
    }

    /**
     * Executes an action of a directory that uses a transformation
     *
     * @param channel the directory
     * @param actionIdentifier the action identifier of the selected entry
     * @throws TransformationException if the transformation failed
     */
    public void executeAction(NeeoDeviceChannelDirectory channel, String actionIdentifier)
            throws TransformationException {
        final JsonObject input = new JsonObject();
        input.addProperty("action", actionIdentifier);
        cache.remove(channel.getListTransformation());
        transformer.transform(channel.getListTransformation(), gson.toJson(input));
    }

    /**
     * Finds out what to do with a selected entry of a directory that does not use a transformation
     *
     * @param channel the directory
     * @param actionIdentifier the action identifier of the selected entry
     * @return the item and value to send
     */
    public Selection getSelection(NeeoDeviceChannelDirectory channel, String actionIdentifier) {
        for (NeeoDeviceChannelDirectoryListItem item : channel.getListItems()) {
            if (actionIdentifier.equals(getIdentifier(item))) {
                final String itemName = item.getItemName();
                return new Selection(itemName == null || itemName.isEmpty() ? channel.getItemName() : itemName,
                        item.getItemValue(), item.getUiAction());
            }
        }
        return new Selection(channel.getItemName(), actionIdentifier, channel.getListOptionsAction());
    }

    /**
     * Remembers the options of an item, to be able to wait for other ones
     *
     * @param itemName the item
     * @return the current state and options
     */
    public OptionsSnapshot getSnapshot(String itemName) {
        State state = null;
        try {
            state = itemRegistry.getItem(itemName).getState();
        } catch (ItemNotFoundException e) {
            // nothing to wait for
        }
        return new OptionsSnapshot(itemName, state, getOptions(itemName));
    }

    /**
     * Waits until the item has other options, so the brain gets these when it reloads the list. A binding may update
     * the state before or after the options, and may keep the same options.
     *
     * @param before the state and options before sending the command
     */
    public void awaitOptions(OptionsSnapshot before) {
        awaitOptions(before, OPTIONS_TIMEOUT, OPTIONS_DELAY);
    }

    void awaitOptions(OptionsSnapshot before, Duration timeout, Duration delay) {
        if (before.state() == null) {
            return;
        }
        long end = System.nanoTime() + timeout.toNanos();
        boolean isStateChanged = false;
        try {
            while (System.nanoTime() - end < 0) {
                final OptionsSnapshot now = getSnapshot(before.itemName());
                if (!now.options().equals(before.options())) {
                    return;
                }
                if (!isStateChanged && !Objects.equals(now.state(), before.state())) {
                    isStateChanged = true;
                    final long delayEnd = System.nanoTime() + delay.toNanos();
                    end = delayEnd - end < 0 ? delayEnd : end;
                }
                Thread.sleep(OPTIONS_POLL_MS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * The action identifier of an entry: the value, with the item in front if it is not the item of the list
     */
    private static String getIdentifier(NeeoDeviceChannelDirectoryListItem item) {
        final String itemName = item.getItemName();
        return itemName == null || itemName.isEmpty() ? item.getItemValue() : itemName + ":" + item.getItemValue();
    }

    private List<CommandOption> getOptions(String itemName) {
        try {
            final CommandDescription description = itemRegistry.getItem(itemName).getCommandDescription();
            return description == null ? List.of() : description.getCommandOptions();
        } catch (ItemNotFoundException e) {
            return List.of();
        }
    }

    private NeeoDirectoryList getOptionsList(NeeoDeviceChannelDirectory channel) {
        final List<NeeoDirectoryResultItem> items = new ArrayList<>();
        for (NeeoDeviceChannelDirectoryListItem item : channel.getListItems()) {
            items.add(convert(item));
        }
        for (CommandOption option : getOptions(channel.getItemName())) {
            items.add(convert(option, channel.getListOptionsAction()));
        }
        return new NeeoDirectoryList(channel.getLabel(), items);
    }

    private NeeoDirectoryList getTransformedList(NeeoDeviceChannelDirectory channel, NeeoDirectoryRequest request)
            throws TransformationException {
        final String transformation = channel.getListTransformation();
        final String browseIdentifier = request.getBrowseIdentifier();

        final CachedList cached = request.getOffset() > 0 ? cache.get(transformation) : null;
        if (cached != null && Objects.equals(cached.browseIdentifier(), browseIdentifier)
                && cached.created().plus(MAX_AGE).isAfter(Instant.now())) {
            return cached.list();
        }

        final JsonObject input = new JsonObject();
        if (browseIdentifier != null && !browseIdentifier.isEmpty()) {
            input.addProperty("browse", browseIdentifier);
        }
        final NeeoDirectoryList list = parse(channel, transformer.transform(transformation, gson.toJson(input)));
        cache.put(transformation, new CachedList(browseIdentifier, list, Instant.now()));
        return list;
    }

    private NeeoDirectoryList parse(NeeoDeviceChannelDirectory channel, @Nullable String json)
            throws TransformationException {
        final ScriptList result;
        try {
            result = gson.fromJson(json, ScriptList.class);
        } catch (JsonParseException e) {
            throw new TransformationException("The transformation did not return a list: " + e.getMessage(), e);
        }
        final List<@Nullable ScriptItem> scriptItems = result == null ? null : result.items;
        if (result == null || scriptItems == null) {
            throw new TransformationException("The transformation did not return a list");
        }
        final List<NeeoDirectoryResultItem> items = new ArrayList<>();
        for (ScriptItem scriptItem : scriptItems) {
            if (scriptItem != null) {
                items.add(convert(scriptItem));
            }
        }
        final String title = result.title;
        return new NeeoDirectoryList(title == null ? channel.getLabel() : title, items);
    }

    private static NeeoDirectoryResultItem convert(NeeoDeviceChannelDirectoryListItem item) {
        return new NeeoDirectoryResultItem(item.getTitle(), null, item.getThumbNailUri(), null, getIdentifier(item),
                item.getUiAction(), true);
    }

    private static NeeoDirectoryResultItem convert(CommandOption option, ListUiAction uiAction) {
        final String label = option.getLabel();
        return new NeeoDirectoryResultItem(label == null ? option.getCommand() : label, null, null, null,
                option.getCommand(), uiAction, true);
    }

    private static NeeoDirectoryResultItem convert(ScriptItem item) {
        final String title = item.title;
        final String image = item.image;
        final String action = item.uiAction;
        final ListUiAction uiAction = action == null || action.isEmpty() ? null : ListUiAction.parse(action);
        if (item.tile && image != null) {
            return new NeeoDirectoryResultItem(List.of(new NeeoDirectoryResultTile(image, item.action, uiAction)));
        }
        return new NeeoDirectoryResultItem(title == null ? "" : title, item.label, image, item.browse, item.action,
                uiAction, false);
    }
}
