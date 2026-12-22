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
package org.openhab.binding.neeo.internal.action;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.neeo.internal.handler.NeeoIrDeviceHandler;
import org.openhab.core.automation.annotation.ActionInput;
import org.openhab.core.automation.annotation.ActionOutput;
import org.openhab.core.automation.annotation.RuleAction;
import org.openhab.core.thing.binding.ThingActions;
import org.openhab.core.thing.binding.ThingActionsScope;
import org.openhab.core.thing.binding.ThingHandler;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.ServiceScope;

/**
 * The actions of a NEEO IR Device.
 *
 * @author Mark Herwege - Initial contribution
 */
@ThingActionsScope(name = "neeo")
@NonNullByDefault
@Component(scope = ServiceScope.PROTOTYPE, service = NeeoIrDeviceActions.class)
public class NeeoIrDeviceActions implements ThingActions {

    private @Nullable NeeoIrDeviceHandler handler;

    @Override
    public void setThingHandler(ThingHandler handler) {
        this.handler = handler instanceof NeeoIrDeviceHandler deviceHandler ? deviceHandler : null;
    }

    @Override
    public @Nullable ThingHandler getThingHandler() {
        return handler;
    }

    @RuleAction(label = "Learn Button", description = "Learns the IR code of a button and saves it in a channel. Start the action, then point the remote at the NEEO Brain and press the button within 10 seconds.")
    public @ActionOutput(name = "result", label = "Result", type = "java.lang.String") String learnButton(
            @ActionInput(name = "channelId", type = "java.lang.String", label = "Channel ID", description = "The ID of the channel. It is created if it doesn't exist, otherwise its code is replaced.", required = true) String channelId,
            @ActionInput(name = "label", type = "java.lang.String", label = "Label", description = "The optional label of the channel.") @Nullable String label) {
        final NeeoIrDeviceHandler deviceHandler = handler;
        return deviceHandler == null ? "The Thing is not initialized" : deviceHandler.learnButton(channelId, label);
    }

    public static String learnButton(ThingActions actions, String channelId) {
        return learnButton(actions, channelId, null);
    }

    public static String learnButton(ThingActions actions, String channelId, @Nullable String label) {
        return ((NeeoIrDeviceActions) actions).learnButton(channelId, label);
    }
}
