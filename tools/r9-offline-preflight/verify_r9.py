#!/usr/bin/env python3
"""Offline byte checks for the TB371FC R9 OTA, not a ROM builder or flasher.

No extraction, network, device I/O, signing, or filesystem changes. Only known
archives are parsed. The optional tree is a trusted, local, unpacked build tree.
"""
import argparse
import base64
import gzip
import hashlib
import io
import json
import os
from pathlib import Path
import stat
import sys
import tarfile
import zipfile

REF = {
    "model": "TB371FC",
    "name": "R9",
    "code": 23,
    "channel": "official",
    "archive": "TB371FC_OneUI9.0_R9_v23_OTA.zip",
    "archive_sha256": "81939bf5508493ca4712c782ca3c76fd34f4f038339482be0038f31a48f37f66",
    "archive_size": 71794555,
    "v22_sha256": "8c1b2fbba4cea9e4d8348020015edf572020ed61ef0d612fc07c7f98fbe3db6f",
    "catalog_sha256": "3d588f5e484d0852947e2f3b4bf06215fe374e8f81c934dc3a722cbc41e74bf2",
    "catalog": {
        "ota_system_apk": "system/priv-app/FotaAgent/FotaAgent.apk",
        "audio_bridge": "system/bin/xgsi-bt-audio-bridge",
        "touch_service": "system/bin/xgsi-sec-touchpad",
        "ota_apply": "system/bin/x810-ota-apply",
        "framework": "system/framework/framework.jar",
        "system_services": "system/framework/services.jar",
        "samsung_audio_policy": "system/etc/audio_policy_configuration_sec.xml",
        "base_audio_policy": "system/etc/audio_policy_configuration_base.xml",
        "device_hal_manifest": "vendor/etc/vintf/manifest.xml",
        "keylayout": "system/usr/keylayout/Generic.kl",
        "paired_keylayout": "system/usr/keylayout/Vendor_17ef_Product_6175.kl",
        "paired_input_config": "system/usr/idc/Vendor_17ef_Product_6175.idc",
        "wireless_display": "system/lib64/libremotedisplay_wfd.so",
        "audio_mixer": "vendor/etc/mixer_paths_qrd.xml",
        "vulkan_manager": "system/lib64/libvkmanager.so",
        "game_driver": "system/priv-app/GameDriver-SM8550/GameDriver-SM8550.apk"
    },
    "additional_targets": [
        "system/bin/xgsi-zram12g.sh",
        "system/etc/audio_effects_common.conf",
        "system/framework/x810-rotation-bridge.jar",
        "system/lib64/libcorefx.so",
        "system/lib64/liblegacyeffects.so",
        "vendor/lib/libeffects.so",
        "vendor/lib64/libeffects.so"
    ],
    "members": {
        "system/priv-app/GameDriver-SM8550/GameDriver-SM8550.apk": "40aba359bff49eef0badfc13dc315b3300d2b5766dd93177696e3a24cfc9bb32",
        "system/priv-app/FotaAgent/FotaAgent.apk": "14b4e8eb6e85baaa7db14c7353de732eee1fccd135284adfd8f1114873f25afc",
        "system/framework/services.jar": "0a235c9d2699de30b6dcb1f8be6029a39123b3928ff6bf0797f7592988bd3834",
        "system/framework/framework.jar": "c802348fc1aae33a973fb0dcceb6e485f71925aefe0cb36ca84f76a4a526bf0b",
        "vendor/etc/mixer_paths_qrd.xml": "cff90c57c8486c4f0cfb5cb9a0eada21f2bb176c70343b77160c0cbd59f73860",
        "system/lib64/libvkmanager.so": "0fdf61d254ff10c50f9f5e9027e3d2f5e0ac1fb938637c086540f85ffb1596e4",
        "system/usr/keylayout/Generic.kl": "84ceb7ba2071048361a76895cbdbb4e089cbac1780bd1b88aa516f643acb2aa9",
        "system/usr/keylayout/Vendor_17ef_Product_6175.kl": "f2467552cc0fa416470c885ac93d1539d5bec3f79b54f62c74af78b1329ba289",
        "system/usr/idc/Vendor_17ef_Product_6175.idc": "bb130e29ca0660a2f9d8fd41bf7ae8334f31ac4d2e845cd14442d130de685670",
        "system/bin/x810-ota-apply": "ecafcaadbceb99934ce0e0b61124da5216a230c858062177b84cbac12890a59b",
        "vendor/etc/vintf/manifest.xml": "bbb3eab383fe94968599185a0d5495cdf949006514b58a0d2bf63dfc1221222f",
        "system/bin/xgsi-sec-touchpad": "93de3659a6c4238cfb406cd41437b7aeb460f63416572b73cd3697767c2c85ac",
        "ota_meta.json": "33cbdfd316caf23029552318faaaa6452b9a5642aeffa64daccaedd29cb6ab7c",
        "system/lib64/libremotedisplay_wfd.so": "227f105038894a15a2df5f022c9d420e1ad3a862480d5ed0459e4b2f53c0e543",
        "system/bin/xgsi-bt-audio-bridge": "c4b83984341b6e84c58c4a4c7339afb4caefc309485b8afa3c38e4979473a926",
        "system/etc/audio_policy_configuration_sec.xml": "13cd124c79f235412b998b092d7f797bf5b3780de28cfe7f8dcd1313c49a0594",
        "system/etc/audio_policy_configuration_base.xml": "13cd124c79f235412b998b092d7f797bf5b3780de28cfe7f8dcd1313c49a0594",
        "vendor/lib/libeffects.so": "10958e16a6c04ad809d08898b88e4059335e83f321d55ac3f6947ab56bfdaf7d",
        "vendor/lib64/libeffects.so": "aeaacbb50a9110520a62e1f5924090d0a69de157af096e8487f1bf1e2725cedd",
        "system/lib64/liblegacyeffects.so": "564d396f73d37647d985f8242d883a0d4a105191cb90c3debc9f999b20dd7e0b",
        "system/etc/audio_effects_common.conf": "8a295c74fd984544e73a2e1a1c34d8e1b5a38d96a76a70b3c259e548306b4e1e",
        "system/lib64/libcorefx.so": "205895b9b744f2b97bfa5d268d1a29e3797645c0ab9085ade43fd4d9dc8ea1ab",
        "system/bin/xgsi-zram12g.sh": "4af2a4a756ed71c2c6b43e58e1bc8e97f73677c8c460f149227985e9e5407350",
        "system/framework/x810-rotation-bridge.jar": "ee2176052ee4ddfbae1b64d986a84820e7f9f77f2d95f7c5dd433409bfbf021e"
    },
    "embedded": {
        "EOF_FH": [
            "system/bin/xgsi-sec-touchpad",
            "f555363014a259c14b3f58f28425896755d64c86f0e01c46660aa48cab5c5499"
        ],
        "EOF_TP": [
            "system/bin/xgsi-sec-touchpad",
            "851e00b0bc8de7df074f90f3d213a14227c37522c3264bf833e6e554726e84c6"
        ],
        "EOF_PEN_APK": [
            "system/bin/x810-ota-apply",
            "14d8ffee8a0179f54f48985d92065d1ab1e9d7b551f42a3239e398ae3f023b58"
        ],
        "EOF_XGSI_DC": [
            "system/bin/x810-ota-apply",
            "83e6763893394b1235effcbcff0d43918e328ffc49b12d86151ee43be37d2506"
        ],
        "EOF_WQDB_UID_V6": [
            "system/bin/x810-ota-apply",
            "2dc3f21b7c521142560c2bc8a5fe00e82cbf5dc926125a97f6b1fd2eb742279d"
        ]
    },
    "collector": {
        "start.sh": "1ab3a53ede8ba17626add5d2f75ba4af670e8f86bf9e5fae9b659971fc58590a",
        "uid-snapshot.sh": "ec4a9e5b003060c9f2a594e0ebf282ca99b56328d6cb614ea780fe93bdde7501",
        "uidwatch": "065424717a0305d7b613475bfa2561dd585960347897838a9274a28dac0d0250",
        "wqdb-bpf-load-only": "58fbff3e7f160c1d5a9c8007afcac1307028b7826ed6f7fde978e2fcb06b7b27",
        "wqdb-stats-egress.o": "07ff12f2067814abccb47082bf3120c2ab27cef41d3e5c755067d2c04865dfbb",
        "wqdb-stats-ingress.o": "bae65ea92ef9e0439ebed81ead0007e2902df6eecc0bc2c11acc73b3c2b32aa9"
    }
}
TARGETS = {n: digest for n, digest in REF["members"].items() if n != "ota_meta.json"}


