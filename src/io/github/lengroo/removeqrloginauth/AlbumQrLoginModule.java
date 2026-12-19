/*
 * AlbumQrLogin - a standalone LSPosed module for QQ/TIM.
 *
 * What it does, in one line: QQ treats a QR code picked from the photo
 * album differently from one scanned with the camera, and may refuse the
 * login. This module makes QQ treat album QR codes the same as camera
 * scans, by flipping one boolean argument ("came from album") to false
 * in QQ's own login-manager call.
 *
 * How it was written: this implementation was written from scratch for
 * this module, on libxposed API 102, with no QQ-version table and no
 * third-party hooking framework. The behaviour it targets - that QQ's
 * QrAgentLoginManager carries an "album" flag, and which method shapes
 * carry it on different QQ versions - is public knowledge about QQ's
 * own code; QAuxiliary's public feature list first pointed it out, and
 * that is credited in README.md. No code from any other project was
 * copied into this file.
 *
 * License: GNU Affero General Public License v3 (see LICENSE.md).
 *
 * WARNING: the album check exists for a reason - a QR code image sent
 * by someone else can be used to log a device into your account. Only
 * enable this module if you understand that risk, and never scan a QR
 * code image from an untrusted source.
 */

package io.github.lengroo.removeqrloginauth;

import android.os.Bundle;
import android.util.Log;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public class AlbumQrLoginModule extends XposedModule {

    private static final String TAG = "AlbumQrLogin";

    /** QQ's login manager, under the class names it has used over time. */
    private static final String[] CANDIDATE_MANAGERS = {
            "com.tencent.open.agent.QrAgentLoginManager",
            "com.tencent.open.agent.QrAgentLoginManager$a",
            "com.tencent.open.agent.QrAgentLoginManager$2",
    };

    private static final String[] SCOPED_PACKAGES = {
            "com.tencent.mobileqq",
            "com.tencent.tim",
    };

    @Override
    public void onPackageReady(PackageReadyParam param) {
        super.onPackageReady(param);
        if (!param.isFirstPackage()) {
            return;
        }
        String pkg = param.getPackageName();
        if (!isScoped(pkg)) {
            return;
        }
        attach(param.getClassLoader(), pkg);
    }

    private static boolean isScoped(String pkg) {
        for (String scoped : SCOPED_PACKAGES) {
            if (scoped.equals(pkg)) {
                return true;
            }
        }
        return false;
    }

    private void attach(ClassLoader loader, String pkg) {
        for (String managerName : CANDIDATE_MANAGERS) {
            Class<?> manager;
            try {
                manager = Class.forName(managerName, false, loader);
            } catch (Throwable t) {
                log(Log.DEBUG, TAG, "no such class: " + managerName);
                continue;
            }
            Target target = findTarget(manager);
            if (target == null) {
                log(Log.WARN, TAG, "no login method with an album flag in " + managerName);
                continue;
            }
            try {
                hook(target.method).intercept(chain -> {
                    List<Object> args = new ArrayList<>(chain.getArgs());
                    if (args.get(target.flagIndex) instanceof Boolean) {
                        args.set(target.flagIndex, Boolean.FALSE);
                    }
                    return chain.proceed(args.toArray());
                });
                log(Log.INFO, TAG, "attached to " + managerName + "#"
                        + target.method.getName() + " in " + pkg
                        + " (album flag at arg " + target.flagIndex + ")");
                return; // first class that attaches wins; don't hook the others
            } catch (Throwable t) {
                log(Log.WARN, TAG, "attach failed for " + managerName + ": " + t, t);
            }
        }
        log(Log.WARN, TAG, "AlbumQrLogin NOT attached in " + pkg
                + ": login manager not found or its signature changed");
    }

    /** A void login method plus the position of its "came from album" flag. */
    private static final class Target {
        final Method method;
        final int flagIndex;

        Target(Method method, int flagIndex) {
            this.method = method;
            this.flagIndex = flagIndex;
        }
    }

    /** First void method in the class that carries an album flag, or null. */
    private static Target findTarget(Class<?> manager) {
        for (Method m : manager.getDeclaredMethods()) {
            int flag = albumFlagIndex(m);
            if (flag >= 0) {
                return new Target(m, flag);
            }
        }
        return null;
    }

    /**
     * Position of the "came from album" boolean in a method, or -1.
     *
     * QQ's login call carries the flag in one of two shapes, both visible
     * in the method's own parameter list:
     *   - a boolean followed by (String, Bundle) - the newer shape, where
     *     the flag is the boolean right before that tail;
     *   - a boolean as the very first parameter - the older shape.
     * Anything else is not the login call this module is looking for.
     */
    private static int albumFlagIndex(Method m) {
        if (m.getReturnType() != Void.TYPE) {
            return -1;
        }
        Class<?>[] p = m.getParameterTypes();
        for (int i = 0; i + 2 < p.length; i++) {
            if (p[i] == boolean.class && p[i + 1] == String.class
                    && p[i + 2] == Bundle.class) {
                return i;
            }
        }
        return p.length > 0 && p[0] == boolean.class ? 0 : -1;
    }
}
