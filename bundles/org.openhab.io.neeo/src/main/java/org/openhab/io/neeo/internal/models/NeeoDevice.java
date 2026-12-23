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

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.items.Item;
import org.openhab.core.thing.Channel;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.link.ItemChannelLinkRegistry;
import org.openhab.core.thing.type.ChannelKind;
import org.openhab.core.thing.type.ChannelType;
import org.openhab.core.thing.type.ChannelTypeRegistry;
import org.openhab.io.neeo.internal.EquipmentModel;
import org.openhab.io.neeo.internal.NeeoUtil;
import org.openhab.io.neeo.internal.ServiceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The model representing a NEEO device
 *
 * @author Tim Roberts - Initial Contribution
 */
@NonNullByDefault
public class NeeoDevice {

    /** The logger */
    private final Logger logger = LoggerFactory.getLogger(NeeoDevice.class);

    /** The thing uid */
    private final NeeoThingUID uid;

    /** The device type */
    private final NeeoDeviceType type;

    /** The manufacturer */
    private final String manufacturer;

    /** The name */
    private final String name;

    /** The channels */
    private final List<NeeoDeviceChannel> channels = new ArrayList<>();

    /** The device capabilities ('alwaysOn', etc) */
    private final List<String> deviceCapabilities = new ArrayList<>();

    /** The device timings */
    private final NeeoDeviceTiming timing;

    /**
     * The specific name for the device, if null - NEEO will default it based on the type (ie "ACCESSORY", etc)
     */

    private final @Nullable String specificName;

    /**
     * The icon name to assign. If null, NEEO will default it to a standard icon based on the type
     */
    private final @Nullable String iconName;

    /**
     * The driver version for the device
     */
    private final int driverVersion;

    /**
     * The adapter name to use on the brain, if null the name follows from the uid
     */
    private final @Nullable String assignedAdapterName;

    /**
     * Creates the device from the given parameters
     *
     * @param thing the non-null thing
     * @param channels the non-null, possibly empty channels
     * @param type the device type
     * @param timing the possibly null device timings
     */
    public NeeoDevice(Thing thing, List<NeeoDeviceChannel> channels, NeeoDeviceType type,
            @Nullable NeeoDeviceTiming timing) {
        this(new NeeoThingUID(thing.getUID()), 0, type, "openHAB", thing.getLabel(), channels, timing, null, null,
                null);
    }

    /**
     * Creates the device from the given parameters
     *
     * @param uid the non-null uid
     * @param driverVersion the driver version for the device
     * @param type the non-null device type
     * @param manufacturer the non-empty manufacturer
     * @param name the non-empty name
     * @param channels the non-null, possibly empty list of channels
     * @param deviceTiming a possibly null device timings
     * @param deviceCapabilities a possibly null, possibly empty list of device capabilities
     * @param specificName a possibly null, possibly empty specific name
     * @param iconName a possibly null, possibly empty custom icon name
     */
    public NeeoDevice(NeeoThingUID uid, int driverVersion, NeeoDeviceType type, String manufacturer,
            @Nullable String name, List<NeeoDeviceChannel> channels, @Nullable NeeoDeviceTiming deviceTiming,
            @Nullable List<String> deviceCapabilities, @Nullable String specificName, @Nullable String iconName) {
        this(uid, driverVersion, type, manufacturer, name, channels, deviceTiming, deviceCapabilities, specificName,
                iconName, null);
    }