class Mismatch(ValueError):
    pass


def require(condition, detail):
    if not condition:
        raise Mismatch(detail)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def local_file(p, limit):
    info = p.lstat()
    require(stat.S_ISREG(info.st_mode) and not link(info), "Not a regular file: " + p.name)
    require(info.st_size <= limit, "File exceeds limit: " + p.name)
    with p.open("rb") as fp:
        data = fp.read(limit + 1)
    require(len(data) == info.st_size, "File size changed: " + p.name)
    return data


def link(info):
    return stat.S_ISLNK(info.st_mode) or bool(getattr(info, "st_file_attributes", 0) & 0x400)


def unique_json(raw):
    def collect(pairs):
        result = dict(pairs)
        require(len(result) == len(pairs), "Duplicate JSON key")
        return result
    return json.loads(raw.decode("utf-8-sig"), object_pairs_hook=collect)


def compare(actual, expected, scope):
    require(actual.keys() == expected.keys(), scope + ": member set differs")
    for name, digest in expected.items():
        require(digest == actual[name], scope + ": mismatch " + name)


def archive(data, digest):
    require(sha(data) == digest, "Archive SHA-256 mismatch; not the pinned OTA")
    return zipfile.ZipFile(io.BytesIO(data))


def embedded(z):
    for tag, (name, digest) in REF["embedded"].items():
        start = b"<<" + repr(tag).encode("ascii")
        end = b"\n" + tag.encode("ascii") + b"\n"
        script = z.read(name)
        require(script.count(start) == script.count(end) == 1, "Embedded block " + tag)
        raw = script.split(start, 1)[1].split(b"\n", 1)[1].split(end, 1)[0]
        binary = base64.b64decode(b"".join(raw.splitlines()), validate=True)
        if tag != "EOF_PEN_APK":
            binary = gzip.decompress(binary)
        require(sha(binary) == digest, "Embedded digest " + tag)
        if tag == "EOF_WQDB_UID_V6":
            with tarfile.open(fileobj=io.BytesIO(binary), mode="r:") as tar:
                actual = {}
                for item in tar:
                    require(item.isfile() and item.name not in actual, "Unexpected runtime member")
                    with tar.extractfile(item) as fp:
                        actual[item.name] = sha(fp.read())
                compare(actual, REF["collector"], "Embedded collector")


