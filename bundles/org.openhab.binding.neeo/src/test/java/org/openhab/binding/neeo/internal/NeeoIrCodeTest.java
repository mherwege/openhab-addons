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

import static org.junit.jupiter.api.Assertions.*;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests the conversion of IR codes
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class NeeoIrCodeTest {

    @Test
    public void sendirIsKept() {
        final String code = "sendir,1:1,1,38000,1,1,67,34,31,3860";

        assertEquals(code, NeeoIrCode.toSendir(code));
        assertEquals(code, NeeoIrCode.toSendir(" sendir,1:1,1,38000,1,1, 67,34,\n31,3860 "));
    }

    @Test
    public void prontoIsConverted() {
        // the part to repeat starts after the first 2 pairs
        assertEquals("sendir,1:1,1,38029,1,5,342,171,21,1500,342,85,21,3800",
                NeeoIrCode.toSendir("0000 006D 0002 0002 0156 00AB 0015 05DC 0156 0055 0015 0ED8"));
        // no part to repeat, or only that
        assertEquals("sendir,1:1,1,38029,1,1,342,171", NeeoIrCode.toSendir("0000 006d 0001 0000 0156 00ab"));
        assertEquals("sendir,1:1,1,38029,1,1,342,171", NeeoIrCode.toSendir("0000 006D 0000 0001 0156 00AB"));
    }

    @Test
    public void learnedCodeOfTheFirstPressIsUsed() {
        // 2 codes, and after 273 ms a part of the next press
        assertEquals("sendir,1:1,1,37037,1,1,65,64,32,3395",
                NeeoIrCode.learnedToSendir("f=37037&s=65.64.32.3395.65.64.32.10124.65.32.32.64"));
    }

    @Test
    public void incompleteRepeatOfALearnedCodeIsDropped() {
        assertEquals("sendir,1:1,1,38000,1,1,342,171,21,1500",
                NeeoIrCode.learnedToSendir("f=38000&s=342.171.21.1500.342.85"));
        assertEquals("sendir,1:1,1,38000,1,1,342,171,21,1500,342,85,21,1500",
                NeeoIrCode.learnedToSendir("f=38000&s=342.171.21.1500.342.85.21"));
    }

    @Test
    public void repeatsOfALearnedCodeAreRemoved() {
        // the times are not exactly the same
        assertEquals("sendir,1:1,1,38000,1,1,32,34,67,66,32,3399",
                NeeoIrCode.learnedToSendir("f=38000&s=32.34.67.66.32.3399.31.35.65.68.34.3397.34.32.66.65.31.3399"));
        // 2 alternating signals
        assertEquals("sendir,1:1,1,38000,1,1,10,30,10,1700,10,70,10,1700",
                NeeoIrCode.learnedToSendir("f=38000&s=10.30.10.1700.10.70.10.1700.10.30.10.1700"));
        // a shorter signal while the button is held
        assertEquals("sendir,1:1,1,38000,1,1,342,171,21,64,21,21,21,1500", NeeoIrCode
                .learnedToSendir("f=38000&s=342.171.21.64.21.21.21.1500.342.85.21.3650.342.85.21.1500"));
    }

    @Test
    public void differentSignalsOfALearnedCodeAreKept() {
        assertEquals("sendir,1:1,1,38000,1,1,32,34,67,1500,32,66,34,1500",
                NeeoIrCode.learnedToSendir("f=38000&s=32.34.67.1500.32.66.34.1500"));
    }

    @Test
    public void codeIsRepeated() {
        final String code = "sendir,1:1,1,38000,1,1,67,34,31,3860";

        assertEquals(code, NeeoIrCode.toSendir(code, 1));
        assertEquals("sendir,1:1,1,38000,1,1,67,34,31,3860,67,34,31,3860,67,34,31,3860", NeeoIrCode.toSendir(code, 3));
        // only the part from the offset is repeated, and the parameter replaces the count in the code
        assertEquals("sendir,1:1,1,38000,1,1,342,171,21,1500,21,1500",
                NeeoIrCode.toSendir("sendir,1:1,1,38000,4,3,342,171,21,1500", 2));
        assertEquals("sendir,1:1,1,38000,4,3,342,171,21,1500",
                NeeoIrCode.toSendir("sendir,1:1,1,38000,4,3,342,171,21,1500", 1));
    }

    @ParameterizedTest
    @ValueSource(ints = { -1, 0, 11 })
    public void invalidRepeatsAreRejected(int repeats) {
        assertThrows(IllegalArgumentException.class,
                () -> NeeoIrCode.toSendir("sendir,1:1,1,38000,1,1,67,34,31,3860", repeats));
    }

    @ParameterizedTest
    @ValueSource(strings = { "0", "2", "5", "99999999999" })
    public void codeWithInvalidOffsetIsNotRepeated(String offset) {
        assertThrows(IllegalArgumentException.class,
                () -> NeeoIrCode.toSendir("sendir,1:1,1,38000,1," + offset + ",67,34,31,3860", 2));
    }

    @Test
    public void learnedCodeWithoutRepeatGetsAnEnd() {
        assertEquals("sendir,1:1,1,38000,1,1,342,171,21,3800", NeeoIrCode.learnedToSendir("f=38000&s=342.171.21"));
    }

    @Test
    public void incompleteLearnedCodesAreRejected() {
        for (String learned : new String[] { "", "f=0&s=", "f=38000&s=", "f=38000&s=342", "f=38000&s=342.171",
                "f=38000&s=342.171.21.64" }) {
            assertThrows(IllegalArgumentException.class, () -> NeeoIrCode.learnedToSendir(learned), learned);
        }
    }

    @Test
    public void invalidCodesAreRejected() {
        for (String code : new String[] { "", "text", "sendir", "sendir,1:1,1,38000,1,1", "sendir,1:1,1,38000,1,1,67",
                "sendir,1:1,1,38000,1,1,67,34,31", "sendir,1:1,1,38000,1,1,67,34&x=1", "0000 006D 0002 0000 0156 00AB",
                "0000 0000 0001 0000 0156 00AB", "0000 006D 0000 0000", "5000 0073 0000 0001" }) {
            assertThrows(IllegalArgumentException.class, () -> NeeoIrCode.toSendir(code), code);
        }
    }
}
