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

import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jetty.client.HttpClient;
import org.eclipse.jetty.http.HttpStatus;
import org.openhab.io.neeo.internal.models.NeeoThingUID;
import org.openhab.io.neeo.internal.net.HttpRequest;
import org.openhab.io.neeo.internal.net.HttpResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Stores the mapping of {@link NeeoThingUID} to all brain keys
 *
 * @author Tim Roberts - Initial Contribution
 */
@NonNullByDefault
public class NeeoDeviceKeys {

    /** The logger */
    private final Logger logger = LoggerFactory.getLogger(NeeoDeviceKeys.class);

    /** The mapping between ThingUID to brain keys */
    private final Map<NeeoThingUID, Set<String>> uidToKey = new ConcurrentHashMap<>();

    /** The brain's url */
    private final String brainUrl;

    /** The service context */
    private final ServiceContext context;

    private final HttpClient httpClient;

    /**
     * Creates the object from the context and brainUrl
     *
     * @param brainUrl the non-empty brain url
     * @param context the service context
     * @param httpClient the HTTP client
     */
    NeeoDeviceKeys(String brainUrl, ServiceContext context, HttpClient httpClient) {
        NeeoUtil.requireNotEmpty(brainUrl, "brainUrl cannot be empty");

        this.brainUrl = brainUrl;
        this.context = context;
        this.httpClient = httpClient;
    }

    /**
     * Refreshes the keys from the brain
     *
     * @throws IOException Signals that an I/O exception has occurred.
     */
    void refresh() throws IOException {
        try (HttpRequest request = new HttpRequest(httpClient)) {
            logger.debug("Getting existing device mappings from {}{}", brainUrl, NeeoConstants.PROJECTS_HOME);
            final HttpResponse resp = request.sendGetCommand(brainUrl + NeeoConstants.PROJECTS_HOME);
            if (resp.getHttpCode() != HttpStatus.OK_200) {
                throw resp.createException();
            }

            final JsonObject root = JsonParser.parseString(resp.getContent()).getAsJsonObject();
            uidToKey.clear();
            for (JsonObject room : getChildren(root, "rooms")) {
                for (JsonObject device : getChildren(room, "devices")) {
                    final JsonElement key = device.get("key");
                    final JsonObject details = device.getAsJsonObject("details");
                    final JsonElement adapterName = details == null ? null : details.get("adapterName");
                    if (key == null || adapterName == null) {
                        logger.debug("Ignoring device without key or adapter name: {}", device);
                        continue;
                    }

                    final NeeoThingUID thingUID = context.getDefinitions().getUid(adapterName.getAsString());
                    if (thingUID != null) {
                        put(thingUID, key.getAsString());
                    }
                }
            }
        }
    }

    /**
     * Gets the children of a part of the brain's project, which has them by key instead of in an array
     */
    static List<JsonObject> getChildren(JsonObject parent, String name) {
        final JsonObject children = parent.getAsJsonObject(name);
        return children == null ? List.of()
                : children.entrySet().stream().map(entry -> entry.getValue().getAsJsonObject()).toList();
    }

    /**
     * Adds the NEEO device key to the relationship with the UID
     *
     * @param uid the non-null uid
     * @param key the non-empty key
     */
    public void put(NeeoThingUID uid, String key) {
        NeeoUtil.requireNotEmpty(key, "key cannot be empty");

        final Set<String> newMap = ConcurrentHashMap.newKeySet();
        final Set<String> uidKeys = uidToKey.putIfAbsent(uid, newMap);
        (uidKeys == null ? newMap : uidKeys).add(key);
    }

    /**
     * Removes all keys for the UID
     *
     * @param uid the non-null uid
     * @return true if keys were removed, false otherwise
     */
    public boolean remove(NeeoThingUID uid) {
        final Set<String> keys = uidToKey.remove(uid);
        return keys != null;
    }

    /**
     * Gets the keys for the given uid
     *
     * @param uid the non-null uid
     * @return a non-null, possibly empty set of device keys
     */
    public Set<String> get(NeeoThingUID uid) {
        final Set<String> keys = uidToKey.get(uid);
        return keys == null ? new HashSet<>() : Collections.unmodifiableSet(keys);
    }

    /**
     * Gets the uids that have been bound on the NEEO Brain (ie have a key)
     *
     * @return a non-null, possibly empty set of uids
     */
    Set<NeeoThingUID> getBoundUids() {
        return Collections.unmodifiableSet(uidToKey.keySet());
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder(200);
        for (Entry<NeeoThingUID, Set<String>> entry : uidToKey.entrySet()) {
            if (sb.length() > 0) {
                sb.append(",");
            }
            sb.append("[");
            sb.append(entry.getKey());
            sb.append("=");
            sb.append(entry.getValue().stream().map(Object::toString).collect(Collectors.joining()));
            sb.append("]");
        }

        return "NeeoDeviceKeys [uidToKey=" + sb.toString() + ", brainUrl=" + brainUrl + "]";
    }
}
