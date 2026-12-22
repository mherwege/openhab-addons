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

/**
 * All entries of one level of a directory, {@link NeeoDirectoryResult} is the page of it that is sent to the brain.
 *
 * @author Mark Herwege - Initial contribution
 * @param title the title shown above the entries
 * @param items the entries
 */
@NonNullByDefault
public record NeeoDirectoryList(String title, List<NeeoDirectoryResultItem> items) {
}
