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

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.CRC32;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.items.Item;
import org.openhab.core.thing.Thing;
import org.openhab.io.neeo.internal.models.NeeoDevice;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannel;
import org.openhab.io.neeo.internal.models.NeeoDeviceType;
import org.openhab.io.neeo.internal.models.NeeoThingUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

/**
 * This class manages device definitions. Device definitions map openHAB things/channels to NEEO device/capabilities.
 * All device definition changes are saved to a JSON file in the user data folder.
 *
 * @author Tim Roberts - Initial Contribution
 */
@NonNullByDefault
public class NeeoDeviceDefinitions {

    /** The logger */
    private final Logger logger = LoggerFactory.getLogger(NeeoDeviceDefinitions.class);

    /** Cross reference between a ThingUID and a NeeoDevice */
    private final ConcurrentHashMap<NeeoThingUID, NeeoDevice> uidToDevice = new ConcurrentHashMap<>();

    /** The gson used to save/restore device definitions */
    private final Gson gson = NeeoUtil.createNeeoDeviceGsonBuilder().create();

    /** The service context */
    private final ServiceContext context;

    /** The openHAB to NEEO converter */
    private final OpenHabToDeviceConverter converter;

    /** Whether the default is to expose all things (as accessories) */
    private final boolean exposeAllThings;

    /** Whether the default is to expose all equipment */
    private final boolean exposeAllEquipment;

    /** Whether the default is to expose all NEEO bindings devices (as accessories) */
    private final boolean exposeNeeoBinding;

    /** The file we store definitions in */
    private final File file;

    /** The highest driver version per thing, kept when a definition is deleted */
    private final DriverVersions driverVersions;

    /**
     * Create the object based on the {@link ServiceContext} and will read the definitions from the {@link #file}
     *
     * @param context the non-null {@link ServiceContext}
     */
    NeeoDeviceDefinitions(ServiceContext context) {
        this(context, new File(NeeoConstants.FILENAME_DEVICEDEFINITIONS),
                new File(NeeoConstants.FILENAME_DRIVERVERSIONS));
    }

    /**
     * Create the object based on the {@link ServiceContext} and will read the definitions and driver versions from
     * the given files
     *
     * @param context the non-null {@link ServiceContext}
     * @param file the non-null file holding the device definitions
     * @param driverVersionsFile the non-null file holding the highest driver version per thing
     */
    NeeoDeviceDefinitions(ServiceContext context, File file, File driverVersionsFile) {
        this.context = context;
        this.file = file;
        this.driverVersions = new DriverVersions(driverVersionsFile);
        this.converter = new OpenHabToDeviceConverter(context);

        exposeAllThings = context.isExposeAllThings();
        exposeAllEquipment = context.isExposeAllEquipment();
        exposeNeeoBinding = context.isExposeNeeoBinding();

        if (file.exists()) {
            try {
                logger.debug("Reading contents of {}", file.getAbsolutePath());
                final byte[] contents = Files.readAllBytes(file.toPath());
                final String json = new String(contents, StandardCharsets.UTF_8);

                // devices can be null on an empty file regardless if Eclipse doesn't think so
                final NeeoDevice[] devices = gson.fromJson(json, NeeoDevice[].class);
                if (devices != null) {
                    boolean versionsChanged = false;
                    for (NeeoDevice device : devices) {
                        // merge to get the latest
                        uidToDevice.put(device.getUid(), device);
                        versionsChanged |= driverVersions.observe(device);
                    }
                    if (versionsChanged) {
                        driverVersions.save();
                    }
                }
            } catch (JsonParseException | UnsupportedOperationException e) {
                logger.debug("JsonParseException reading {}: {}", file.toPath(), e.getMessage(), e);
            } catch (IOException e) {
                logger.debug("IOException reading {}: {}", file.toPath(), e.getMessage(), e);
            }
        }
    }

    /**
     * Saves the current definitions to the {@link #file}. Any {@link IOException} will be logged and ignored.
     */
    public void save() {
        logger.debug("Saving devices to {}", file.toPath());
        try {
            // ensure full path exists
            final File directory = file.getParentFile();
            if (directory != null) {
                directory.mkdirs();
            }

            final List<NeeoDevice> devices = new ArrayList<>();

            // filter for only things and equipment that are still valid
            for (NeeoDevice device : uidToDevice.values()) {
                if (exists(device.getUid())) {
                    devices.add(device);
                }
            }

            final String json = gson.toJson(devices);
            final byte[] contents = json.getBytes(StandardCharsets.UTF_8);
            Files.write(file.toPath(), contents);
        } catch (IOException e) {
            logger.debug("IOException writing {}: {}", file.toPath(), e.getMessage(), e);
        }
    }