    /**
     * Creates the device from the given parameters
     *
     * @param uid the non-null uid
     * @param driverVersion the driver version for the device
     * @param type the non-null device type
     * @param manufacturer the non-empty manufacturer
     * @param name the non-empty name
     * @param channels the non-null, possibly empty list of channels
     * @param deviceTiming a possibly null device timings
     * @param deviceCapabilities a possibly null, possibly empty list of device capabilities
     * @param specificName a possibly null, possibly empty specific name
     * @param iconName a possibly null, possibly empty custom icon name
     * @param assignedAdapterName the adapter name to use on the brain, null to use the uid
     */
    public NeeoDevice(NeeoThingUID uid, int driverVersion, NeeoDeviceType type, String manufacturer,
            @Nullable String name, List<NeeoDeviceChannel> channels, @Nullable NeeoDeviceTiming deviceTiming,
            @Nullable List<String> deviceCapabilities, @Nullable String specificName, @Nullable String iconName,
            @Nullable String assignedAdapterName) {
        NeeoUtil.requireNotEmpty(manufacturer, "manufacturer is required");

        String powerSensorItem = null;
        final Set<String> uniqueLabels = new HashSet<>();
        final Map<Entry<String, ItemSubType>, Set<Integer>> uniqueIds = new HashMap<>();

        for (NeeoDeviceChannel channel : channels) {
            final String itemName = channel.getItemName();
            final Entry<String, ItemSubType> key = new AbstractMap.SimpleEntry<>(channel.getItemName(),
                    channel.getSubType());

            Set<Integer> ids = uniqueIds.get(key);
            if (ids == null) {
                ids = new HashSet<>();
                uniqueIds.put(key, ids);
            }

            final int channelNbr = channel.getChannelNbr();
            if (!ids.add(channelNbr)) {
                throw new IllegalArgumentException(
                        "Channel '" + itemName + "' didn't have a unique channel number: " + channelNbr);
            }

            if (channel.getType() != NeeoCapabilityType.EXCLUDE && channel.getKind() == NeeoDeviceChannelKind.ITEM) {
                final String label = channel.getLabel();
                if (uniqueLabels.contains(label)) {
                    throw new IllegalArgumentException(
                            "Channel '" + itemName + "' didn't have a unique label: " + label);
                }
                uniqueLabels.add(label);
            }

            if (channel.getType() == NeeoCapabilityType.SENSOR_POWER) {
                if (powerSensorItem != null) {
                    throw new IllegalArgumentException(
                            "Only 1 channel should be defined as a NEEO POWER type.  Channels: " + itemName + " and "
                                    + powerSensorItem + " were power types");
                }
                powerSensorItem = itemName;
            }
        }

        for (Entry<Entry<String, ItemSubType>, Set<Integer>> entry : uniqueIds.entrySet()) {
            if (!entry.getValue().contains(1)) {
                throw new IllegalArgumentException(
                        "Channel " + entry.getKey() + " doesn't have the original channel nbr (1)");
            }
        }

        this.uid = uid;
        this.driverVersion = driverVersion;
        this.type = type;
        this.manufacturer = manufacturer;
        this.name = name == null || name.isEmpty() ? "(N/A)" : name;
        this.specificName = specificName;
        this.iconName = iconName;
        this.assignedAdapterName = assignedAdapterName;
        this.channels.addAll(channels);
        this.timing = deviceTiming == null ? new NeeoDeviceTiming() : deviceTiming;
        if (deviceCapabilities != null) {
            this.deviceCapabilities.addAll(deviceCapabilities);
        }
    }

    /**
     * Gets the {@link NeeoThingUID}
     *
     * @return the {@link NeeoThingUID}
     */
    public NeeoThingUID getUid() {
        return uid;
    }

    /**
     * Gets the device type
     *
     * @return the device type
     */
    public NeeoDeviceType getType() {
        return type;
    }

    /**
     * Gets the manufacturer
     *
     * @return the manufacturer
     */
    public String getManufacturer() {
        return manufacturer;
    }

    /**
     * Gets the name
     *
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the specific name assigned to the device
     *
     * @return a possibly null, possibly empty specific name
     */
    public @Nullable String getSpecificName() {
        return specificName;
    }

    /**
     * Returns the custom icon assigned to the device
     *
     * @return a possibly null, possibly empty icon name
     */
    public @Nullable String getIconName() {
        return iconName;
    }

    /**
     * Returns the driver version for the device
     *
     * @return a non-null driver version
     */
    public int getDriverVersion() {
        return driverVersion;
    }

    /**
     * Returns a copy of this device with the given driver version
     *
     * @param driverVersion the driver version
     * @return this device if the driver version is the same, otherwise a new {@link NeeoDevice}
     */
    public NeeoDevice withDriverVersion(int driverVersion) {
        if (driverVersion == this.driverVersion) {
            return this;
        }
        return new NeeoDevice(uid, driverVersion, type, manufacturer, name, channels, timing, deviceCapabilities,
                specificName, iconName, assignedAdapterName);
    }

    /**
     * Returns the adapter name assigned to the device, because the name that follows from the uid was in use
     *
     * @return the assigned adapter name, null if the name follows from the uid
     */
    public @Nullable String getAssignedAdapterName() {
        return assignedAdapterName;
    }

    /**
     * Returns a copy of this device with the given adapter name
     *
     * @param adapterName the adapter name to use on the brain, null to use the uid
     * @return this device if the adapter name is the same, otherwise a new {@link NeeoDevice}
     */
    public NeeoDevice withAssignedAdapterName(@Nullable String adapterName) {
        if (Objects.equals(adapterName, assignedAdapterName)) {
            return this;
        }
        return new NeeoDevice(uid, driverVersion, type, manufacturer, name, channels, timing, deviceCapabilities,
                specificName, iconName, adapterName);
    }

    /**
     * Returns the adapter name to send to the brain
     *
     * @return the adapter name
     */
    public String getAdapterName() {
        final String adapterName = assignedAdapterName;
        return adapterName == null ? uid.getNeeoUID() : adapterName;
    }