def verify_zip(path):
    data = local_file(path, REF["archive_size"])
    require(len(data) == REF["archive_size"], "Not the R9 OTA length")
    with archive(data, REF["archive_sha256"]) as z:
        require(len(z.infolist()) == len(set(z.namelist())), "Duplicate ZIP name")
        actual = {n: sha(z.read(n)) for n in z.namelist()}  # also validates ZIP CRC
        compare(actual, REF["members"], "R9")
        meta = unique_json(z.read("ota_meta.json"))
        require((meta["version_code"], meta["version_name"]) == (23, "R9"), "Wrong OTA version")
        embedded(z)
    return "R9 v23: 24/24 ZIP members, 23 overlay files, 5 embedded blocks, 6 collector files"


def catalog(data):
    require(sha(data) == REF["catalog_sha256"], "Catalog digest mismatch")
    lines = ["tb371fc.patch-catalog.v1", "device=TB371FC", "channel=official",
             "version_code=23", "version_name=R9", "archive_sha256=" + REF["archive_sha256"]]
    lines += [k + "=" + TARGETS[p] for k, p in REF["catalog"].items()]
    require(data.decode("ascii").splitlines() == lines, "Catalog does not match components")
    extra = set(TARGETS) - set(REF["catalog"].values())
    require(extra == set(REF["additional_targets"]), "Additional target list mismatch")
    return "Catalog 16/16; remaining 7/7 covered independently here, not by catalog v1"