    private boolean exists(NeeoThingUID uid) {
        if (uid.isVirtual()) {
            return true;
        }
        // an item without semantic tag keeps its definition, the tag may come back
        return uid.isEquipment() ? context.getItemRegistry().get(uid.getId()) != null
                : context.getThingRegistry().get(uid.asThingUID()) != null;
    }

    /**
     * Adds/Replaces the specified device definition and then {@link #save()}. The driver version is raised if it isn't
     * higher than any driver version stored before for the same thing. The device gets its own adapter name if the
     * brain can't distinguish its uid from that of another device.
     *
     * @param device the non-null device definition
     * @return the stored device definition, with its possibly raised driver version and assigned adapter name
     */
    public synchronized NeeoDevice put(NeeoDevice device) {
        // the driver version must go up, also when the definition was deleted before, or the brain ignores changes
        final NeeoDevice stored = driverVersions.update(assignAdapterName(device));
        uidToDevice.put(stored.getUid(), stored);
        save();
        return stored;
    }

    /**
     * Removed the device definition for the specified {@link NeeoThingUID}
     *
     * @param uid the non-null uid
     * @return true if found and removed, false otherwise
     */
    public boolean remove(NeeoThingUID uid) {
        final boolean found = uidToDevice.remove(uid) != null;
        if (found) {
            save();
        }
        return found;
    }

    /**
     * Returns a list of {@link NeeoDevice} that have been exposed (where the type isn't {@link NeeoDeviceType#EXCLUDE})
     *
     * @return a non-null, possibly empty list of {@link NeeoDevice}
     */
    public List<NeeoDevice> getExposed() {
        final List<NeeoDevice> devices = new ArrayList<>();
        final boolean exposeByDefault = exposeAllThings || exposeAllEquipment || exposeNeeoBinding;
        for (NeeoDevice device : exposeByDefault ? getAllDevices() : uidToDevice.values()) {
            if (device.getExposedChannels().length > 0 && !NeeoDeviceType.EXCLUDE.equals(device.getType())
                    && !device.getType().toString().isEmpty()) {
                devices.add(device);
            }
        }

        return devices;
    }

    /**
     *
     * Checks to see if the specified itemName is bound given the {@link NeeoDeviceKeys}. This method will find any
     * {@link NeeoDevice} that is bound (according to the {@link NeeoDeviceKeys}) and then will determine if the item
     * name has been bound on that {@link NeeoDevice}.
     *
     * @param keys a non-null {@link NeeoDeviceKeys}
     * @param itemName a non-null, non-empty item name to use
     * @return true if bound, false otherwise
     */
    public boolean isBound(NeeoDeviceKeys keys, String itemName) {
        NeeoUtil.requireNotEmpty(itemName, "itemName must not be empty");

        logger.trace("isBound: {} --- {}", itemName, keys);
        for (NeeoDevice device : getBoundDevices(keys)) {
            if (device.isExposed(itemName)) {
                logger.trace("isBound(YES!): {} --- {} --- {}", device.getUid(), itemName, keys);
                return true;
            }
        }

        logger.trace("isBound(NO): {} --- {}", itemName, keys);
        return false;
    }

    /**
     * Gets the list of {@link NeeoDevice} and {@link NeeoDeviceChannel} that are currently bound. This list will
     * include ALL bound devices/channels
     *
     * @param keys a non-null {@link NeeoDeviceKeys}
     * @return a non-null, possibly empty list
     */
    public List<Map.Entry<NeeoDevice, NeeoDeviceChannel>> getBound(NeeoDeviceKeys keys) {
        return getBound(keys, null);
    }

    /**
     * Gets the list of {@link NeeoDevice} and {@link NeeoDeviceChannel} that are currently bound for the given itemName
     * (or all if the itemName is null)
     *
     * @param keys a non-null {@link NeeoDeviceKeys}
     * @param itemName a possibly null, possibly empty item name to use
     * @return a non-null, possibly empty list
     */
    public List<Map.Entry<NeeoDevice, NeeoDeviceChannel>> getBound(NeeoDeviceKeys keys, @Nullable String itemName) {
        final List<Map.Entry<NeeoDevice, NeeoDeviceChannel>> channels = new ArrayList<>();
        for (NeeoDevice device : getBoundDevices(keys)) {
            for (NeeoDeviceChannel channel : device.getExposedChannels()) {
                if (itemName == null || itemName.equalsIgnoreCase(channel.getItemName())) {
                    channels.add(new AbstractMap.SimpleImmutableEntry<>(device, channel));
                }
            }
        }
        return channels;
    }

