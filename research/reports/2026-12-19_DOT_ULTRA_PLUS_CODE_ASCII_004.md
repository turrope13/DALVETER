# DALVETER: reject Unicode expansions in Plus Code input
Date 2026-12-19 MSK. Parent 263679b10931de1da6bcd66fd195eeebbe996e8e.

The offline full-code entry point accepted a pasted U+FB00 ligature: uppercasing expanded it to two ASCII symbols before validating the alphabet and lengths. This created a location for an input that was not actually a full Plus Code. Validate original trimmed characters against the explicit ASCII uppercase and lowercase alphabet, then fold with Locale.ROOT. Ordinary lowercase and surrounding spaces still work; the vendored Java implementation, encoding and coordinate formulas are unchanged.

Baseline: the exact ligature regression fails. Corrected: canonical package-free check with --upstream passes 30,178 assertions; 302 upstream integer encodings and 420 decode cases pass. The 13 degree-boundary differences (1 among 10-symbol codes) also occur on the exact unchanged base and are not fixed here. This does not claim complete parity with degree encoding at every boundary. Android UI/device and final Lint are not tested by this host run. No APK/AAB.
