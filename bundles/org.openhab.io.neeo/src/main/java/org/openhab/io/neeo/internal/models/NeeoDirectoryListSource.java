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

import com.google.gson.annotations.SerializedName;

/**
 * Where the entries of a {@link NeeoDeviceChannelDirectory} come from.
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public enum NeeoDirectoryListSource {
    /** The entries defined in the dashboard */
    @SerializedName("items")
    ITEMS,

    /** The command options of the item, or its state options if there are none */
    @SerializedName("options")
    OPTIONS,

    /** A transformation, typically a script, that provides the entries and executes the actions */
    @SerializedName("transformation")
    TRANSFORMATION
}
