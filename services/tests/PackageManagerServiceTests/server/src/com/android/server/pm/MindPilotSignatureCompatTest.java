/*
 * Copyright (C) 2026 The Infinity-X Project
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

package com.android.server.pm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;

import org.junit.Test;

import java.security.MessageDigest;

public class MindPilotSignatureCompatTest {
    private static final String GMS = "com.google.android.gms";
    private static final long BOTH =
            PackageManager.GET_SIGNATURES | PackageManager.GET_SIGNING_CERTIFICATES;
    private static final String ORIGINAL_SHA256 =
            "c9305ee38a28e5ee0e469b7f66164af4dc680d6141b8f56a090e6de25578b651";

    private static PackageInfo target() {
        PackageInfo info = new PackageInfo();
        info.packageName = "com.oplus.aiassistant";
        info.applicationInfo = new ApplicationInfo();
        info.applicationInfo.flags = ApplicationInfo.FLAG_SYSTEM;
        info.applicationInfo.privateFlags = ApplicationInfo.PRIVATE_FLAG_PRIVILEGED
                | ApplicationInfo.PRIVATE_FLAG_SIGNED_WITH_PLATFORM_KEY;
        info.signatures = new Signature[] {new Signature("0102")};
        info.signingInfo = new SigningInfo();
        return info;
    }

    private static String digest(Signature signature) throws Exception {
        byte[] bytes = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray());
        StringBuilder result = new StringBuilder();
        for (byte b : bytes) result.append(String.format("%02x", b & 255));
        return result.toString();
    }

    private static void assertUnchanged(PackageInfo info, long flags, String[] callers) {
        Signature[] signatures = info.signatures;
        SigningInfo signingInfo = info.signingInfo;
        assertFalse(MindPilotSignatureCompat.applyIfNeeded(info, flags, callers));
        assertSame(signatures, info.signatures);
        assertSame(signingInfo, info.signingInfo);
    }

    @Test
    public void bothSignatureApisReturnOriginalCertificate() throws Exception {
        PackageInfo info = target();
        assertTrue(MindPilotSignatureCompat.applyIfNeeded(info, BOTH, new String[] {GMS}));
        assertEquals(ORIGINAL_SHA256, digest(info.signatures[0]));
        assertEquals(ORIGINAL_SHA256, digest(info.signingInfo.getApkContentsSigners()[0]));
        assertFalse(info.signingInfo.hasMultipleSigners());
        assertFalse(info.signingInfo.hasPastSigningCertificates());
    }

    @Test
    public void legacyQueryDoesNotPopulateModernField() throws Exception {
        PackageInfo info = target();
        SigningInfo original = info.signingInfo;
        assertTrue(MindPilotSignatureCompat.applyIfNeeded(
                info, PackageManager.GET_SIGNATURES, new String[] {GMS}));
        assertEquals(ORIGINAL_SHA256, digest(info.signatures[0]));
        assertSame(original, info.signingInfo);
    }

    @Test
    public void modernQueryDoesNotPopulateLegacyField() throws Exception {
        PackageInfo info = target();
        Signature[] original = info.signatures;
        assertTrue(MindPilotSignatureCompat.applyIfNeeded(
                info, PackageManager.GET_SIGNING_CERTIFICATES, new String[] {GMS}));
        assertEquals(ORIGINAL_SHA256, digest(info.signingInfo.getApkContentsSigners()[0]));
        assertSame(original, info.signatures);
    }

    @Test
    public void queriesWithoutSignatureFlagsAreUnchanged() {
        assertUnchanged(target(), 0, new String[] {GMS});
        assertUnchanged(target(), PackageManager.GET_PERMISSIONS, new String[] {GMS});
    }

    @Test
    public void otherCallersIncludingSelfAreUnchanged() {
        for (String caller : new String[] {"android", "com.android.shell",
                "com.oplus.aiassistant", "com.google.android.gms.other", "example.app"}) {
            assertUnchanged(target(), BOTH, new String[] {caller});
        }
        assertUnchanged(target(), BOTH, new String[0]);
        assertUnchanged(target(), BOTH, null);
    }

    @Test
    public void sharedUidCallerOrderingDoesNotMatter() {
        assertTrue(MindPilotSignatureCompat.applyIfNeeded(
                target(), BOTH, new String[] {"other.shared.package", GMS}));
    }

    @Test
    public void otherPackagesAreUnchanged() {
        for (String name : new String[] {"android", "com.google.android.gms",
                "com.oplus.matrix", "com.oneplus.account", "com.oplus.aiassistant.other"}) {
            PackageInfo info = target();
            info.packageName = name;
            assertUnchanged(info, BOTH, new String[] {GMS});
        }
    }

    @Test
    public void ordinaryDataAppIsUnchanged() {
        PackageInfo info = target();
        info.applicationInfo.flags &= ~ApplicationInfo.FLAG_SYSTEM;
        assertUnchanged(info, BOTH, new String[] {GMS});
    }

    @Test
    public void nonPrivilegedSystemAppIsUnchanged() {
        PackageInfo info = target();
        info.applicationInfo.privateFlags &= ~ApplicationInfo.PRIVATE_FLAG_PRIVILEGED;
        assertUnchanged(info, BOTH, new String[] {GMS});
    }

    @Test
    public void systemAppWithAnotherSigningKeyIsUnchanged() {
        PackageInfo info = target();
        info.applicationInfo.privateFlags &= ~ApplicationInfo.PRIVATE_FLAG_SIGNED_WITH_PLATFORM_KEY;
        assertUnchanged(info, BOTH, new String[] {GMS});
    }

    @Test
    public void missingPackageOrApplicationInfoIsIgnored() {
        assertFalse(MindPilotSignatureCompat.applyIfNeeded(null, BOTH, new String[] {GMS}));
        PackageInfo info = target();
        info.applicationInfo = null;
        assertUnchanged(info, BOTH, new String[] {GMS});
    }

    @Test
    public void responsesDoNotShareArraysAndKeepOtherMetadata() {
        PackageInfo first = target();
        PackageInfo second = target();
        ApplicationInfo app = first.applicationInfo;
        long version = first.getLongVersionCode();
        int privateFlags = app.privateFlags;
        assertTrue(MindPilotSignatureCompat.applyIfNeeded(first, BOTH, new String[] {GMS}));
        assertTrue(MindPilotSignatureCompat.applyIfNeeded(second, BOTH, new String[] {GMS}));
        assertNotSame(first.signatures, second.signatures);
        assertNotSame(first.signingInfo, second.signingInfo);
        assertNotSame(first.signingInfo.getApkContentsSigners(),
                second.signingInfo.getApkContentsSigners());
        assertSame(app, first.applicationInfo);
        assertEquals(privateFlags, app.privateFlags);
        assertEquals(version, first.getLongVersionCode());
        assertEquals("com.oplus.aiassistant", first.packageName);
    }
}
