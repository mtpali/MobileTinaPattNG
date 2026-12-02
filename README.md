# MobileTinaPattNG

Two independent Android editions under development on PattNG 2.4.4-P78. **Work in progress: do not distribute or install as an upgrade.**

## Pinned inputs and branches

| Input | Commit |
|---|---|
| PattNG 2.4.4-P78 release | [79e2b78](https://github.com/patterniha/PattNG/releases/tag/2.4.4-P78) |
| PattNG 2.4.3-P77 release | [3120573](https://github.com/patterniha/PattNG/releases/tag/2.4.3-P77) |
| PattNG original comparison baseline | [8d1e399](https://github.com/patterniha/PattNG/commit/8d1e39937c1dfae843277ce0feca7bf96faf702a) |
| v2rayNG comparison baseline | [aa4b055](https://github.com/2dust/v2rayNG/commit/aa4b05503a504a3f2e43818e6ee8ebf1caaa3df0) |
| MobileTina final source | [6e035a2](https://github.com/mtpali/MobileTinaVPN/commit/6e035a2a8401f9529abb502558cb28e34b5748e1) |
| AliMTP final source | [b3e9deb](https://github.com/mtpali/MobileTinaVPN/commit/b3e9debe05a63fb6cb242d4fab440de9cb0985f0) |

- [pattng-base](../../tree/pattng-base): exact upstream commit, including gitlinks and history; keep unchanged.
- [mobiletina](../../tree/mobiletina): MobileTina, com.v2ray.mobiletina, [draft review #1](../../pull/1).
- [alimtp](../../tree/alimtp): VPN / AliMTP, com.v2ray.alimtp, [draft review #2](../../pull/2).
- main: migration inventory and orchestration only.
- pattng-workflow-seed: isolated import setup branch, not an edition.

The draft reviews compare each independent edition against the same immutable baseline. Do not merge either into the baseline.

## P78 screenshot corrections and new application IDs

| Edition | Android name | Application ID | Verified source | Standalone ARM test APK |
|---|---|---|---|---|
| MobileTina | فیلترشکن | `com.pattng.mobiletina` | [0fa10ba6](https://github.com/mtpali/MobileTinaPattNG/commit/0fa10ba697a771d940680f49c88c02481576d54e) | [APK](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46930113131/artifacts/15634572556) |
| AliMTP | VPN | `com.pattng.alimtp` | [9d016f43](https://github.com/mtpali/MobileTinaPattNG/commit/9d016f43926530d23ed13a327bd0715a62abce51) | [APK](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46929065738/artifacts/15633167697) |

The phone drawer uses the four edition actions. The toolbar has the dedicated QR shortcut and the reduced import and overflow menus. Manual mode shows subscription tabs with an underline, compact outlined server rows with latency when available, and the original dock overlap. The first-use dialog uses the original border and button treatment. The system VPN settings shortcut, help link and unused startup-setting handlers were removed.

Smart Connect preserves prior measured latency during selection retries and refreshes the UI from the stored results when a probe is cancelled or the daemon connects. The JVM regression reproduces a persisted measurement arriving before the UI receives a probe reply. MobileTina's bundled encrypted records still use their original sealing context, independently of the installed application ID.

[Android and native validation passed for both commits](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46930111712). Each standalone APK was checked for its Android label, application ID, signing certificate and ten native libraries per ARM ABI. Android treats the new IDs as separate installations. The F-Droid variants keep their `.fdroid` suffix. **Not run** — visual comparison and Smart Connect acceptance on a physical Android device.

## P78 phone UI and dual-ARM package

The phone launcher now follows the original MobileTinaVPN layouts at [MobileTina 6e035a2a](https://github.com/mtpali/MobileTinaVPN/commit/6e035a2a8401f9529abb502558cb28e34b5748e1) and [AliMTP b3e9debe](https://github.com/mtpali/MobileTinaVPN/commit/b3e9debe05a63fb6cb242d4fab440de9cb0985f0). The two mode tabs, scrollable Auto panel, 92 dp Manual control and dock, original font, blue/OLED theme, and edition-specific drawer artwork now use the existing P78 service and storage state. Server management uses the legacy Edit / Share / Delete flow, retains protected-source checks, and starts single-profile Real Delay when the VPN is off. The subscription card shows the remaining time or ending state. The first-use notice precedes the camera and VPN permission flows, and the About page reads its edition's brand links from the vault.

| Edition | Source | APK target |
|---|---|---|
| MobileTina | [cfea2fcc](https://github.com/mtpali/MobileTinaPattNG/commit/cfea2fcc6ddca10bb48fe403316508b9325fe509) | arm64-v8a and armeabi-v7a |
| AliMTP | [76a83647](https://github.com/mtpali/MobileTinaPattNG/commit/76a83647457065e5a2710aa5697a253dc2cdaaae) | arm64-v8a and armeabi-v7a |

The default Gradle build produces one APK carrying both ARM architectures per distribution. The packaging gate verifies the native libraries inside that same file and uploads one standalone Play Store test APK for each edition.

- [Passed Android regression and lint checks for both editions](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46923262506)
- [MobileTina standalone APK](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46923337406/artifacts/15629712172)
- [AliMTP signed APK archive from the same source commits](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46923263181/artifacts/15629642928)

The two verified test APKs each contain ten 32-bit ARM libraries and ten 64-bit ARM libraries.

**Not run** — visual, permission, touch, VPN and widget acceptance on a phone or emulator. APKs from this workflow are signed for clean-install testing. The original compatible signing keys are needed for updates to installed releases.

## PattNG 2.4.4-P78 checkpoint

Both editions now use the official [PattNG 2.4.4-P78 release](https://github.com/patterniha/PattNG/releases/tag/2.4.4-P78) at `79e2b783a692e8926a2060bfa4e1dafcf11cbfba`. The four upstream paths updated the AndroidLibXrayLite revision, version metadata, Gradle wrapper and Android Gradle Plugin. The edition branches carry forward their validated P77 source history and app IDs.

| Edition | Source commit | Minimum Android |
|---|---|---|
| MobileTina | [2fee0c8a](https://github.com/mtpali/MobileTinaPattNG/commit/2fee0c8a1d02107adfcb46eb0513e770ca8473b2) | 10 / API 29 |
| AliMTP | [435c1017](https://github.com/mtpali/MobileTinaPattNG/commit/435c1017b6886bfd05da34a9ce4044448972e41e) | 10 / API 29 |

P78 pins AndroidLibXrayLite at `21404f2ab5732072b6fde1607366e82a050dadf4`, Gradle at 9.9.3 and AGP at 9.5.2. The wrapper uses the same Xray replacement source as P77, so the three native patches for AmneziaWG, recovery and VLESS carry forward. The APK version code is 764.

- [Passed P78 Android regression and lint checks](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46871958913)
- [P78 Android ARM APK packaging and signing checks](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46871963288)

Both edition jobs passed the native compatibility checks, Play Store and F-Droid unit tests, and lint checks. Each verified 16 VLESS test entries and both ARM ABIs.

The packaging workflow creates APKs with test signatures for clean-install testing. In-place upgrades require the original compatible signing keys. Device acceptance remains pending.

## PattNG 2.4.3-P77 checkpoint

Both independent editions now incorporate all source changes between the original [comparison baseline](https://github.com/patterniha/PattNG/commit/8d1e39937c1dfae843277ce0feca7bf96faf702a) and the official [2.4.3-P77 release](https://github.com/patterniha/PattNG/releases/tag/2.4.3-P77) at `3120573a47b79c6b5e9e9da6df36626db83ff33e`. The edition commits add Brazilian Portuguese, TV settings, DNS whitespace normalization, shared dynamic SOCKS port persistence, SNI for certificate fingerprints, asset-screen state restoration, and scroll-to-first after delay sorting. The boot auto-connect option stays absent in both mobile and TV edition settings. The expiry receiver still recovers pending work after boot and package update.

| Edition | Source commit | Minimum Android |
|---|---|---|
| MobileTina | [64def4a6](https://github.com/mtpali/MobileTinaPattNG/commit/64def4a6d06c6ee80bfd5f6b6b8cbb5f1ad6412a) | 10 / API 29 |
| AliMTP | [fa798170](https://github.com/mtpali/MobileTinaPattNG/commit/fa7981709d4e4052b0ca3d18ee872d1800acb7ac) | 10 / API 29 |

P77 pins AndroidLibXrayLite at `31b8ca3bdab48f1726cbe6951ed83b7edd0a1431` and Xray at `15494e07126ff81ca9fbd898aabfeabb9690aa4e`. The three native patches applied to that exact Xray checkout with zero fuzz. The updated VLESS patch accepts saved single-server, single-user VLESS configurations using `vnext` and applies the current encryption and flow checks. It preserves the independent Trojan policy and upstream XDrive validation. The edition ancestry includes the reset lease and stale-write guards, subscription expiry and retirement work, independent artwork and vaults, and AliMTP's daemon-owned Smart Connect and widget.

[Passed Android CI at the P77 source commits](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46869780194)  
[Dual-ARM APK packaging and signing checks](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46869784480)

**Not run** — physical-device or emulator acceptance of VPN start, stop, sleep/network recovery, QR and widget interactions, and expiry retirement. The execution workspace has neither a connected Android device nor a KVM-backed emulator. The packaging job uses per-run test signatures for clean-install acceptance. In-place upgrades require the original compatible signing keys.

## Historical checkpoints

### Initial implementation

Both branches contain initial edition identity, APK prefix and update endpoint/asset filtering changes, and a port of the pure subscription display policy with regression test sources. The policy is not yet wired to the new Compose UI.

Native migration stage: AWG v3 and recovery patches were rebased onto the exact PattNG replacement module (`github.com/patterniha/xray-core` at `7131abd488e0`, wrapper `99a179ae5bc2f98dc3a5f2d03ff185e0bb0eb58a`). Both initial CI jobs reached the baseline VLESS test and accepted plaintext VLESS; the historical expected rejection was wrong for this fork. The revised patch restores the independent Trojan restriction without disabling VLESS validation of encryption/flow or changing TLS/REALITY. Both branches also contain the AWG profile fields, URI/INI parser and export, reserved-triplet normalization, address-family policy and outbound mapping. PattNG DNS filtering and dialMode remain. The Kotlin service recovery trigger, editor preservation, UI, and other contracts are not yet integrated.

Current pinned heads: MobileTina `0a789e7d47f63888b09c60e364f7c47e47479708`; AliMTP `7d9e6bf4ddc93d4193e7b7233395f5efde1e1aeb`.

Validation: [native source tests](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46616917051) and [patched ARM AAR + Android unit suites](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46617046754). Native source CI passed for both editions, including the local VLESS TCP round-trip, 10 config cases, AWG config tests, WireGuard recovery and MASQUE package tests. Android AAR/Gradle CI is still in progress at this checkpoint. Do not use the inherited upstream release workflow, which still downloads an unpatched AAR. No APK has been released; no device acceptance is claimed.

[Complete path inventory](migration/path-inventory.tsv) compares four pinned Git trees (642 changed paths). It identifies 86 divergent paths for each edition; these are review candidates, not a count of actual Git merge conflicts.

### Initial migration gates

- Native: retain PattNG Aether/Psiphon/other protocols and exact upstream gitlinks; adapt and validate AWG, recovery and narrow VLESS compatibility patches against the new native core. Never replace the new core with the old AAR.
- Data: preserve MMKV, profile GUIDs, raw/custom JSON, metadata, protected subscription restrictions, expiry/retirement and session limits; port .ir routing and GeoData integrity.
- UI: Auto/Manual, Smart Connect, QR hold 1.5s, scanner/import/reset, per-app defaults, notification, subscription display and links, themes, artwork and edition differences. AliMTP alone has the daemon-owned widget. Do not restore removed per-app usage history.
- Security: preserve edition-specific vault context, integrity, signing and R8 contracts; never publish private keys. Minimum API 29 (Android 10) is explicitly approved by the owner; API 26–28 support is no longer a release gate. Historical checkpoints below are retained for audit.
- Release: build and test both distributions for both editions, native ABI/provenance checks, APK contents/signature and device acceptance. Original compatible signing keys are needed for in-place upgrades. No release until all gates pass.

At this initial checkpoint, the published release was 2.4.1-P76 and the migration used the 2.4.3 development checkout.


### Android 8 and Real Delay checkpoint

Both editions now target minimum Android 8.0 (API 26), with the original target/compile SDK unchanged. The gomobile, HEV and Aether build scripts also target API 26. This is a compatibility target, not a verified installation claim: the manifest merge, dependency requirements, lint NewApi results, native builds and Android 8 device/emulator acceptance must all pass. No manifest override of incompatible dependencies is allowed.

Real Delay: remove the one-second direct TCP gate from the real-protocol path (TCP-only tests remain separate); restore the secondary URL fallback for ordinary Xray probes, respecting cancellation and avoiding duplicate URLs; cap concurrent workers at 4 on API 26–28 or low-RAM devices and 32 otherwise; foreground notification precedes JNI initialization; dispatch/initialization failures send a terminal event, and service callbacks are serialized on the main looper. The current connected-server probe retains its own fallback and now signals unexpected completion errors. Aether retains its existing tunnel-specific budget. Added RealPingPolicy regression tests.

The preceding Android build produced and verified the patched ARM AAR but failed the Playstore unit suite (CoreOutboundBuilderTest and SubscriptionIndexTest). The WireGuard targetStrategy default is restored to PattNG's AsIs behavior in this checkpoint to address the first regression while retaining address filtering and explicit user strategy. The storage-log test remains unresolved; no test has been disabled.

Pinned heads: MobileTina `a173eb215bc92bfc44a103873c16756b586feb93`, AliMTP `89e4f7599a3d2801346715084ea29516987dd21d`.
[API 26 Android gates](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46618686928); [HEV/Aether native gate](https://github.com/mtpali/MobileTinaPattNG/actions/workflows/validate-api26-native.yml). No APK or device acceptance yet.


### API 26 follow-up and subscription UI integration

The API 26 HEV/Aether build gate passed ([run 46618743520](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46618743520)). The previous Android gate verified 12 native VLESS test entries for both ARM ABIs and compiled both distributions of both editions. Each of the four unit-test suites ran 1041 tests with one failure in SubscriptionIndexTest; lint found an unguarded API 29 connection-owner lookup. The WireGuard strategy regression from the earlier run is no longer failing.

This checkpoint guards registration and invocation of the connection-owner API on Android 8/9 (no process UID attribution on those versions), serializes native initialization and marks it initialized only after success, and makes the storage-refusal log test explicitly configure the log level without removing its assertions. The original subscription information card is now integrated in the Compose group pager, including traffic, expiry-first labels, support/panel links sanitized at click source, manual refresh, and lifecycle-bound expiry updates. It uses existing group reloads and does not rewrite saved profiles. Both editions preserve their independent IDs. New source changes have not yet passed the new gate; no device acceptance or APK claim.

MobileTina: `b3fb0c104a3405705c0d8ac6988aee71b93f578f`; AliMTP: `65564e175b90c80fab5450f6a920d6dc45a3037e`. [New validation run](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46666008653).


### GeoData cold-start checkpoint

Ported the original atomic GeoData bootstrap into native initialization and replaced the old non-atomic GeoData copy in SettingsManager (the separate PattNG Psiphon update behavior is retained). Ported the compact CN/private GeoIP resolver to generated rules and full custom JSON before the no-TUN return, preserving other fields. Four original resolver tests are adapted to JUnit Jupiter. The pinned release 202610182205 and both SHA-256 values are unchanged from the original project; the latest validation workflow downloads and verifies these assets. Existing plausible user-managed GeoData files remain untouched.

Heads: MobileTina `c106e32807709808c5a2b95ed9d3313bd38f4697`; AliMTP `6c5f9b7d3f6b38952d9853f50df527c651a26dea`. [Validation run](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46666458220). Full APK packaging, runtime GeoData/Real Delay device tests, API 26/28 process-routing behavior, and the .ir runtime routing policy remain open. The inherited upstream release workflow is not an approved release pipeline: it still downloads the upstream AAR rather than the patched one. Do not use it to publish either edition until the release workflow is migrated and verified.


### Android 10 owner decision, Iran routing, protected actions, AWG editor and per-app checkpoint

The owner explicitly approved Android 10 and newer only. Both editions now declare minSdk 29; targetSdk 37, compile SDK, package IDs and independent branches are retained. The gomobile, HEV and Aether build scripts target API 29 again. Earlier API 26 gates are historical, not release requirements.

The .ir runtime transform and DNS routing policy, including preservation of PattNG Aether infrastructure and FakeDNS, are present in both editions. [Run 46669249187](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46669249187) completed both Android unit suites for each edition without reported test failures; lint failed only on the API 27 windowLightNavigationBar attribute under the old minSdk 26. The API 29 gates below must still pass.

Both editions now have sticky actionRestricted storage, protected profile and subscription checks for user-facing deletion/edit/export, mobile row controls hidden for restricted sources, and subscription sharing rechecked by persisted ID. Internal subscription housekeeping and full-reset storage primitives remain separate. The AWG editor now carries AllowedIPs, keepalive, optional Reserved and all AWG fields through ProfileItem and its saved-state conversion. Per-app selection seeds the five installed pinned packages only when no saved set exists; saved empty sets remain empty, and enable/bypass defaults remain false. Icon fetching is bounded to four IO workers with small density-aware raster images and package update/version/night-mode memory cache keys. Regression tests were added. These new changes are not yet CI-verified.

Current heads: MobileTina [7c0e5a1](https://github.com/mtpali/MobileTinaPattNG/commit/7c0e5a1cb28ca213c4dfe5206490aca58da3a770), AliMTP [16be621](https://github.com/mtpali/MobileTinaPattNG/commit/16be621b65171f7fc02d99997304d129a40f44c5).
- [API 29 Android gate, current heads](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46671137423)
- [API 29 HEV/Aether gate](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46671147292)

Open: complete protected action audit including TV and header hold, ordinary QR/copy menu contract, backup/import/reset generation fencing, expiry/session retirement, daemon-owned Smart Connect and widget, VPN teardown/resume, scanner, artwork and edition-specific vault/signing, and final release pipeline/device acceptance. No APK published. Do not merge either review into pattng-base.


### Scanner and Smart Connect request isolation checkpoint

The API 29 Android gate passed for the earlier lint fixes, session limiter and normalized import checkpoints ([46725916133](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46725916133), [46727123567](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46727123567), [46727942364](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46727942364)). The subsequent Real Delay/Smart Connect gate [46731416089](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46731416089) failed lint for the untranslated Smart Connect label; a later commit marks the label as intentionally falling back to English outside Persian. This change is not yet validated on the current heads.

Both branches now include the original ScanResultDispatcher and its tests, per-session QR reader, lifecycle-bound main-thread delivery after frame release, disposal fencing, Y-plane stride/padding handling and additional regression cases, sampled gallery decoding, one-shot Activity delivery, callback clearing before invocation, and bounded 8 MiB mobile local-file reads on IO. Device camera/gallery acceptance and reset-generation fencing remain open.

The original SmartConnectRunner and tests have been ported, with 6 s / 300 ms / 5 s probe timing, 350 ms settle and 15 s start watchdog. Smart probes use explicit server GUIDs, at most eight workers, matching request UUID and batch acknowledgement, and fresh in-memory results rather than persisted old delays. Automatic remove/sort housekeeping is suppressed for smart probes. The mobile UI has separate VPN permission callback and cancellation guards. This is a shared interim Activity/ViewModel integration, **not** the final AliMTP daemon-owned Auto/widget architecture. The original AliMTP foreground-service delegate, tokenized same-service handoff, widget permission flow and pending-state reconciliation must still be migrated. MobileTina refresh grace and post-handoff sort are also outstanding. The regular Real Delay service is present, but its actual device reliability is unverified.

Current heads: [MobileTina c6781bb](https://github.com/mtpali/MobileTinaPattNG/commit/c6781bb63956161925178febc913883428bf6e13), [AliMTP a98908b](https://github.com/mtpali/MobileTinaPattNG/commit/a98908ba8174c3c6b0324368377d0ca8683d3fa5). [Current Android gate](https://github.com/mtpali/MobileTinaPattNG/actions/runs/46817263733) queued at checkpoint. No APK published or device acceptance claimed. Keep pattng-base immutable.
