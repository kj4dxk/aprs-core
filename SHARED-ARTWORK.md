# Shared APRS artwork

`assets/aprs-symbols` is the canonical artwork for all APRSERJ applications.
It contains the complete 94 primary and 94 alternate APRS SVG symbols, including
the corrected blue WX station. The filenames are hexadecimal ASCII codes.
An alphanumeric overlay uses the alternate base and is drawn by the host app.
Application branding and platform rendering code stay with their applications.

Desktop consumers load `/aprs-symbols/primary/5f.svg` and its peers directly from
the core runtime JAR. Android generates its WebView asset directory from the
pinned core checkout during the build. Apple bundles the same core asset folder
and reads its native PNG derivatives for map glyphs, lists and the symbol picker.
No consumer should maintain an editable copy of these tables.

Edit the SVG source, then regenerate all native PNGs and the content manifest:

```sh
python3 -m venv .artwork-tools
.artwork-tools/bin/pip install CairoSVG==2.8.2
.artwork-tools/bin/python tools/symbol_artwork.py --generate
python3 tools/symbol_artwork.py
./gradlew test
```

The generator needs the system Cairo library. On Windows use the virtual
environment's Scripts directory. CairoSVG is a development tool only; it is not
a core or application runtime dependency. PNGs are 96 pixels for 32-point Apple
icons at 3x; the SVGs remain the source for resolution-independent renderers.
The manifest and core tests detect missing, stale or changed derivatives. Update
and test each application's core pin together so fixes cannot silently diverge.

See `assets/aprs-symbols/README.md` and the repository licenses for provenance.

## Other shared data

The assets root also owns tocalls.json (the device-identification catalog,
maintained by Hessu OH7LZB and the APRS identifier contributors;
https://github.com/hessu/aprs-deviceid) and aprs_servers.json (first-run
server presets with source URLs and snapshot date embedded in the file).
Windows and Linux load these through the core runtime JAR at their existing
resource paths. They are bundled defaults; this move does not change saved
server presets or override a user-selected external device catalog. Mobile
applications retain their existing server setup behavior. App icons and logos
are application branding and remain in their host repositories.
