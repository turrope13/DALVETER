#!/usr/bin/env python3
"""Bounded API-26 no-native debug guest and offline catalogue smoke."""
import json
import subprocess
import emulator_smoke as smoke

def property_(name):
    return smoke.adb("shell", "getprop", name, timeout=12).decode().strip()

def setting(name):
    return smoke.adb("shell", "settings", "get", "global", name, timeout=12).decode().strip()

def main():
    api = property_("ro.build.version.sdk")
    abi = property_("ro.product.cpu.abi")
    assert api == "26" and abi == "x86_64", (api, abi)
    # Stock guest diagnostics only: no run-as, preference writes, root, permission grants or data seeds.
    assert setting("wifi_on") == "0" and setting("mobile_data") == "0"
    print(json.dumps({"api": api, "abi": abi, "wifi_on": "0", "mobile_data": "0"}), flush=True)
    guest = "Продолжить как гость"
    smoke.launch()
    smoke.wait_for(lambda tree: smoke.point(tree, guest) is not None, seconds=90, context="guest entry")
    print("API26 PASS cold launch / guest action visible", flush=True)
    smoke.tap(guest)
    smoke.wait_for(smoke.home, seconds=70, context="fresh guest home")
    print("API26 PASS guest reaches Home", flush=True)
    smoke.tap("Знания")
    smoke.wait_for(smoke.knowledge_destination, seconds=70, context="offline knowledge catalogue")
    print("API26 PASS local catalogue content after one navigation action", flush=True)
    assert setting("wifi_on") == "0" and setting("mobile_data") == "0"

if __name__ == "__main__":
    main()
