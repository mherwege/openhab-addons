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

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.neeo.internal.NeeoConstants;
import org.openhab.binding.neeo.internal.NeeoIrButtonConfig;
import org.openhab.binding.neeo.internal.NeeoIrCode;
import org.openhab.binding.neeo.internal.action.NeeoIrDeviceActions;
import org.openhab.core.config.core.Configuration;
import org.openhab.core.library.types.OnOffType;
import org.openhab.core.thing.Bridge;
import org.openhab.core.thing.Channel;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.thing.ThingStatusInfo;
import org.openhab.core.thing.binding.BaseThingHandler;
import org.openhab.core.thing.binding.ThingHandlerCallback;
import org.openhab.core.thing.binding.ThingHandlerService;
import org.openhab.core.thing.binding.builder.ChannelBuilder;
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

    private static final Pattern CHANNEL_ID = Pattern.compile("[A-Za-z0-9_-]+");

    /** The codes to send by channel id */
    private volatile Map<String, String> codes = Map.of();

    /** What is wrong with the codes, null if they are valid */
    private volatile @Nullable String codeError;

    NeeoIrDeviceHandler(Thing thing) {
        super(thing);
    }

    @Override
    public void initialize() {
        readCodes();
        updateThingStatus();
    }

    private void readCodes() {
        final Map<String, String> newCodes = new HashMap<>();
        String error = null;
        for (Channel channel : getThing().getChannels()) {
            final String channelId = channel.getUID().getId();
            final NeeoIrButtonConfig config = channel.getConfiguration().as(NeeoIrButtonConfig.class);
            try {
                newCodes.put(channelId, NeeoIrCode.toSendir(config.code, config.repeats));
            } catch (IllegalArgumentException e) {
                error = "Channel " + channelId + ": " + e.getMessage();
            }
        }
        codes = Map.copyOf(newCodes);
        codeError = error;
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

    /**
     * Learns the IR code of a button of a remote, and saves it in a channel. This waits for 10 seconds, the button has
     * to be pressed in that time.
     *
     * @param channelId the id of the channel, it is created if it does not exist yet
     * @param label the label of the channel, null or empty to keep it or to use the id
     * @return a message with the result
     */
    public String learnButton(String channelId, @Nullable String label) {
        if (!CHANNEL_ID.matcher(channelId).matches()) {
            return "Invalid channel ID, use only letters, digits, '-' and '_'";
        }
        final Bridge bridge = getBridge();
        if (bridge == null || !(bridge.getHandler() instanceof NeeoBrainHandler brainHandler)) {
            return "No NEEO Brain to learn the IR code";
        }
        final String code;
        try {
            code = brainHandler.learnIr();
        } catch (IOException | IllegalArgumentException e) {
            return "Not learned: " + e.getMessage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Not learned: interrupted";
        }
        return saveButton(channelId, label == null ? "" : label, code);
    }

    private String saveButton(String channelId, String label, String code) {
        final ThingHandlerCallback callback = getCallback();
        if (callback == null) {
            return "Not saved, the Thing was removed or disabled. The code is " + code;
        }
        final ChannelUID channelUID = new ChannelUID(getThing().getUID(), channelId);
        final Channel oldChannel = getThing().getChannel(channelUID);
        final ChannelBuilder builder = oldChannel != null ? ChannelBuilder.create(oldChannel)
                : callback.createChannelBuilder(channelUID, NeeoConstants.IR_BUTTON_UID).withLabel(channelId);
        final Configuration configuration = oldChannel != null ? new Configuration(oldChannel.getConfiguration())
                : new Configuration();
        configuration.put(NeeoConstants.CONFIG_IR_CODE, code);
        builder.withConfiguration(configuration);
        if (!label.isBlank()) {
            builder.withLabel(label);
        }

        // keep the order of the channels
        final List<Channel> channels = new ArrayList<>(getThing().getChannels());
        if (oldChannel != null) {
            channels.set(channels.indexOf(oldChannel), builder.build());
        } else {
            channels.add(builder.build());
        }
        updateThing(editThing().withChannels(channels).build());
        readCodes();
        updateThingStatus();
        return (oldChannel != null ? "Changed channel " : "Added channel ") + channelId + ": " + code;
    }

    @Override
    public Collection<Class<? extends ThingHandlerService>> getServices() {
        return List.of(NeeoIrDeviceActions.class);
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
