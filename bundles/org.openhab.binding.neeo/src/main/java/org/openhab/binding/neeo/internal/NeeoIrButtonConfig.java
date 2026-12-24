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
package org.openhab.binding.neeo.internal;

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * The configuration of a channel that sends an IR code
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoIrButtonConfig {

    /** The IR code, either sendir or Pronto */
    public String code = "";

    /** How many times the signal is sent */
    public int repeats = 1;
}