def manifest(m):
    records = [r for r in m["releases"] if r.get("version_code") == 23]
    require(len(records) == 1, "No unique v23 release")
    expected = {"version_name": "R9", "file_name": REF["archive"],
                "download_url": "https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/download/v23/" + REF["archive"],
                "sha256": REF["archive_sha256"], "size_bytes": REF["archive_size"],
                "patch_catalog_sha256": REF["catalog_sha256"]}
    for key, val in expected.items():
        require(records[0].get(key) == val, "Manifest mismatch: " + key)
    return "Manifest: v23 record verified, irrespective of subsequent releases"


def previous(path):
    with archive(local_file(path, 73059488), REF["v22_sha256"]) as z:
        old = {n: sha(z.read(n)) for n in z.namelist()}
    new = REF["members"]
    require(old.keys() <= new.keys() and len(old) == 17, "Missing v22 path")
    require(sum(d == new[n] for n, d in old.items()) == 11, "Unexpected v22 delta")
    require(set(new) - set(old) == set(REF["additional_targets"]), "Unexpected new targets")
    return "R8.2 to R9: retained 11, replaced 6, added 7, deleted 0 (includes metadata)"


def check_tree(root):
    root = Path(os.path.abspath(root))
    for name, digest in TARGETS.items():
        cur = root
        for part in name.split("/"):
            info = cur.lstat()
            require(stat.S_ISDIR(info.st_mode) and not link(info), "Linked directory for " + name)
            cur = cur / part
        require(sha(local_file(cur, 80 * 1024 * 1024)) == digest, "Tree mismatch: " + name)
    return "Tree: 23/23 file contents match, not a full image or boot validation"


def self_test():
    rejected = 0

    def reject(function, *args):
        nonlocal rejected
        try:
            function(*args)
        except Mismatch:
            rejected += 1
            return
        raise Mismatch("Invalid fixture was accepted")

    compare(TARGETS.copy(), TARGETS, "positive")
    for name in TARGETS:
        missing = TARGETS.copy()
        del missing[name]
        reject(compare, missing, TARGETS, "missing")
        changed = dict(TARGETS, **{name: "0" * 64})
        reject(compare, changed, TARGETS, "changed")
    reject(compare, dict(TARGETS, unexpected="invalid"), TARGETS, "extra")
    reject(archive, b"not a signed input", REF["archive_sha256"])
    reject(catalog, b"wrong")
    reject(manifest, {"releases": []})
    reject(manifest, {"releases": [{"version_code": 23}] * 2})
    reject(unique_json, b'{"releases":[],"releases":[]}')
    require(rejected == 52, "Failure test count")
    return "Self-test: 52/52 negative fixtures rejected, clean inventory accepted"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("ota", type=Path, help="Official TB371FC R9 (v23) OTA ZIP")
    parser.add_argument("--catalog", type=Path, help="Official patch-catalogs/23.txt")
    parser.add_argument("--manifest", type=Path, help="Official ota_manifest.json")
    parser.add_argument("--v22", type=Path, help="Official prior R8.2 OTA ZIP")
    parser.add_argument("--tree", type=Path, help="Optional trusted extracted post-build root containing system/ and vendor/")
    parser.add_argument("--self-test", action="store_true", help="Also test negative synthetic fixtures")
    args = parser.parse_args()
    checks = [verify_zip(args.ota)]
    if args.catalog:
        checks.append(catalog(local_file(args.catalog, 8192)))
    if args.manifest:
        checks.append(manifest(unique_json(local_file(args.manifest, 1024 * 1024))))
    if args.v22:
        checks.append(previous(args.v22))
    if args.tree:
        checks.append(check_tree(args.tree))
    if args.self_test:
        checks.append(self_test())
    for check in checks:
        print("PASS", check)
    print("INPUT CHECK ONLY | NO FLASHABLE IMAGE | NOT A TB371FC-FLASH PACKAGE")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (ValueError, OSError, KeyError, TypeError, AttributeError, EOFError,
            RecursionError, IndexError, zipfile.BadZipFile, tarfile.TarError) as err:
        message = str(err) if isinstance(err, Mismatch) else type(err).__name__
        print("FAIL:", message, file=sys.stderr)
        sys.exit(1)
