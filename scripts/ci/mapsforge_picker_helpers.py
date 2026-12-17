import re
import time
import mapsforge_local_smoke_helpers as ui
smoke=ui.smoke
APP=ui.APP
SYSTEM={"com.android.documentsui", "com.google.android.documentsui"}
NAME="kaliningrad.map"

def matches(node, value):
    return any(field == value or field.startswith((value + "\n", value + ", ", value + " "))
               for field in (node.get("text", ""), node.get("content-desc", "")))

def button(tree, packages, value, enabled=True):
    parents = {child: parent for parent in tree.iter() for child in parent}
    nodes = set()
    for node in tree.iter("node"):
        if node.get("package") not in packages or not matches(node, value):
            continue
        while node is not None and node.get("package") in packages:
            if node.get("clickable") == "true" or node.get("enabled") == "false":
                if node.get("enabled") == str(enabled).lower():
                    bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
                    if bounds:
                        x1, y1, x2, y2 = map(int, bounds.groups())
                        if x2 > x1 and y2 > y1:
                            nodes.add(((x1 + x2)//2, (y1 + y2)//2))
                break
            node = parents.get(node)
    if len(nodes) > 1:
        raise AssertionError(f"Ambiguous clickable {value!r}")
    return next(iter(nodes), None)

def tap_point(point):
    smoke.adb("shell", "input", "tap", *map(str, point))

def tap(packages, label, timeout=35):
    root = smoke.wait_for(lambda tree: button(tree, packages, label) is not None,
                          timeout, context=f"clickable {label}")
    tap_point(button(root, packages, label))
    return root

def scroll_points(tree):
    rects = []
    for node in tree.iter("node"):
        if node.get("package") != APP or node.get("scrollable") != "true":
            continue
        bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
        if bounds:
            x1, y1, x2, y2 = map(int, bounds.groups())
            if x2 > x1 and y2 > y1:
                rects.append((x1, y1, x2, y2))
    if not rects:
        raise AssertionError("No visible DALVETER scrollable bounds")
    x1, y1, x2, y2 = max(rects, key=lambda r: (r[2]-r[0])*(r[3]-r[1]))
    return ((x1+x2)//2, y1 + 3*(y2-y1)//4, y1 + (y2-y1)//2)

def pick_archive():
    def picker(root):
        return any(n.get("package") in SYSTEM for n in root.iter("node"))

    root = smoke.wait_for(picker, 25, context="system DocumentsUI window")
    smoke.capture("04-system-picker-open", root)
    for attempt in range(2):
        for _ in range(4):
            root = smoke.wait_for(picker, 12, context="system DocumentsUI active")
            file = button(root, SYSTEM, NAME)
            if file:
                smoke.capture("05-system-picker-with-official-local-map", root)
                tap_point(file)
                return
            time.sleep(1)
        if attempt == 0:
            roots = next((button(root, SYSTEM, x) for x in
                          ("Show roots", "Open navigation drawer", "Показать источники")
                          if button(root, SYSTEM, x)), None)
            if not roots:
                break
            tap_point(roots)
            tap(SYSTEM, "Downloads", 18)
    smoke.capture("05-system-picker-file-not-found", root)
    raise AssertionError(f"System picker never exposed {NAME}")