    /**
     * Gets the devices on the brain, also those without a stored definition as they can be exposed by default
     */
    private List<NeeoDevice> getBoundDevices(NeeoDeviceKeys keys) {
        final List<NeeoDevice> devices = new ArrayList<>();
        for (NeeoThingUID uid : keys.getBoundUids()) {
            final NeeoDevice device = getDevice(uid);
            if (device != null) {
                devices.add(device);
            }
        }
        return devices;
    }

    /**
     * Gets the {@link NeeoDevice} for the given {@link NeeoThingUID}. If no definition has been created yet, the
     * definition
     * will be created (but not saved) and returned. Note that any saved definition will be merged with the latest
     * openHAB thing definition to pick up on any channel changes (added or removed)
     *
     * @param uid the non-null uid
     * @return the neeo device or null if unknown (or a neeo uid)
     */
    @Nullable
    public NeeoDevice getDevice(NeeoThingUID uid) {
        final NeeoDevice device = uidToDevice.get(uid);
        if (device == null && uid.isEquipment()) {
            final Item equipment = EquipmentModel.get(context.getItemRegistry(), uid);
            final NeeoDevice converted = equipment == null ? null : converter.convertEquipment(equipment);
            return converted == null ? null : driverVersions.apply(converted);
        } else if (device == null) {
            final Thing thing = context.getThingRegistry().get(uid.asThingUID());
            if (thing == null) {
                logger.debug("Unknown thing uid {}", uid);
                return null;
            } else {
                final NeeoDevice converted = converter.convert(thing);
                return converted == null ? null : driverVersions.apply(converted);
            }
        } else {
            return device;
        }
    }

    /**
     * Keeps the adapter name that was assigned to the device before, or assigns one if there is a conflict
     */
    private NeeoDevice assignAdapterName(NeeoDevice device) {
        final NeeoThingUID uid = device.getUid();
        final NeeoDevice stored = uidToDevice.get(uid);
        final String assigned = stored == null ? null : stored.getAssignedAdapterName();
        if (assigned != null || !isInConflict(device)) {
            return device.withAssignedAdapterName(assigned);
        }

        // the start of the uid with a checksum of the complete uid, so it is always the same for a device
        final CRC32 crc = new CRC32();
        crc.update(uid.getAsString().getBytes(StandardCharsets.UTF_8));
        final String suffix = String.format("-%08x", crc.getValue());
        final int length = NeeoConstants.NEEO_ADAPTER_NAME_MAX_LENGTH - suffix.length();
        final String adapterName = uid.getNeeoUID().substring(0, length) + suffix;
        logger.info("The brain can't distinguish {} from another device, using adapter name {}", uid, adapterName);
        return device.withAssignedAdapterName(adapterName);
    }

    /**
     * Checks if the brain can't distinguish the uid of the device from the adapter name of another device
     */
    private boolean isInConflict(NeeoDevice device) {
        final NeeoThingUID uid = device.getUid();
        final String brainUid = NeeoUtil.getBrainUid(uid.getNeeoUID());
        if (brainUid.length() < NeeoConstants.NEEO_ADAPTER_NAME_MAX_LENGTH || !isIncluded(device)) {
            return false;
        }
        return findExposed(brainUid).stream().anyMatch(other -> !other.equals(uid));
    }

    private static boolean isIncluded(NeeoDevice device) {
        return !NeeoDeviceType.EXCLUDE.equals(device.getType());
    }

    /**
     * Finds the exposed devices without an assigned adapter name that have the given name on the brain
     */
    private Set<NeeoThingUID> findExposed(String brainUid) {
        final Set<NeeoThingUID> uids = new HashSet<>();
        for (NeeoDevice device : uidToDevice.values()) {
            final NeeoThingUID uid = device.getUid();
            if (device.getAssignedAdapterName() == null && isIncluded(device) && hasBrainUid(uid, brainUid)) {
                uids.add(uid);
            }
        }
        for (NeeoThingUID uid : findThings(brainUid)) {
            // without a stored definition, things are only on the brain when they are exposed by default
            if (isExposedByDefault(uid)) {
                uids.add(uid);
            }
        }
        return uids;
    }

    private boolean isExposedByDefault(NeeoThingUID uid) {
        if (uid.isEquipment()) {
            final Item equipment = EquipmentModel.get(context.getItemRegistry(), uid);
            return exposeAllEquipment && equipment != null
                    && !EquipmentModel.isPartOfEquipment(context.getItemRegistry(), equipment);
        }
        return exposeAllThings
                || (exposeNeeoBinding && NeeoConstants.NEEOBINDING_BINDING_ID.equals(uid.getBindingId()));
    }

