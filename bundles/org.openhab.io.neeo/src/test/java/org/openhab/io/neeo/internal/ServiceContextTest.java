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

import java.util.Dictionary;
import java.util.Hashtable;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.openhab.core.addon.AddonInfoRegistry;
import org.openhab.core.events.EventPublisher;
import org.openhab.core.io.transport.mdns.MDNSClient;
import org.openhab.core.items.ItemRegistry;
import org.openhab.core.net.NetworkAddressService;
import org.openhab.core.thing.ThingRegistry;
import org.openhab.core.thing.link.ItemChannelLinkRegistry;
import org.openhab.core.thing.type.ChannelTypeRegistry;
import org.openhab.core.thing.type.ThingTypeRegistry;
import org.ops4j.pax.web.service.http.HttpService;
import org.osgi.service.component.ComponentContext;

/**
 * Tests the configuration in the {@link ServiceContext}
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class ServiceContextTest {

    @ParameterizedTest
    @CsvSource({ "false,false,false,false", "true,false,true,false", "false,true,false,true", "true,true,false,true" })
    public void allThingsAndAllEquipmentAreMutuallyExclusive(boolean cfgThings, boolean cfgEquipment, boolean things,
            boolean equipment) {
        final Dictionary<String, Object> properties = new Hashtable<>();
        properties.put("exposeAll", cfgThings);
        properties.put("exposeAllEquipment", cfgEquipment);
        final ComponentContext componentContext = mock(ComponentContext.class);
        when(componentContext.getProperties()).thenReturn(properties);

        final ServiceContext context = new ServiceContext(componentContext, mock(HttpService.class),
                mock(ItemRegistry.class), mock(AddonInfoRegistry.class), mock(ThingRegistry.class),
                mock(ThingTypeRegistry.class), mock(ItemChannelLinkRegistry.class), mock(ChannelTypeRegistry.class),
                mock(MDNSClient.class), mock(EventPublisher.class), mock(NetworkAddressService.class));

        assertEquals(things, context.isExposeAllThings());
        assertEquals(equipment, context.isExposeAllEquipment());
    }
}
