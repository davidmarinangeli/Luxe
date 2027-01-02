#!/usr/bin/env python3
"""What must not be in the Google Play edition: `python3 tools/play/check.py <app-release.aab>` (docs/play-store.md)."""
import re, sys, zipfile

aab = zipfile.ZipFile(sys.argv[1])
dex = b"".join(aab.read(n) for n in aab.namelist() if n.endswith(".dex"))
manifest = aab.read("base/manifest/AndroidManifest.xml")
wrong = []
# On Play only Google Play updates an app, and the kiosk's device admin has no use there.
for word in (b"PackageInstaller", b"api.github.com", b"DevicePolicyManager"):
    if word in dex: wrong.append(f"the code names {word.decode()}")
for word in (b"INSTALL_PACKAGES", b"DockAdminReceiver", b"UpdateReceiver", b"BIND_DEVICE_ADMIN"):
    if word in manifest: wrong.append(f"the manifest names {word.decode()}")
# Ninja's photos are downloaded by this address.
if b"assets.sharkninja.com" in dex: wrong.append("the code downloads Ninja's photos")
if b"dev.marinangeli.luxe" not in manifest: wrong.append("the application id is not dev.marinangeli.luxe")
if re.search(rb"AIza[0-9A-Za-z_-]{35}|AQ\.[0-9A-Za-z_-]{30,}|gh[pousr]_[0-9A-Za-z]{36}|github_pat_[0-9A-Za-z_]{50,}", dex): wrong.append("a key or token is built in")
clips = [n for n in aab.namelist() if n.endswith(".mp4") and "/clips/shared/scale_" not in n]
if clips: wrong.append(f"clips that are not ours: {clips}")
for w in wrong: print("::error::Play edition: " + w)
print("Play edition: " + (f"{len(wrong)} problem(s)" if wrong else "nothing in it that Play refuses."))
sys.exit(bool(wrong))
