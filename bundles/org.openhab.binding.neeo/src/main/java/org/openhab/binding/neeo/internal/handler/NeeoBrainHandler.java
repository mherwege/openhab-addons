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
import java.net.InetSocketAddress;
import java.net.MalformedURLException;
import java.net.Socket;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.eclipse.jetty.client.HttpClient;
import org.openhab.binding.neeo.internal.NeeoBrainApi;
import org.openhab.binding.neeo.internal.NeeoBrainConfig;
import org.openhab.binding.neeo.internal.NeeoConstants;
import org.openhab.binding.neeo.internal.NeeoIrCode;
import org.openhab.binding.neeo.internal.NeeoUtil;
import org.openhab.binding.neeo.internal.action.NeeoBrainActions;
import org.openhab.binding.neeo.internal.models.NeeoAction;
import org.openhab.binding.neeo.internal.models.NeeoBrain;
import org.openhab.core.net.CidrAddress;
import org.openhab.core.net.NetworkAddressChangeListener;
import org.openhab.core.net.NetworkAddressService;
import org.openhab.core.thing.Bridge;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.thing.binding.BaseBridgeHandler;
import org.openhab.core.thing.binding.ThingHandlerService;
import org.openhab.core.types.Command;
import org.ops4j.pax.web.service.http.HttpService;
import org.ops4j.pax.web.service.http.NamespaceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.Gson;

import jakarta.servlet.ServletException;

/**
 * A subclass of {@link BaseBridgeHandler} is responsible for handling commands and discovery for a
 * {@link NeeoBrain}
 *
 * @author Tim Roberts - Initial contribution
 */
@NonNullByDefault
public class NeeoBrainHandler extends BaseBridgeHandler implements NetworkAddressChangeListener {

    /** The logger */
    private final Logger logger = LoggerFactory.getLogger(NeeoBrainHandler.class);

    /** The {@link HttpService} to register callbacks */
    private final HttpService httpService;

    /** The {@link NetworkAddressService} to use */
    private final NetworkAddressService networkAddressService;

    private final HttpClient httpClient;

    /** GSON implementation - only used to deserialize {@link NeeoAction} */
    private final Gson gson = new Gson();

    /** The port the HTTP service is listening on */
    private final int servicePort;

    /**
     * The initialization task (null until set by {@link #initializeTask()} and set back to null in {@link #dispose()}
     */
    private final AtomicReference<@Nullable Future<?>> initializationTask = new AtomicReference<>();

    /** The check status task (not-null when connecting, null otherwise) */
    private final AtomicReference<@Nullable Future<?>> checkStatus = new AtomicReference<>();

    /** The lock that protected multi-threaded access to the state variables */
    private final ReadWriteLock stateLock = new ReentrantReadWriteLock();

    /** The {@link NeeoBrainApi} (null until set by {@link #initializationTask}) */
    @Nullable
    private NeeoBrainApi neeoBrainApi;

    /** How long to wait before trying to connect again, if the status isn't checked */
    private static final int RETRY_SECONDS = 60;

    /** How long to wait for the button of a remote when learning its IR code */
    private static final int IR_LEARN_MS = 10_000;

    /** Set while learning an IR code, the brain can learn only one at a time */
    private final AtomicBoolean isLearningIr = new AtomicBoolean();

    /** The path to the forward action servlet - will be null if not enabled */
    @Nullable
    private String servletPath;

    /** The servlet for forward actions - will be null if not enabled */
    @Nullable
    private NeeoForwardActionsServlet forwardActionServlet;

    /**
     * Instantiates a new neeo brain handler from the {@link Bridge}, service port, {@link HttpService} and
     * {@link NetworkAddressService}.
     *
     * @param bridge the non-null {@link Bridge}
     * @param servicePort the service port the http service is listening on
     * @param httpService the non-null {@link HttpService}
     * @param networkAddressService the non-null {@link NetworkAddressService}
     */
    NeeoBrainHandler(Bridge bridge, int servicePort, HttpService httpService,
            NetworkAddressService networkAddressService, HttpClient httpClient) {
        super(bridge);

        this.servicePort = servicePort;
        this.httpService = httpService;
        this.networkAddressService = networkAddressService;
        this.httpClient = httpClient;
    }

