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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.eclipse.jetty.client.HttpClient;
import org.junit.jupiter.api.Test;
import org.openhab.binding.neeo.internal.models.NeeoAction;
import org.openhab.binding.neeo.internal.models.NeeoRoom;
import org.openhab.core.library.types.OnOffType;
import org.openhab.core.library.types.StringType;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.types.State;

/**
 * Tests the channels a room updates
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoRoomProtocolTest {

    private static final String ROOM = """
            {"key": "1", "name": "Living", "scenarios": {"S": {"key": "2", "name": "Watch TV", "configured": true}},
             "recipes": {"R": {"key": "3", "name": "Watch TV", "type": "launch", "enabled": true}}}
            """;

    private final Map<String, State> states = new HashMap<>();

    private NeeoRoomProtocol protocol() throws IOException {
        final NeeoBrainApi api = new NeeoBrainApi("192.0.2.1", mock(HttpClient.class)) {
            @Override
            public NeeoRoom getRoom(String roomKey) {
                return Objects.requireNonNull(NeeoUtil.getGson().fromJson(ROOM, NeeoRoom.class));
            }
        };
        return new NeeoRoomProtocol(new NeeoHandlerCallback() {
            @Override
            public void statusChanged(ThingStatus status, ThingStatusDetail detail, String msg) {
            }

            @Override
            public void stateChanged(String channelId, State state) {
                states.put(channelId, state);
            }

            @Override
            public void setProperty(String propertyName, String propertyValue) {
            }

            @Override
            public void scheduleTask(Runnable task, long milliSeconds) {
            }

            @Override
            public void triggerEvent(String channelID, String event) {
            }

            @Override
            public @Nullable NeeoBrainApi getApi() {
                return api;
            }
        }, "1");
    }

    @Test
    public void scenarioUpdatesItsOwnChannels() throws IOException {
        final NeeoRoomProtocol protocol = protocol();
        protocol.refreshScenarioName("2");
        protocol.refreshScenarioConfigured("2");
        protocol.refreshScenarioStatus("2");

        assertEquals(Map.of("scenario#name-2", new StringType("Watch TV"), "scenario#configured-2", OnOffType.ON,
                "scenario#status-2", OnOffType.OFF), states);
    }

    @Test
    public void roomOfAnActionIsFound() throws IOException {
        final NeeoRoomProtocol protocol = protocol();

        assertTrue(protocol.isRoomOf(action("{'action': 'launch', 'recipe': 'Watch TV'}")));
        assertTrue(protocol.isRoomOf(action("{'action': 'launch', 'recipe': 'Watch TV', 'room': 'Living'}")));
        assertFalse(protocol.isRoomOf(action("{'action': 'launch', 'recipe': 'Watch TV', 'room': 'Kitchen'}")));
        assertFalse(protocol.isRoomOf(action("{'action': 'launch', 'recipe': 'Play music'}")));
        assertFalse(protocol.isRoomOf(action("{'action': 'VOLUME UP', 'device': 'TV', 'room': 'Living'}")));
    }

    private static NeeoAction action(String json) {
        return Objects.requireNonNull(NeeoUtil.getGson().fromJson(json, NeeoAction.class));
    }

    @Test
    public void recipeUpdatesItsOwnChannels() throws IOException {
        final NeeoRoomProtocol protocol = protocol();
        protocol.refreshRecipeName("3");
        protocol.refreshRecipeType("3");
        protocol.refreshRecipeEnabled("3");

        assertEquals(Map.of("recipe#name-3", new StringType("Watch TV"), "recipe#type-3", new StringType("launch"),
                "recipe#enabled-3", OnOffType.ON), states);
    }
}
