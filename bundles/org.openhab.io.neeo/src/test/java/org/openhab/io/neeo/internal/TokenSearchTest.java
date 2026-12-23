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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import java.nio.file.Path;
import java.util.Dictionary;
import java.util.Hashtable;
import java.util.List;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openhab.core.items.ItemRegistry;
import org.openhab.core.thing.ThingRegistry;
import org.openhab.io.neeo.internal.models.ItemSubType;
import org.openhab.io.neeo.internal.models.NeeoCapabilityType;
import org.openhab.io.neeo.internal.models.NeeoDevice;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannel;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannelKind;
import org.openhab.io.neeo.internal.models.NeeoDeviceType;
import org.openhab.io.neeo.internal.models.NeeoThingUID;
import org.osgi.service.component.ComponentContext;

/**
 * Tests the search for devices
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class TokenSearchTest {

    @TempDir
    @NonNullByDefault({})
    Path tempDir;

    private List<String> search(int limit, String query, String... names) {
        final Dictionary<String, Object> properties = new Hashtable<>();
        properties.put("searchLimit", limit);
        final ComponentContext componentContext = mock(ComponentContext.class);
        when(componentContext.getProperties()).thenReturn(properties);

        final ThingRegistry thingRegistry = mock(ThingRegistry.class);
        when(thingRegistry.getAll()).thenReturn(List.of());
        final ItemRegistry itemRegistry = mock(ItemRegistry.class);
        when(itemRegistry.getItems()).thenReturn(List.of());

        final ServiceContext context = mock(ServiceContext.class);
        when(context.getComponentContext()).thenReturn(componentContext);
        when(context.getThingRegistry()).thenReturn(thingRegistry);
        when(context.getItemRegistry()).thenReturn(itemRegistry);
        final NeeoDeviceDefinitions definitions = new NeeoDeviceDefinitions(context,
                tempDir.resolve("neeodefinitions.json").toFile(), tempDir.resolve("driverversions.json").toFile());
        when(context.getDefinitions()).thenReturn(definitions);

        for (int i = 0; i < names.length; i++) {
            definitions.put(device("device" + i, names[i]));
        }
        return new TokenSearch(context, 0.5).search(query).getDevices().stream().map(d -> d.getItem().getName())
                .toList();
    }

    private static NeeoDevice device(String id, String name) {
        final NeeoDeviceChannel channel = new NeeoDeviceChannel(NeeoDeviceChannelKind.ITEM, "Item", 1,
                NeeoCapabilityType.SWITCH, ItemSubType.NONE, "Item", null, null);
        return new NeeoDevice(new NeeoThingUID("virtual", id), 1, NeeoDeviceType.parse("TV"), "openHAB", name,
                List.of(channel), null, null, null, null);
    }

    @Test
    public void bestMatchIsFirst() {
        assertEquals(List.of("Kitchen TV", "Kitchen", "TV"), search(10, "Kitchen TV", "Kitchen", "Kitchen TV", "TV"));
    }

    @Test
    public void bestMatchIsKeptWithinTheLimit() {
        assertEquals(List.of("Kitchen TV"), search(1, "Kitchen TV", "Kitchen", "Kitchen TV", "TV"));
    }
}