    /**
     * Handles any {@link Command} sent - this bridge has no commands and does nothing
     *
     * @see
     *      org.openhab.core.thing.binding.ThingHandler#handleCommand(org.openhab.core.thing.ChannelUID,
     *      org.openhab.core.types.Command)
     */
    @Override
    public void handleCommand(ChannelUID channelUID, Command command) {
    }

    /**
     * Cancels any existing initialization tasks and schedules a new task
     *
     * @see org.openhab.core.thing.binding.BaseThingHandler#initialize()
     */
    @Override
    public void initialize() {
        networkAddressService.addNetworkAddressChangeListener(this);
        connect();
    }

    @Override
    public void onPrimaryAddressChanged(@Nullable String oldPrimaryAddress, @Nullable String newPrimaryAddress) {
        if (newPrimaryAddress != null && getBrainConfig().isEnableForwardActions()) {
            logger.debug("Primary address changed to {}, registering the forward actions again", newPrimaryAddress);
            connect();
        }
    }

    @Override
    public void onChanged(List<CidrAddress> added, List<CidrAddress> removed) {
        // only the primary address is used
    }

    private void connect() {
        NeeoUtil.cancel(initializationTask.getAndSet(scheduler.submit(() -> {
            initializeTask();
        })));
    }

    /**
     * Initializes the bridge by connecting to the configuration ip address and parsing the results. Properties will be
     * set and the thing will go online. If the brain can't be reached, another attempt is planned.
     */
    private void initializeTask() {
        int retrySeconds = RETRY_SECONDS;
        final Lock writerLock = stateLock.writeLock();
        writerLock.lock();
        try {
            NeeoUtil.checkInterrupt();

            final NeeoBrainConfig config = getBrainConfig();
            logger.trace("Brain-UID {}: config is {}", thing.getUID(), config);
            if (config.getCheckStatusInterval() > 0) {
                retrySeconds = config.getCheckStatusInterval();
            }

            // left from the previous connection
            NeeoUtil.cancel(checkStatus.getAndSet(null));
            removeServlet();

            final String ipAddress = config.getIpAddress();
            if (ipAddress == null || ipAddress.isEmpty()) {
                updateStatus(ThingStatusDetail.CONFIGURATION_ERROR, "Brain IP Address must be specified");
                return;
            }
            final NeeoBrainApi api = new NeeoBrainApi(ipAddress, httpClient);
            final NeeoBrain brain = api.getBrain();
            final String brainId = getNeeoBrainId();

            NeeoUtil.checkInterrupt();
            neeoBrainApi = api;

            final Map<String, String> properties = new HashMap<>();
            addProperty(properties, "Name", brain.getName());
            addProperty(properties, "Version", brain.getVersion());
            addProperty(properties, "Label", brain.getLabel());
            addProperty(properties, "Is Configured", String.valueOf(brain.isConfigured()));
            addProperty(properties, "Key", brain.getKey());
            addProperty(properties, "AirKey", brain.getAirkey());
            addProperty(properties, "Last Change", String.valueOf(brain.getLastChange()));
            updateProperties(properties);

            if (config.isEnableForwardActions()) {
                NeeoUtil.checkInterrupt();

                forwardActionServlet = new NeeoForwardActionsServlet(scheduler, json -> {
                    triggerChannel(NeeoConstants.CHANNEL_BRAIN_FOWARDACTIONS, json);

                    final NeeoAction action = gson.fromJson(json, NeeoAction.class);
                    if (action == null) {
                        logger.debug("Ignoring empty forward action");
                        return;
                    }
                    processAction(action);
                }, config.getForwardChain(), httpClient);

                NeeoUtil.checkInterrupt();
                try {
                    String servletPath = NeeoConstants.WEBAPP_FORWARDACTIONS.replace("{brainid}", brainId);

                    Hashtable<Object, Object> initParams = new Hashtable<>();
                    initParams.put("servlet-name", servletPath);

                    httpService.registerServlet(servletPath, forwardActionServlet, initParams,
                            httpService.createDefaultHttpContext());
                    this.servletPath = servletPath;

                    final URL callbackURL = createCallbackUrl(brainId, config);
                    if (callbackURL == null) {
                        logger.debug(
                                "Unable to create a callback URL because there is no primary address specified (please set the primary address in the configuration)");
                    } else {
                        final URL url = callbackURL.toURI().resolve(servletPath).toURL();
                        api.registerForwardActions(url);
                    }
                } catch (NamespaceException | ServletException | URISyntaxException e) {
                    logger.debug("Error registering forward actions to {}: {}", servletPath, e.getMessage(), e);
                }
            }

            NeeoUtil.checkInterrupt();
            updateStatus(ThingStatus.ONLINE);
            NeeoUtil.checkInterrupt();
            if (config.getCheckStatusInterval() > 0) {
                NeeoUtil.cancel(checkStatus.getAndSet(scheduler.scheduleWithFixedDelay(() -> {
                    try {
                        NeeoUtil.checkInterrupt();
                        checkStatus(ipAddress);
                    } catch (InterruptedException e) {
                        // do nothing - we were interrupted and should stop
                    }
                }, config.getCheckStatusInterval(), config.getCheckStatusInterval(), TimeUnit.SECONDS)));
            }
        } catch (IOException e) {
            logger.debug("Exception occurred connecting to brain: {}", e.getMessage(), e);
            neeoBrainApi = null;
            removeServlet();
            if (!Thread.currentThread().isInterrupted()) {
                updateStatus(ThingStatusDetail.COMMUNICATION_ERROR,
                        "Exception occurred connecting to brain: " + e.getMessage());
                initializationTask.set(scheduler.schedule(this::initializeTask, retrySeconds, TimeUnit.SECONDS));
            }
        } catch (InterruptedException e) {
            logger.debug("Initialization was interrupted", e);
        } finally {
            writerLock.unlock();
        }
    }

