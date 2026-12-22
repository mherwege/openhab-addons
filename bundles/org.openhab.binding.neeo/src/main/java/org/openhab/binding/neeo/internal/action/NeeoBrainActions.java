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
import org.openhab.binding.neeo.internal.NeeoIrCode;
import org.openhab.binding.neeo.internal.handler.NeeoBrainHandler;
import org.openhab.core.automation.annotation.ActionInput;
import org.openhab.core.automation.annotation.RuleAction;
import org.openhab.core.thing.binding.ThingActions;
import org.openhab.core.thing.binding.ThingActionsScope;
import org.openhab.core.thing.binding.ThingHandler;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.ServiceScope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The actions of the NEEO Brain.
 *
 * @author Mark Herwege - Initial contribution
 */
@ThingActionsScope(name = "neeo")
@NonNullByDefault
@Component(scope = ServiceScope.PROTOTYPE, service = NeeoBrainActions.class)
public class NeeoBrainActions implements ThingActions {

    private final Logger logger = LoggerFactory.getLogger(NeeoBrainActions.class);

    private @Nullable NeeoBrainHandler handler;

    @Override
    public void setThingHandler(ThingHandler handler) {
        this.handler = handler instanceof NeeoBrainHandler brainHandler ? brainHandler : null;
    }

    @Override
    public @Nullable ThingHandler getThingHandler() {
        return handler;
    }

    @RuleAction(label = "Send IR Code", description = "Sends an IR code with the NEEO Brain.")
    public void sendIr(
            @ActionInput(name = "code", type = "java.lang.String", label = "IR Code", description = "The IR code in sendir (Global Caché) or learned Pronto format.", required = true) String code) {
        final NeeoBrainHandler brainHandler = handler;
        if (brainHandler == null) {
            return;
        }
        try {
            brainHandler.sendIr(NeeoIrCode.toSendir(code));
        } catch (IllegalArgumentException e) {
            logger.warn("Cannot send IR code: {}", e.getMessage());
        }
    }

    public static void sendIr(ThingActions actions, String code) {
        ((NeeoBrainActions) actions).sendIr(code);
    }
}
