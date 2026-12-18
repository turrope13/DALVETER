"""Sanitized geometry observations for the guarded Safety editor probe.

Values describe the bounds reported by Android, not a proven raster/occlusion.
This module can block input, never authorize it: the probe also requires exact
ownership, a stable UI/window snapshot, and exact focus before entering text.
"""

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
