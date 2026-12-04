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

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningDetails;
import android.content.pm.SigningInfo;
import android.util.Base64;
import android.util.Slog;

import java.security.cert.CertificateException;

/** Compatibility for the platform-signed Mind Pilot port's Google account login. */
final class MindPilotSignatureCompat {
    private static final String TARGET_PACKAGE = "com.oplus.aiassistant";
    private static final String GOOGLE_PLAY_SERVICES = "com.google.android.gms";
    private static final long SIGNATURE_FLAGS =
            PackageManager.GET_SIGNATURES | PackageManager.GET_SIGNING_CERTIFICATES;

    // Public signing certificate from the OP15 COS17 Mind Pilot APK. Google registers
    // its OAuth client against this certificate and the original package name.
    // SHA-256: c9305ee38a28e5ee0e469b7f66164af4dc680d6141b8f56a090e6de25578b651
    private static final String ORIGINAL_CERTIFICATE_BASE64 =
            "MIIF7TCCA9WgAwIBAgIJAOxn5zBtLuWZMA0GCSqGSIb3DQEBCwUAMIGLMQswCQYDVQQGEwJDTjESMBAGA1UECAwJR3VhbmdE"
            + "b25nMREwDwYDVQQHDAhEb25nR3VhbjEOMAwGA1UECgwFT3BsdXMxDzANBgNVBAsMBk9TVGVhbTEUMBIGA1UEAwwLQW5kcm9p"
            + "ZFRlYW0xHjAcBgkqhkiG9w0BCQEWD29wbHVzQG9wbHVzLmNvbTAgFw0yNTA1MjAwMzA1MTFaGA8yMDc1MDUwODAzMDUxMVow"
            + "gYsxCzAJBgNVBAYTAkNOMRIwEAYDVQQIDAlHdWFuZ0RvbmcxETAPBgNVBAcMCERvbmdHdWFuMQ4wDAYDVQQKDAVPcGx1czEP"
            + "MA0GA1UECwwGT1NUZWFtMRQwEgYDVQQDDAtBbmRyb2lkVGVhbTEeMBwGCSqGSIb3DQEJARYPb3BsdXNAb3BsdXMuY29tMIIC"
            + "IjANBgkqhkiG9w0BAQEFAAOCAg8AMIICCgKCAgEAurZXdoLVXW6oTtKcYBQFQ6Z5CNRR7pPobgXTQh66Q5yFWbIP1Zy69VBc"
            + "VmZtC8jgdSbJtfFZzK5sKmZ5xzdWS9wv5ekmlap5QwHQZkETrqyWIYFafYECUN9o3HQNQ83O2RQX+8dfGlDfbzcGpYZnFDWS"
            + "PdbJ6gbNhG+IHQEAQU4fR+1MHcGJhv8sBwEgBnxGsuVPtkFBqAEKhse8rOEQEaqqIux2jdo8QPsTBB4ARGRbaIQDHob67xkk"
            + "5zxTCquc8hnJRiJcKa8ouKKEEkTmYclhtH1GFpPfWSD1S9PVdclCxUKZ4mpMYxCshIei62LCHd6QdhvL2WWkjnMOf3UZ7uR+"
            + "ryY5eVNfs4ov/y01JIyUpAAtCx2DMoy/54V6JTlMgD8WQo20IFvg3Mdhkwq+SmkEpUKcB/QEonedcWvccRk6T+WOrV3fUEkw"
            + "EB3rH+MRVd3uVemaQe7O2ApEcDxNNATP1l4ygu/BScIDkuIQ1UDGAo4Hn5Im/KKSEZAUQu7KeXczyEbAvRGZ7fVLUrfiHMiI"
            + "+WIo/IM3KlBMIAv6k29rghRTPx+gnIkr2ehIzbbsISiqByVYAB0xtx7bq7YAF25Cs2JilxdFGL7m5NNZ8YXIDIj+HxN4Wpuq"
            + "feRVOEJ8qX4vAdSYQlxYgozjhH/09Cw/Yt1mqaRdnn3k+kAAHf8CAwEAAaNQME4wHQYDVR0OBBYEFI9R4uXdcZ+8ccGk9r/I"
            + "8L+sCY1MMB8GA1UdIwQYMBaAFI9R4uXdcZ+8ccGk9r/I8L+sCY1MMAwGA1UdEwQFMAMBAf8wDQYJKoZIhvcNAQELBQADggIB"
            + "ABcTmnU1BeTJ3pIFE6ZGmB+oPtxlni9Uy5Bck2z/wHQ6rlJqINalRler3eZTVtQfngRRwuCfVjANOUimndg3vZZyAODdLJMF"
            + "kibylTkpVzH6m/bttVGNlZWwgiUOYUXW2h/5yTSNwWYMsN+gydPL4A+RBurUWH2HYvA59qSwdzOiHyL7aUAWugYBAWhUA/tb"
            + "NIYhJzX+I7UB7o6SwSCEn4oez+P0uw9RJQqqSXyMFN6nIRo+pDcTpD+z/Htqas8YQVeajNo2MiLiIXIWeb/r2ONhLrOrySvp"
            + "pp7Um4LFCuyo2J3cnUvHziBQNgYIwqgyJCbQ6QqHk+Ow8HQhMTzjmwjniAqRDfRJEypE7enraGb2XFJlAmpALZ0nyLQ/xY9X"
            + "G/0aGh9MgH3U4nqAC66C1lfyOC6uezth+VBq26JsxDiWRwp2uYzDLZhbRDoAfkILIK36trVig1/M3KRnX3RI6ReLLfnflojb"
            + "33NaNugn7QsFoRZB9WlkwOCelFTb66vRz1fo8aqJyFePuAevOJfG6hOZk6L/1u0LplyWW50saklxQ8eqRoiR2FM7Kr1Wdcm5"
            + "aHDEMuyIpeihM5OCl3XV0Z2qyaInONDspA81bI91k7uexxZgaS1XjVXVHV5SaBvCxDKZKlPVzIf5lWJSlgNDsAcaiP0mztTi"
            + "GaxaIl6DfWTw";

