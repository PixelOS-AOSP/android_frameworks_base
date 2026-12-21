/*
 * Copyright (C) 2026 The PixelOS Project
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
 */

package android.security.trickystore;

import android.annotation.Hide;

import java.util.Set;

@Hide
public final class TrickyStoreTargets {
    // Attesting through a hooked process breaks STRONG — always skipped
    // regardless of what mode the target list has for them, and never
    // auto-targeted by SpoofManager. Kept off TrickyStoreService so processes
    // loading the keystore hooks do not allocate these package names in their heap.
    public static final Set<String> XPOSED_PACKAGES = Set.of(
            "org.lsposed.manager",
            "io.github.lsposed.manager",
            "de.robv.android.xposed.installer",
            "org.meowcat.edxposed.manager",
            "com.solohsu.android.edxp.manager",
            "io.va.exposed",
            "com.topjohnwu.lsplant.manager",
            "me.weishu.exposed"
    );

    // Default TrickyStore targets, in the same syntax as SPOOF_TRICKYSTORE_TARGET:
    // "pkg" is AUTO, "pkg?" leaf hack, "pkg!" cert generation, "pkg-" skip.
    // SpoofManager writes this into a target setting that was never set, so a
    // fresh install attests GMS and friends without anyone opening Settings, and
    // the Settings reset and app picker read the same list rather than keeping a copy.
    public static final String DEFAULT_TARGET_LIST = String.join("\n",
            "android",
            // GMS and friends, AUTO mode
            "com.android.vending",
            "com.google.android.gsf",
            "com.google.android.gms",
            "com.google.android.contactkeys",
            "com.google.android.ims",
            "com.google.android.safetycore",
            "com.google.android.apps.walletnfcrel",
            "com.google.android.apps.nbu.paisa.user",
            // Cert generation
            "com.revolut.revolut!",
            // Key attestation checkers, leaf hack
            "io.github.qwq233.keyattestation?",
            "io.github.vvb2060.keyattestation?",
            "io.github.vvb2060.mahoshojo?",
            "icu.nullptr.nativetest?",
            "com.reveny.nativecheck?",
            "com.zhenxi.hunter?",
            "com.android.nativetest?",
            "io.liankong.riskdetector?",
            "luna.safe.luna?",
            "com.eltavine.duckdetector?",
            "com.rem01gaming.disclosure?",
            "wu.keyChain.test?",
            "com.kikyps.crackme?",
            "com.chunqiunativecheck?"
    );

    private TrickyStoreTargets() {}
}
