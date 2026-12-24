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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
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

    /** A learned code: the frequency, and the on and off times starting with an on time */
    private static final Pattern LEARNED = Pattern.compile("f=(\\d+)&s=(\\d+(?:\\.\\d+)*)");

    /** An off time in ms from which it separates 2 repeats of a code, inside a code these are shorter */
    private static final int REPEAT_GAP_MS = 10;

    /** An off time in ms from which it separates 2 presses of a button, repeats while holding it are closer */
    private static final int PRESS_GAP_MS = 150;

    /** The off time in ms after a code without repeats */
    private static final int END_GAP_MS = 100;

    /** The maximum number of times a signal can be sent */
    private static final int MAX_REPEATS = 10;

    /** The difference between 2 times that are the same, in periods of the carrier and as a part of the time */
    private static final int TOLERANCE = 8;
    private static final double RELATIVE_TOLERANCE = 0.25;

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

    /**
     * Converts a code, and repeats the signal
     *
     * @param code the code, either sendir or Pronto
     * @param repeats how many times the signal is sent, 1 to send the code as it is
     * @return the code in sendir format
     * @throws IllegalArgumentException if the code or the number of repeats is not valid
     */
    public static String toSendir(String code, int repeats) {
        if (repeats < 1 || repeats > MAX_REPEATS) {
            throw new IllegalArgumentException("Repeats must be from 1 to " + MAX_REPEATS);
        }
        final String sendir = toSendir(code);
        if (repeats == 1) {
            return sendir;
        }
        // sendir, connector address, id, frequency, repeat, offset, times
        final String[] parts = sendir.split(",", 7);
        final String[] times = parts[6].split(",");
        final int start;
        try {
            start = Integer.parseInt(parts[5]) - 1;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid sendir code");
        }
        if (start < 0 || start >= times.length || start % 2 != 0) {
            throw new IllegalArgumentException("Invalid sendir code");
        }
        final String repeated = String.join(",", Arrays.asList(times).subList(start, times.length));
        return String.join(",", parts[0], parts[1], parts[2], parts[3], "1", "1", parts[6])
                + ("," + repeated).repeat(repeats - 1);
    }

    /**
     * Converts a code learned by the brain. It may have more than one press of the button, and may be cut off in the
     * middle of a code. Only the complete codes of the first press are used. A remote repeats the signal as long as the
     * button is held, these repeats are removed.
     *
     * @param learned the result of the brain
     * @return the code in sendir format
     * @throws IllegalArgumentException if there is no complete code
     */
    public static String learnedToSendir(String learned) {
        final Matcher matcher = LEARNED.matcher(learned.trim());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("No IR code received");
        }
        final int frequency = Integer.parseInt(matcher.group(1));
        final int[] times = Pattern.compile("\\.").splitAsStream(matcher.group(2)).mapToInt(Integer::parseInt)
                .toArray();

        int end = 0;
        int gap = 0;
        for (int i = 1; i < times.length; i += 2) {
            final long ms = 1000L * times[i] / Math.max(1, frequency);
            if (ms >= REPEAT_GAP_MS) {
                end = i;
                if (ms >= PRESS_GAP_MS) {
                    break;
                }
                gap = times[i];
            } else if (i == times.length - 2) {
                // ends with an on time, so the last code is complete
                end = times.length;
            }
        }
        if (end == 0) {
            throw new IllegalArgumentException("The IR code is not complete");
        }
        end = getSignalEnd(times, end, frequency);
        return "sendir,1:1,1," + frequency + ",1,1,"
                + IntStream.of(times).limit(end).mapToObj(String::valueOf).collect(Collectors.joining(",")) + ","
                + (gap > 0 ? gap : frequency * END_GAP_MS / 1000);
    }

    /**
     * Finds the end of the signal without its repeats. A signal has 2 parts if the remote alternates between them.
     *
     * @param times the on and off times
     * @param end the end of the last complete part, without the off time after it
     * @param frequency the frequency
     * @return the end of the signal, without the off time after it
     */
    private static int getSignalEnd(int[] times, int end, int frequency) {
        final List<int[]> parts = new ArrayList<>();
        final List<Integer> ends = new ArrayList<>();
        int start = 0;
        for (int i = 1; i <= end; i += 2) {
            if (i == end || 1000L * times[i] / Math.max(1, frequency) >= REPEAT_GAP_MS) {
                parts.add(Arrays.copyOfRange(times, start, i));
                ends.add(i);
                start = i + 1;
            }
        }
        for (int length = 1; length <= 2; length++) {
            if (parts.size() > length && isRepeated(parts, length)) {
                return ends.get(length - 1);
            }
        }
        // some remotes send a much shorter signal while the button is held
        if (parts.size() > 1 && parts.get(1).length * 2 < parts.get(0).length
                && isRepeated(parts.subList(1, parts.size()), 1)) {
            return ends.get(0);
        }
        return end;
    }

    private static boolean isRepeated(List<int[]> parts, int length) {
        return IntStream.range(length, parts.size()).allMatch(i -> isSame(parts.get(i), parts.get(i - length)));
    }

    private static boolean isSame(int[] part, int[] other) {
        return part.length == other.length && IntStream.range(0, part.length).allMatch(i -> Math
                .abs(part[i] - other[i]) <= Math.max(TOLERANCE, RELATIVE_TOLERANCE * Math.max(part[i], other[i])));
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
