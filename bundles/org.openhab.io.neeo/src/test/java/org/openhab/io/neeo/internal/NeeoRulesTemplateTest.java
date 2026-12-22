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

import java.util.List;
import java.util.regex.Pattern;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;
import org.openhab.io.neeo.internal.models.ItemSubType;
import org.openhab.io.neeo.internal.models.NeeoCapabilityType;
import org.openhab.io.neeo.internal.models.NeeoDevice;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannel;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannelKind;
import org.openhab.io.neeo.internal.models.NeeoDeviceType;
import org.openhab.io.neeo.internal.models.NeeoThingUID;

/**
 * Tests the exported example rules
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoRulesTemplateTest {

    private static NeeoDeviceChannel channel(NeeoDeviceChannelKind kind, String name, int channelNbr, String label) {
        return new NeeoDeviceChannel(kind, name, channelNbr, NeeoCapabilityType.BUTTON, ItemSubType.NONE, label, null,
                null);
    }

    private static NeeoDevice device(String name, NeeoDeviceChannel... channels) {
        return new NeeoDevice(new NeeoThingUID("mqtt:topic:tv"), 1, NeeoDeviceType.parse("TV"), "openHAB", name,
                List.of(channels), null, null, null, null);
    }

    @Test
    public void eachTriggerChannelIsUsedOnce() {
        final NeeoDeviceChannel up = channel(NeeoDeviceChannelKind.TRIGGER, "keys", 1, "Up");
        final NeeoDeviceChannel down = channel(NeeoDeviceChannelKind.TRIGGER, "keys", 2, "Down");
        final NeeoDeviceChannel power = channel(NeeoDeviceChannelKind.TRIGGER, "power", 1, "Power");
        final NeeoDeviceChannel mute = channel(NeeoDeviceChannelKind.ITEM, "TV_Mute", 1, "Mute");
        final NeeoDevice device = device("TV", up, down, power, mute);

        final String file = NeeoRulesTemplate.createFile(device);

        assertEquals(2, count(file, "rules.JSRule("));
        assertEquals(1, count(file, "triggers.ChannelEventTrigger('mqtt:topic:tv:keys')"));
        assertEquals(1, count(file, "triggers.ChannelEventTrigger('mqtt:topic:tv:power')"));
        assertEquals(0, count(file, "TV_Mute"));

        final String rule = NeeoRulesTemplate.createUiRule(device);

        assertEquals(1, count(rule, "  neeo-mqtt-topic-tv:\n"));
        assertEquals(1, count(rule, "channelUID: 'mqtt:topic:tv:keys'"));
        assertEquals(1, count(rule, "channelUID: 'mqtt:topic:tv:power'"));
        assertEquals(1, count(rule, "case 'mqtt:topic:tv:keys':"));
        assertEquals(1, count(rule, "case 'mqtt:topic:tv:power':"));
        assertEquals(1, count(rule, "- id: \"3\"\n        type: script.ScriptAction"));
        assertEquals(0, count(rule, "TV_Mute"));
    }

    @Test
    public void namesAreEscaped() {
        final NeeoDevice device = device("Mark's\nTV\\", channel(NeeoDeviceChannelKind.TRIGGER, "power", 1, "Power"));

        final String file = NeeoRulesTemplate.createFile(device);

        assertEquals(1, count(file, "// Example rules for Mark's TV\\\n"));
        assertEquals(1, count(file, "name: 'Mark\\'s TV\\\\ power'"));
        assertEquals(1, count(NeeoRulesTemplate.createUiRule(device), "label: 'Mark''s TV\\'\n"));
    }

    private static int count(String text, String part) {
        return text.split(Pattern.quote(part), -1).length - 1;
    }
}