    /**
     * Finds the things and equipment without a stored definition that have the given name on the brain
     */
    private Set<NeeoThingUID> findThings(String brainUid) {
        final Set<NeeoThingUID> uids = new HashSet<>();
        for (Thing thing : context.getThingRegistry().getAll()) {
            final NeeoThingUID uid = new NeeoThingUID(thing.getUID());
            if (!uidToDevice.containsKey(uid) && hasBrainUid(uid, brainUid)) {
                uids.add(uid);
            }
        }
        for (Item equipment : EquipmentModel.getAll(context.getItemRegistry())) {
            final NeeoThingUID uid = new NeeoThingUID(NeeoConstants.EQUIPMENT_THING_TYPE, equipment.getName());
            if (!uidToDevice.containsKey(uid) && hasBrainUid(uid, brainUid)) {
                uids.add(uid);
            }
        }
        return uids;
    }

    private static boolean hasBrainUid(NeeoThingUID uid, String brainUid) {
        return brainUid.equals(NeeoUtil.getBrainUid(uid.getNeeoUID()));
    }

    /**
     * Gets the {@link NeeoThingUID} for an adapter name received from the brain. The brain cuts off long adapter names,
     * a name of the maximum length is therefore completed from the known devices.
     *
     * @param adapterName the adapter name as received from the brain
     * @return the uid, or null if the name isn't a valid uid or if it is cut off and matches several devices
     */
    public @Nullable NeeoThingUID getUid(String adapterName) {
        final NeeoThingUID uid = parseUid(adapterName);
        if (adapterName.length() != NeeoConstants.NEEO_ADAPTER_NAME_MAX_LENGTH) {
            return uid;
        }

        for (NeeoDevice device : uidToDevice.values()) {
            if (adapterName.equals(device.getAssignedAdapterName())) {
                return device.getUid();
            }
        }

        final Set<NeeoThingUID> exposed = findExposed(adapterName);
        final Set<NeeoThingUID> matches = exposed.isEmpty() ? findThings(adapterName) : exposed;
        if (matches.isEmpty() || (uid != null && matches.contains(uid))) {
            return uid;
        }
        if (matches.size() > 1) {
            logger.warn("Adapter name {} was cut off by the brain and matches several devices: {}", adapterName,
                    matches);
            return null;
        }
        return matches.iterator().next();
    }

    private @Nullable NeeoThingUID parseUid(String adapterName) {
        try {
            return new NeeoThingUID(adapterName);
        } catch (IllegalArgumentException e) {
            logger.debug("Adapter name {} is not a valid thing UID", adapterName);
            return null;
        }
    }

    /**
     * Get's all things defined in openHAB. This will include virtual devices defined by the user plus all equipment and
     * things in the registries (merged with our definition)
     *
     * @return a non-null, possibly empty list of {@link NeeoDevice}
     */
    public List<NeeoDevice> getAllDevices() {
        final List<NeeoDevice> devices = new ArrayList<>();
        for (Entry<NeeoThingUID, NeeoDevice> entry : uidToDevice.entrySet()) {
            final NeeoDevice mergedDevice = entry.getValue().merge(context);
            if (mergedDevice == null) {
                logger.debug("{} doesn't exist in registry anymore", entry.getKey());
            } else {
                devices.add(mergedDevice);
            }
        }

        for (Item equipment : EquipmentModel.getAll(context.getItemRegistry())) {
            if (!uidToDevice.containsKey(new NeeoThingUID(NeeoConstants.EQUIPMENT_THING_TYPE, equipment.getName()))) {
                final NeeoDevice device = converter.convertEquipment(equipment);
                if (device != null) {
                    devices.add(driverVersions.apply(device));
                }
            }
        }

        for (Thing thing : context.getThingRegistry().getAll()) {
            if (!uidToDevice.containsKey(new NeeoThingUID(thing.getUID()))) {
                final NeeoDevice device = converter.convert(thing);
                if (device != null) {
                    devices.add(driverVersions.apply(device));
                }
            }
        }

        return devices;
    }

    /**
     * Returns a {@link NeeoDeviceChannel} that represents the given itemname (or null if itemname is not found)
     *
     * @param itemName a possibly empty, possibly null item name
     * @return a {@link NeeoDeviceChannel} representing the item name or null if not found
     */
    public @Nullable List<NeeoDeviceChannel> getNeeoDeviceChannel(String itemName) {
        return converter.getNeeoDeviceChannel(itemName);
    }
}
