# MobileTinaPattNG

Migration workspace for two independent Android editions: MobileTina and AliMTP.

Status: initialization only. No migrated APK or validated implementation yet.

Pinned inputs:
- PattNG `my-releases` (2.4.3): https://github.com/patterniha/PattNG/commit/8d1e39937c1dfae843277ce0feca7bf96faf702a
- MobileTina: https://github.com/mtpali/MobileTinaVPN/commit/6e035a2a8401f9529abb502558cb28e34b5748e1
- AliMTP: https://github.com/mtpali/MobileTinaVPN/commit/b3e9debe05a63fb6cb242d4fab440de9cb0985f0

Target branches: `pattng-base`, `mobiletina`, `alimtp`. Preserve the two application IDs, edition-specific artwork, personal-only widget, upstream protocols, and removal of per-app usage history. No private signing keys or credentials belong in this repository.
