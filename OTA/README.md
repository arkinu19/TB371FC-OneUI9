# TB371FC One UI 9 OTA application source: R12.1 build 092

This directory publishes the project-authored portions cleared for sharing from the R12.1 build 092 OTA application. Of the 134 files in the app source directory, 98 are reproduced unchanged and 36 are published with redactions. OEM components, APKs, production configuration and private installation components are not included. The README itself is not part of the source-file count.

The first eight edited files are `AutoLogPlan.java`, `AutoLogTransport.java`, `BugReportRelay.java`, `DiagRequestHelper.java`, `KernelCompatibility.java`, `KernelManagerInstaller.java`, `OtaPublicFeed.java` and `OtaTestInstallPolicy.java`. They omit operational settings, deployment identifiers or diagnostic file requests. Unconfigured operations are not enabled by this snapshot.

The other 24 edited files had operational security data removed:

| Files | Removed |
| --- | --- |
| `KernelPins.java`, `R11Pins.java`, `RollbackCatalog.java`, `KernelBundle.java`, `KernelIdentity.java`, `KernelMenu.java` | Verification keys, embedded catalogs, approved releases and image fingerprints |
| `DirectProductRecoveryPolicy.java`, `ProductSystemOtaPolicy.java`, `OtaPatchCatalogDevice.java`, `PenRateBridgeProvider.java` | Recovery trust data, build identities, approval conditions, signer digests and the bridge caller |
| `R11OtaAuthority.java`, `RomRestore.java`, `KernelIndex.java`, `UserInitEntryActivity.java`, `TestKernelDisplay.java` | Operational paths, feed locations, release origins and test asset names |
| `KernelClient.java`, `DexModeActivity.java`, `DexPanel.java`, `SmartPanel.java`, `RegionPicker.java`, `FaceScorePanel.java` | Privileged service connections and command names |
| `FactoryChain.java`, `FactoryHeaders.java` | Vendor-derived headers and the base build identity |
| `AndroidManifest.xml` | Privileged permissions, provider authorities, vendor Settings integration and exported entry points |

Four more files were edited later: `ReleaseInfo.java` (payload size and digests), `FirstUpgrade.java` (base record path), and `BootReport.java` and `AutoLogService.java` (service exchanges).

With these values empty, catalog verification, kernel installation, ROM updates and ROM restore are rejected. Screens that depend on the privileged service show an unavailable or error state.

## Values to supply for your own build

The tables describe the type and format of each omitted value. They do not contain the values used by the official releases. Generate your own keys, sign your own catalogs, and use hashes measured from your own files. Never put a private key in the app or in this repository.

Unless stated otherwise, a SHA-256 value is 64 lowercase hexadecimal characters, a public key is Base64-encoded X.509 SubjectPublicKeyInfo DER on one line, and `<owner>/<repo>` is your own GitHub repository.

### Keys and signed data

| Setting | Value to supply |
| --- | --- |
| `KernelPins.SPKI` | RSA public key that verifies your kernel catalogs (`SHA256withRSA`) |
| `KernelPins.BASE`, `R10_BASE` | Complete signed kernel catalogs, including line breaks. Line 1 is `KOTA3\|TB371FC\|spinel\|<revision>`. Each image row has 13 `\|`-separated fields: name, variant, build, kernel version, vbmeta digest, boot SHA-256, vbmeta SHA-256, package SHA-256, package size, status, minimum ROM code, wake support and family SHA-256. The last line is the Base64 signature of everything before it, followed by a line break |
| `KernelPins.bestFor()`, `cached` | Absolute paths of the two catalog cache files in the app's no-backup folder. May stay empty |
| `R11Pins.PUBLIC` | RSA-2048 public key that verifies the signed OTA loader |
| `R11Pins.catalog()` | One `h.put(Part.<NAME>, "<SHA-256>")` line for every `OtaPatchCatalogCore.Part` except `OTA_SYSTEM_APK` and `OTA_APPLY`, which the code calculates |
| `AutoLogPlan.DIAGNOSTIC_ISSUER` | RSA public key for diagnostic plans. It must differ from `KernelPins.SPKI` |
| `DirectProductRecoveryPolicy.RECOVERY_PUBLIC_ARCHIVE` | Base64 of a ZIP that contains only `releasekey.x509.pem`, the certificate trusted by your recovery (RSA, at least 2048 bits) |
| `DirectProductRecoveryPolicy.RECOVERY_SHA` | SHA-256 of that decoded ZIP |
| `DirectProductRecoveryPolicy.APPROVAL_FORMAT`, `LEGACY_SHA` | The `format` and `legacy_sha256` values in your signed approval JSON |

### Fingerprints and approved releases

