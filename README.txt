2026-12-18: Canonical APRS SVG artwork and native PNG derivatives now live in
assets/aprs-symbols. See SHARED-ARTWORK.md for consumer integration and generation.
The core JAR includes these resources; protocol code gains no UI dependency.
Artwork completeness and derivative integrity have automated JVM tests.

2026-11-20 update: local packet filters, UTC position timestamp reconstruction,
GSV/GSA diagnostics, base-91 and Mic-E telemetry, Ultimeter weather decoding,
and email packet splitting. Compiled with APRSERJ64 0.7.0; tests were deliberately
not run for this update. Previous test results below apply to earlier revisions.

Shared APRS core for APRSERJa, APRSERJ64 and APRSERJi
Apple client (JP Watters, KC9KKO): https://github.com/jpwatters/APRSERJi

Canonical source: https://github.com/kj4dxk/aprs-core
The APRS engine is based on APRSIS32 and APRSISMO. Project code is licensed under
AGPL-3.0, matching APRSFoundation/APRSISMO's LICENSE.

Kotlin sources use org.aprsfoundation.core. Clients updating their core pin
must update their imports to that package.

Build: Java 17, ./gradlew test. The Windows parent can compile the same sources
with its newer Kotlin compiler. Android includes src/commonMain/kotlin directly
from a pinned git submodule; this preserves its existing KMP/iOS source sets and
avoids forcing a desktop toolchain upgrade on the Android build.

Protocol and application services contain no Android or desktop UI dependencies.
Current scope: APRS-IS positions, verified beaconing, text/ACK/REJ/reply-ACK,
bounded station cache, endpoint/identity parsing and durable-chat orchestration.
Mic-E encoding/decoding, centered ambiguous positions, long-chat splitting,
frequency decoding and optional per-message routing/ACK metadata are implemented.
The Windows 0.6.0 release runs 55 shared-core tests including independent Mic-E
specification vectors. Complete historical APRSIS32 parity is not claimed.

Unbuilt beaconing additions (2026-11-20): BeaconEngine implements APRS-IS
position/object/item/status formatting and adaptive scheduling; NmeaPosition
decodes checksummed RMC/GGA/GLL fixes. AprsIsClient.sendBroadcast uses the
verified session. New tests are prepared but NOT RUN. No APRSIS32 source copied.
Platform GPS I/O, preferences, persistence and lifecycle remain in the host app.

Unbuilt radio additions (2026-11-20): RadioPacket/Ax25Ui, streaming KISS and AGW
codecs, TNC monitor parsing, RadioRouter digipeater and IGate policy. ChatSession
now accepts AprsMessageTransport for shared RF/IS chat handling. AprsIsClient
remains compatible for Android callers. New regression source is NOT RUN.

Source-only spatial additions (2026-11-20; NOT compiled or tested): AprsSpatial
provides PHG/DF decoding, predictions, horizon, multiline and area geometry.
QruObjects provides requester-centered selection and item-in-message formatting.
AprsProtocol retains compressed motion/altitude and accepts addressed items,
including owner-scoped kills in AprsStationStore. Regression fixtures are added
but not executed. Rendering and radio-history persistence remain in the host.
