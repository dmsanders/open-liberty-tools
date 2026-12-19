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
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;

import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.wst.server.core.IServer;
import org.junit.Test;

import com.ibm.ws.st.core.internal.ConsoleLines;
import com.ibm.ws.st.core.internal.WebSphereServerBehaviour;

public class ServerMonitorTest {
    private static class Behaviour extends WebSphereServerBehaviour {
        static IStatus await(int state, Map<String, Integer> pending, NullProgressMonitor monitor, long timeout) {
            IServer server = (IServer) Proxy.newProxyInstance(IServer.class.getClassLoader(), new Class<?>[] { IServer.class },
                                                             (proxy, method, args) -> state);
            return waitForApplicationStatus(server, pending, monitor, timeout);
        }
    }

    @Test(timeout = 5000)
    public void missingUpdateReportsPendingApplications() {
        Map<String, Integer> pending = Collections.synchronizedMap(new HashMap<String, Integer>());
        pending.put("DemoEAR", 43);
        NullProgressMonitor monitor = new NullProgressMonitor();
        IStatus result = Behaviour.await(IServer.STATE_STARTED, pending, monitor, 1);
        assertEquals(IStatus.ERROR, result.getSeverity());
        assertTrue(result.getMessage().contains("DemoEAR"));
        assertTrue(pending.containsKey("DemoEAR"));
        assertTrue(Behaviour.await(IServer.STATE_STARTED, pending, monitor, 0).isOK());
        assertTrue(Behaviour.await(IServer.STATE_STARTING, pending, monitor, -1).isOK());
        monitor.setCanceled(true);
        assertEquals(IStatus.CANCEL, Behaviour.await(IServer.STATE_STARTED, pending, monitor, -1).getSeverity());
    }

    @Test(timeout = 5000)
    public void confirmationDuringWaitCompletesPublish() throws Exception {
        Map<String, Integer> pending = Collections.synchronizedMap(new HashMap<String, Integer>());
        pending.put("DemoEAR", 43);
        CountDownLatch started = new CountDownLatch(1);
        NullProgressMonitor monitor = new NullProgressMonitor() {
            @Override
            public boolean isCanceled() {
                started.countDown();
                return false;
            }
        };
        FutureTask<IStatus> publish = new FutureTask<>(() -> Behaviour.await(IServer.STATE_STARTED, pending, monitor, -1));
        new Thread(publish).start();
        try {
            started.await();
            synchronized (pending) {
                pending.remove("DemoEAR");
                pending.notifyAll();
            }
            assertTrue(publish.get().isOK());
        } finally {
            publish.cancel(true);
        }
    }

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
