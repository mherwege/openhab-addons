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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;

import com.google.gson.annotations.SerializedName;

/**
 * Represents the result of a directory list request. This class is simply used for serialization of the result back to
 * the brain.
 *
 * @author Tim Roberts - Initial Contribution
 *
 */
@NonNullByDefault
public class NeeoDirectoryResult {
    /** The most items the brain accepts in one page */
    static final int MAX_ITEMS = 64;

    /** The title of the directory */
    private final String title;

    /** The amount of items to show (the limit) */
    private final int limit;

    /** The offset index position of the first item in items */
    private final int offset;

    /** The total number of items overally */
    private final int totalMatchingItems;

    /** The browse identifier of the list, null for the top level */
    @Nullable
    private final String browseIdentifier;

    /** The subset of items in this result (index 0 = offset position in total) */
    private final NeeoDirectoryResultItem[] items;

    /** The meta data describing the current, previous and next positions */
    @SerializedName("_meta")
    private final NeeoDirectoryResultMeta meta;

    /**
     * Constructs the page of the list that is asked for in the request. Rows of tiles are not counted in the offsets
     * and totals, as in the NEEO SDK.
     *
     * @param req the {@link NeeoDirectoryRequest}
     * @param list the {@link NeeoDirectoryList} with all entries
     */
    public NeeoDirectoryResult(NeeoDirectoryRequest req, NeeoDirectoryList list) {
        this.title = list.title();
        this.limit = req.getLimit() > 0 ? Math.min(req.getLimit(), MAX_ITEMS) : MAX_ITEMS;
        this.offset = req.getOffset();
        this.browseIdentifier = req.getBrowseIdentifier();

        final List<NeeoDirectoryResultItem> page = new ArrayList<>();
        int total = 0;
        int nextOffset = this.offset;
        for (NeeoDirectoryResultItem item : list.items()) {
            // at least one entry that counts, or the next page would be this one again
            final boolean hasRoom = page.size() < this.limit || nextOffset == this.offset;
            final boolean isNext = total == nextOffset;
            if (!item.isTileRow()) {
                total++;
            }
            if (isNext && hasRoom) {
                page.add(item);
                nextOffset = total;
            }
        }
        this.items = page.toArray(NeeoDirectoryResultItem[]::new);
        this.totalMatchingItems = total;

        final NeeoDirectoryRequest current = new NeeoDirectoryRequest(this.offset, this.limit, this.browseIdentifier);

        final NeeoDirectoryRequest previous = this.offset > 0
                ? new NeeoDirectoryRequest(Math.max(0, this.offset - this.limit), Math.min(this.offset, this.limit),
                        this.browseIdentifier)
                : null;

        final NeeoDirectoryRequest next = total > nextOffset
                ? new NeeoDirectoryRequest(nextOffset, this.limit, this.browseIdentifier)
                : null;

        this.meta = new NeeoDirectoryResultMeta(total, total, current, previous, next);
    }

    /**
     * Returns the title
     *
     * @return a non-null title
     */
    public String getTitle() {
        return title;
    }

    /**
     * Returns the result limit
     *
     * @return the result limit (>= 0)
     */
    public int getLimit() {
        return limit;
    }

    /**
     * Returns the offset of the items
     *
     * @return the offset (> = 0)
     */
    public int getOffset() {
        return offset;
    }

    /**
     * The total matching items
     *
     * @return the total items (>=0)
     */
    public int getTotalMatchingItems() {
        return totalMatchingItems;
    }

    /**
     * The browse identifier
     *
     * @return a non-null possibly empty browse identifier
     */
    @Nullable
    public String getBrowseIdentifier() {
        return browseIdentifier;
    }

    /**
     * The items in this result
     *
     * @return a non-null, possibly empty list of items
     */
    public NeeoDirectoryResultItem[] getItems() {
        return items;
    }

    /**
     * The meta data for the request
     *
     * @return a non-null meta data
     */
    public NeeoDirectoryResultMeta getMeta() {
        return meta;
    }

    @Override
    public String toString() {
        return "NeeoDiscoveryListResult [title=" + title + ", limit=" + limit + ", offset=" + offset
                + ", totalMatchingItems=" + totalMatchingItems + ", browseIdentifier=" + browseIdentifier + ", items="
                + Arrays.toString(items) + ", meta=" + meta + "]";
    }
}
