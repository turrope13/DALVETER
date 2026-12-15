# Field device diagnostics
2026-12-14. Android official references:
https://developer.android.com/develop/sensors-and-location/sensors/sensors_overview
https://developer.android.com/reference/android/hardware/SensorManager
https://developer.android.com/reference/android/os/BatteryManager
The app queries availability only; it does not register sensor listeners, change device settings or request additional permissions. A sticky battery broadcast is read on demand. Missing/invalid extras remain unknown. User supplies earlier and later charge and interval; estimates require confirmation that the interval was without charging under comparable load. One percentage point of allowance for integer display rounding is an arithmetic precaution, not an actual runtime guarantee. No external code or data needed.
Host tests exercise the pure battery policy only; Android API behavior, UI and actual sensors not tested.
