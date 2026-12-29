/*
 * SPDX-FileCopyrightText: The PixelOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.custom;

/**
 * Settings of the OpenSSH server. Only the Settings app may call this.
 *
 * @hide
 */
interface ISshAccessService {
    boolean isEnabled();
    void setEnabled(boolean enabled);

    boolean isRootLoginAllowed();
    /** Not allowing it anymore ends all open sessions. */
    void setRootLoginAllowed(boolean allowed);

    /** Returns every line of the authorized keys file that sshd would try. */
    List<String> getKeys();
    /** Adds public keys, one per string and without options. Skips those that are saved already. */
    void addKeys(in List<String> lines);
    /** Removes a line as returned by getKeys(), and ends all open sessions. */
    void removeKey(String line);
}
