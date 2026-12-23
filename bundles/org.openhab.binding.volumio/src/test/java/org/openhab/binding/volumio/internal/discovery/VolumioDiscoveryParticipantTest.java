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
package org.openhab.binding.volumio.internal.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.openhab.binding.volumio.internal.discovery.VolumioDiscoveryParticipant.getHostname;

import java.util.List;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;

/**
 * Tests the discovery of a player that is already added
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class VolumioDiscoveryParticipantTest {

    private static final List<String> ADDRESSES = List.of("192.0.2.11", "192.0.2.12");

    @Test
    public void announcedHostnameIsUpdated() {
        assertEquals("kitchen.local.", getHostname("volumio.local.", "kitchen.local.", ADDRESSES));
        assertEquals("volumio.local", getHostname("volumio.local", "Volumio.local.", ADDRESSES));
    }

    @Test
    public void addressIsUpdatedWithAnAddress() {
        assertEquals("192.0.2.11", getHostname("192.0.2.99", "volumio.local.", ADDRESSES));
        assertEquals("192.0.2.12", getHostname("192.0.2.12", "volumio.local.", ADDRESSES));
        assertEquals("192.0.2.99", getHostname("192.0.2.99", "volumio.local.", List.of()));
    }

    @Test
    public void otherHostnameIsKept() {
        assertEquals("volumio.example.com", getHostname("volumio.example.com", "volumio.local.", ADDRESSES));
        assertEquals("volumio", getHostname("volumio", "volumio.local.", ADDRESSES));
    }
}
