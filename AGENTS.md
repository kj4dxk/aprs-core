# Shared core boundaries

- APRS protocol and reusable data/services stay independent of platform UI.
- `assets/aprs-symbols` is the canonical artwork for every application. Edit SVGs
  here, regenerate PNG derivatives with `tools/symbol_artwork.py --generate`,
  verify its manifest and run core tests. See SHARED-ARTWORK.md.
- Do not add Compose, Android, SwiftUI, map-host or image-renderer dependencies to
  protocol code. Native rendering and overlay composition stay in consumers.
- Update consumer submodule pins to the same tested commit. Do not maintain or
  restore application-local copies of shared symbol tables.
