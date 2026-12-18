"""Sanitized geometry observations for the guarded Safety editor probe.

Values describe the bounds reported by Android, not a proven raster/occlusion.
This module can block input, never authorize it: the probe also requires exact
ownership, a stable UI/window snapshot, and exact focus before entering text.
"""

import re

def _positive(rect):
    left, top, right, bottom = rect
    return 0 <= left < right and 0 <= top < bottom


def _inside(rect, outer):
    return (_positive(rect) and _positive(outer)
            and outer[0] <= rect[0] < rect[2] <= outer[2]
            and outer[1] <= rect[1] < rect[3] <= outer[3])


def _overlaps(a, b):
    return a[0] < b[2] and b[0] < a[2] and a[1] < b[3] and b[1] < a[3]


def _permille(rect, display):
    return [int((v - origin) * 1000 / size)
            for v, origin, size in zip(rect, display[:2] * 2,
                                      (display[2] - display[0], display[3] - display[1]) * 2)]


def assess_editor_bounds(editor, frame, display, upper_windows, bars, ime,
                         editor_focused, ime_target_matches):
    """Return original guard equivalent plus an allowlisted, token-free summary."""
    reasons = []
    if not _positive(display):
        return False, {"sample": "unconfirmed", "reasons": ["invalid_display"]}
    if not _inside(editor, frame) or not _inside(frame, display):
        reasons.append("outside_focused_frame")
    if not _inside(editor, display):
        reasons.append("outside_display")
    for kind, rects in (("upper_window", upper_windows), ("system_bar", bars), ("ime", ime)):
        if any(not _inside(rect, display) for rect in rects):
            reasons.append(kind + "_geometry_unconfirmed")
        if any(_overlaps(editor, rect) for rect in rects):
            reasons.append(kind + "_intersects_editor")
    return not reasons, {
        "sample": "reported_bounds_only",
        "own_focused_window_verified": True,
        "editor_focused": bool(editor_focused),
        "ime_target_matches_focused_window": bool(ime_target_matches),
        "ime_visible_count": len(ime),
        "editor_bounds_permille": _permille(editor, display),
        "focused_frame_permille": _permille(frame, display),
        "ime_bounds_permille": [_permille(rect, display) for rect in ime],
        "reasons": reasons,
    }

# Android WindowState.dump exposes LayoutParams, reported view visibility and
# the touchable region. They describe different things: none proves drawn pixels.
_UPPER_KIND = {
    "2011": "ime", "INPUT_METHOD": "ime",
    "2012": "ime_dialog", "INPUT_METHOD_DIALOG": "ime_dialog",
    "2000": "status_bar", "STATUS_BAR": "status_bar",
    "2019": "navigation_bar", "NAVIGATION_BAR": "navigation_bar",
    "2038": "application_overlay", "APPLICATION_OVERLAY": "application_overlay",
    "1": "application", "BASE_APPLICATION": "application",
    "2": "application", "APPLICATION": "application",
    "3": "application", "APPLICATION_STARTING": "application",
    "1000": "application_subwindow", "APPLICATION_PANEL": "application_subwindow",
    "1002": "application_subwindow", "APPLICATION_SUB_PANEL": "application_subwindow",
}
_VIEW_VISIBILITY = {"0x0": "visible", "0x4": "invisible", "0x8": "gone"}
_RECT = re.compile(r"\((-?\d+),(-?\d+),(-?\d+),(-?\d+)\)")
_REGION = re.compile(r"SkRegion\((?:\(-?\d+,-?\d+,-?\d+,-?\d+\)){0,16}\)")


def _one(values):
    return values[0] if len(values) == 1 else None


def _touchable_region(section, display):
    items = re.findall(r"(?m)^[ \t]*touchable region=([^\r\n]*)[ \t]*$", section)
    if not items:
        return "absent", ()
    value = _one(items)
    if value is None or not _REGION.fullmatch(value.strip()):
        return "unknown", ()
    rects = tuple(tuple(map(int, rect)) for rect in _RECT.findall(value))
    if any(not _inside(rect, display) for rect in rects):
        return "unknown", ()
    return ("reported" if rects else "reported_empty"), rects


def _intersection_permille(editor, rect):
    if not _positive(editor) or not _positive(rect) or not _overlaps(editor, rect):
        return 0
    left, top, right, bottom = editor
    width = min(right, rect[2]) - max(left, rect[0])
    height = min(bottom, rect[3]) - max(top, rect[1])
    return (width * height * 1000) // ((right - left) * (bottom - top))


def describe_blocking_upper_layers(editor, display, upper_layers, ime, limit=8):
    """Report only allowlisted category, visibility and intersection measurements.

    Input sections are transient dumpsys text; no titles, package names, tokens,
    unknown raw types or process details are returned. This is diagnostic only.
    """
    if not _positive(editor) or not _positive(display):
        return {"intersecting_frame_count": 0, "observations": [], "sample": "unconfirmed"}
    blockers = [(frame, section) for frame, section in upper_layers if _overlaps(editor, frame)]
    observations = []
    for frame, section in blockers[:limit]:
        attrs = _one(re.findall(r"(?m)^[ \t]*mAttrs=([^\r\n]*)", section))
        type_token = _one(re.findall(r"(?:^|[ \t{])ty=([A-Z_0-9]+)(?=[ \t}]|$)", attrs or ""))
        kind = _UPPER_KIND.get(type_token, "unknown")
        visibility = _one(re.findall(r"(?m)^[ \t]*mViewVisibility=(0x[0-9a-f]+)(?=[ \t]|$)", section))
        screen = _one(re.findall(r"(?m)^[ \t]*isOnScreen=(true|false)[ \t]*$", section))
        status, touchables = _touchable_region(section, display)
        known_ime_inset = kind == "ime" and len(ime) == 1 and _inside(ime[0], display)
        observations.append({
            "kind": kind,
            "reported_on_screen": None if screen is None else screen == "true",
            "reported_view_visibility": _VIEW_VISIBILITY.get(visibility, "unknown"),
            "frame_overlap_editor_permille": _intersection_permille(editor, frame),
            "touchable_status": status,
            "any_reported_touchable_rect_intersects_editor":
                any(_overlaps(editor, rect) for rect in touchables) if status.startswith("reported") else None,
            "max_reported_touchable_rect_overlap_editor_permille":
                max((_intersection_permille(editor, rect) for rect in touchables), default=0)
                if status.startswith("reported") else None,
            "display_ime_inset_overlap_editor_permille":
                _intersection_permille(editor, ime[0]) if known_ime_inset else None,
            "display_ime_inset_inside_reported_frame":
                _inside(ime[0], frame) if known_ime_inset else None,
        })
    return {
        "sample": "reported_bounds_only",
        "intersecting_frame_count": len(blockers),
        "truncated": len(blockers) > len(observations),
        "observations": observations,
    }
