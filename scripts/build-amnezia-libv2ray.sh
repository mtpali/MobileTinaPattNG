#!/usr/bin/env bash

set -euo pipefail

if [[ $# -ne 1 ]]; then
    echo "Usage: $0 <output-aar|--test-only>" >&2
    exit 2
fi

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
android_lib="$repo_root/AndroidLibXrayLite"
core_patch="$repo_root/core/patches/xray-core-amneziawg.patch"
test_only=false
if [[ "$1" == "--test-only" ]]; then
    test_only=true
    output_aar="$repo_root/build/native-tests/unused.aar"
else
    output_aar="$(realpath -m "$1")"
fi
core_module="github.com/xtls/xray-core"
# Resolve the wrapper's actual replacement, not the official upstream requirement.
read -r core_source_module core_version < <(
    cd "$android_lib"
    GOWORK=off go mod edit -json | python3 -c 'import json,sys; j=json.load(sys.stdin); r=[x["New"] for x in j.get("Replace",[]) if x["Old"]["Path"]=="github.com/xtls/xray-core"]; assert len(r)==1 and r[0]["Path"]=="github.com/patterniha/xray-core" and r[0]["Version"]=="v0.0.0-20261201165146-15494e07126f"; print(r[0]["Path"],r[0]["Version"])'
)
[[ "$core_source_module" == "github.com/patterniha/xray-core" ]]
[[ "$core_version" == "v0.0.0-20261201165146-15494e07126f" ]]
test "$(git -C "$android_lib" rev-parse HEAD)" = "a746c541507207d83c06f1b3215fba017bb52e7e"
task_dir="$(mktemp -d)"
patched_core="$task_dir/xray-core"
wrapper="$task_dir/AndroidLibXrayLite"
native_reports="$repo_root/build/native-tests"

cleanup() {
    chmod -R u+w "$task_dir" 2>/dev/null || true
    rm -rf -- "$task_dir"
}
trap cleanup EXIT

command -v go >/dev/null
if ! $test_only; then command -v gomobile >/dev/null; fi
command -v patch >/dev/null
build_go_version="$(go env GOVERSION)"
python3 - "$build_go_version" <<'PY'
import re
import sys
version = re.fullmatch(r'go(\d+)\.(\d+)\.(\d+)', sys.argv[1])
if version is None or tuple(map(int, version.groups())) < (1, 27, 3):
    raise SystemExit('PattNG native build requires Go 1.27.3 or newer')
PY
[[ -d "$android_lib" ]]
[[ -s "$core_patch" ]]

module_json="$(cd "$task_dir" && GOWORK=off go mod download -json "$core_source_module@$core_version")"
core_source="$(python3 -c 'import json,sys; print(json.load(sys.stdin)["Dir"])' <<<"$module_json")"
[[ -d "$core_source" ]]

mkdir -p "$patched_core" "$wrapper" "$(dirname "$output_aar")" "$native_reports"
cp -a "$core_source/." "$patched_core/"
cp -a "$android_lib/." "$wrapper/"
chmod -R u+w "$patched_core" "$wrapper"

patch --batch --forward --fuzz=0 --silent -p1 -d "$patched_core" < "$core_patch"
patch --batch --forward --fuzz=0 --silent -p1 -d "$patched_core" < "$repo_root/core/patches/xray-core-amneziawg-recovery.patch"
cp "$repo_root/core/mobile-recovery/libv2ray_recovery.go" "$wrapper/"
mkdir -p "$patched_core/testing/mobiletina_compat"
cp "$repo_root"/core/vless-compat/*.go "$patched_core/testing/mobiletina_compat/"

# The pinned PattNG Xray fork creates the device eagerly and raises it through locked up().
# Keep setup, recovery registration and shutdown in that same lifecycle lock.
python3 - "$patched_core/proxy/wireguard/client.go" <<'PY'
from pathlib import Path
import sys

source = Path(sys.argv[1]).read_text()
process_start = source.index("func (h *Handler) Process(")
process_end = source.index("func (h *Handler) Close()", process_start)
process = source[process_start:process_end]
up_start = source.index("func (h *Handler) up(")
up_end = source.index("func MakeResolveLocal(", up_start)
up = source[up_start:up_end]
close = source[process_end:up_start]

if 'if err := h.up(ctx); err != nil {' not in process:
    raise SystemExit("WireGuard Process must initialize and raise the device through the locked helper")
if 'if h.dev == nil {' in process or 'h.dev.Up()' in process:
    raise SystemExit("WireGuard Device.Up must not run outside Handler.mu")
for required in ('h.mu.Lock()', 'defer h.mu.Unlock()', 'if h.dev == nil {', 'return errors.New("closed")', 'h.dev.Up()', 'amneziaHandlers.Store(h, struct{}{})'):
    if required not in up:
        raise SystemExit(f"missing locked WireGuard lifecycle contract: {required}")
if up.index('h.mu.Lock()') > up.index('h.dev.Up()'):
    raise SystemExit("WireGuard device raised outside its lifecycle lock")
if 'amneziaHandlers.Delete(h)' not in close:
    raise SystemExit("Closed Amnezia handlers must leave the recovery registry")
PY

(
    cd "$patched_core"
    gofmt -w infra/conf/wireguard.go infra/conf/wireguard_amnezia_test.go proxy/wireguard/*.go testing/mobiletina_compat/*.go
    GOWORK=off go mod tidy
    # The pinned PattNG fork already accepts plain VLESS. Prove it before
    # restoring the separate Trojan restriction, rather than expecting failure.
    GOWORK=off go test -json ./testing/mobiletina_compat \
        -run '^TestMobileTinaVlessCompatibility$/^empty-security$' -count=1 -timeout=60s \
        | tee "$native_reports/before.jsonl"
    python3 "$repo_root/scripts/verify-vless-compat.py" baseline
    patch --batch --forward --fuzz=0 --silent -p1 < "$repo_root/core/patches/xray-core-vless-compat.patch"
    gofmt -w infra/conf/xray.go
    GOWORK=off go test -json ./testing/mobiletina_compat -count=1 -timeout=90s \
        | tee "$native_reports/after.jsonl"
    GOWORK=off go test ./infra/conf -run 'TestAmnezia' -count=1
    GOWORK=off go test ./proxy/wireguard ./proxy/masque -count=1 -timeout=120s
)

(
    cd "$wrapper"
    GOWORK=off go mod edit "-replace=github.com/xtls/xray-core=$patched_core"
    GOWORK=off go mod tidy
    # Exercise the P80 wrapper's GeoData reload against the patched core we ship.
    GOWORK=off go test -ldflags=-checklinkname=0 . -run '^TestACoreStartedAfterTheGeodataFilesChangedMatchesByTheNewOnes$' -count=1 -timeout=90s
    if ! $test_only; then
        GOWORK=off gomobile bind \
            -v \
            -target=android/arm,android/arm64 \
            -androidapi 29 \
            -trimpath \
            "-ldflags=-s -w -buildid= -checklinkname=0" \
            -o "$output_aar" \
            ./
    fi
)

if $test_only; then
    echo "Native source regression checks passed; no AAR was built"
    exit 0
fi

[[ -s "$output_aar" ]]
python3 "$repo_root/scripts/verify-vless-compat.py" record "$output_aar"
