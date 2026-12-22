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
package org.openhab.binding.volumio.internal.action;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.volumio.internal.VolumioHandler;
import org.openhab.core.automation.annotation.ActionInput;
import org.openhab.core.automation.annotation.RuleAction;
import org.openhab.core.thing.binding.ThingActions;
import org.openhab.core.thing.binding.ThingActionsScope;
import org.openhab.core.thing.binding.ThingHandler;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.ServiceScope;

/**
 * The {@link VolumioActions} are the actions on the queue and the playlists of Volumio.
 *
 * @author Mark Herwege - Initial contribution
 */
@ThingActionsScope(name = "volumio")
@NonNullByDefault
@Component(scope = ServiceScope.PROTOTYPE, service = VolumioActions.class)
public class VolumioActions implements ThingActions {

    private @Nullable VolumioHandler handler;

    @Override
    public void setThingHandler(ThingHandler handler) {
        this.handler = handler instanceof VolumioHandler volumioHandler ? volumioHandler : null;
    }

    @Override
    public @Nullable ThingHandler getThingHandler() {
        return handler;
    }

    @RuleAction(label = "Remove from Queue", description = "Removes an entry from the queue.")
    public void removeFromQueue(
            @ActionInput(name = "index", type = "int", label = "Index", description = "The index of the entry in the queue, starting from 0.", required = true) int index) {
        VolumioHandler volumioHandler = handler;
        if (volumioHandler != null) {
            volumioHandler.removeFromQueue(index);
        }
    }

    @RuleAction(label = "Save Queue to Playlist", description = "Saves the queue to a new or existing playlist.")
    public void saveQueueToPlaylist(
            @ActionInput(name = "name", type = "java.lang.String", label = "Name", description = "The name of the playlist.", required = true) String name) {
        VolumioHandler volumioHandler = handler;
        if (volumioHandler != null) {
            volumioHandler.saveQueueToPlaylist(name);
        }
    }

    @RuleAction(label = "Delete Playlist", description = "Deletes a playlist.")
    public void deletePlaylist(
            @ActionInput(name = "name", type = "java.lang.String", label = "Name", description = "The name of the playlist.", required = true) String name) {
        VolumioHandler volumioHandler = handler;
        if (volumioHandler != null) {
            volumioHandler.deletePlaylist(name);
        }
    }

    public static void removeFromQueue(ThingActions actions, int index) {
        ((VolumioActions) actions).removeFromQueue(index);
    }

    public static void saveQueueToPlaylist(ThingActions actions, String name) {
        ((VolumioActions) actions).saveQueueToPlaylist(name);
    }

    public static void deletePlaylist(ThingActions actions, String name) {
        ((VolumioActions) actions).deletePlaylist(name);
    }
}
