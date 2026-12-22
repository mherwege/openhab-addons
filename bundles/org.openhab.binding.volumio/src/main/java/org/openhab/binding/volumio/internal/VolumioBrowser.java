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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.json.JSONArray;
import org.json.JSONObject;
import org.openhab.binding.volumio.internal.mapping.VolumioEntry;
import org.openhab.core.types.StateOption;

/**
 * The position in the music library of Volumio. This class is not thread safe and does no communication, the
 * {@link VolumioHandler} takes care of both.
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class VolumioBrowser {

    /** Goes to the parent of the current container */
    static final String UP = "..";

    /** The containers above the current one, the nearest one first */
    private final Deque<VolumioEntry> parents = new ArrayDeque<>();

    /** The container of which the entries are listed */
    private VolumioEntry container = VolumioEntry.ROOT;

    /** The entry last selected, either the container or a track */
    private VolumioEntry selected = VolumioEntry.ROOT;

    /** The entries listed by their URI */
    private Map<String, VolumioEntry> entries = Map.of();

    /** The parent according to Volumio, empty if unknown */
    private String previousUri = "";

    private boolean isLoaded;
    private boolean isSearchResult;
    private boolean isFailed;

    /**
     * Whether any entries were received
     *
     * @return false if still empty
     */
    public boolean isLoaded() {
        return isLoaded;
    }

    public VolumioEntry getSelected() {
        return selected;
    }

    /**
     * The entry to play or add to the queue
     *
     * @return the entry last selected, null if there is none or the last attempt to browse or search failed
     */
    public @Nullable VolumioEntry getPlayable() {
        boolean isOnlySearched = isSearchResult && selected.equals(container);
        return isFailed || isOnlySearched || selected.equals(VolumioEntry.ROOT) ? null : selected;
    }

    /**
     * Remembers that the last attempt to browse or search failed, so a command that follows does not play the entry
     * that was selected before.
     */
    public void setFailed() {
        isFailed = true;
    }

    /**
     * Finds the entry to select
     *
     * @param target the URI or {@link #UP}
     * @return the entry
     */
    public VolumioEntry find(String target) {
        if (UP.equals(target)) {
            return getParent();
        }
        VolumioEntry entry = entries.get(target);
        if (entry != null) {
            return entry;
        }
        if (target.equals(VolumioEntry.ROOT.uri())) {
            return VolumioEntry.ROOT;
        }
        if (target.equals(container.uri())) {
            return container;
        }
        for (VolumioEntry parent : parents) {
            if (target.equals(parent.uri())) {
                return parent;
            }
        }
        return VolumioEntry.from(target);
    }

    private VolumioEntry getParent() {
        if (isSearchResult || !selected.equals(container)) {
            return container;
        }
        VolumioEntry parent = parents.peek();
        if (parent != null) {
            return parent;
        }
        return previousUri.isEmpty() || previousUri.equals(container.uri()) ? VolumioEntry.ROOT : find(previousUri);
    }

    /**
     * Selects a track. The list stays the same, so another one can be selected.
     *
     * @param track the track
     */
    public void selectTrack(VolumioEntry track) {
        selected = track;
        isFailed = false;
    }

    /**
     * Opens a container
     *
     * @param newContainer the container
     * @param result the result of browsing it
     */
    public void open(VolumioEntry newContainer, JSONObject result) {
        if (newContainer.equals(VolumioEntry.ROOT)) {
            parents.clear();
        } else if (parents.contains(newContainer)) {
            while (!newContainer.equals(parents.pop())) {
                // drop the levels below it
            }
        } else if (entries.containsKey(newContainer.uri())) {
            parents.push(container);
        } else if (!newContainer.equals(container)) {
            // somewhere else in the library
            parents.clear();
        }
        container = newContainer;
        isSearchResult = false;
        setResult(result);
    }

    /**
     * Shows the result of a search. The current container stays the same, going up returns to it.
     *
     * @param result the result of the search
     */
    public void showSearchResult(JSONObject result) {
        isSearchResult = true;
        setResult(result);
    }

    private void setResult(JSONObject result) {
        selected = container;
        isLoaded = true;
        isFailed = false;
        previousUri = "";
        entries = new LinkedHashMap<>();
        JSONObject navigation = result.optJSONObject("navigation");
        if (navigation == null) {
            return;
        }
        JSONObject previous = navigation.optJSONObject("prev");
        if (previous != null) {
            previousUri = previous.optString("uri", "");
        }
        JSONArray lists = navigation.optJSONArray("lists");
        for (int i = 0; lists != null && i < lists.length(); i++) {
            JSONObject list = lists.optJSONObject(i);
            if (list == null) {
                continue;
            }
            JSONArray items = list.optJSONArray("items");
            if (items == null) {
                // the top level is a list of containers
                addEntry(list);
            }
            for (int j = 0; items != null && j < items.length(); j++) {
                JSONObject item = items.optJSONObject(j);
                if (item != null) {
                    addEntry(item);
                }
            }
        }
    }

    private void addEntry(JSONObject json) {
        VolumioEntry entry = VolumioEntry.from(json);
        if (!entry.uri().isEmpty()) {
            entries.putIfAbsent(entry.uri(), entry);
        }
    }

    /**
     * The entries to select from
     *
     * @return the options, with the URI as the value
     */
    public List<StateOption> getOptions() {
        List<StateOption> options = new ArrayList<>();
        if (isSearchResult || !selected.equals(VolumioEntry.ROOT)) {
            options.add(new StateOption(UP, UP));
        }
        for (VolumioEntry entry : entries.values()) {
            // a search returns entries of different artists
            String label = isSearchResult && !entry.artist().isEmpty() ? entry.title() + " - " + entry.artist()
                    : entry.title();
            options.add(new StateOption(entry.uri(), label));
        }
        return options;
    }
}
