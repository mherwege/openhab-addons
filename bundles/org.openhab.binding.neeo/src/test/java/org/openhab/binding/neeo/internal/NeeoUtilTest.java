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
package org.openhab.binding.neeo.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests the labels of things
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoUtilTest {

    private static String label(@Nullable String current) {
        return NeeoUtil.getThingLabel(current, "Neeo Room", "Living", "1234", "d487672e");
    }

    @Test
    public void labelFollowsTheNameOnTheBrain() {
        assertEquals("Living (NEEO 1234)", label(null));
        assertEquals("Living (NEEO 1234)", label("Neeo Room"));
        // from discovery, and from a previous start
        assertEquals("Living (NEEO 1234)", label("Old name (NEEO d487672e)"));
        assertEquals("Living (NEEO 1234)", label("Old name (NEEO 1234)"));
    }

    @Test
    public void labelOfTheUserIsKept() {
        assertEquals("My room", label("My room"));
    }
}
