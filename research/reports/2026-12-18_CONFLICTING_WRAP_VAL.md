# Conflicting `val wrap` in OfflineDatelineRendererTest

Super Lab `50358162191` `compileDebugUnitTestKotlin` failed on
`wrappingPacificHeaderCannotBeAMapsforgeBoundingBox`: two `val wrap` in the same
function (header BoundingBox rejection vs occupancy wrap). Both scenarios remain,
as `headerWrap` and `occupancyWrap`.

Super Lab now compiles Kotlin before JVM shards and writes Gradle diagnostics
to the Job Summary.
