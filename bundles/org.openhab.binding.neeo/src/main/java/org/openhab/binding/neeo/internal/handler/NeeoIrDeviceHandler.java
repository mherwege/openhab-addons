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
package org.openhab.binding.neeo.internal.handler;

import java.util.HashMap;
import java.util.Map;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.neeo.internal.NeeoConstants;
import org.openhab.binding.neeo.internal.NeeoIrCode;
import org.openhab.core.library.types.OnOffType;
import org.openhab.core.thing.Bridge;
import org.openhab.core.thing.Channel;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.thing.ThingStatusInfo;
import org.openhab.core.thing.binding.BaseThingHandler;
import org.openhab.core.types.Command;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles a device that is controlled with IR codes from the channel configurations, sent by the brain.
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoIrDeviceHandler extends BaseThingHandler {

    private final Logger logger = LoggerFactory.getLogger(NeeoIrDeviceHandler.class);

    /** The codes to send by channel id */
    private volatile Map<String, String> codes = Map.of();

    /** What is wrong with the codes, null if they are valid */
    private volatile @Nullable String codeError;

    NeeoIrDeviceHandler(Thing thing) {
        super(thing);
    }

    @Override
    public void initialize() {
        final Map<String, String> newCodes = new HashMap<>();
        String error = null;
        for (Channel channel : getThing().getChannels()) {
            final String channelId = channel.getUID().getId();
            final Object code = channel.getConfiguration().get(NeeoConstants.CONFIG_IR_CODE);
            try {
                newCodes.put(channelId, NeeoIrCode.toSendir(code == null ? "" : code.toString()));
            } catch (IllegalArgumentException e) {
                error = "Channel " + channelId + ": " + e.getMessage();
            }
        }
        codes = Map.copyOf(newCodes);
        codeError = error;
        updateThingStatus();
    }

    @Override
    public void bridgeStatusChanged(ThingStatusInfo bridgeStatusInfo) {
        updateThingStatus();
    }

    private void updateThingStatus() {
        final String error = codeError;
        final Bridge bridge = getBridge();
        if (bridge == null) {
            updateStatus(ThingStatusDetail.CONFIGURATION_ERROR, "A NEEO Brain must be selected as bridge");
        } else if (error != null) {
            updateStatus(ThingStatusDetail.CONFIGURATION_ERROR, error);
        } else if (bridge.getStatus() == ThingStatus.ONLINE) {
            updateStatus(ThingStatus.ONLINE);
        } else {
            updateStatus(ThingStatusDetail.BRIDGE_OFFLINE);
        }
    }

    @Override
    public void handleCommand(ChannelUID channelUID, Command command) {
        if (command != OnOffType.ON) {
            return;
        }
        final String code = codes.get(channelUID.getId());
        if (code == null) {
            logger.debug("No valid IR code for {}", channelUID);
            return;
        }
        final Bridge bridge = getBridge();
        if (bridge != null && bridge.getHandler() instanceof NeeoBrainHandler brainHandler) {
            brainHandler.sendIr(code);
        } else {
            logger.debug("No NEEO Brain to send the IR code of {}", channelUID);
        }
    }
}
