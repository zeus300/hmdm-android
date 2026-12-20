/*
 * Headwind MDM: Open Source Android MDM Software
 * https://h-mdm.com
 *
 * Copyright (C) 2019 Headwind Solutions LLC (http://h-sms.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * MODIFIED BY SecurityPro360: this file implements the kiosk mode
 * (Android Lock Task) that upstream Headwind MDM ships only in the paid
 * build. It uses the public DevicePolicyManager API on devices where the
 * launcher is the Device Owner. Everything else remains a stub.
 */

package com.hmdm.launcher.pro;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.os.Build;
import android.util.Log;
import android.view.View;

import com.hmdm.launcher.Const;
import com.hmdm.launcher.R;
import com.hmdm.launcher.helper.SettingsHelper;
import com.hmdm.launcher.json.Application;
import com.hmdm.launcher.json.ServerConfig;
import com.hmdm.launcher.ui.MainActivity;
import com.hmdm.launcher.util.LegacyUtils;
import com.hmdm.launcher.util.Utils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * These functions are available in Pro-version only.
 * In this build, only the kiosk mode (Lock Task) functions are implemented.
 */
public class ProUtils {

    public static boolean isPro() {
        return false;
    }

    public static boolean kioskModeRequired(Context context) {
        try {
            ServerConfig config = SettingsHelper.getInstance(context).getConfig();
            return config != null && config.isKioskMode();
        } catch (Exception e) {
            return false;
        }
    }

    public static void initCrashlytics(Context context) {
        // Stub
    }

    public static void sendExceptionToCrashlytics(Throwable e) {
        // Stub
    }

    // Start the service checking if the foreground app is allowed to the user (by usage statistics)
    public static boolean checkAccessibilityService(Context context) {
        // Stub
        return true;
    }

    // Pro-version
    public static boolean checkUsageStatistics(Context context) {
        // Stub
        return true;
    }

    // Add a transparent view on top of the status bar which prevents user interaction with the status bar
    public static View preventStatusBarExpansion(Activity activity) {
        // Stub
        return null;
    }

    // Add a transparent view on top of a swipeable area at the right (opens app list on Samsung tablets)
    public static View preventApplicationsList(Activity activity) {
        // Stub
        return null;
    }

    public static View createKioskUnlockButton(Activity activity) {
        // Stub
        return null;
    }

