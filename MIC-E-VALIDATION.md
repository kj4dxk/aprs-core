# APRS-IS receive validation — 2026-12-06

A receive-only, three-minute `t/p` capture from APRS-IS contained 11,098
packets, including 735 Mic-E reports and 36 packets with non-UTF-8 octets.
No position reports were transmitted during collection. Raw captures remain
outside the repository; regression fixtures omit station identities, paths,
and unrelated free text.

The capture was replayed in Kubuntu through the shared byte framer and position
parser, and compared with aprslib 0.7.2. The reference implementation was used
as a cross-check, with the protocol specification resolving differences.

| Check | Before | After |
| --- | ---: | ---: |
| Mic-E altitude mismatches | 390 | 0 |
| Mic-E latitude mismatches | 32 | 0 |
| Mic-E longitude mismatches | 28 | 0 |
| Reference positions rejected | 99 | 4 |

All 735 Mic-E reports match for latitude, longitude, altitude, speed, course,
ambiguity, symbols, and message status. The 11,032 accepted reference positions
have no coordinate mismatches. The four remaining rejected reports contain
minutes of 60.00, 62.91, 67.87, or 88.93; the reference normalizes those invalid
coordinates, whereas this parser retains strict coordinate validation.
Another 60 packets were rejected by the reference and two had its `invalid`
format. These figures describe this capture, not exhaustive protocol coverage.

An application-level replay also identified malformed numeric positions being
misinterpreted as compressed coordinates. Compressed reports cannot begin with
a digit: numeric overlays use `a`–`j`. Rejecting digit-led compressed data prevents
33 malformed reports in this capture from producing fabricated coordinates.
Four valid raw NMEA reports rejected as unsupported by the reference remain
supported by this core, as do valid positions whose Internet header identifiers
the reference rejects.

Corrections include Mic-E altitude following radio-identification prefixes,
DAO precision shared with uncompressed positions, compressed `a`–`j` numeric
overlays, Internet identifiers with longer suffixes within the nine-character
limit, and the legacy `!` position marker through information-field byte 40.
NUL bytes in received comment text no longer hide otherwise valid positions.
Transmit and RF address validation are unchanged.

The bounded APRS-IS framer preserves valid UTF-8 comments and falls back to
one-character-per-octet decoding for other packets. Oversized lines are consumed
and discarded without disconnecting or truncating them into apparent packets.
Loopback tests exercise the real shared transport and the Linux desktop route
with Mic-E, non-UTF-8 text, an oversized line, and a following Unicode report.
Additional tests cover hemisphere/longitude folds, ambiguity, DAO sign handling,
telemetry boundaries, and malformed coordinates.

References:

- [APRS protocol reference, chapters 5, 9, 10 and 20](https://www.aprs.org/doc/APRS101.PDF)
- [APRS precision and datum extension](https://www.aprs.org/aprs12/datum.txt)
- [APRS-IS connection and octet handling](https://www.aprs-is.net/Connecting.aspx)
- [Independent aprslib parser](https://github.com/rossengeorgiev/aprs-python)