    /**
     * Gets the channels (this is a disconnected array)
     *
     * @return the channels
     */
    public List<NeeoDeviceChannel> getChannels() {
        return Collections.unmodifiableList(channels);
    }

    /**
     * Gets the device timing or null if using the default values
     *
     * @return a possibly null {@link NeeoDeviceTiming}
     */
    public @Nullable NeeoDeviceTiming getDeviceTiming() {
        if (supportTiming(this)) {
            return timing;
        }
        return null;
    }

    /**
     * Gets the device capabilities
     *
     * @return a possibly empty list of device capabilities
     */
    public List<String> getDeviceCapabilities() {
        return Collections.unmodifiableList(deviceCapabilities);
    }

    /**
     * Returns all exposed channels
     *
     * @return a non-null array of {@link NeeoDeviceChannel}
     */
    public NeeoDeviceChannel[] getExposedChannels() {
        final List<NeeoDeviceChannel> exposedChannels = new ArrayList<>(channels.size());
        for (NeeoDeviceChannel channel : channels) {
            if (channel.getType() != NeeoCapabilityType.EXCLUDE && !channel.getType().toString().isEmpty()) {
                exposedChannels.add(channel);
            }
        }
        return exposedChannels.toArray(new NeeoDeviceChannel[0]);
    }

    /**
     * Determines if the given itemname has been exposed to the NEEO brain or not
     *
     * @param itemName a non-null, non-empty item name
     * @return true if exposed, false otherwise
     */
    public boolean isExposed(String itemName) {
        NeeoUtil.requireNotEmpty(itemName, "itemName cannot be empty");
        logger.trace("isExposed: {}", itemName);

        for (NeeoDeviceChannel channel : channels) {

            final boolean notExcluded = channel.getType() != NeeoCapabilityType.EXCLUDE;
            final boolean notEmpty = !channel.getType().toString().isEmpty();
            final boolean isItemMatch = itemName.equalsIgnoreCase(channel.getItemName());

            logger.trace("isExposed(channel): {} --- notExcluded({}) -- notEmpty({}) -- isItemMatch({}) -- {}",
                    itemName, notExcluded, notEmpty, isItemMatch, channel);
            if (notExcluded && notEmpty && isItemMatch) {
                return true;
            }
        }

        logger.trace("isExposed (FALSE): {}", itemName);
        return false;
    }

    /**
     * Gets the channel for the given item name (and channel number)
     *
     * @param itemName the non-empty item name
     * @param subType the non-null sub type
     * @param channelNbr the channel nbr
     * @return the channel or null if none found
     */
    public @Nullable NeeoDeviceChannel getChannel(String itemName, ItemSubType subType, int channelNbr) {
        NeeoUtil.requireNotEmpty(itemName, "itemName cannot be empty");

        for (NeeoDeviceChannel channel : channels) {
            if (itemName.equalsIgnoreCase(channel.getItemName()) && channel.getSubType() == subType
                    && channel.getChannelNbr() == channelNbr) {
                return channel;
            }
        }
        return null;
    }

    /**
     * Merges the latest {@link Thing} or equipment into this device to create a new {@link NeeoDevice} that includes
     * any changes from when it was defined to now (like channels being added or removed) or a new label
     *
     * @param context the non-null service context
     * @return the new {@link NeeoDevice} or null if the {@link Thing} or equipment doesn't exist anymore
     */
    public @Nullable NeeoDevice merge(ServiceContext context) {
        if (uid.isVirtual()) {
            return this;
        }

        if (uid.isEquipment()) {
            final Item equipment = EquipmentModel.get(context.getItemRegistry(), uid);
            return equipment == null ? null : mergeEquipment(equipment, context.isExposeAllEquipment());
        }

        final Thing thing = context.getThingRegistry().get(uid.asThingUID());
        if (thing == null) {
            return null;
        }

        return merge(thing, context.getChannelTypeRegistry(), context.getItemChannelLinkRegistry(),
                context.isExposeAllThings());
    }

