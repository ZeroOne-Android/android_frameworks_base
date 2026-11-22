/*
 * SPDX-FileCopyrightText: DerpFest AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.phone;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.TextUtils;

/** Status bar icon tint: system default, accent, or user-chosen color. */
public final class StatusBarIconTintHelper {
    private StatusBarIconTintHelper() {}

    public static final int MODE_SYSTEM = 0;
    public static final int MODE_ACCENT = 1;
    public static final int MODE_CUSTOM = 2;

    private static final int MODE_UNSET = -1;
    private static final int CACHE_INVALID = Integer.MIN_VALUE;
    /** Sentinel for Settings.System integer color when unset (ColorPicker uses int ARGB). */
    private static final int CUSTOM_COLOR_UNSET = Integer.MIN_VALUE;

    private static final Object sLock = new Object();
    private static boolean sObserverRegistered = false;
    private static volatile int sCachedMode = CACHE_INVALID;
    private static volatile boolean sCustomColorCached = false;
    private static volatile int sCachedCustomColor = Color.WHITE;

    private static void ensureObserver(Context context) {
        if (sObserverRegistered) {
            return;
        }
        synchronized (sLock) {
            if (sObserverRegistered) {
                return;
            }
            Context appContext = context.getApplicationContext();
            ContentResolver cr = (appContext != null ? appContext : context).getContentResolver();
            if (cr == null) {
                return;
            }
            ContentObserver observer = new ContentObserver(new Handler(Looper.getMainLooper())) {
                @Override
                public void onChange(boolean selfChange) {
                    sCachedMode = CACHE_INVALID;
                    sCustomColorCached = false;
                }
            };
            try {
                cr.registerContentObserver(
                        Settings.System.getUriFor(Settings.System.STATUSBAR_ICON_TINT_MODE),
                        false, observer, UserHandle.USER_ALL);
                cr.registerContentObserver(
                        Settings.System.getUriFor(Settings.System.TINT_STATUSBAR_ICONS_WITH_ACCENT),
                        false, observer, UserHandle.USER_ALL);
                cr.registerContentObserver(
                        Settings.System.getUriFor(Settings.System.STATUSBAR_ICON_TINT_CUSTOM_COLOR),
                        false, observer, UserHandle.USER_ALL);
                sObserverRegistered = true;
            } catch (RuntimeException ignored) {
                // Fall back to direct reads in test environments without SettingsProvider.
            }
        }
    }

    /**
     * Returns {@link #MODE_SYSTEM}, {@link #MODE_ACCENT}, or {@link #MODE_CUSTOM}. If the new
     * setting was never written, falls back to {@link Settings.System#TINT_STATUSBAR_ICONS_WITH_ACCENT}.
     */
    public static int getMode(Context context) {
        ensureObserver(context);
        int cached = sCachedMode;
        if (cached != CACHE_INVALID) {
            return cached;
        }
        int mode = Settings.System.getIntForUser(
                context.getContentResolver(),
                Settings.System.STATUSBAR_ICON_TINT_MODE,
                MODE_UNSET,
                UserHandle.USER_CURRENT);
        if (mode == MODE_UNSET) {
            boolean legacyAccent = Settings.System.getIntForUser(
                    context.getContentResolver(),
                    Settings.System.TINT_STATUSBAR_ICONS_WITH_ACCENT,
                    0,
                    UserHandle.USER_CURRENT) == 1;
            mode = legacyAccent ? MODE_ACCENT : MODE_SYSTEM;
        }
        if (sObserverRegistered) {
            sCachedMode = mode;
        }
        return mode;
    }

    /**
     * ARGB color used when mode is {@link #MODE_CUSTOM}. Supports hex strings (e.g. {@code #FFFFFF})
     * and integer ARGB as stored by {@code ColorPickerSystemPreference}.
     */
    public static int getCustomColorArgb(Context context) {
        ensureObserver(context);
        if (sCustomColorCached) {
            return sCachedCustomColor;
        }
        int color = Color.WHITE;
        String raw = Settings.System.getStringForUser(
                context.getContentResolver(),
                Settings.System.STATUSBAR_ICON_TINT_CUSTOM_COLOR,
                UserHandle.USER_CURRENT);
        if (!TextUtils.isEmpty(raw) && raw.startsWith("#")) {
            try {
                color = Color.parseColor(raw);
            } catch (IllegalArgumentException e) {
                color = Color.WHITE;
            }
        } else {
            int asInt = Settings.System.getIntForUser(
                    context.getContentResolver(),
                    Settings.System.STATUSBAR_ICON_TINT_CUSTOM_COLOR,
                    CUSTOM_COLOR_UNSET,
                    UserHandle.USER_CURRENT);
            if (asInt != CUSTOM_COLOR_UNSET) {
                color = asInt;
            }
        }
        if (sObserverRegistered) {
            sCachedCustomColor = color;
            sCustomColorCached = true;
        }
        return color;
    }
}
