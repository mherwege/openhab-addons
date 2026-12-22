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

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.Test;
import org.openhab.core.items.GenericItem;
import org.openhab.core.library.items.DimmerItem;
import org.openhab.core.library.items.PlayerItem;
import org.openhab.core.library.items.StringItem;
import org.openhab.core.library.items.SwitchItem;
import org.openhab.core.library.types.OnOffType;
import org.openhab.core.library.types.PercentType;
import org.openhab.core.library.types.PlayPauseType;
import org.openhab.core.library.types.RewindFastforwardType;
import org.openhab.core.library.types.StringType;
import org.openhab.core.types.Command;
import org.openhab.core.types.State;
import org.openhab.io.neeo.internal.servletservices.models.PathInfo;

/**
 * Tests the commands of buttons
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoItemValueConverterTest {

    private static @Nullable Command press(GenericItem item, @Nullable State state, String value) {
        if (state != null) {
            item.setState(state);
        }
        final PathInfo path = new PathInfo(
                new String[] { "device", "volumio:player:test", item.getName(), "1", "button", value, "default" });
        return NeeoItemValueConverter.convert(item, path);
    }

    @Test
    public void toggleSwitchesToTheOtherState() {
        assertEquals(OnOffType.ON, press(new SwitchItem("Item"), null, "TOGGLE"));
        assertEquals(OnOffType.OFF, press(new SwitchItem("Item"), OnOffType.ON, "TOGGLE"));
        assertEquals(OnOffType.ON, press(new SwitchItem("Item"), OnOffType.OFF, "toggle"));
        assertEquals(OnOffType.OFF, press(new DimmerItem("Item"), new PercentType(30), "TOGGLE"));
        assertEquals(PlayPauseType.PLAY, press(new PlayerItem("Item"), PlayPauseType.PAUSE, "TOGGLE"));
        assertEquals(PlayPauseType.PAUSE, press(new PlayerItem("Item"), PlayPauseType.PLAY, "TOGGLE"));
        assertEquals(PlayPauseType.PLAY, press(new PlayerItem("Item"), RewindFastforwardType.REWIND, "TOGGLE"));
    }

    @Test
    public void otherValuesAreNotToggled() {
        assertEquals(new StringType("TOGGLE"), press(new StringItem("Item"), null, "TOGGLE"));
        assertEquals(PlayPauseType.PLAY, press(new PlayerItem("Item"), PlayPauseType.PLAY, "PLAY"));
        assertEquals(OnOffType.ON, press(new SwitchItem("Item"), OnOffType.ON, "ON"));
    }
}
