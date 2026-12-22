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

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;

/**
 * A large image in a directory (this class is purely used to serialize the result to the brain).
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoDirectoryResultTile {
    /** Marks this as a tile for the brain */
    private final boolean isTile = true;

    /** Whether the item is queueable (no explanation posted by NEEO) */
    private final boolean isQueueable = false;

    /** The URI of the image */
    private final String thumbnailUri;

    /** The action identifier, null if nothing happens when the image is touched */
    private final @Nullable String actionIdentifier;

    /** What the remote does after the action */
    private final @Nullable String uiAction;

    /**
     * Creates the tile
     *
     * @param thumbnailUri the URI of the image
     * @param actionIdentifier the action identifier, null if nothing happens when the image is touched
     * @param uiAction what the remote does after the action, null to stay in the directory
     */
    public NeeoDirectoryResultTile(String thumbnailUri, @Nullable String actionIdentifier,
            @Nullable ListUiAction uiAction) {
        this.thumbnailUri = thumbnailUri;
        this.actionIdentifier = actionIdentifier;
        this.uiAction = uiAction == null ? null : uiAction.toString();
    }

    @Override
    public String toString() {
        return "NeeoDirectoryResultTile [isTile=" + isTile + ", isQueueable=" + isQueueable + ", thumbnailUri="
                + thumbnailUri + ", actionIdentifier=" + actionIdentifier + ", uiAction=" + uiAction + "]";
    }
}