| Setting | Value to supply |
| --- | --- |
| `ReleaseInfo.SERVICES_SIZE`, `SERVICES_SHA` | Size in bytes and SHA-256 of your `services.jar` |
| `ReleaseInfo.FRAMEWORK_SHA`, `WFD_SHA`, `TOUCH_SHA`, `PEN_SHA` | SHA-256 of your framework, wireless display, touch service and pen companion APK payloads |
| `RollbackCatalog.RELEASES` | One `new Pin(<version code>, "<version name>", "<file>.zip", <size in bytes>, "<SHA-256>")` per approved full package |
| `KernelBundle.legacy()` | Family SHA-256 for each old profile name. Needed only for catalogs with 9 or 12 columns |
| `KernelIdentity.supportsWake()`, `KernelMenu.bootBase()`, `KernelCompatibility.LEGACY_DISPLAY_DIGEST` | Optional comparisons for older images: vbmeta digests for the first and third, family SHA-256 to display name for the second |
| `FactoryHeaders.VERSION`, `BOOT`, `VBMETA`, `DATA` | Eight entries each, in the order of `FactoryChain.TYPES`: kernel version string, boot image SHA-256, SHA-256 of the vbmeta image padded to 65,536 bytes, and Base64 of the unpadded vbmeta data |
| `PenRateBridgeProvider.CALLER_PKG`, `PEN_CERT_SHA256` | Package name of your pen companion and its signing certificate SHA-256 as 32 bytes, not text |
| `OtaPatchCatalogDevice.CERT` | Signing certificate SHA-256 shared by your OTA app and pen companion |
| `OtaPatchCatalogDevice.WAKE_CERT`, `WAKE_SHA` | Signing certificate SHA-256 and APK SHA-256 of your wake companion |
| `KernelManagerInstaller.CONTENT`, `SIGNER` | APK SHA-256 and signing certificate SHA-256 of the kernel manager you distribute |
| `DirectProductRecoveryPolicy` and `ProductSystemOtaPolicy`: `RECOVERY_SOURCE`, `RECOVERY_INCREMENTAL` | Build fingerprint and incremental version of the installed recovery base. Use the same values in both files |
| `ProductSystemOtaPolicy.MIN_BASELINE` | Lowest installed version code approved for a product update. `Integer.MAX_VALUE` blocks all of them |

### Addresses

| Setting | Value to supply |
| --- | --- |
| `OtaPublicFeed.RELEASE_FEED`, `TEST_FEED` | `https://raw.githubusercontent.com/<owner>/<repo>/main/`, with the final slash |
| `UserInitEntryActivity.DEFAULT_MANIFEST_URL`, `TEST_MANIFEST_URL` | The matching feed address followed by `ota_manifest.json` |
| `UserInitEntryActivity.RELEASE_DOWNLOAD_ROOT` | `https://github.com/<owner>/<repo>/releases/download/v`. The code appends the version code |
| `R11OtaAuthority.OFFICIAL`, `ProductSystemOtaPolicy.ORIGIN` | `https://github.com/<owner>/<repo>/releases/download/` |
| `OtaTestInstallPolicy.GITHUB` | The same form for your test repository |
| `KernelIndex.API` | `https://api.github.com/repos/<owner>/<kernel repo>/releases` |
| `KernelIndex.ROOT`, `LEGACY_ROOT` | `https://github.com/<owner>/<kernel repo>/releases/download/`. `LEGACY_ROOT` may stay empty |
| `KernelIndex.FEED`, `DIRECT_FEED`, `FAMILIES`, `DIRECT_FAMILIES`, `POLICY`, `DIRECT_POLICY`, `LEGACY_FEED` | Full raw GitHub addresses of signed catalogs. `FEED` and `DIRECT_FEED` must contain `/main/`. Unused feeds may stay empty |
| `KernelIndex.NOTES` | Full raw GitHub address of the kernel release notes JSON |
| `KernelIndex.NAME`, `DIRECT_NAME` | Catalog file names. Replace the placeholders with the names used for your GitHub release assets |
| `AutoLogTransport.URL_BASE` | Your HTTPS telemetry address without a final slash. The code adds `-profile` when it reads a plan |
| `BugReportRelay`, first argument of `RelayTransport.endpoint` | Your HTTPS report address. Its path must equal `RelayTransport.PATH`, with no query string |
| `TestKernelDisplay.DIR`, `FEED`, `KEY`, `LEAF` | Asset folder with a final slash, name of the asset that holds the catalog address, name of the DER key asset (RSA-3072, exponent 65537, different from `KernelPins.SPKI`), and the catalog file name at the end of that address |

### Device paths

| Setting | Value to supply |
| --- | --- |
| `R11OtaAuthority.ROOT` | Absolute path of your overlay folder. It must be owned by root and not writable by group or others |
| `R11OtaAuthority.RECORD` | Absolute path of the installed-release JSON, with the same protection as `ROOT`. Fields: `protocol` = 1, `complete` = true, `fingerprint` and `version_code` |
| `R11OtaAuthority.ANDROID_BACKING` | Absolute path of the current-version JSON that contains `version_code` |
| `RomRestore.BASE_RECORD`, `FirstUpgrade.BASE_RECORD` | Absolute path of the base-version JSON in your system image, with `version_code` and `version_name`. Use the same path in both files |
| `<private-overlay-dir>` in `Documents` | The same folder as `R11OtaAuthority.ROOT` |

### Parts that need code, not only values

Filling in the tables does not restore these parts:

- `KernelBundle.SOCKET` is the abstract socket name of your own root service. The service is not included. Keep the check that the peer UID is 0.
- The `READ`, `ENABLE`, `DISABLE`, `CHANGE`, `ERASE` and `REPLY` constants and the first argument of each `RegionPicker.Field` are command names that you define together with that service. You must also write the omitted exchange in `DexModeActivity.request`, `DexPanel.exchange`, `SmartPanel.request`, `FaceScorePanel.request`, `TestKernelDisplay.evidence`, `RomRestore.request`, `BootReport.read`, `AutoLogService.sampleDetail` and `probe`, and `KernelClient.readChain`, `unlockBase` and `request`. Commands that change a setting also need to send the old and new values.
- `KernelClient.factoryBase()` must compare the base build record in your system image with your expected build name.
- `DiagRequestHelper` omits file and folder requests. They stay unsupported unless you add your own path validation.
- `AndroidManifest.xml` needs the privileged permissions, providers, push receiver, companion package queries and entry points for your app. Privileged permissions also require your platform signature or a privileged-permission allowlist.

This is a partial source release, not a standalone build or an installable OTA. It does not include all ROM changes shipped with build 092.