    public static boolean isKioskAppInstalled(Context context) {
        try {
            String pkg = context.getPackageName();
            ServerConfig config = SettingsHelper.getInstance(context).getConfig();
            if (config != null && config.getMainApp() != null && config.getMainApp().trim().length() > 0) {
                pkg = config.getMainApp().trim();
            }
            if (pkg.equals(context.getPackageName())) {
                return true;
            }
            context.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isKioskModeRunning(Context context) {
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            return am != null && am.getLockTaskModeState() != ActivityManager.LOCK_TASK_MODE_NONE;
        } catch (Exception e) {
            return false;
        }
    }

    public static Intent getKioskAppIntent(String kioskApp, Activity activity) {
        if (kioskApp == null) {
            return null;
        }
        try {
            if (kioskApp.trim().equals(activity.getPackageName())) {
                // Multi-application kiosk: the launcher itself is the kiosk app
                Intent intent = new Intent(activity, MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                return intent;
            }
            return activity.getPackageManager().getLaunchIntentForPackage(kioskApp.trim());
        } catch (Exception e) {
            return null;
        }
    }

    // Start COSU kiosk mode
    public static boolean startCosuKioskMode(String kioskApp, Activity activity, boolean enableSettings) {
        try {
            if (kioskApp == null || kioskApp.trim().length() == 0) {
                return false;
            }
            if (!Utils.isDeviceOwner(activity)) {
                return false;
            }
            ServerConfig config = SettingsHelper.getInstance(activity).getConfig();
            String app = kioskApp.trim();

            if (app.equals(activity.getPackageName())) {
                // Multi-application kiosk: the launcher stays in the foreground,
                // locked in Lock Task mode with the options of the configuration.
                setLockTaskPackages(activity, app);
                setLockTaskFeatures(activity, config, enableSettings);
                if (!isKioskModeRunning(activity)) {
                    activity.startLockTask();
                }
                // Returning false lets the caller continue drawing the launcher desktop
                return false;
            }

            // Single-application kiosk: launch the content app in Lock Task mode
            setLockTaskPackages(activity, app);
            setLockTaskFeatures(activity, config, enableSettings);
            Intent intent = getKioskAppIntent(app, activity);
            if (intent == null) {
                return false;
            }
            activity.startActivity(intent);
            return true;
        } catch (Exception e) {
            Log.e(Const.LOG_TAG, "startCosuKioskMode failed: " + e.getMessage());
            return false;
        }
    }

    // Set/update kiosk mode options (lock task features)
    public static void updateKioskOptions(Activity activity) {
        try {
            ServerConfig config = SettingsHelper.getInstance(activity).getConfig();
            setLockTaskFeatures(activity, config, false);
        } catch (Exception e) {
            Log.e(Const.LOG_TAG, "updateKioskOptions failed: " + e.getMessage());
        }
    }

    // Update the app list in the kiosk mode (only the launcher itself is allowed)
    public static void updateKioskAllowedApps(String kioskApp, Activity activity, boolean enableSettings) {
        try {
            if (kioskApp != null && kioskApp.trim().length() > 0) {
                setLockTaskPackages(activity, kioskApp.trim());
            }
        } catch (Exception e) {
            Log.e(Const.LOG_TAG, "updateKioskAllowedApps failed: " + e.getMessage());
        }
    }

    public static void unlockKiosk(Activity activity) {
        try {
            if (isKioskModeRunning(activity)) {
                activity.stopLockTask();
            }
        } catch (Exception e) {
            Log.e(Const.LOG_TAG, "unlockKiosk failed: " + e.getMessage());
        }
    }

    private static void setLockTaskPackages(Context context, String kioskApp) {
        DevicePolicyManager dpm = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (dpm == null || !dpm.isDeviceOwnerApp(context.getPackageName())) {
            return;
        }
        ComponentName admin = LegacyUtils.getAdminComponentName(context);

        if (!kioskApp.equals(context.getPackageName())) {
            // Single-application kiosk: only the content app is allowed
            dpm.setLockTaskPackages(admin, new String[] { kioskApp });
            return;
        }

        // Multi-application kiosk: the launcher and every app of the configuration
        List<String> allowed = new ArrayList<>();
        allowed.add(context.getPackageName());
        try {
            ServerConfig config = SettingsHelper.getInstance(context).getConfig();
            if (config != null && config.getApplications() != null) {
                for (Application application : config.getApplications()) {
                    if (application != null && application.getPkg() != null) {
                        String pkg = application.getPkg().trim();
                        if (pkg.length() > 0 && !allowed.contains(pkg)) {
                            allowed.add(pkg);
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e(Const.LOG_TAG, "setLockTaskPackages: cannot list configuration apps: " + e.getMessage());
        }
        dpm.setLockTaskPackages(admin, allowed.toArray(new String[0]));
    }

    private static void setLockTaskFeatures(Context context, ServerConfig config, boolean enableSettings) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return;
        }
        DevicePolicyManager dpm = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (dpm == null || !dpm.isDeviceOwnerApp(context.getPackageName())) {
            return;
        }
        ComponentName admin = LegacyUtils.getAdminComponentName(context);

        int features = DevicePolicyManager.LOCK_TASK_FEATURE_NONE;

        if (enableSettings) {
            // Temporary access to the system settings (repair flow)
            features = DevicePolicyManager.LOCK_TASK_FEATURE_HOME
                    | DevicePolicyManager.LOCK_TASK_FEATURE_OVERVIEW
                    | DevicePolicyManager.LOCK_TASK_FEATURE_NOTIFICATIONS
                    | DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO
                    | DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS;
        } else if (config != null) {
            boolean home = config.getKioskHome() != null && config.getKioskHome();
            if (home) {
                features |= DevicePolicyManager.LOCK_TASK_FEATURE_HOME;
                // Recents, notifications and system info require the Home button (Android 9+)
                if (config.getKioskRecents() != null && config.getKioskRecents()) {
                    features |= DevicePolicyManager.LOCK_TASK_FEATURE_OVERVIEW;
                }
                if (config.getKioskNotifications() != null && config.getKioskNotifications()) {
                    features |= DevicePolicyManager.LOCK_TASK_FEATURE_NOTIFICATIONS;
                }
                if (config.getKioskSystemInfo() != null && config.getKioskSystemInfo()) {
                    features |= DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO;
                }
            }
            if (config.getKioskKeyguard() != null && config.getKioskKeyguard()) {
                features |= DevicePolicyManager.LOCK_TASK_FEATURE_KEYGUARD;
            }
            boolean lockButtons = config.getKioskLockButtons() != null && config.getKioskLockButtons();
            if (!lockButtons) {
                // The global actions dialog (power menu) is blocked unless explicitly allowed
                features |= DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS;
            }
        }

        try {
            dpm.setLockTaskFeatures(admin, features);
        } catch (Exception e) {
            Log.e(Const.LOG_TAG, "setLockTaskFeatures failed: " + e.getMessage());
        }
    }

    public static void processConfig(Context context, ServerConfig config) {
        // Stub
    }

    public static void processLocation(Context context, Location location, String provider) {
        // Stub
    }

    public static String getAppName(Context context) {
        return context.getString(R.string.app_name);
    }

    public static String getCopyright(Context context) {
        return "(c) " + Calendar.getInstance().get(Calendar.YEAR) + " " + context.getString(R.string.vendor);
    }
}
