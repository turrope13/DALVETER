#!/usr/bin/env python3
"""Source-manifest regression audit (not a merged manifest or runtime audit)."""
import xml.etree.ElementTree as ET
from pathlib import Path

A="{http://schemas.android.com/apk/res/android}"
def check(root):
    errors=[]
    app=root.find("application")
    if app is None:
        return ["Missing application"]
    for name in ("allowBackup","usesCleartextTraffic"):
        if app.get(A+name)!="false":
            errors.append(name+" must explicitly remain false")
    if app.get(A+"allowTaskReparenting")=="true":
        errors.append("Unexpected application task reparenting")
    for tag in ("activity","activity-alias","service","receiver","provider"):
        for node in app.findall(tag):
            name=node.get(A+"name","?")
            is_launcher=(tag=="activity" and name==".MainActivity" and
                         any(x.get(A+"name")=="android.intent.action.MAIN" for x in node.findall("intent-filter/action")) and
                         any(x.get(A+"name")=="android.intent.category.LAUNCHER" for x in node.findall("intent-filter/category")))
            expected="true" if is_launcher else "false"
            if node.get(A+"exported")!=expected:
                errors.append(f"Unexpected exported policy: {tag} {name}")
            if node.get(A+"allowTaskReparenting")=="true":
                errors.append("Unexpected activity task reparenting: "+name)
    return errors

def main():
    root=ET.parse(Path("app/src/main/AndroidManifest.xml")).getroot()
    errors=check(root)
    print("Source manifest policy findings:",len(errors))
    for error in errors:
        print(error)
    print("Scope: source XML only; merged manifests and legacy OS task-affinity risk require separate review.")
    return int(bool(errors))
if __name__=="__main__":
    raise SystemExit(main())
