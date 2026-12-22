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
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;
import java.util.TreeMap;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.io.neeo.internal.models.NeeoDevice;
import org.openhab.io.neeo.internal.models.NeeoThingUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

/**
 * Keeps the highest driver version used per thing, also after its device definition has been deleted. The brain only
 * picks up changes to a device when its driver version increases, so the driver version of a thing must never go
 * backwards. The versions are saved to a JSON file in the user data folder.
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class DriverVersions {

    private final Logger logger = LoggerFactory.getLogger(DriverVersions.class);

    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    private final File file;

    /** The highest driver version per thing uid (as string, to keep the file readable) */
    private final Map<String, Integer> versions = new TreeMap<>();

    /**
     * Creates the object and reads the versions from the given file (if it exists)
     *
     * @param file the non-null file to read from and save to
     */
    public DriverVersions(File file) {
        this.file = file;

        if (file.exists()) {
            try {
                final String json = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
                final Type type = new TypeToken<Map<String, Integer>>() {
                }.getType();
                final @Nullable Map<String, @Nullable Integer> read = gson.fromJson(json, type);
                if (read != null) {
                    read.forEach((uid, version) -> {
                        if (version != null) {
                            versions.put(uid, version);
                        }
                    });
                }
            } catch (JsonParseException | IOException e) {
                logger.debug("Exception reading {}: {}", file.toPath(), e.getMessage(), e);
            }
        }
    }

    /**
     * Gets the highest driver version known for the thing
     *
     * @param uid the non-null thing uid
     * @return the highest driver version, 0 if none known
     */
    public synchronized int get(NeeoThingUID uid) {
        final Integer version = versions.get(uid.toString());
        return version == null ? 0 : version;
    }

    /**
     * Returns the device with its driver version raised to the highest known version for its thing, if it was lower.
     * Use this for devices that are shown or exposed, but not stored.
     *
     * @param device the non-null device
     * @return the device with a driver version that didn't go backwards
     */
    public NeeoDevice apply(NeeoDevice device) {
        final int known = get(device.getUid());
        return device.getDriverVersion() < known ? device.withDriverVersion(known) : device;
    }

    /**
     * Records the driver version of a device that is being stored. If it isn't higher than the highest known version,
     * it is raised to one above that, so the brain sees the change as an update.
     *
     * @param device the non-null device being stored
     * @return the device with its, possibly raised, driver version
     */
    public synchronized NeeoDevice update(NeeoDevice device) {
        final String uid = device.getUid().toString();
        final Integer known = versions.get(uid);

        NeeoDevice result = device;
        if (known != null && device.getDriverVersion() <= known) {
            logger.debug("Raising driver version of {} from {} to {}", uid, device.getDriverVersion(), known + 1);
            result = device.withDriverVersion(known + 1);
        }

        versions.put(uid, result.getDriverVersion());
        save();
        return result;
    }

    /**
     * Records the driver version of an already stored device (like one read from the definitions file) if it is
     * higher than the known version. Doesn't save, call {@link #save()} afterwards.
     *
     * @param device the non-null device
     * @return true if the known version changed
     */
    public synchronized boolean observe(NeeoDevice device) {
        final String uid = device.getUid().toString();
        final Integer known = versions.get(uid);
        if (known == null || device.getDriverVersion() > known) {
            versions.put(uid, device.getDriverVersion());
            return true;
        }
        return false;
    }

    /**
     * Saves the versions to the file. Any {@link IOException} is logged and ignored.
     */
    public synchronized void save() {
        try {
            final File parent = file.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            Files.write(file.toPath(), gson.toJson(versions).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            logger.debug("IOException writing {}: {}", file.toPath(), e.getMessage(), e);
        }
    }
}
