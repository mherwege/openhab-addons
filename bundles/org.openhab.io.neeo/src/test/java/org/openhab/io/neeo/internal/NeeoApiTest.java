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

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonParseException;

/**
 * Tests how {@link NeeoApi} checks its registration in the list of adapters returned by the brain
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoApiTest {

    private static final String NAME = "src-openHAB-11111111-2222-3333-4444-555555555555";
    private static final String OTHER = "{\"name\":\"src-0123456789\",\"host\":\"192.168.0.2\",\"port\":\"4016\"}";
    private static final String OURS = "{\"name\":\"" + NAME + "\",\"host\":\"192.168.0.2\",\"port\":\"8080\"}";

    @Test
    public void registeredAdapterIsFound() {
        assertTrue(NeeoApi.isRegistered("[" + OTHER + "," + OURS + "]", NAME));
    }

    @Test
    public void missingAdapterIsNotFound() {
        assertFalse(NeeoApi.isRegistered("[" + OTHER + "]", NAME));
        assertFalse(NeeoApi.isRegistered("[]", NAME));
    }

    @Test
    public void otherOpenHABInstanceIsNotOurs() {
        assertFalse(NeeoApi.isRegistered("[" + OURS + "]", "src-openHAB-other"));
    }

    @Test
    public void adapterWithoutNameIsIgnored() {
        assertTrue(NeeoApi.isRegistered("[{\"host\":\"192.168.0.2\"},{\"name\":null}," + OURS + "]", NAME));
    }

    @Test
    public void invalidResponseIsRejected() {
        assertThrows(IllegalStateException.class, () -> NeeoApi.isRegistered("", NAME));
        assertThrows(IllegalStateException.class, () -> NeeoApi.isRegistered("{\"error\":\"x\"}", NAME));
        assertThrows(JsonParseException.class, () -> NeeoApi.isRegistered("[{", NAME));
    }
}