    static boolean isTarget(PackageInfo info, long flags) {
        if (info == null || (flags & SIGNATURE_FLAGS) == 0
                || !TARGET_PACKAGE.equals(info.packageName)) {
            return false;
        }
        ApplicationInfo app = info.applicationInfo;
        return app != null && app.isSystemApp() && app.isPrivilegedApp()
                && app.isSignedWithPlatformKey();
    }

    static boolean applyIfNeeded(PackageInfo info, long flags, String[] callingPackages) {
        if (!isTarget(info, flags) || callingPackages == null) {
            return false;
        }
        boolean isGooglePlayServices = false;
        for (String name : callingPackages) {
            if (GOOGLE_PLAY_SERVICES.equals(name)) {
                isGooglePlayServices = true;
                break;
            }
        }
        if (!isGooglePlayServices) {
            return false;
        }
        SigningDetails original = OriginalSigner.DETAILS;
        if (original == null) {
            return false;
        }
        // Only change the requested PackageInfo response. Never alter PackageState,
        // installation verification, signature permissions or the APK itself.
        if ((flags & PackageManager.GET_SIGNATURES) != 0) {
            info.signatures = new Signature[] {
                    new Signature(original.getSignatures()[0].toByteArray())};
        }
        if ((flags & PackageManager.GET_SIGNING_CERTIFICATES) != 0) {
            info.signingInfo = new SigningInfo(original);
        }
        return true;
    }

    private static final class OriginalSigner {
        // Parse only after a qualifying GMS query, not during early package-manager startup.
        static final SigningDetails DETAILS = create();

        private static SigningDetails create() {
            try {
                Signature signer = new Signature(
                        Base64.decode(ORIGINAL_CERTIFICATE_BASE64, Base64.DEFAULT));
                return new SigningDetails(new Signature[] {signer},
                        SigningDetails.SignatureSchemeVersion.SIGNING_BLOCK_V3);
            } catch (CertificateException | IllegalArgumentException e) {
                Slog.e("MindPilotSignatureCompat", "Invalid bundled signing certificate", e);
                return null;
            }
        }
    }

    private MindPilotSignatureCompat() {}
}
