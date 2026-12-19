# DOT ULTRA 015: Keep exceptional saved dates editable

Base `a97909a7d7a0e4b4e8d6020f48d7b588d1450764`, draft #437. Budget 0 ₽.

The stored plan schema accepts positive, representable timestamps when the end time also fits; this is broader than the UI calendar. Material3 1.3.1 (Compose BOM 2024.12.01) requires preselected year to be within its calendar range, including the initial displayed month. Verified against the AndroidX source artifact on Google Maven. Pass no selection for stored dates outside the widget range, leaving the stored value untouched until a valid date is explicitly picked. The time editor also declines a local time whose instant exceeds epoch-millisecond storage. DST gap and overlap rules remain the same.

Host RED: selecting 23:59 on the day of a representable saved timestamp 60 seconds below Long.MAX_VALUE threw ArithmeticException. GREEN: four groups of checks for overflow, existing timestamp precision, DST gap/overlap, and UTC picker bounds. Added two Android JVM regression tests. Compose UI compilation pending CI; actual DatePicker rendering and physical Android testing have not run. No APK/AAB or data migration.
