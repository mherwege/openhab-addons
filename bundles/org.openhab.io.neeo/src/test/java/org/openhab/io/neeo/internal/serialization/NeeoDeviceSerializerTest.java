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
package org.openhab.io.neeo.internal.serialization;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Objects;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.Test;
import org.openhab.io.neeo.internal.NeeoUtil;
import org.openhab.io.neeo.internal.models.NeeoDevice;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannel;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannelDirectory;
import org.openhab.io.neeo.internal.models.NeeoDeviceType;

import com.google.gson.Gson;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/**
 * Tests reading device definitions, as sent by the dashboard and stored in neeodefinitions.json
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoDeviceSerializerTest {

    private static final String DEVICE = """
            {
              "uid": "mqtt:topic:tv",
              "type": "TV",
              "manufacturer": "openHAB",
              "name": "TV",
              "driverVersion": 3,
              "channels": [
                {
                  "kind": "item",
                  "itemName": "TV_Source",
                  "label": "Source",
                  "channelNbr": 1,
                  "type": "directory",
                  "subType": "none",
                  "listItems": []
                }
              ]
            }
            """;

    private final Gson gson = NeeoUtil.createNeeoDeviceGsonBuilder(null, null).create();

    private static JsonObject device() {
        return JsonParser.parseString(DEVICE).getAsJsonObject();
    }

    private static JsonObject channel(JsonObject device) {
        return device.getAsJsonArray("channels").get(0).getAsJsonObject();
    }

    private NeeoDevice read(JsonObject json) {
        final @Nullable NeeoDevice device = gson.fromJson(json.toString(), NeeoDevice.class);
        return Objects.requireNonNull(device);
    }

    private void assertInvalid(JsonObject json) {
        assertThrows(JsonParseException.class, () -> gson.fromJson(json.toString(), NeeoDevice.class));
    }

    @Test
    public void completeDeviceIsRead() {
        final NeeoDevice device = read(device());

        assertEquals("mqtt:topic:tv", device.getUid().getAsString());
        assertEquals(NeeoDeviceType.parse("TV"), device.getType());
        assertEquals(3, device.getDriverVersion());
        assertEquals(1, device.getChannels().size());
        assertEquals("TV_Source", device.getChannels().get(0).getItemName());
    }

    @Test
    public void requiredDeviceAttributesAreChecked() {
        for (String attribute : new String[] { "uid", "type", "channels" }) {
            final JsonObject json = device();
            json.remove(attribute);
            assertInvalid(json);
        }
    }

    @Test
    public void emptyChannelIsInvalid() {
        final JsonObject json = device();
        json.getAsJsonArray("channels").set(0, JsonNull.INSTANCE);
        assertInvalid(json);
    }

    @Test
    public void requiredChannelAttributesAreChecked() {
        for (String attribute : new String[] { "itemName", "channelNbr", "type" }) {
            final JsonObject json = device();
            channel(json).remove(attribute);
            assertInvalid(json);
        }
    }

    @Test
    public void optionalChannelAttributesHaveDefaults() {
        final JsonObject json = device();
        for (String attribute : new String[] { "kind", "subType", "label", "listItems" }) {
            channel(json).remove(attribute);
        }

        final NeeoDeviceChannel channel = read(json).getChannels().get(0);

        assertEquals(NeeoUtil.NOTAVAILABLE, channel.getLabel());
        assertInstanceOf(NeeoDeviceChannelDirectory.class, channel);
        assertEquals(0, ((NeeoDeviceChannelDirectory) channel).getListItems().length);
    }
}
