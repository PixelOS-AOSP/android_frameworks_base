/*
 * SPDX-FileCopyrightText: The PixelOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.custom;

import android.app.ActivityManagerInternal;
import android.content.Context;
import android.os.Binder;
import android.os.FileUtils;
import android.os.Process;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Slog;

import com.android.internal.annotations.GuardedBy;
import com.android.internal.custom.ISshAccessService;
import com.android.server.LocalServices;
import com.android.server.SystemService;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Owns the switch, the authorized keys and the root login setting of the OpenSSH server.
 *
 * <p>These are here and not in the Settings app, because SELinux can't tell Settings from the other
 * apps that run as the system user. None of them may let a computer log in.
 */
public class SshAccessService extends SystemService {

    private static final String TAG = "SshAccessService";

    private static final String SERVICE_NAME = "ssh_access";
    private static final String SETTINGS_PACKAGE = "com.android.settings";

    private static final String INIT_SERVICE = "sshd";
    private static final String PROPERTY_SSH_ENABLED = "persist.sys.ssh.enabled";
    private static final File DIRECTORY = new File("/data/ssh/keys");
    private static final File KEYS_FILE = new File(DIRECTORY, "authorized_keys");
    // sshd allows root logins while this exists. It isn't a property, because a shell login could
    // set that.
    private static final File ROOT_LOGIN_FILE = new File(DIRECTORY, "root_login");

    /** A key type, the key and a comment. Doesn't match lines that start with options. */
    private static final Pattern KEY_LINE = Pattern.compile(
            "((?:ssh|ecdsa|sk-ssh|sk-ecdsa)-[a-z0-9@.-]+ [A-Za-z0-9+/]+={0,2})(?: [^\\p{Cntrl}]*)?");

    private final Object mLock = new Object();

    public SshAccessService(Context context) {
        super(context);
    }

    @Override
    public void onStart() {
        publishBinderService(SERVICE_NAME, mService);
    }

    private final ISshAccessService.Stub mService = new ISshAccessService.Stub() {
        @Override
        public boolean isEnabled() {
            enforceCallerIsSettings(false /* mainUserOnly */);
            return isServerEnabled();
        }

        @Override
        public void setEnabled(boolean enabled) {
            // Every user who can turn off developer options may turn this off.
            enforceCallerIsSettings(enabled /* mainUserOnly */);
            SystemProperties.set(PROPERTY_SSH_ENABLED, enabled ? "1" : "0");
        }

        @Override
        public boolean isRootLoginAllowed() {
            enforceCallerIsSettings(true /* mainUserOnly */);
            return ROOT_LOGIN_FILE.exists();
        }

        @Override
        public void setRootLoginAllowed(boolean allowed) {
            enforceCallerIsSettings(true /* mainUserOnly */);
            synchronized (mLock) {
                try {
                    if (allowed) {
                        writeLocked(ROOT_LOGIN_FILE, "");
                    } else if (Files.deleteIfExists(ROOT_LOGIN_FILE.toPath())) {
                        restartServer();
                    }
                } catch (IOException e) {
                    throw failed("change root login", e);
                }
            }
        }

        @Override
        public List<String> getKeys() {
            enforceCallerIsSettings(true /* mainUserOnly */);
            synchronized (mLock) {
                try {
                    final List<String> keys = readLinesLocked();
                    keys.removeIf(line -> line.isBlank() || line.stripLeading().startsWith("#"));
                    return keys;
                } catch (IOException e) {
                    throw failed("read the keys", e);
                }
            }
        }

        @Override
        public void addKeys(List<String> newLines) {
            enforceCallerIsSettings(true /* mainUserOnly */);
            for (String line : newLines) {
                if (getKey(line) == null) {
                    throw new IllegalArgumentException("Not a public key");
                }
            }
            synchronized (mLock) {
                try {
                    final List<String> lines = readLinesLocked();
                    final Set<String> known = new HashSet<>();
                    for (String line : lines) {
                        known.add(getKey(line));
                    }
                    for (String line : newLines) {
                        if (known.add(getKey(line))) {
                            lines.add(line);
                        }
                    }
                    writeLinesLocked(lines);
                } catch (IOException e) {
                    throw failed("add keys", e);
                }
            }
        }

        @Override
        public void removeKey(String line) {
            enforceCallerIsSettings(true /* mainUserOnly */);
            synchronized (mLock) {
                try {
                    final List<String> lines = readLinesLocked();
                    if (lines.removeIf(line::equals)) {
                        writeLinesLocked(lines);
                        restartServer();
                    }
                } catch (IOException e) {
                    throw failed("remove a key", e);
                }
            }
        }
    };

    /** Only the Settings app. Having the same user ID isn't enough. */
    private static void enforceCallerIsSettings(boolean mainUserOnly) {
        final int uid = Binder.getCallingUid();
        final String packageName =
                (mainUserOnly ? uid : UserHandle.getAppId(uid)) == Process.SYSTEM_UID
                ? LocalServices.getService(ActivityManagerInternal.class)
                        .getPackageNameByPid(Binder.getCallingPid())
                : null;
        if (!SETTINGS_PACKAGE.equals(packageName)) {
            throw new SecurityException("Only Settings may use " + SERVICE_NAME + ", not uid "
                    + uid + " pid " + Binder.getCallingPid() + " "
                    + packageName);
        }
    }

    private static boolean isServerEnabled() {
        return SystemProperties.getBoolean(PROPERTY_SSH_ENABLED, false);
    }

    /** init kills everything that the server has started, which includes all open sessions. */
    private static void restartServer() {
        if (isServerEnabled()) {
            SystemProperties.set("ctl.restart", INIT_SERVICE);
        }
    }

    /** Returns the type and the key without the comment, or null for any other line. */
    private static String getKey(String line) {
        final Matcher matcher = KEY_LINE.matcher(line);
        return matcher.matches() ? matcher.group(1) : null;
    }

    private static RuntimeException failed(String action, IOException e) {
        Slog.e(TAG, "Can't " + action, e);
        return new IllegalStateException("Can't " + action);
    }

    @GuardedBy("mLock")
    private List<String> readLinesLocked() throws IOException {
        return KEYS_FILE.exists()
                ? new ArrayList<>(Files.readAllLines(KEYS_FILE.toPath())) : new ArrayList<>();
    }

    @GuardedBy("mLock")
    private void writeLinesLocked(List<String> lines) throws IOException {
        writeLocked(KEYS_FILE, lines.isEmpty() ? "" : String.join("\n", lines) + "\n");
    }

    /** Replaces a file in one step, so sshd never sees half of it. */
    @GuardedBy("mLock")
    private void writeLocked(File file, String text) throws IOException {
        final File temp = new File(DIRECTORY, file.getName() + ".new");
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                // sshd reads the keys as the user who logs in, so they are readable for all.
                Os.fchmod(out.getFD(), 0644);
                out.write(text.getBytes(StandardCharsets.UTF_8));
                if (!FileUtils.sync(out)) {
                    throw new IOException("Can't sync " + temp);
                }
            }
            Os.rename(temp.getPath(), file.getPath());
        } catch (ErrnoException e) {
            throw new IOException(e);
        } finally {
            temp.delete();
        }
    }
}
