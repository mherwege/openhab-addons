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

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.items.GroupItem;
import org.openhab.core.items.Item;
import org.openhab.core.items.ItemRegistry;
import org.openhab.core.semantics.Equipment;
import org.openhab.core.semantics.Location;
import org.openhab.core.semantics.Point;
import org.openhab.core.semantics.SemanticTags;
import org.openhab.core.semantics.Tag;
import org.openhab.core.types.StateDescription;
import org.openhab.io.neeo.internal.models.ItemSubType;
import org.openhab.io.neeo.internal.models.NeeoCapabilityType;
import org.openhab.io.neeo.internal.models.NeeoDeviceType;
import org.openhab.io.neeo.internal.models.NeeoThingUID;

/**
 * Finds the equipment in the semantic model with its points, and suggests the NEEO types to use for them
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class EquipmentModel {

    /** The NEEO device type by semantic tag, the first matching tag is used */
    private static final Map<String, String> DEVICE_TYPES = new LinkedHashMap<>();
    static {
        DEVICE_TYPES.put("Projector", "PROJECTOR");
        DEVICE_TYPES.put("Television", "TV");
        DEVICE_TYPES.put("MediaPlayer", "MEDIAPLAYER");
        DEVICE_TYPES.put("Receiver", "AVRECEIVER");
        DEVICE_TYPES.put("Speaker", "AUDIO");
        DEVICE_TYPES.put("LightSource", "LIGHT");
        DEVICE_TYPES.put("Thermostat", "THERMOSTAT");
        DEVICE_TYPES.put("RadiatorControl", "THERMOSTAT");
        DEVICE_TYPES.put("HVAC", "CLIMA");
    }

    private EquipmentModel() {
        // static methods only
    }

    /**
     * Checks if the item is an equipment in the semantic model
     *
     * @param item the item
     * @return true if the item is an equipment
     */
    public static boolean isEquipment(Item item) {
        return isA(item, Equipment.class);
    }

    /**
     * Gets all equipment
     *
     * @param itemRegistry the item registry
     * @return the items that are an equipment in the semantic model
     */
    public static Collection<Item> getAll(ItemRegistry itemRegistry) {
        return itemRegistry.getItems().stream().filter(EquipmentModel::isEquipment).toList();
    }

    /**
     * Gets the equipment for the given uid
     *
     * @param itemRegistry the item registry
     * @param uid the uid of the device
     * @return the equipment, or null if it doesn't exist or isn't an equipment anymore
     */
    public static @Nullable Item get(ItemRegistry itemRegistry, NeeoThingUID uid) {
        final Item item = uid.isEquipment() ? itemRegistry.get(uid.getId()) : null;
        return item != null && isEquipment(item) ? item : null;
    }

    /**
     * Checks if the equipment is part of another equipment, its points are then also points of that equipment
     *
     * @param itemRegistry the item registry
     * @param equipment the equipment
     * @return true if it is part of another equipment
     */
    public static boolean isPartOfEquipment(ItemRegistry itemRegistry, Item equipment) {
        for (String groupName : equipment.getGroupNames()) {
            final Item group = itemRegistry.get(groupName);
            if (group != null && isEquipment(group)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Gets the points of the equipment, including those of equipment that is part of it. An equipment that isn't a
     * group is a point itself, as it is the item to control.
     *
     * @param equipment the equipment
     * @return the points, with the label of the equipment inside the given equipment they belong to (empty for the
     *         points of the given equipment itself)
     */
    public static Map<Item, String> getPoints(Item equipment) {
        final Map<Item, String> points = new LinkedHashMap<>();
        addPoints(equipment, "", points, new HashSet<>());
        return points;
    }

    private static void addPoints(Item equipment, String label, Map<Item, String> points, Set<String> visited) {
        if (!visited.add(equipment.getName())) {
            return;
        }
        if (!(equipment instanceof GroupItem group)) {
            points.putIfAbsent(equipment, label);
            return;
        }
        // own points first, so they never get the label of an equipment inside this one
        for (Item member : group.getMembers()) {
            if (isA(member, Point.class)) {
                points.putIfAbsent(member, label);
            }
        }
        for (Item member : group.getMembers()) {
            if (isEquipment(member)) {
                // the label of an equipment that isn't a group is already the label of its point
                addPoints(member, member instanceof GroupItem ? getLabel(member) : label, points, visited);
            }
        }
    }

    /**
     * Gets the label of the item, or its name if it has no label
     *
     * @param item the item
     * @return the label
     */
    public static String getLabel(Item item) {
        final String label = item.getLabel();
        return label == null || label.isBlank() ? item.getName() : label;
    }

    /**
     * Gets the label of the location of the equipment
     *
     * @param itemRegistry the item registry
     * @param equipment the equipment
     * @return the label of the location, or null if the equipment isn't directly in a location
     */
    public static @Nullable String getLocation(ItemRegistry itemRegistry, Item equipment) {
        for (String groupName : equipment.getGroupNames()) {
            final Item group = itemRegistry.get(groupName);
            if (group != null && isA(group, Location.class)) {
                return getLabel(group);
            }
        }
        return null;
    }

    /**
     * Suggests a NEEO device type from the semantic tag of the equipment
     *
     * @param equipment the equipment
     * @return the suggested type, an accessory if there is no better match
     */
    public static NeeoDeviceType suggestDeviceType(Item equipment) {
        for (Entry<String, String> entry : DEVICE_TYPES.entrySet()) {
            final Class<? extends Tag> tag = SemanticTags.getById(entry.getKey());
            if (tag != null && isA(equipment, tag)) {
                return NeeoDeviceType.parse(entry.getValue());
            }
        }
        return NeeoDeviceType.ACCESSOIRE;
    }

    /**
     * Suggests a NEEO capability type from the semantic tag and the type of the item
     *
     * @param item the item
     * @param subType the part of the item, for a color item
     * @return the suggested type, {@link NeeoCapabilityType#EXCLUDE} if there is no good match
     */
    public static NeeoCapabilityType suggestCapabilityType(Item item, ItemSubType subType) {
        final StateDescription stateDescription = item.getStateDescription();
        final boolean isReadOnly = (stateDescription != null && stateDescription.isReadOnly())
                || isA(item, SemanticTags.getById("Measurement")) || isA(item, SemanticTags.getById("Status"));

        final Item baseItem = item instanceof GroupItem group ? group.getBaseItem() : item;
        if (baseItem == null) {
            return NeeoCapabilityType.EXCLUDE;
        }
        switch (baseItem.getType().split(":")[0]) {
            case "Switch":
            case "Rollershutter":
                return isReadOnly ? NeeoCapabilityType.TEXTLABEL : NeeoCapabilityType.SWITCH;
            case "Dimmer":
                return isReadOnly ? NeeoCapabilityType.TEXTLABEL : NeeoCapabilityType.SLIDER;
            case "Color":
                return isReadOnly || subType != ItemSubType.BRIGHTNESS ? NeeoCapabilityType.EXCLUDE
                        : NeeoCapabilityType.SLIDER;
            case "Contact":
            case "DateTime":
            case "Number":
            case "String":
                return NeeoCapabilityType.TEXTLABEL;
            default:
                return NeeoCapabilityType.EXCLUDE;
        }
    }

    private static boolean isA(Item item, @Nullable Class<? extends Tag> tag) {
        final Class<? extends Tag> type = SemanticTags.getSemanticType(item);
        return tag != null && type != null && tag.isAssignableFrom(type);
    }
}
