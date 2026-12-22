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

    @RuleAction(label = "Play from Queue", description = "Plays an entry of the queue.")
    public void playFromQueue(
            @ActionInput(name = "index", type = "int", label = "Index", description = "The index of the entry in the queue, starting from 0.", required = true) int index) {
        VolumioHandler volumioHandler = handler;
        if (volumioHandler != null) {
            volumioHandler.playFromQueue(index);
        }
    }

    @RuleAction(label = "Move in Queue", description = "Moves an entry of the queue.")
    public void moveInQueue(
            @ActionInput(name = "from", type = "int", label = "From", description = "The index of the entry in the queue, starting from 0.", required = true) int from,
            @ActionInput(name = "to", type = "int", label = "To", description = "The new index of the entry.", required = true) int to) {
        VolumioHandler volumioHandler = handler;
        if (volumioHandler != null) {
            volumioHandler.moveInQueue(from, to);
        }
    }

    @RuleAction(label = "Add to Queue", description = "Adds a track, album or stream at the end of the queue.")
    public void addToQueue(
            @ActionInput(name = "uri", type = "java.lang.String", label = "URI", description = "The URI of the track, album or stream.", required = true) String uri,
            @ActionInput(name = "title", type = "java.lang.String", label = "Title", description = "The title of the entry.", required = true) String title,
            @ActionInput(name = "service", type = "java.lang.String", label = "Service", description = "The service of the URI, e.g. mpd, webradio or spop.", required = true) String service) {
        VolumioHandler volumioHandler = handler;
        if (volumioHandler != null) {
            volumioHandler.addToQueue(uri, title, service);
        }
    }

    @RuleAction(label = "Play Next", description = "Adds a track, album or stream to the queue after the current track.")
    public void playNext(
            @ActionInput(name = "uri", type = "java.lang.String", label = "URI", description = "The URI of the track, album or stream.", required = true) String uri,
            @ActionInput(name = "title", type = "java.lang.String", label = "Title", description = "The title of the entry.", required = true) String title,
            @ActionInput(name = "service", type = "java.lang.String", label = "Service", description = "The service of the URI, e.g. mpd, webradio or spop.", required = true) String service) {
        VolumioHandler volumioHandler = handler;
        if (volumioHandler != null) {
            volumioHandler.playNext(uri, title, service);
        }
    }

    @RuleAction(label = "Add Playlist to Queue", description = "Adds all tracks of a playlist at the end of the queue.")
    public void addPlaylistToQueue(
            @ActionInput(name = "name", type = "java.lang.String", label = "Name", description = "The name of the playlist.", required = true) String name) {
        VolumioHandler volumioHandler = handler;
        if (volumioHandler != null) {
            volumioHandler.addPlaylistToQueue(name);
        }
    }

    @RuleAction(label = "Create Playlist", description = "Creates an empty playlist.")
    public void createPlaylist(
            @ActionInput(name = "name", type = "java.lang.String", label = "Name", description = "The name of the playlist.", required = true) String name) {
        VolumioHandler volumioHandler = handler;
        if (volumioHandler != null) {
            volumioHandler.createPlaylist(name);
        }
    }

    @RuleAction(label = "Add to Playlist", description = "Adds a track, album or stream to a playlist.")
    public void addToPlaylist(
            @ActionInput(name = "name", type = "java.lang.String", label = "Name", description = "The name of the playlist.", required = true) String name,
            @ActionInput(name = "uri", type = "java.lang.String", label = "URI", description = "The URI of the track, album or stream.", required = true) String uri,
            @ActionInput(name = "service", type = "java.lang.String", label = "Service", description = "The service of the URI, e.g. mpd, webradio or spop.", required = true) String service) {
        VolumioHandler volumioHandler = handler;
        if (volumioHandler != null) {
            volumioHandler.addToPlaylist(name, uri, service);
        }
    }

    @RuleAction(label = "Remove from Playlist", description = "Removes a track or stream from a playlist.")
    public void removeFromPlaylist(
            @ActionInput(name = "name", type = "java.lang.String", label = "Name", description = "The name of the playlist.", required = true) String name,
            @ActionInput(name = "uri", type = "java.lang.String", label = "URI", description = "The URI of the track, album or stream.", required = true) String uri,
            @ActionInput(name = "service", type = "java.lang.String", label = "Service", description = "The service of the URI, e.g. mpd, webradio or spop.", required = true) String service) {
        VolumioHandler volumioHandler = handler;
        if (volumioHandler != null) {
            volumioHandler.removeFromPlaylist(name, uri, service);
        }
    }

    @RuleAction(label = "Add to Favourites", description = "Adds a track or stream to the favourites.")
    public void addToFavourites(
            @ActionInput(name = "uri", type = "java.lang.String", label = "URI", description = "The URI of the track, album or stream.", required = true) String uri,
            @ActionInput(name = "title", type = "java.lang.String", label = "Title", description = "The title of the entry.", required = true) String title,
            @ActionInput(name = "service", type = "java.lang.String", label = "Service", description = "The service of the URI, e.g. mpd, webradio or spop.", required = true) String service) {
        VolumioHandler volumioHandler = handler;
        if (volumioHandler != null) {
            volumioHandler.addToFavourites(uri, title, service);
        }
    }

    @RuleAction(label = "Remove from Favourites", description = "Removes a track or stream from the favourites.")
    public void removeFromFavourites(
            @ActionInput(name = "uri", type = "java.lang.String", label = "URI", description = "The URI of the track, album or stream.", required = true) String uri,
            @ActionInput(name = "service", type = "java.lang.String", label = "Service", description = "The service of the URI, e.g. mpd, webradio or spop.", required = true) String service) {
        VolumioHandler volumioHandler = handler;
        if (volumioHandler != null) {
            volumioHandler.removeFromFavourites(uri, service);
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

    public static void playFromQueue(ThingActions actions, int index) {
        ((VolumioActions) actions).playFromQueue(index);
    }

    public static void moveInQueue(ThingActions actions, int from, int to) {
        ((VolumioActions) actions).moveInQueue(from, to);
    }

    public static void addToQueue(ThingActions actions, String uri, String title, String service) {
        ((VolumioActions) actions).addToQueue(uri, title, service);
    }

    public static void playNext(ThingActions actions, String uri, String title, String service) {
        ((VolumioActions) actions).playNext(uri, title, service);
    }

    public static void addPlaylistToQueue(ThingActions actions, String name) {
        ((VolumioActions) actions).addPlaylistToQueue(name);
    }

    public static void createPlaylist(ThingActions actions, String name) {
        ((VolumioActions) actions).createPlaylist(name);
    }

    public static void addToPlaylist(ThingActions actions, String name, String uri, String service) {
        ((VolumioActions) actions).addToPlaylist(name, uri, service);
    }

    public static void removeFromPlaylist(ThingActions actions, String name, String uri, String service) {
        ((VolumioActions) actions).removeFromPlaylist(name, uri, service);
    }

    public static void addToFavourites(ThingActions actions, String uri, String title, String service) {
        ((VolumioActions) actions).addToFavourites(uri, title, service);
    }

    public static void removeFromFavourites(ThingActions actions, String uri, String service) {
        ((VolumioActions) actions).removeFromFavourites(uri, service);
    }
}
