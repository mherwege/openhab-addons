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
package org.openhab.io.neeo.internal.models;

import java.util.List;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;

/**
 * Represents a directory list item. This class is simply used for serialization of the result back to the brain.
 *
 * @author Tim Roberts - Initial Contribution
 *
 */
@NonNullByDefault
public class NeeoDirectoryResultItem {
    /** The title of the item, null for a row of tiles */
    private final @Nullable String title;

    /** The second line of the item */
    private final @Nullable String label;

    /** The URI to the thumbnail representing the item */
    private final @Nullable String thumbnailUri;

    /** The browse identifier (reflected back in a request if this item is a container) */
    private final @Nullable String browseIdentifier;

    /** The action identifier (reflected back in a request if this is a leaf) */
    private final @Nullable String actionIdentifier;

    /** What the remote does after the action */
    private final @Nullable String uiAction;

    /** Whether the item is queueable (no explanation posted by NEEO) */
    private final @Nullable Boolean isQueueable;

    /** The images of a row of tiles, null for all other items */
    private final @Nullable List<NeeoDirectoryResultTile> tiles;

    /**
     * Creates an item with a title. An item without browse and action identifier is only shown.
     *
     * @param title the title
     * @param label the second line, null for none
     * @param thumbnailUri the URI to the thumbnail, null for none
     * @param browseIdentifier identifies the list to open when the item is selected, null for none
     * @param actionIdentifier identifies the action to execute when the item is selected, null for none
     * @param uiAction what the remote does after the action, null to stay in the directory
     * @param isQueueable true/false if queueable
     */
    public NeeoDirectoryResultItem(String title, @Nullable String label, @Nullable String thumbnailUri,
            @Nullable String browseIdentifier, @Nullable String actionIdentifier, @Nullable ListUiAction uiAction,
            boolean isQueueable) {
        this.title = title;
        this.label = label;
        this.thumbnailUri = thumbnailUri;
        this.browseIdentifier = browseIdentifier;
        this.actionIdentifier = actionIdentifier;
        this.uiAction = uiAction == null ? null : uiAction.toString();
        this.isQueueable = isQueueable;
        this.tiles = null;
    }

    /**
     * Creates a row of tiles
     *
     * @param tiles the tiles, the remote has room for 2 in a row
     */
    public NeeoDirectoryResultItem(List<NeeoDirectoryResultTile> tiles) {
        this.title = null;
        this.label = null;
        this.thumbnailUri = null;
        this.browseIdentifier = null;
        this.actionIdentifier = null;
        this.uiAction = null;
        this.isQueueable = null;
        this.tiles = tiles;
    }

    /**
     * The title of the item
     *
     * @return the title, null for a row of tiles
     */
    public @Nullable String getTitle() {
        return title;
    }

    /**
     * The second line of the item
     *
     * @return the second line, null if none
     */
    public @Nullable String getLabel() {
        return label;
    }

    /**
     * The thumbnail URI representing the item
     *
     * @return a possibly null, possibly empty thumbnail URI
     */
    public @Nullable String getThumbnailUri() {
        return thumbnailUri;
    }

    /**
     * The browse identifier
     *
     * @return a possibly null, possibly empty browse identifier
     */
    public @Nullable String getBrowseIdentifier() {
        return browseIdentifier;
    }

    /**
     * The action identifier
     *
     * @return a possibly null, possibly empty action identifier
     */
    public @Nullable String getActionIdentifier() {
        return actionIdentifier;
    }

    /**
     * What the remote does after the action
     *
     * @return the action as the brain expects it, null if the remote stays in the directory
     */
    public @Nullable String getUiAction() {
        return uiAction;
    }

    /**
     * Whether this is a row of tiles
     *
     * @return true for a row of tiles, false otherwise
     */
    public boolean isTileRow() {
        return tiles != null;
    }

    @Override
    public String toString() {
        return "NeeoDirectoryResultItem [title=" + title + ", label=" + label + ", thumbnailUri=" + thumbnailUri
                + ", browseIdentifier=" + browseIdentifier + ", actionIdentifier=" + actionIdentifier + ", uiAction="
                + uiAction + ", isQueueable=" + isQueueable + ", tiles=" + tiles + "]";
    }
}
