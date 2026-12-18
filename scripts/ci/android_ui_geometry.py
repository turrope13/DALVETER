"""Pure, fail-closed decisions for an Android UI smoke driver. No ADB here."""
from __future__ import annotations

import re
from dataclasses import dataclass
from xml.etree import ElementTree as ET


@dataclass(frozen=True)
class Rect:
    left: int
    top: int
    right: int
    bottom: int

    @property
    def valid(self):
        return self.left >= 0 and self.top >= 0 and self.right > self.left and self.bottom > self.top

    def clip(self, other):
        return Rect(max(self.left, other.left), max(self.top, other.top),
                    min(self.right, other.right), min(self.bottom, other.bottom))

    def inset(self, margin):
        return Rect(self.left + margin, self.top + margin,
                    self.right - margin, self.bottom - margin)

    def center(self):
        return (self.left + self.right) // 2, (self.top + self.bottom) // 2


@dataclass(frozen=True)
class Decision:
    kind: str
    reason: str
    points: tuple[tuple[int, int], ...] = ()
    before: tuple = ()


def _bounds(node):
    match = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    return Rect(*map(int, match.groups())) if match else Rect(0, 0, 0, 0)


def plan(xml: str, *, app: str, focus: str, window: Rect,
         forbidden: tuple[Rect, ...], label: str, previous: Decision | None = None,
         vertical_classes: tuple[str, ...] = ("android.widget.ScrollView",)) -> Decision:
    """Only tap or propose ONE upward gesture per call chain.

    Caller must independently measure window and nav/system occlusion rectangles;
    an empty forbidden tuple means measured unobstructed, not unknown. Pass fresh
    exact foreground package, never infer it from XML. Recheck focus before dispatch.
    A RecyclerView should be included only if the caller knows the lane is vertical.
    """
    def stop(reason):
        return Decision("stop", reason)

    if not app or focus != app:
        return stop("foreign_focus")
    if window is None or not window.valid or forbidden is None or any(not r.valid for r in forbidden):
        return stop("invalid_geometry")
    if previous is not None and (previous.kind != "swipe" or not previous.before):
        return stop("invalid_previous")
    if not label or len(xml) > 2_000_000 or "<!" in xml:
        return stop("invalid_xml_or_label")
    try:
        root = ET.fromstring(xml)
    except ET.ParseError:
        return stop("invalid_xml_or_label")
    if root.tag != "hierarchy":
        return stop("invalid_xml_or_label")
    nodes = list(root.iter("node"))
    parents = {child: parent for parent in root.iter() for child in parent if child.tag == "node"}

    def visible(node):
        region = _bounds(node).clip(window)
        current = node
        while current.tag == "node":
            if current.get("visible-to-user") == "false" or current.get("displayed") == "false":
                return Rect(0, 0, 0, 0)
            region = region.clip(_bounds(current))
            current = parents.get(current, root)
        return region

    def owns(node):
        while node.tag == "node":
            if node.get("package") != app:
                return False
            node = parents.get(node, root)
        return True

    # A foreign visible root/node (IME, overlay, stale mixed window) is not
    # a reason to try another gesture. Nav provided out of band is clipped below.
    if any(n.get("package") != app and visible(n).valid for n in nodes):
        return stop("mixed_window")
    own_nodes = [(n, visible(n)) for n in nodes if owns(n)]
    own_nodes = [(n, r) for n, r in own_nodes if r.valid]
    if not own_nodes:
        return stop("absent_app_window")

    def fit(region):
        # Remove edge strips only when their rectangle spans the entire opposite
        # axis. Interior and partial overlaps are ambiguous, never routed around.
        for block in forbidden:
            hit = region.clip(block)
            if not hit.valid:
                continue
            if (hit.left, hit.right) == (region.left, region.right):
                if hit.top == region.top:
                    region = Rect(region.left, hit.bottom, region.right, region.bottom)
                elif hit.bottom == region.bottom:
                    region = Rect(region.left, region.top, region.right, hit.top)
                else:
                    return None
            elif (hit.top, hit.bottom) == (region.top, region.bottom):
                if hit.left == region.left:
                    region = Rect(hit.right, region.top, region.right, region.bottom)
                elif hit.right == region.right:
                    region = Rect(region.left, region.top, hit.left, region.bottom)
                else:
                    return None
            else:
                return None
            if not region.valid:
                return None
        return region

    matches = [(n, r) for n, r in own_nodes
               if label in (n.get("text"), n.get("content-desc"))]
    if len(matches) > 1:
        return stop("ambiguous_target")
    if matches:
        node, match_region = matches[0]
        while node.tag == "node" and node.get("clickable") != "true":
            if not owns(node) or node.get("enabled") != "true":
                return stop("target_not_clickable")
            node = parents.get(node, root)
        if node.tag != "node" or not owns(node) or node.get("enabled") != "true":
            return stop("target_not_clickable")
        region = fit(visible(node).clip(match_region))
        if region is None or not region.inset(2).valid:
            return stop("target_obstructed")
        return Decision("tap", "unique_exact_target", (region.center(),))

    scrollers = [(n, region) for n, region in own_nodes if n.get("scrollable") == "true"]
    if len(scrollers) != 1:
        return stop("ambiguous_scroll_container" if scrollers else "absent_scroll_container")
    container, region = scrollers[0]
    if container.get("class") not in vertical_classes or container.get("enabled") != "true":
        return stop("unverified_scroll_axis")
    region = fit(region)
    if region is None:
        return stop("scroll_container_obstructed")
    lane = region.inset(16)
    if not lane.valid or lane.bottom - lane.top < 120 or lane.right - lane.left < 48:
        return stop("insufficient_scroll_geometry")

    def descends(node):
        while node.tag == "node":
            if node is container:
                return True
            node = parents.get(node, root)
        return False

    before = tuple((n.get("resource-id", ""), n.get("text", ""), n.get("content-desc", ""),
                    r.clip(lane)) for n, r in own_nodes if n is not container and descends(n)
                   and r.clip(lane).valid
                   and any(n.get(k) for k in ("resource-id", "text", "content-desc")))
    if not before:
        return stop("unobservable_scroll")
    if previous is not None:
        return stop("no_progress" if previous.before == before else "target_absent_after_swipe")
    x, _ = lane.center()
    height = lane.bottom - lane.top
    return Decision("swipe", "unique_safe_vertical_lane",
                    ((x, lane.bottom - height // 5), (x, lane.top + height // 5)), before)
