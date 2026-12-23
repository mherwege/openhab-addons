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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openhab.core.items.Item;
import org.openhab.core.library.items.StringItem;
import org.openhab.core.library.items.SwitchItem;
import org.openhab.core.thing.Channel;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingRegistry;
import org.openhab.core.thing.ThingTypeUID;
import org.openhab.core.thing.ThingUID;
import org.openhab.core.thing.binding.builder.ChannelBuilder;
import org.openhab.core.thing.binding.builder.ThingBuilder;
import org.openhab.core.thing.link.ItemChannelLinkRegistry;
import org.openhab.core.thing.type.ChannelKind;
import org.openhab.core.thing.type.ChannelTypeRegistry;
import org.openhab.core.thing.type.ChannelTypeUID;
import org.openhab.io.neeo.internal.ServiceContext;

/**
 * Tests merging a stored {@link NeeoDevice} definition with the current state of its {@link Thing}
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoDeviceMergeTest {

    private static final ThingTypeUID THING_TYPE = new ThingTypeUID("lghorizon", "box");
    private static final ThingUID THING_UID = new ThingUID(THING_TYPE, "settopbox");
    private static final ChannelTypeUID CHANNEL_TYPE = new ChannelTypeUID("lghorizon", "dummy");

    private final ChannelTypeRegistry channelTypeRegistry = mock(ChannelTypeRegistry.class);
    private final ItemChannelLinkRegistry linkRegistry = mock(ItemChannelLinkRegistry.class);
    private final List<Channel> thingChannels = new ArrayList<>();

    @BeforeEach
    public void setUp() {
        when(linkRegistry.getLinkedItems(any())).thenReturn(Set.of());
    }

    private Channel addChannel(String id, Item... items) {
        final Channel channel = ChannelBuilder.create(new ChannelUID(THING_UID, id)).withType(CHANNEL_TYPE).build();
        thingChannels.add(channel);
        when(linkRegistry.getLinkedItems(channel.getUID()))
                .thenReturn(Arrays.stream(items).collect(Collectors.toSet()));
        return channel;
    }

    private void addTriggerChannel(String id) {
        thingChannels.add(ChannelBuilder.create(new ChannelUID(THING_UID, id)).withKind(ChannelKind.TRIGGER)
                .withType(CHANNEL_TYPE).build());
    }

    private Thing thing() {
        return ThingBuilder.create(THING_TYPE, THING_UID).withLabel("Set-top box").withChannels(thingChannels).build();
    }

    private static NeeoDeviceChannel itemChannel(String itemName, int nbr, NeeoCapabilityType type, String label) {
        return new NeeoDeviceChannel(NeeoDeviceChannelKind.ITEM, itemName, nbr, type, ItemSubType.NONE, label, null,
                null);
    }

    private static NeeoDeviceChannel triggerChannel(String channelId, NeeoCapabilityType type) {
        return new NeeoDeviceChannel(NeeoDeviceChannelKind.TRIGGER, channelId, 1, type, ItemSubType.NONE, channelId, "",
                null);
    }

    private static NeeoDevice stored(NeeoDeviceChannel... channels) {
        return new NeeoDevice(new NeeoThingUID(THING_UID), 3, NeeoDeviceType.parse("MEDIAPLAYER"), "openHAB",
                "Old label", List.of(channels), null, null, null, null);
    }

    private static @Nullable NeeoDeviceChannel find(NeeoDevice device, String itemName, int nbr) {
        return device.getChannel(itemName, ItemSubType.NONE, nbr);
    }

    @Test
    public void newlyLinkedItemsAreAddedAsExcludedAndMappingsAreKept() {
        addChannel("power", new SwitchItem("Box_Power"));
        addChannel("player", new StringItem("Box_Player"));
        addChannel("channel-up", new SwitchItem("Box_ChannelUp"));
        addChannel("key-code", new StringItem("Box_KeyCode"));

        final NeeoDevice device = stored(itemChannel("Box_Power", 1, NeeoCapabilityType.SWITCH, "Power"),
                itemChannel("Box_Player", 1, NeeoCapabilityType.EXCLUDE, "Player"));

        final NeeoDevice merged = device.merge(thing(), channelTypeRegistry, linkRegistry, false);

        assertEquals(4, merged.getChannels().size());
        final NeeoDeviceChannel power = find(merged, "Box_Power", 1);
        assertNotNull(power);
        assertEquals(NeeoCapabilityType.SWITCH, power.getType());
        assertEquals("Power", power.getLabel());

        final NeeoDeviceChannel channelUp = find(merged, "Box_ChannelUp", 1);
        assertNotNull(channelUp);
        assertEquals(NeeoCapabilityType.EXCLUDE, channelUp.getType());
        assertNotNull(find(merged, "Box_KeyCode", 1));

        // only the mapped channel is exposed, device level settings are kept, label follows the thing
        assertEquals(1, merged.getExposedChannels().length);
        assertEquals(3, merged.getDriverVersion());
        assertEquals(device.getType(), merged.getType());
        assertEquals("Set-top box", merged.getName());
    }

    @Test
    public void unlinkedOrDeletedItemsAreDropped() {
        // Box_Info was unlinked, Box_Stop was deleted (link registry no longer resolves it), so only power remains
        addChannel("power", new SwitchItem("Box_Power"));
        addChannel("info");
        addChannel("stop");

        final NeeoDevice device = stored(itemChannel("Box_Power", 1, NeeoCapabilityType.SWITCH, "Power"),
                itemChannel("Box_Info", 1, NeeoCapabilityType.BUTTON, "Info"),
                itemChannel("Box_Stop", 1, NeeoCapabilityType.BUTTON, "Stop"));

        final NeeoDevice merged = device.merge(thing(), channelTypeRegistry, linkRegistry, false);

        assertEquals(1, merged.getChannels().size());
        assertNotNull(find(merged, "Box_Power", 1));
        assertNull(find(merged, "Box_Info", 1));
        assertFalse(merged.isExposed("Box_Stop"));
    }

    @Test
    public void itemMovedToAnotherThingIsDropped() {
        addChannel("power", new SwitchItem("Box_Power"));
        // Other_Item still exists but is not linked to this thing anymore
        final NeeoDevice device = stored(itemChannel("Box_Power", 1, NeeoCapabilityType.SWITCH, "Power"),
                itemChannel("Other_Item", 1, NeeoCapabilityType.SWITCH, "Other"));

        final NeeoDevice merged = device.merge(thing(), channelTypeRegistry, linkRegistry, false);

        assertNull(find(merged, "Other_Item", 1));
    }

    @Test
    public void duplicatedChannelsOfLinkedItemAreKept() {
        addChannel("key-code", new StringItem("Box_KeyCode"));
        final NeeoDevice device = stored(itemChannel("Box_KeyCode", 1, NeeoCapabilityType.BUTTON, "Key 1"),
                itemChannel("Box_KeyCode", 2, NeeoCapabilityType.BUTTON, "Key 2"));

        final NeeoDevice merged = device.merge(thing(), channelTypeRegistry, linkRegistry, false);

        assertEquals(2, merged.getChannels().size());
        assertNotNull(find(merged, "Box_KeyCode", 2));
    }

    @Test
    public void itemLinkedToMultipleChannelsIsAddedOnce() {
        final SwitchItem item = new SwitchItem("Box_Enter");
        addChannel("enter", item);
        addChannel("ok", item);

        final NeeoDevice merged = stored().merge(thing(), channelTypeRegistry, linkRegistry, false);

        assertEquals(1, merged.getChannels().size());
    }

    @Test
    public void triggerChannelsAreMerged() {
        addTriggerChannel("button-a");
        addTriggerChannel("button-c");
        final NeeoDevice device = stored(triggerChannel("button-a", NeeoCapabilityType.BUTTON),
                triggerChannel("button-b", NeeoCapabilityType.BUTTON));

        final NeeoDevice merged = device.merge(thing(), channelTypeRegistry, linkRegistry, false);

        assertEquals(3, merged.getChannels().size());
        final NeeoDeviceChannel kept = find(merged, "button-a", 1);
        assertNotNull(kept);
        assertEquals(NeeoCapabilityType.BUTTON, kept.getType());
        // not a channel of the thing, so added by the user
        assertNotNull(find(merged, "button-b", 1));
        final NeeoDeviceChannel added = find(merged, "button-c", 1);
        assertNotNull(added);
        assertEquals(NeeoCapabilityType.EXCLUDE, added.getType());
    }

    @Test
    public void newTriggerChannelIsExposedWhenExposeAll() {
        addTriggerChannel("button-a");

        final NeeoDevice merged = stored().merge(thing(), channelTypeRegistry, linkRegistry, true);

        final NeeoDeviceChannel added = find(merged, "button-a", 1);
        assertNotNull(added);
        assertEquals(NeeoCapabilityType.BUTTON, added.getType());
    }

    @Test
    public void newLabelsDoNotClashWithStoredLabels() {
        final SwitchItem item = new SwitchItem("Box_Record");
        item.setLabel("Power");
        addChannel("power", new SwitchItem("Box_Power"));
        addChannel("record", item);
        final NeeoDevice device = stored(itemChannel("Box_Power", 1, NeeoCapabilityType.SWITCH, "Power"));

        final NeeoDevice merged = device.merge(thing(), channelTypeRegistry, linkRegistry, false);

        final NeeoDeviceChannel record = find(merged, "Box_Record", 1);
        assertNotNull(record);
        assertNotEquals("Power", record.getLabel());
    }

    @Test
    public void mergeWithContextUsesThingRegistry() {
        addChannel("power", new SwitchItem("Box_Power"));
        addChannel("info", new SwitchItem("Box_Info"));
        final ThingRegistry thingRegistry = mock(ThingRegistry.class);
        final ServiceContext context = mock(ServiceContext.class);
        when(context.getThingRegistry()).thenReturn(thingRegistry);
        when(context.getChannelTypeRegistry()).thenReturn(channelTypeRegistry);
        when(context.getItemChannelLinkRegistry()).thenReturn(linkRegistry);

        final NeeoDevice device = stored(itemChannel("Box_Power", 1, NeeoCapabilityType.SWITCH, "Power"));

        // thing was removed
        assertNull(device.merge(context));

        when(thingRegistry.get(THING_UID)).thenReturn(thing());
        final NeeoDevice merged = device.merge(context);
        assertNotNull(merged);
        assertNotNull(find(merged, "Box_Info", 1));
    }
}
