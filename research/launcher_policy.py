"""Conservative source-only launcher intent and component identity checks."""
A = "{http://schemas.android.com/apk/res/android}"
COMPONENTS = ("activity", "activity-alias", "service", "receiver", "provider")


def check_launcher_intents(activity):
    filters = activity.findall("intent-filter")
    if len(filters) != 1:
        return ["Exported launcher must have exactly one intent filter"]
    actual = [(node.tag, node.get(A + "name")) for node in filters[0]]
    expected = [("action", "android.intent.action.MAIN"),
                ("category", "android.intent.category.LAUNCHER")]
    if sorted(actual, key=repr) != sorted(expected, key=repr):
        return ["Exported launcher filter must contain only MAIN and LAUNCHER"]
    if any(len(node) or set(node.attrib) != {A + "name"} for node in filters[0]):
        return ["Unexpected launcher filter child attributes"]
    return []


def check_component_names(application):
    errors = []
    seen = set()
    for tag in COMPONENTS:
        for node in application.findall(tag):
            name = node.get(A + "name")
            if not name or not name.strip():
                errors.append("Missing component name: " + tag)
            elif name in seen:
                errors.append("Duplicate component name: " + name)
            else:
                seen.add(name)
    return errors
