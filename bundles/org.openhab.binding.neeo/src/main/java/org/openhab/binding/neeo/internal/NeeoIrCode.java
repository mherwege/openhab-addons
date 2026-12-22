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

import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.eclipse.jdt.annotation.NonNullByDefault;

/**
 * Converts IR codes to the format the brain sends, which is the sendir format of Global Caché.
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoIrCode {

    /** sendir, connector address, id, frequency, repeat, offset and pairs of on and off times */
    private static final Pattern SENDIR = Pattern.compile("sendir,\\d+:\\d+(,\\d+){4}((,\\d+){2})+");

    /** A learned Pronto code: 4 or more words of 4 hexadecimal digits */
    private static final Pattern PRONTO = Pattern.compile("0000( [0-9a-fA-F]{4}){3,}");

    /** The length in µs of the unit in which a Pronto code gives the carrier frequency */
    private static final double PRONTO_CLOCK = 0.241246;

    private NeeoIrCode() {
    }

    /**
     * Converts a code
     *
     * @param code the code, either sendir or Pronto
     * @return the code in sendir format
     * @throws IllegalArgumentException if the code is not valid
     */
    public static String toSendir(String code) {
        final String trimmed = code.trim();
        if (trimmed.startsWith("sendir")) {
            final String sendir = trimmed.replaceAll("\\s", "");
            if (!SENDIR.matcher(sendir).matches()) {
                throw new IllegalArgumentException("Invalid sendir code");
            }
            return sendir;
        }
        final String pronto = trimmed.replaceAll("\\s+", " ");
        if (PRONTO.matcher(pronto).matches()) {
            return prontoToSendir(pronto);
        }
        throw new IllegalArgumentException("Not a sendir or learned Pronto code");
    }

    private static String prontoToSendir(String pronto) {
        final int[] words = Pattern.compile(" ").splitAsStream(pronto).mapToInt(word -> Integer.parseInt(word, 16))
                .toArray();
        final int onceLength = words[2] * 2;
        final int repeatLength = words[3] * 2;
        final int length = onceLength + repeatLength;
        if (words[1] == 0 || length == 0 || words.length != 4 + length) {
            throw new IllegalArgumentException("Invalid Pronto code");
        }
        final long frequency = Math.round(1_000_000 / (words[1] * PRONTO_CLOCK));
        // where the part to repeat starts, counting from 1
        final int offset = repeatLength == 0 ? 1 : onceLength + 1;
        return "sendir,1:1,1," + frequency + ",1," + offset + ","
                + IntStream.of(words).skip(4).mapToObj(String::valueOf).collect(Collectors.joining(","));
    }
}
