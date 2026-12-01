# MobileTinaPattNG

Two independent Android editions under development on PattNG 2.4.3. **Work in progress: do not distribute or install as an upgrade.**

## Pinned inputs and branches

| Input | Commit |
|---|---|
| PattNG my-releases | [8d1e399](https://github.com/patterniha/PattNG/commit/8d1e39937c1dfae843277ce0feca7bf96faf702a) |
| v2rayNG comparison baseline | [aa4b055](https://github.com/2dust/v2rayNG/commit/aa4b05503a504a3f2e43818e6ee8ebf1caaa3df0) |
| MobileTina final source | [6e035a2](https://github.com/mtpali/MobileTinaVPN/commit/6e035a2a8401f9529abb502558cb28e34b5748e1) |
| AliMTP final source | [b3e9deb](https://github.com/mtpali/MobileTinaVPN/commit/b3e9debe05a63fb6cb242d4fab440de9cb0985f0) |

- [pattng-base](../../tree/pattng-base): exact upstream commit, including gitlinks and history; keep unchanged.
- [mobiletina](../../tree/mobiletina): MobileTina, com.v2ray.mobiletina, [draft review #1](../../pull/1).
- [alimtp](../../tree/alimtp): VPN / AliMTP, com.v2ray.alimtp, [draft review #2](../../pull/2).
- main: migration inventory and orchestration only.
- pattng-workflow-seed: isolated import setup branch, not an edition.

The draft reviews compare each independent edition against the same immutable baseline. Do not merge either into the baseline.

## Current implementation

Both branches contain initial edition identity, APK prefix and update endpoint/asset filtering changes, and a port of the pure subscription display policy with regression test sources. The policy is not yet wired to the new Compose UI. No APK has been released. No Android build or device acceptance is claimed.

[Complete path inventory](migration/path-inventory.tsv) compares four pinned Git trees (642 changed paths). It identifies 86 divergent paths for each edition; these are review candidates, not a count of actual Git merge conflicts.

## Remaining migration gates

- Native: retain PattNG Aether/Psiphon/other protocols and exact upstream gitlinks; adapt and validate AWG, recovery and narrow VLESS compatibility patches against the new native core. Never replace the new core with the old AAR.
- Data: preserve MMKV, profile GUIDs, raw/custom JSON, metadata, protected subscription restrictions, expiry/retirement and session limits; port .ir routing and GeoData integrity.
- UI: Auto/Manual, Smart Connect, QR hold 1.5s, scanner/import/reset, per-app defaults, notification, subscription display and links, themes, artwork and edition differences. AliMTP alone has the daemon-owned widget. Do not restore removed per-app usage history.
- Security: preserve edition-specific vault context, integrity, signing and R8 contracts; never publish private keys. Review upstream minSdk 29 versus previous minSdk 24 before deciding supported Android versions.
- Release: build and test both distributions for both editions, native ABI/provenance checks, APK contents/signature and device acceptance. Original compatible signing keys are needed for in-place upgrades. No release until all gates pass.

The latest published PattNG release was 2.4.1-P76; the selected newer development source is 2.4.3. This is a deliberate development baseline, not a claim that 2.4.3 is a published stable release.
