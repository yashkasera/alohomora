#!/usr/bin/env bash
# Removes AlohomoraKit (debug-only DevTools, via the alohomora_flutter plugin) from
# every non-Debug build. Runs as the Runner target's last build phase, after the
# frameworks are embedded and before Xcode signs the bundle. Two steps,
# both required:
#
#   1. Check every AlohomoraKit import is weak, and make sure its load command is
#      LC_LOAD_WEAK_DYLIB.
#   2. Delete the embedded AlohomoraKit.framework (Compose/skiko, tens of MB).
#
# SwiftPM links a binary target into every configuration, so the dynamic
# AlohomoraKit framework is linked and embedded even in Release, and the plugin's
# bridge (a package target) is compiled in too: Xcode builds packages with debug
# settings under custom configuration names, so the plugin cannot compile itself
# out. Instead the Runner target links AlohomoraKit with `-weak_framework` in every
# non-Debug configuration (OTHER_LDFLAGS), which marks the load command and every
# imported symbol weak. With the framework deleted, dyld then binds those symbols
# to null rather than aborting with "Library not loaded" — and nothing calls them,
# because the Dart layer sends nothing outside kDebugMode. A native host that
# compiles its call sites out has no imports to weaken.
#
# Debug-<flavor> configurations keep the framework: that is where the console runs.
# Release-<flavor> and Profile-<flavor> (Flutter's profile mode is a release build
# with kDebugMode false) are stripped.
set -euo pipefail

case "${CONFIGURATION:-}" in
  Debug*) echo "note: ${CONFIGURATION} keeps AlohomoraKit"; exit 0 ;;
  "") echo "error: CONFIGURATION is unset" >&2; exit 1 ;;
esac

exe="${TARGET_BUILD_DIR}/${EXECUTABLE_PATH}"

# Fails the build if any AlohomoraKit import is strong (the -weak_framework flag is
# missing for this configuration), so a binary that would crash once the framework
# is gone can never ship. Then flips any remaining strong load command to weak.
python3 - "$exe" <<'PY'
import struct, subprocess, sys

LC_LOAD_DYLIB = 0x0C
LC_LOAD_WEAK_DYLIB = 0x18 | 0x80000000  # LC_REQ_DYLD
NEEDLE = b"AlohomoraKit"

path = sys.argv[1]

# dyld_info -imports prints one line per imported symbol, ending in
# "(from <library>)" plus a weak marker for weak imports; fat binaries repeat the
# list per slice.
imports = subprocess.run(
    ["xcrun", "dyld_info", "-imports", path], capture_output=True, text=True, check=True
).stdout
ours = [l for l in imports.splitlines() if "(from AlohomoraKit)" in l]
strong = [l.strip() for l in ours if "weak" not in l.lower()]
if strong:
    sys.exit(f"error: Runner has {len(strong)} strong AlohomoraKit import(s) in a "
             f"non-Debug build (e.g. {strong[0]}); add -weak_framework AlohomoraKit to "
             "OTHER_LDFLAGS for this configuration, or stripping crashes at launch")
print(f"note: {len(ours)} AlohomoraKit import(s), all weak")

data = bytearray(open(path, "rb").read())

def weaken_macho(base):
    magic = struct.unpack_from("<I", data, base)[0]
    if magic in (0xFEEDFACF, 0xFEEDFACE):
        end, is64 = "<", magic == 0xFEEDFACF
    elif magic in (0xCFFAEDFE, 0xCEFAEDFE):
        end, is64 = ">", magic == 0xCFFAEDFE
    else:
        return 0, 0
    ncmds = struct.unpack_from(end + "I", data, base + 16)[0]
    off = base + (32 if is64 else 28)
    found = changed = 0
    for _ in range(ncmds):
        cmd, cmdsize = struct.unpack_from(end + "II", data, off)
        if cmd in (LC_LOAD_DYLIB, LC_LOAD_WEAK_DYLIB):
            name_off = struct.unpack_from(end + "I", data, off + 8)[0]
            name = bytes(data[off + name_off: off + cmdsize]).split(b"\x00", 1)[0]
            if NEEDLE in name:
                found += 1
                if cmd == LC_LOAD_DYLIB:
                    struct.pack_into(end + "I", data, off, LC_LOAD_WEAK_DYLIB)
                    changed += 1
        off += cmdsize
    return found, changed

magic = struct.unpack_from(">I", data, 0)[0]
slices = []
if magic in (0xCAFEBABE, 0xCAFEBABF):  # fat
    wide = magic == 0xCAFEBABF
    nfat = struct.unpack_from(">I", data, 4)[0]
    p = 8
    for _ in range(nfat):
        offset = struct.unpack_from(">Q" if wide else ">I", data, p + 8)[0]
        slices.append(offset)
        p += 32 if wide else 20
else:
    slices.append(0)

found = changed = 0
for base in slices:
    f, c = weaken_macho(base)
    found += f; changed += c

if changed:
    open(path, "wb").write(data)
    print(f"note: weakened {changed} AlohomoraKit load command(s)")
elif found:
    print("note: AlohomoraKit load commands already weak")
else:
    print("note: no AlohomoraKit load command in executable (nothing to weaken)")
PY

fw="${TARGET_BUILD_DIR}/${FRAMEWORKS_FOLDER_PATH}/AlohomoraKit.framework"
if [ -d "$fw" ]; then
  echo "note: removing AlohomoraKit.framework from ${CONFIGURATION}"
  rm -rf "$fw"
else
  echo "note: AlohomoraKit.framework not embedded in ${CONFIGURATION} (nothing to strip)"
fi