    /**
     * Processes a forward action. If several rooms have a recipe with that name, the brain is asked which one is
     * active.
     */
    private void processAction(NeeoAction action) {
        final List<NeeoRoomHandler> rooms = new ArrayList<>();
        for (Thing room : getThing().getThings()) {
            if (room.getHandler() instanceof NeeoRoomHandler roomHandler && roomHandler.isRoomOf(action)) {
                rooms.add(roomHandler);
            }
        }
        if (rooms.size() == 1) {
            rooms.getFirst().processAction(action);
        } else {
            rooms.forEach(NeeoRoomHandler::scheduleRefresh);
        }
    }

    /**
     * Helper method to add a property to the properties map if the value is not null
     *
     * @param properties a non-null properties map
     * @param key a non-null, non-empty key
     * @param value a possibly null, possibly empty key
     */
    private void addProperty(Map<String, String> properties, String key, @Nullable String value) {
        if (value != null && !value.isEmpty()) {
            properties.put(key, value);
        }
    }

    /**
     * Gets the {@link NeeoBrainApi} used by this bridge
     *
     * @return a possibly null {@link NeeoBrainApi}
     */
    @Nullable
    public NeeoBrainApi getNeeoBrainApi() {
        final Lock readerLock = stateLock.readLock();
        readerLock.lock();
        try {
            return neeoBrainApi;
        } finally {
            readerLock.unlock();
        }
    }

    /**
     * Sends an IR code
     *
     * @param code the code in sendir format
     */
    public void sendIr(String code) {
        final NeeoBrainApi api = getNeeoBrainApi();
        if (api == null) {
            logger.debug("Not connected to the brain, IR code is not sent");
            return;
        }
        try {
            api.sendIr(code);
        } catch (IOException e) {
            logger.warn("Could not send IR code: {}", e.getMessage());
        }
    }

    /**
     * Learns an IR code. This waits for 10 seconds, a button of the remote has to be pressed in that time.
     *
     * @return the code in sendir format
     * @throws IOException if the brain can't learn a code now
     * @throws IllegalArgumentException if there was no complete code
     * @throws InterruptedException if interrupted while waiting
     */
    public String learnIr() throws IOException, InterruptedException {
        final NeeoBrainApi api = getNeeoBrainApi();
        if (api == null) {
            throw new IOException("Not connected to the brain");
        }
        if (!isLearningIr.compareAndSet(false, true)) {
            throw new IOException("Already learning another IR code");
        }
        try {
            final String signal;
            api.startIrLearn();
            try {
                Thread.sleep(IR_LEARN_MS);
            } finally {
                signal = api.stopIrLearn();
            }
            logger.debug("Learned IR signal: {}", signal);
            return NeeoIrCode.learnedToSendir(signal);
        } finally {
            isLearningIr.set(false);
        }
    }

    @Override
    public Collection<Class<? extends ThingHandlerService>> getServices() {
        return List.of(NeeoBrainActions.class);
    }

