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
package org.openhab.io.neeo.internal.servletservices;

import static org.mockito.Mockito.*;

import java.io.IOException;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.Test;
import org.openhab.io.neeo.internal.ServiceContext;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Tests that {@link NeeoBrainSearchService} rejects incomplete db requests with a 400
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoBrainSearchServiceTest {

    private final NeeoBrainSearchService service = new NeeoBrainSearchService(mock(ServiceContext.class));

    private void assertBadRequest(@Nullable String queryString, String... paths) throws IOException {
        final HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getQueryString()).thenReturn(queryString);
        final HttpServletResponse resp = mock(HttpServletResponse.class);

        service.handleGet(req, paths, resp);

        verify(resp).sendError(HttpServletResponse.SC_BAD_REQUEST);
    }

    @Test
    public void dbWithoutSearchOrIdIsBadRequest() throws IOException {
        assertBadRequest(null, "db");
    }

    @Test
    public void searchWithoutTermIsBadRequest() throws IOException {
        assertBadRequest(null, "db", "search");
        assertBadRequest("", "db", "search");
        assertBadRequest("q=", "db", "search");
        assertBadRequest("q", "db", "search");
    }
}