    /**
     * Merges the given {@link Thing} into this device. Stored channels keep their mapping as long as their item is
     * still linked to a channel of the thing, others are dropped. Stored trigger channels are always kept, as the user
     * can add trigger channels that don't exist in the thing. Items newly linked to the thing, and new trigger
     * channels, are added unmapped (excluded) unless exposeAll is set.
     *
     * @param thing the non-null thing this device represents
     * @param channelTypeRegistry the non-null channel type registry
     * @param linkRegistry the non-null item channel link registry
     * @param exposeAll whether new channels should get a guessed capability type instead of being excluded
     * @return the new, merged {@link NeeoDevice}
     */
    NeeoDevice merge(Thing thing, ChannelTypeRegistry channelTypeRegistry, ItemChannelLinkRegistry linkRegistry,
            boolean exposeAll) {
        // Snapshot of what the thing currently offers: linked items (per channel) and trigger channel ids
        final Map<String, Entry<Item, Channel>> linkedItems = new LinkedHashMap<>();
        final Map<String, Channel> triggerChannels = new LinkedHashMap<>();
        for (Channel channel : thing.getChannels()) {
            if (channel.getKind() == ChannelKind.TRIGGER) {
                triggerChannels.put(channel.getUID().getId(), channel);
            } else {
                for (Item item : linkRegistry.getLinkedItems(channel.getUID())) {
                    linkedItems.putIfAbsent(item.getName(), new AbstractMap.SimpleImmutableEntry<>(item, channel));
                }
            }
        }

        final Set<String> knownNames = new HashSet<>();
        final Set<String> existingLabels = new HashSet<>();
        final List<NeeoDeviceChannel> newChannels = new ArrayList<>();

        // Keep stored channels (and their mapping) that still exist, drop the others
        for (NeeoDeviceChannel c : channels) {
            if (c.getKind() == NeeoDeviceChannelKind.TRIGGER || linkedItems.containsKey(c.getItemName())) {
                knownNames.add(c.getItemName());
                newChannels.add(c);
                existingLabels.add(c.getLabel());
            } else {
                logger.debug("Dropping {} from device {}: no longer linked to the thing", c.getItemName(), uid);
            }
        }

        // Add any new trigger channels
        for (Entry<String, Channel> entry : triggerChannels.entrySet()) {
            if (knownNames.add(entry.getKey())) {
                newChannels.addAll(NeeoDeviceChannel.from(entry.getValue(),
                        exposeAll ? NeeoCapabilityType.BUTTON : NeeoCapabilityType.EXCLUDE, ItemSubType.NONE,
                        existingLabels));
            }
        }

        // Add any newly linked items
        for (Entry<String, Entry<Item, Channel>> entry : linkedItems.entrySet()) {
            if (knownNames.add(entry.getKey())) {
                final Item item = entry.getValue().getKey();
                final Channel channel = entry.getValue().getValue();
                final @Nullable ChannelType channelType = channelTypeRegistry
                        .getChannelType(channel.getChannelTypeUID());
                newChannels.addAll(NeeoDeviceChannel.from(item, channel, channelType,
                        exposeAll ? NeeoCapabilityType.guessType(channelType) : NeeoCapabilityType.EXCLUDE,
                        existingLabels));
            }
        }

        return with(thing.getLabel(), newChannels);
    }

    /**
     * Merges the given equipment into this device. Stored channels keep their mapping as long as their item is still a
     * point of the equipment, others are dropped. New points are added unmapped (excluded) unless exposeAll is set.
     * Trigger channels are always kept, as they are added by the user.
     *
     * @param equipment the non-null equipment this device represents
     * @param exposeAll whether new points should get the suggested capability type instead of being excluded
     * @return the new, merged {@link NeeoDevice}
     */
    NeeoDevice mergeEquipment(Item equipment, boolean exposeAll) {
        final Map<Item, String> points = EquipmentModel.getPoints(equipment);
        final Set<String> pointNames = points.keySet().stream().map(Item::getName).collect(Collectors.toSet());

        final Set<String> knownNames = new HashSet<>();
        final Set<String> existingLabels = new HashSet<>();
        final List<NeeoDeviceChannel> newChannels = new ArrayList<>();
        for (NeeoDeviceChannel c : channels) {
            if (c.getKind() == NeeoDeviceChannelKind.TRIGGER) {
                newChannels.add(c);
            } else if (pointNames.contains(c.getItemName())) {
                knownNames.add(c.getItemName());
                newChannels.add(c);
                existingLabels.add(c.getLabel());
            } else {
                logger.debug("Dropping {} from device {}: no longer a point of the equipment", c.getItemName(), uid);
            }
        }

        for (Entry<Item, String> point : points.entrySet()) {
            if (!knownNames.contains(point.getKey().getName())) {
                newChannels.addAll(NeeoDeviceChannel.from(point.getKey(), point.getValue(), exposeAll, existingLabels));
            }
        }

        return with(EquipmentModel.getLabel(equipment), newChannels);
    }

    private NeeoDevice with(@Nullable String newName, List<NeeoDeviceChannel> newChannels) {
        return new NeeoDevice(uid, driverVersion, type, manufacturer, newName, newChannels, timing, deviceCapabilities,
                specificName, iconName, assignedAdapterName);
    }

    /**
     * Helper method to determine if the device supports timing or not
     *
     * @param device a non-null device to check
     * @return true if it support timing, false otherwise
     */
    private static boolean supportTiming(NeeoDevice device) {
        return !NeeoDeviceType.EXCLUDE.equals(device.type) && !NeeoDeviceType.ACCESSOIRE.equals(device.type)
                && !NeeoDeviceType.LIGHT.equals(device.type);
    }
}