    /**
     * Gets the brain id used by this bridge
     *
     * @return a non-null, non-empty brain id
     */
    public String getNeeoBrainId() {
        return getThing().getUID().getId();
    }

    /**
     * Helper method to get the {@link NeeoBrainConfig}
     *
     * @return the {@link NeeoBrainConfig}
     */
    private NeeoBrainConfig getBrainConfig() {
        return getConfigAs(NeeoBrainConfig.class);
    }

    /**
     * Checks the status of the brain via a quick socket connection. If the status is unavailable and we are
     * {@link ThingStatus#ONLINE}, then we go {@link ThingStatus#OFFLINE}. If the status is available and we are
     * {@link ThingStatus#OFFLINE}, we go {@link ThingStatus#ONLINE}.
     *
     * @param ipAddress a non-null, non-empty IP address
     */
    private void checkStatus(String ipAddress) {
        NeeoUtil.requireNotEmpty(ipAddress, "ipAddress cannot be empty");

        try {
            try (Socket soc = new Socket()) {
                soc.connect(new InetSocketAddress(ipAddress, NeeoConstants.DEFAULT_BRAIN_PORT), 5000);
            }
            logger.trace("Checking connectivity to {}:{} - successful", ipAddress, NeeoConstants.DEFAULT_BRAIN_PORT);

            if (getThing().getStatus() != ThingStatus.ONLINE) {
                updateStatus(ThingStatus.ONLINE);
            }
        } catch (IOException e) {
            if (getThing().getStatus() == ThingStatus.ONLINE) {
                logger.debug("Checking connectivity to {}:{} - unsuccessful - going offline: {}", ipAddress,
                        NeeoConstants.DEFAULT_BRAIN_PORT, e.getMessage(), e);
                updateStatus(ThingStatusDetail.COMMUNICATION_ERROR,
                        "Exception occurred connecting to brain: " + e.getMessage());
            } else {
                logger.debug("Checking connectivity to {}:{} - unsuccessful - still offline", ipAddress,
                        NeeoConstants.DEFAULT_BRAIN_PORT);
            }
        }
    }

    /**
     * Disposes of the bridge by closing/removing the {@link #neeoBrainApi} and canceling/removing any pending
     * {@link #initializeTask()}
     */
    @Override
    public void dispose() {
        networkAddressService.removeNetworkAddressChangeListener(this);

        // stop a running initialization, it holds the lock
        NeeoUtil.cancel(initializationTask.getAndSet(null));

        final Lock writerLock = stateLock.writeLock();
        writerLock.lock();
        try {
            final NeeoBrainApi api = neeoBrainApi;
            neeoBrainApi = null;

            // the initialization could have planned another attempt before it stopped
            NeeoUtil.cancel(initializationTask.getAndSet(null));
            NeeoUtil.cancel(checkStatus.getAndSet(null));

            if (forwardActionServlet != null && api != null) {
                try {
                    api.deregisterForwardActions();
                } catch (IOException e) {
                    logger.debug("IOException occurred deregistering the forward actions: {}", e.getMessage(), e);
                }
            }
            removeServlet();

            NeeoUtil.close(api);
        } finally {
            writerLock.unlock();
        }
    }

    /**
     * Removes the servlet for the forward actions, if there is one
     */
    private void removeServlet() {
        forwardActionServlet = null;
        final String localServletPath = servletPath;
        if (localServletPath != null) {
            servletPath = null;
            httpService.unregister(localServletPath);
        }
    }

    /**
     * Creates the URL the brain should callback. Note: if there is multiple interfaces, we try to prefer the one on the
     * same subnet as the brain
     *
     * @param brainId the non-null, non-empty brain identifier
     * @param config the non-null brain configuration
     * @return the callback URL
     * @throws MalformedURLException if the URL is malformed
     * @throws URISyntaxException if the URI is malformed
     */
    @Nullable
    private URL createCallbackUrl(String brainId, NeeoBrainConfig config)
            throws MalformedURLException, URISyntaxException {
        NeeoUtil.requireNotEmpty(brainId, "brainId cannot be empty");

        final String ipAddress = networkAddressService.getPrimaryIpv4HostAddress();
        if (ipAddress == null) {
            logger.debug("No network interface could be found.");
            return null;
        }

        return new URI("http", null, ipAddress, servicePort, null, null, null).toURL();
    }
}
