/*******************************************************************************
 * Copyright (c) 2026 IBM Corporation and others.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v10.html
 *
 * Contributors:
 *     IBM Corporation - initial API and implementation
 *******************************************************************************/
package com.ibm.ws.st.core.tests.config;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.ibm.ws.st.core.internal.ConsoleLines;

public class ServerMonitorTest {
    @Test
    public void reassembleEverySplitIncludingJsonAndCrLf() {
        String[] messages = { "CWWKZ0003I: The application DemoEAR updated in 0.2 seconds.",
                              "CWWKZ0001I: Application DemoEAR started in 0.94 seconds.",
                              "{\"message\":\"CWWKF0011I: The server is ready.\"}" };
        for (String message : messages) {
            for (int i = 0; i <= message.length(); i++) {
                ConsoleLines lines = new ConsoleLines();
                assertEquals("", lines.append(message.substring(0, i)));
                assertEquals(message + "\r\n", lines.append(message.substring(i) + "\r\n"));
            }
        }
    }

    @Test
    public void keepSeparateTailsAndRecoverAfterOversizedOutput() {
        ConsoleLines out = new ConsoleLines();
        ConsoleLines err = new ConsoleLines();
        assertEquals("a\rb\n", out.append("a\rb\nCWWK"));
        assertEquals("", err.append("error"));
        assertEquals("CWWKF0011I\r", out.append("F0011I\r"));
        assertEquals("error\n", err.append("\n"));
        assertEquals("\n", out.append("\npartial"));
        assertEquals("", out.append(new String(new char[1024 * 1024])));
        assertEquals("ok\n", out.append("tail\nok\n"));
    }
}
