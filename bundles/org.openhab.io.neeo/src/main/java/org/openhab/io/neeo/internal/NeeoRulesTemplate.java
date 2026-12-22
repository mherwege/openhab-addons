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

import java.util.List;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.openhab.core.thing.ChannelUID;
import org.openhab.io.neeo.internal.models.NeeoDevice;
import org.openhab.io.neeo.internal.models.NeeoDeviceChannelKind;

/**
 * Creates example rules in JavaScript for the trigger channels of a device
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoRulesTemplate {

    private static final String FILE_HEADER = """
            // Example rules for %s
            // Put this file in the folder automation/js of your openHAB configuration

            const { rules, triggers } = require('openhab');
            """;

    private static final String FILE_RULE = """

            rules.JSRule({
              name: %s,
              triggers: [triggers.ChannelEventTrigger(%s)],
              execute: (event) => {
                const payload = event.receivedEvent;
                // do something here with the payload
              }
            });
            """;

    private static final String UI_RULE = """
            version: 1
            rules:
              %s:
                label: %s
                triggers:
            """;

    private static final String UI_TRIGGER = """
                  - id: "%d"
                    type: core.ChannelEventTrigger
                    config:
                      channelUID: %s
            """;

    private static final String UI_ACTION = """
                actions:
                  - id: "%d"
                    type: script.ScriptAction
                    config:
                      type: application/javascript
                      script: |
                        const payload = event.receivedEvent;
                        switch (event.channelUID) {
            """;

    private static final String UI_CASE = """
                          case %s:
                            // do something here with the payload
                            break;
            """;

    private static final String UI_END = """
                        }
            """;

    private NeeoRulesTemplate() {
    }

    /**
     * Creates a script file with a rule for each trigger channel
     *
     * @param device the device
     * @return the JavaScript code
     */
    public static String createFile(NeeoDevice device) {
        final String name = toLine(device.getName());
        final StringBuilder sb = new StringBuilder(FILE_HEADER.formatted(name));
        for (ChannelUID uid : getTriggers(device)) {
            sb.append(FILE_RULE.formatted(quoteScript(name + " " + uid.getId()), quoteScript(uid.getAsString())));
        }
        return sb.toString();
    }

    /**
     * Creates a single rule for all trigger channels, in the format of the code tab of a rule in the UI
     *
     * @param device the device
     * @return the YAML code
     */
    public static String createUiRule(NeeoDevice device) {
        final List<ChannelUID> uids = getTriggers(device);
        final String ruleUid = "neeo-" + device.getUid().getAsString().replace(':', '-');

        final StringBuilder sb = new StringBuilder(UI_RULE.formatted(ruleUid, quoteYaml(toLine(device.getName()))));
        int id = 1;
        for (ChannelUID uid : uids) {
            sb.append(UI_TRIGGER.formatted(id++, quoteYaml(uid.getAsString())));
        }
        sb.append(UI_ACTION.formatted(id));
        for (ChannelUID uid : uids) {
            sb.append(UI_CASE.formatted(quoteScript(uid.getAsString())));
        }
        return sb.append(UI_END).toString();
    }

    /**
     * Gets the trigger channels, a channel can have several buttons that each have their own payload
     */
    private static List<ChannelUID> getTriggers(NeeoDevice device) {
        return device.getChannels().stream().filter(channel -> channel.getKind() == NeeoDeviceChannelKind.TRIGGER)
                .map(channel -> new ChannelUID(device.getUid(), channel.getItemName())).distinct().toList();
    }

    private static String toLine(String text) {
        return text.replaceAll("\\R", " ");
    }

    private static String quoteScript(String text) {
        return "'" + text.replace("\\", "\\\\").replace("'", "\\'") + "'";
    }

    private static String quoteYaml(String text) {
        return "'" + text.replace("'", "''") + "'";
    }
}
