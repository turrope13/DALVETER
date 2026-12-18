# Parallel batch: kits, Super Lab logs, weather/GPS/safety/journal

- Super Lab now tees Gradle to `super-lab-gradle.txt` so compile errors survive Azure job-log EOF.
- MODULE LAB runs wrap-header and Super Lab contracts.
- Field Mode packing uses the same `plannerTripGearSelection` as the planner dialog; unresolved kits keep mass UNKNOWN.
- Blank kit item IDs are not packed.
- GPS route-fix age, MET cache clock, weather diary, journal duration overflow, approximate astronomy dateline, AI follow-up.

No APK/`main`. Tile occupancy math unchanged.
