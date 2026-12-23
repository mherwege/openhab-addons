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
import static org.mockito.Mockito.*;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openhab.core.items.GenericItem;
import org.openhab.core.items.GroupItem;
import org.openhab.core.items.ItemNotFoundException;
import org.openhab.core.items.ItemRegistry;
import org.openhab.core.library.items.ColorItem;
import org.openhab.core.library.items.DimmerItem;
import org.openhab.core.library.items.PlayerItem;
import org.openhab.core.library.items.RollershutterItem;
import org.openhab.core.library.items.StringItem;
import org.openhab.core.library.items.SwitchItem;
import org.openhab.core.semantics.Equipment;
import org.openhab.core.semantics.Point;
import org.openhab.core.semantics.SemanticTags;
import org.openhab.core.thing.ThingRegistry;
import org.openhab.core.thing.link.ItemChannelLinkRegistry;
import org.openhab.io.neeo.internal.models.ItemSubType;
import org.openhab.io.neeo.internal.models.NeeoCapabilityType;
import org.openhab.io.neeo.internal.models.NeeoDevice;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannel;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannelKind;
import org.openhab.io.neeo.internal.models.NeeoDeviceType;
import org.openhab.io.neeo.internal.models.NeeoThingUID;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

/**
 * Tests using the equipment in the semantic model as devices
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class EquipmentModelTest {

    private static final NeeoThingUID UID = new NeeoThingUID("neeo_io:equipment:TV");

    /** The tags of openHAB are only available when its tag registry runs */
    private interface Television extends Equipment {
    }

    private interface Status extends Point {
    }

    @TempDir
    @NonNullByDefault({})
    Path tempDir;

    private final GroupItem tv = tag(new GroupItem("TV"), "TV set", "Television");
    private final GroupItem receiver = tag(new GroupItem("Receiver"), "Receiver", "Equipment");
    private final SwitchItem power = tag(new SwitchItem("TV_Power"), "Power", "Point");
    private final DimmerItem volume = tag(new DimmerItem("Receiver_Volume"), "Volume", "Point");

    private final ItemRegistry itemRegistry = mock(ItemRegistry.class);
    private final ServiceContext context = mock(ServiceContext.class);

    @BeforeEach
    public void setUp() {
        SemanticTags.addTagSet("Television", Television.class);
        SemanticTags.addTagSet("Status", Status.class);

        tv.addMember(receiver);
        tv.addMember(power);
        tv.addMember(new StringItem("TV_NotInModel"));
        receiver.addMember(volume);

        final ThingRegistry thingRegistry = mock(ThingRegistry.class);
        when(thingRegistry.getAll()).thenReturn(List.of());
        when(context.getThingRegistry()).thenReturn(thingRegistry);
        when(itemRegistry.getItems()).thenReturn(List.of(tv, receiver, power, volume));
        when(itemRegistry.get("TV")).thenReturn(tv);
        when(context.getItemRegistry()).thenReturn(itemRegistry);
    }

    private static <T extends GenericItem> T tag(T item, String label, String tag) {
        item.setLabel(label);
        item.addTag(tag);
        return item;
    }

    private NeeoDeviceDefinitions definitions() {
        final File definitions = tempDir.resolve("neeodefinitions.json").toFile();
        return new NeeoDeviceDefinitions(context, definitions, tempDir.resolve("driverversions.json").toFile());
    }

    private static NeeoDevice device(NeeoDeviceDefinitions definitions) {
        final NeeoDevice device = find(definitions);
        assertNotNull(device);
        return device;
    }

    private static @Nullable NeeoDevice find(NeeoDeviceDefinitions definitions) {
        return definitions.getAllDevices().stream().filter(d -> UID.equals(d.getUid())).findFirst().orElse(null);
    }

    private static NeeoDevice stored(NeeoDeviceChannel... channels) {
        return new NeeoDevice(UID, 1, NeeoDeviceType.parse("TV"), "openHAB", "Old label", List.of(channels), null, null,
                null, null);
    }

    private static NeeoDeviceChannel channel(NeeoDeviceChannelKind kind, String name, String label) {
        return new NeeoDeviceChannel(kind, name, 1, NeeoCapabilityType.BUTTON, ItemSubType.NONE, label, "", null);
    }

    @Test
    public void equipmentIsAnExcludedDevice() {
        final NeeoDeviceDefinitions definitions = definitions();

        // the receiver inside the tv set is a device too
        assertEquals(2, definitions.getAllDevices().size());
        final NeeoDevice device = device(definitions);
        assertEquals("TV set", device.getName());
        assertEquals(NeeoDeviceType.EXCLUDE, device.getType());
        assertEquals(0, device.getExposedChannels().length);
        assertTrue(definitions.getExposed().isEmpty());
        assertEquals(List.of("Power", "Receiver Volume"),
                device.getChannels().stream().map(NeeoDeviceChannel::getLabel).toList());
        assertNotNull(definitions.getDevice(UID));
    }

    @Test
    public void allEquipmentCanBeExposed() {
        when(context.isExposeAllEquipment()).thenReturn(true);
        receiver.addGroupName("TV");
        final NeeoDeviceDefinitions definitions = definitions();

        // not the receiver, its points are already exposed by the tv set
        final List<NeeoDevice> exposed = definitions.getExposed();
        assertEquals(1, exposed.size());
        assertEquals(UID, exposed.get(0).getUid());
        assertEquals("TV", exposed.get(0).getType().toString());
        assertEquals(List.of(NeeoCapabilityType.SWITCH, NeeoCapabilityType.SLIDER),
                exposed.get(0).getChannels().stream().map(NeeoDeviceChannel::getType).toList());
    }

    @Test
    public void changesOfEquipmentExposedByDefaultAreSent() {
        final NeeoDeviceKeys keys = mock(NeeoDeviceKeys.class);
        when(keys.getBoundUids()).thenReturn(Set.of(UID));

        // on the brain, but not exposed anymore
        final NeeoDeviceDefinitions excluded = definitions();
        assertFalse(excluded.isBound(keys, "TV_Power"));
        assertTrue(excluded.getBound(keys).isEmpty());

        // exposed without a stored definition
        when(context.isExposeAllEquipment()).thenReturn(true);
        final NeeoDeviceDefinitions exposed = definitions();
        assertTrue(exposed.isBound(keys, "TV_Power"));
        assertFalse(exposed.isBound(keys, "TV_NotInModel"));
        assertEquals(1, exposed.getBound(keys, "TV_Power").size());
        assertEquals(2, exposed.getBound(keys).size());

        // not on the brain
        when(keys.getBoundUids()).thenReturn(Set.of());
        assertFalse(exposed.isBound(keys, "TV_Power"));
    }

    @Test
    public void storedEquipmentFollowsTheModel() {
        final NeeoDeviceDefinitions definitions = definitions();
        definitions.put(stored(channel(NeeoDeviceChannelKind.ITEM, "TV_Power", "POWER TOGGLE"),
                channel(NeeoDeviceChannelKind.ITEM, "TV_Removed", "Removed"),
                channel(NeeoDeviceChannelKind.TRIGGER, "movie", "Movie")));
        tv.setLabel("New label");

        final NeeoDevice device = device(definitions);
        assertEquals("New label", device.getName());
        assertEquals("TV", device.getType().toString());
        assertEquals(List.of("POWER TOGGLE", "Movie", "Receiver Volume"),
                device.getChannels().stream().map(NeeoDeviceChannel::getLabel).toList());
        // new points are excluded
        assertEquals(2, device.getExposedChannels().length);
        assertEquals(1, definitions.getExposed().size());
    }

    @Test
    public void dashboardGetsSuggestedTypes() throws ItemNotFoundException {
        tv.removeMember(power);
        when(itemRegistry.getItem("Receiver_Volume")).thenReturn(volume);
        when(context.getItemChannelLinkRegistry()).thenReturn(mock(ItemChannelLinkRegistry.class));

        final Gson gson = NeeoUtil.createNeeoDeviceGsonBuilder(null, context).create();
        final JsonObject json = gson.toJsonTree(device(definitions())).getAsJsonObject();

        assertEquals("equipment", json.get("thingType").getAsString());
        assertEquals("TV", json.get("suggestedType").getAsString());
        final JsonObject channel = json.getAsJsonArray("channels").get(0).getAsJsonObject();
        assertEquals("slider", channel.get("suggestedType").getAsString());
        assertEquals("Receiver#Volume", channel.get("itemLabel").getAsString());
        assertEquals("", channel.get("type").getAsString());
    }

    @Test
    public void definitionIsKeptWhenTheEquipmentIsMissing() {
        definitions().put(stored(channel(NeeoDeviceChannelKind.ITEM, "TV_Power", "Power")));

        when(itemRegistry.get("TV")).thenReturn(new GroupItem("TV"));
        assertNotUsed(definitions()); // no equipment tag
        when(itemRegistry.get("TV")).thenReturn(null);
        assertNotUsed(definitions()); // no item

        when(itemRegistry.get("TV")).thenReturn(tv);
        assertEquals("TV", device(definitions()).getType().toString());
    }

    private static void assertNotUsed(NeeoDeviceDefinitions definitions) {
        assertNull(find(definitions));
        assertTrue(definitions.getExposed().isEmpty());
        definitions.save();
    }

    @Test
    public void equipmentWithoutGroupIsItsOwnPoint() {
        final SwitchItem plug = tag(new SwitchItem("Plug"), "Plug", "Equipment");
        assertEquals(List.of(plug), List.copyOf(EquipmentModel.getPoints(plug).keySet()));

        // no double label when it is inside another equipment
        tv.addMember(plug);
        assertEquals("", EquipmentModel.getPoints(tv).get(plug));
    }

    @Test
    public void circularGroupsAreHandled() {
        receiver.addMember(tv);

        assertEquals(2, EquipmentModel.getPoints(tv).size());
    }

    @Test
    public void typesAreSuggested() {
        assertEquals("TV", EquipmentModel.suggestDeviceType(tv).toString());
        assertEquals(NeeoDeviceType.ACCESSOIRE, EquipmentModel.suggestDeviceType(receiver));

        assertEquals(NeeoCapabilityType.SWITCH, EquipmentModel.suggestCapabilityType(power, ItemSubType.NONE));
        assertEquals(NeeoCapabilityType.SLIDER, EquipmentModel.suggestCapabilityType(volume, ItemSubType.NONE));
        final RollershutterItem blinds = new RollershutterItem("Blinds");
        assertEquals(NeeoCapabilityType.SLIDER, EquipmentModel.suggestCapabilityType(blinds, ItemSubType.NONE));
        final SwitchItem status = tag(new SwitchItem("Status"), "Status", "Status");
        assertEquals(NeeoCapabilityType.TEXTLABEL, EquipmentModel.suggestCapabilityType(status, ItemSubType.NONE));
        final ColorItem color = new ColorItem("Color");
        assertEquals(NeeoCapabilityType.EXCLUDE, EquipmentModel.suggestCapabilityType(color, ItemSubType.HUE));
        assertEquals(NeeoCapabilityType.SLIDER, EquipmentModel.suggestCapabilityType(color, ItemSubType.BRIGHTNESS));
        assertEquals(NeeoCapabilityType.EXCLUDE,
                EquipmentModel.suggestCapabilityType(new PlayerItem("Player"), ItemSubType.NONE));
    }
}
