package com.idm.fotaagent.enabler.ui.userinit;

import java.util.regex.Pattern;

/** Single source of trusted GitHub repositories, hosts, and path prefixes. */
final class GithubOrigins {
    // Repository names are omitted from the public source.
    static final String OTA_REPO = "";
    static final String TEST_OTA_REPO = "";
    static final String KERNEL_REPO = "";

    static final String WEB_HOST = "github.com";
    static final String RAW_HOST = "raw.githubusercontent.com";
    static final String API_HOST = "api.github.com";
    static final String RELEASE_ASSETS_HOST = "release-assets.githubusercontent.com";
    static final String OBJECTS_HOST = "objects.githubusercontent.com";

    static final String WEB_ORIGIN = "https://" + WEB_HOST + "/";
    static final String RAW_ORIGIN = "https://" + RAW_HOST + "/";
    static final String API_ORIGIN = "https://" + API_HOST + "/";

    // Derived repository addresses are omitted with the repository names.
    static final String OTA_RAW_MAIN = "";
    static final String TEST_OTA_RAW_MAIN = "";
    static final String OTA_MANIFEST_URL = "";
    static final String TEST_OTA_MANIFEST_URL = "";
    static final String OTA_API_MANIFEST_URL = "";
    static final String TEST_OTA_API_MANIFEST_URL = "";
    static final String OTA_RELEASE_DOWNLOAD = "";
    static final String TEST_OTA_RELEASE_DOWNLOAD = "";
    static final String KERNEL_RELEASE_DOWNLOAD = "";

    private static final Pattern NOTICE_ROOT_PATH = Pattern.compile(
            "(?:/[A-Za-z0-9._-]+/[A-Za-z0-9._-]+)/(?:main|[a-f0-9]{40})/");

    private GithubOrigins() {}

    static String otaRawMain(boolean test) {
        return test ? TEST_OTA_RAW_MAIN : OTA_RAW_MAIN;
    }

    static String otaReleaseAsset(int code, String file) {
        if (OTA_RELEASE_DOWNLOAD.isEmpty()) return "";
        return OTA_RELEASE_DOWNLOAD + "v" + code + "/" + file;
    }

    static boolean isReleaseAssetRedirectHost(String host) {
        return RELEASE_ASSETS_HOST.equals(host) || OBJECTS_HOST.equals(host);
    }

    static boolean isAllowedNoticeRootPath(String rawPath) {
        return !OTA_REPO.isEmpty() && rawPath != null && NOTICE_ROOT_PATH.matcher(rawPath).matches();
    }
}
