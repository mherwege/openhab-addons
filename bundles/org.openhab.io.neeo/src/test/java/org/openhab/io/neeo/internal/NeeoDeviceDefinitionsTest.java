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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openhab.core.items.ItemRegistry;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingRegistry;
import org.openhab.core.thing.ThingUID;
import org.openhab.io.neeo.internal.models.NeeoDevice;
import org.openhab.io.neeo.internal.models.NeeoDeviceType;
import org.openhab.io.neeo.internal.models.NeeoThingUID;

import com.google.gson.JsonParser;

/**
 * Tests finding the device for an adapter name received from the brain, which cuts off long names
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoDeviceDefinitionsTest {

    private static final String LONG_UID = "volumio:player:aa5b82be-f4a0-440e-b948-f63870ed772e-Volumio";
    private static final String CUT_OFF_NAME = "apt-volumio:player:aa5b82be-f4a0-440e-b948-f6387";

    @TempDir
    @NonNullByDefault({})
    Path tempDir;

    private final List<Thing> things = new ArrayList<>();
    private final ServiceContext context = mock(ServiceContext.class);

    @BeforeEach
    public void setUp() {
        final ThingRegistry thingRegistry = mock(ThingRegistry.class);
        when(thingRegistry.getAll()).thenReturn(things);
        when(context.getThingRegistry()).thenReturn(thingRegistry);
        final ItemRegistry itemRegistry = mock(ItemRegistry.class);
        when(itemRegistry.getItems()).thenReturn(List.of());
        when(context.getItemRegistry()).thenReturn(itemRegistry);
    }

    private NeeoDeviceDefinitions definitions(String... storedUids) {
        final NeeoDeviceDefinitions definitions = new NeeoDeviceDefinitions(context,
                tempDir.resolve("neeodefinitions.json").toFile(), tempDir.resolve("driverversions.json").toFile());
        for (String uid : storedUids) {
            definitions.put(device(uid, "MEDIAPLAYER"));
        }
        return definitions;
    }

    private static NeeoDevice device(String uid, String type) {
        return new NeeoDevice(new NeeoThingUID(uid), 1, NeeoDeviceType.parse(type), "openHAB", "Device", List.of(),
                null, null, null, null);
    }

    private void addThing(String uid) {
        final Thing thing = mock(Thing.class);
        when(thing.getUID()).thenReturn(new ThingUID(uid));
        things.add(thing);
    }

    @Test
    public void oneInvalidDefinitionDoesNotLoseTheOthers() throws IOException {
        definitions("mqtt:topic:tv", LONG_UID);
        final Path file = tempDir.resolve("neeodefinitions.json");
        final String content = Files.readString(file);
        final String invalid = content.replace(LONG_UID, "not a uid");
        Files.writeString(file, invalid);

        final NeeoDeviceDefinitions definitions = definitions();
        assertNotNull(definitions.getDevice(new NeeoThingUID("mqtt:topic:tv")));
        definitions.save();

        assertEquals(invalid, Files.readString(tempDir.resolve("neeodefinitions.json.invalid")));
        assertEquals(1, JsonParser.parseString(Files.readString(file)).getAsJsonArray().size());
    }

    @Test
    public void incompleteFileIsKept() throws IOException {
        final Path file = tempDir.resolve("neeodefinitions.json");
        Files.writeString(file, "[{\"uid\": \"mqtt:to");
        definitions().save();

        assertEquals("[{\"uid\": \"mqtt:to", Files.readString(tempDir.resolve("neeodefinitions.json.invalid")));
    }

    @Test
    public void completeNameIsUsedAsIs() {
        final NeeoDeviceDefinitions definitions = definitions(LONG_UID, "mqtt:topic:tv");

        assertEquals(new NeeoThingUID("mqtt:topic:tv"), definitions.getUid("apt-mqtt:topic:tv"));
        assertEquals(new NeeoThingUID(LONG_UID), definitions.getUid("apt-" + LONG_UID));
    }

    @Test
    public void cutOffNameIsCompleted() {
        assertEquals(48, CUT_OFF_NAME.length());
        assertEquals(new NeeoThingUID(LONG_UID), definitions(LONG_UID, "mqtt:topic:tv").getUid(CUT_OFF_NAME));
    }

    @Test
    public void nameCutOffAfterSeparatorIsCompleted() {
        final String uid = "neeo_io:virtual-with-a-very-long-thing-type:device";
        final String name = "apt-neeo_io:virtual-with-a-very-long-thing-type:";
        assertEquals(48, name.length());

        assertEquals(new NeeoThingUID(uid), definitions(uid).getUid(name));
    }

    @Test
    public void ambiguousNameHasNoMatch() {
        // without stored definitions, so without assigned names
        addThing(LONG_UID);
        addThing(LONG_UID + "2");

        assertNull(definitions().getUid(CUT_OFF_NAME));
    }

    @Test
    public void conflictingDeviceGetsItsOwnName() {
        final NeeoDeviceDefinitions definitions = definitions(LONG_UID);
        final NeeoDevice second = definitions.put(device(LONG_UID + "2", "MEDIAPLAYER"));
        final String name = second.getAdapterName();

        assertEquals(48, name.length());
        assertTrue(name.startsWith("apt-volumio:player:"));
        assertNotEquals(CUT_OFF_NAME, name);
        assertEquals(second.getUid(), definitions.getUid(name));

        // the first device keeps its name, and that isn't ambiguous
        assertEquals(new NeeoThingUID(LONG_UID), definitions.getUid(CUT_OFF_NAME));
        assertNull(definitions.put(device(LONG_UID, "MEDIAPLAYER")).getAssignedAdapterName());
    }

    @Test
    public void assignedNameIsKept() {
        final String first = "neeo_io:virtual:aa5b82be-f4a0-440e-b948-f63870ed772e-1";
        final String second = "neeo_io:virtual:aa5b82be-f4a0-440e-b948-f63870ed772e-2";
        final String name = definitions(first, second).put(device(second, "TV")).getAdapterName();
        assertEquals(48, name.length());

        // read from the file, also when there is no conflict anymore
        final NeeoDeviceDefinitions definitions = definitions();
        definitions.remove(new NeeoThingUID(first));
        assertEquals(new NeeoThingUID(second), definitions.getUid(name));
        assertEquals(name, definitions.put(device(second, "TV")).getAdapterName());
    }

    @Test
    public void nameIsOnlyAssignedForConflict() {
        final NeeoDevice changed = device(LONG_UID, "TV").withAssignedAdapterName("apt-other");
        assertNull(definitions("mqtt:topic:tv").put(changed).getAssignedAdapterName());

        // not on the brain, so no conflict
        final NeeoDeviceDefinitions definitions = definitions();
        definitions.put(device(LONG_UID + "2", NeeoDeviceType.EXCLUDE.toString()));
        addThing(LONG_UID + "3");
        when(context.isExposeNeeoBinding()).thenReturn(true);
        assertNull(definitions.put(device(LONG_UID, "TV")).getAssignedAdapterName());
    }

    @Test
    public void exactMatchIsPreferred() {
        final String uid = CUT_OFF_NAME.substring("apt-".length());
        addThing(LONG_UID);
        addThing(uid);

        assertEquals(new NeeoThingUID(uid), definitions().getUid(CUT_OFF_NAME));
    }

    @Test
    public void unknownNameIsNotCompleted() {
        final NeeoDeviceDefinitions definitions = definitions(LONG_UID);

        // one character shorter than the brain would make it, so not cut off
        final String shorter = CUT_OFF_NAME.substring(0, CUT_OFF_NAME.length() - 1);
        assertEquals(new NeeoThingUID(shorter), definitions.getUid(shorter));

        final String other = CUT_OFF_NAME.replace("volumio", "unknown");
        assertEquals(new NeeoThingUID(other), definitions.getUid(other));

        assertNull(definitions.getUid("not a thing"));
    }

    @Test
    public void thingWithoutDefinitionIsFound() {
        addThing(LONG_UID);

        assertEquals(new NeeoThingUID(LONG_UID), definitions().getUid(CUT_OFF_NAME));
    }

    @Test
    public void onlyExposedThingsAreInConflict() {
        addThing(LONG_UID);
        addThing(LONG_UID + "2");

        assertEquals(new NeeoThingUID(LONG_UID), definitions(LONG_UID).getUid(CUT_OFF_NAME));

        when(context.isExposeAllThings()).thenReturn(true);
        final NeeoDevice stored = definitions(LONG_UID).put(device(LONG_UID, "MEDIAPLAYER"));
        assertNotNull(stored.getAssignedAdapterName());
    }
}
