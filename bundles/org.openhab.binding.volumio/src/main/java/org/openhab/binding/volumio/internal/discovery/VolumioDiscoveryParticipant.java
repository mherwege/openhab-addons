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

import static org.openhab.binding.volumio.internal.VolumioBindingConstants.THING_TYPE_VOLUMIO;

import java.net.InetAddress;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.jmdns.ServiceInfo;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.volumio.internal.VolumioBindingConstants;
import org.openhab.core.config.discovery.DiscoveryResult;
import org.openhab.core.config.discovery.DiscoveryResultBuilder;
import org.openhab.core.config.discovery.mdns.MDNSDiscoveryParticipant;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingRegistry;
import org.openhab.core.thing.ThingTypeUID;
import org.openhab.core.thing.ThingUID;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * @author Patrick Sernetz - Initial contribution
 * @author Chris Wohlbrecht - Adaption for openHAB 3
 * @author Michael Loercher - Adaption for openHAB 3
 */
@NonNullByDefault
@Component(configurationPid = "discovery.volumio")
public class VolumioDiscoveryParticipant implements MDNSDiscoveryParticipant {

    private static final Pattern IPV4_ADDRESS = Pattern.compile("\\d+\\.\\d+\\.\\d+\\.\\d+");

    private final Logger logger = LoggerFactory.getLogger(VolumioDiscoveryParticipant.class);

    private final ThingRegistry thingRegistry;

    @Activate
    public VolumioDiscoveryParticipant(final @Reference ThingRegistry thingRegistry) {
        this.thingRegistry = thingRegistry;
    }

    @Override
    public Set<ThingTypeUID> getSupportedThingTypeUIDs() {
        return Set.of(THING_TYPE_VOLUMIO);
    }

    @Override
    public String getServiceType() {
        return VolumioBindingConstants.DISCOVERY_SERVICE_TYPE;
    }

    @Override
    public @Nullable DiscoveryResult createResult(ServiceInfo serviceInfo) {
        String volumioName = serviceInfo.getPropertyString(VolumioBindingConstants.DISCOVERY_NAME_PROPERTY);
        Map<String, Object> properties = new HashMap<>();
        ThingUID thingUID = getThingUID(serviceInfo);

        logger.debug("Service Device: {}", serviceInfo);
        logger.debug("Thing UID: {}", thingUID);

        DiscoveryResult discoveryResult = null;
        if (thingUID != null) {
            Thing thing = thingRegistry.get(thingUID);
            if (thing == null) {
                properties.put(VolumioBindingConstants.CONFIG_PROPERTY_HOSTNAME, serviceInfo.getServer());
                properties.put(VolumioBindingConstants.CONFIG_PROPERTY_PORT, serviceInfo.getPort());
                properties.put(VolumioBindingConstants.CONFIG_PROPERTY_PROTOCOL, "http");
            } else {
                // the configuration of the thing is updated with these properties, so only return what has to change
                Object hostname = thing.getConfiguration().get(VolumioBindingConstants.CONFIG_PROPERTY_HOSTNAME);
                List<String> addresses = Stream.of(serviceInfo.getInet4Addresses()).map(InetAddress::getHostAddress)
                        .toList();
                properties.put(VolumioBindingConstants.CONFIG_PROPERTY_HOSTNAME,
                        getHostname(String.valueOf(hostname), serviceInfo.getServer(), addresses));
            }
            properties.put(VolumioBindingConstants.PROPERTY_UUID,
                    serviceInfo.getPropertyString(VolumioBindingConstants.DISCOVERY_UUID_PROPERTY));

            discoveryResult = DiscoveryResultBuilder.create(thingUID).withProperties(properties)
                    .withRepresentationProperty(VolumioBindingConstants.PROPERTY_UUID).withLabel(volumioName).build();
            logger.debug("DiscoveryResult: {}", discoveryResult);
        }
        return discoveryResult;
    }

    @Override
    public @Nullable ThingUID getThingUID(ServiceInfo serviceInfo) {
        Collections.list(serviceInfo.getPropertyNames()).forEach(s -> logger.debug("PropertyName: {}", s));

        String volumioName = serviceInfo.getPropertyString("volumioName");
        if (volumioName == null) {
            return null;
        }

        String uuid = serviceInfo.getPropertyString(VolumioBindingConstants.DISCOVERY_UUID_PROPERTY);
        if (uuid == null) {
            return null;
        }

        ThingUID existing = findThing(uuid);
        if (existing != null) {
            return existing;
        }

        String uuidAndServername = String.format("%s-%s", uuid, volumioName);
        logger.debug("return new ThingUID({}, {});", THING_TYPE_VOLUMIO, uuidAndServername);
        return new ThingUID(THING_TYPE_VOLUMIO, uuidAndServername);
    }

    /**
     * Finds the thing for a player, its UID can have an older UUID or name of the player
     */
    private @Nullable ThingUID findThing(String uuid) {
        for (Thing thing : thingRegistry.getAll()) {
            if (THING_TYPE_VOLUMIO.equals(thing.getThingTypeUID())
                    && uuid.equals(thing.getProperties().get(VolumioBindingConstants.PROPERTY_UUID))) {
                return thing.getUID();
            }
        }
        return null;
    }

    /**
     * Gets the hostname for an existing thing. It stays the same if it still is one of the player, or if the user chose
     * a name that isn't announced by the player.
     *
     * @param current the hostname or IP address in the configuration
     * @param server the hostname announced by the player
     * @param addresses the IP addresses announced by the player
     * @return the hostname or IP address to use
     */
    static String getHostname(String current, String server, List<String> addresses) {
        if (IPV4_ADDRESS.matcher(current).matches()) {
            return addresses.isEmpty() || addresses.contains(current) ? current : addresses.getFirst();
        }
        String name = withoutLastDot(current);
        return !name.endsWith(".local") || name.equals(withoutLastDot(server)) ? current : server;
    }

    private static String withoutLastDot(String hostname) {
        String name = hostname.toLowerCase(Locale.ROOT);
        return name.endsWith(".") ? name.substring(0, name.length() - 1) : name;
    }
}
