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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingRegistry;
import org.openhab.core.thing.ThingTypeUID;
import org.openhab.core.thing.ThingUID;
import org.openhab.io.neeo.internal.models.NeeoDevice;
import org.openhab.io.neeo.internal.models.NeeoDeviceType;
import org.openhab.io.neeo.internal.models.NeeoThingUID;

/**
 * Tests that the driver version of a thing never goes backwards ({@link DriverVersions} and its use in
 * {@link NeeoDeviceDefinitions})
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class DriverVersionsTest {

    private static final ThingUID THING_UID = new ThingUID(new ThingTypeUID("lghorizon", "box"), "settopbox");
    private static final NeeoThingUID UID = new NeeoThingUID(THING_UID);

    @TempDir
    @NonNullByDefault({})
    Path tempDir;

    private File versionsFile() {
        return tempDir.resolve("neeo").resolve("driverversions.json").toFile();
    }

    private File definitionsFile() {
        return tempDir.resolve("neeo").resolve("neeodefinitions.json").toFile();
    }

    private static NeeoDevice device(int driverVersion) {
        return new NeeoDevice(UID, driverVersion, NeeoDeviceType.parse("MEDIAPLAYER"), "openHAB", "Set-top box",
                List.of(), null, null, null, null);
    }

    private NeeoDeviceDefinitions definitions() {
        final ThingRegistry thingRegistry = mock(ThingRegistry.class);
        when(thingRegistry.get(THING_UID)).thenReturn(mock(Thing.class));
        final ServiceContext context = mock(ServiceContext.class);
        when(context.getThingRegistry()).thenReturn(thingRegistry);
        return new NeeoDeviceDefinitions(context, definitionsFile(), versionsFile());
    }

    @Test
    public void firstVersionIsAccepted() {
        final DriverVersions versions = new DriverVersions(versionsFile());

        assertEquals(0, versions.get(UID));
        assertEquals(3, versions.update(device(3)).getDriverVersion());
        assertEquals(3, versions.get(UID));
    }

    @Test
    public void lowerOrEqualVersionIsRaised() {
        final DriverVersions versions = new DriverVersions(versionsFile());
        versions.update(device(8));

        assertEquals(9, versions.update(device(1)).getDriverVersion());
        assertEquals(10, versions.update(device(9)).getDriverVersion());
        assertEquals(15, versions.update(device(15)).getDriverVersion());
        assertEquals(15, versions.get(UID));
    }

    @Test
    public void applyOnlyRaises() {
        final DriverVersions versions = new DriverVersions(versionsFile());
        versions.update(device(8));

        assertEquals(8, versions.apply(device(0)).getDriverVersion());
        final NeeoDevice higher = device(12);
        assertSame(higher, versions.apply(higher));
        // apply doesn't record anything
        assertEquals(8, versions.get(UID));
    }

    @Test
    public void versionsSurviveRestart() {
        new DriverVersions(versionsFile()).update(device(8));

        assertEquals(8, new DriverVersions(versionsFile()).get(UID));
    }

    @Test
    public void corruptFileIsIgnored() throws Exception {
        Files.createDirectories(versionsFile().toPath().getParent());
        Files.write(versionsFile().toPath(), "not json".getBytes(StandardCharsets.UTF_8));

        assertEquals(0, new DriverVersions(versionsFile()).get(UID));
    }

    @Test
    public void deletingDefinitionKeepsDriverVersion() {
        final NeeoDeviceDefinitions definitions = definitions();
        assertEquals(8, definitions.put(device(8)).getDriverVersion());

        assertTrue(definitions.remove(UID));

        // the dashboard starts from a fresh (version 0) device and increments it before saving
        final NeeoDevice saved = definitions.put(device(1));
        assertEquals(9, saved.getDriverVersion());

        // also after a restart
        final NeeoDeviceDefinitions reloaded = definitions();
        assertTrue(reloaded.remove(UID));
        assertEquals(10, reloaded.put(device(1)).getDriverVersion());
    }

    @Test
    public void existingDefinitionsSeedVersions() {
        // definitions saved by an older version, without a driver versions file
        definitions().put(device(8));
        assertTrue(versionsFile().delete());

        final NeeoDeviceDefinitions definitions = definitions();
        assertEquals(8, new DriverVersions(versionsFile()).get(UID));
        definitions.remove(UID);
        assertEquals(9, definitions.put(device(1)).getDriverVersion());
    }
}
