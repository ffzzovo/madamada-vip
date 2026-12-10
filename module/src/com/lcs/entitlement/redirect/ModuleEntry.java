package com.lcs.entitlement.redirect;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** entries: assets/xposed_init → com.lcs.entitlement.redirect.ModuleEntry */
public final class ModuleEntry implements IXposedHookLoadPackage {

    private final EntitlementHook impl = new EntitlementHook();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        impl.handleLoadPackage(lp);
    }
}
