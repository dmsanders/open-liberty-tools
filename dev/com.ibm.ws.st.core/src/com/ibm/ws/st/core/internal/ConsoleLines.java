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
package com.ibm.ws.st.core.internal;

/** Reassemble complete lines from one Eclipse process stream. */
public final class ConsoleLines {
    // Bound retained data from applications that print indefinitely without a newline.
    private static final int MAX_PENDING = 1024 * 1024;
    private final StringBuilder pending = new StringBuilder();
    private boolean skipping;

    public synchronized String append(String chunk) {
        int start = 0;
        if (skipping) {
            while (start < chunk.length() && chunk.charAt(start) != '\r' && chunk.charAt(start) != '\n')
                start++;
            if (start == chunk.length())
                return "";
            skipping = false;
            start++;
        }

        int end = Math.max(chunk.lastIndexOf('\r'), chunk.lastIndexOf('\n')) + 1;
        String lines = "";
        if (end > start) {
            lines = pending.length() == 0 ? chunk.substring(start, end) : pending.append(chunk, start, end).toString();
            pending.setLength(0);
            start = end;
        }
        if (chunk.length() - start > MAX_PENDING - pending.length()) {
            pending.setLength(0);
            skipping = true;
        } else {
            pending.append(chunk, start, chunk.length());
        }
        return lines;
    }
}
