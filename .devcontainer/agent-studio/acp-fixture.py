#!/usr/bin/env python3
"""Fixed-response ACP test endpoint. No network, filesystem tools, shell or models."""
import json
import sys
import uuid


def serve(mode):
    sessions = set()

    def emit(value):
        print(json.dumps({"jsonrpc": "2.0", **value}), flush=True)

    for raw in sys.stdin.buffer:
        if len(raw) > 65536:
            return 2
        try:
            request = json.loads(raw)
        except (ValueError, UnicodeError):
            emit({"id": None, "error": {"code": -32700, "message": "Invalid JSON"}})
            continue
        if not isinstance(request, dict) or "id" not in request:
            continue
        call, data, message_id = request.get("method"), request.get("params") or {}, request["id"]
        err = None
        if not isinstance(data, dict):
            err = (-32602, "Invalid params")
        elif call == "initialize":
            result = {"protocolVersion": 1, "agentInfo": {"name": "dalveter-offline-fixture", "version": "1.0.0"},
                      "agentCapabilities": {"loadSession": False}, "authMethods": []}
        elif call == "session/new":
            sid = uuid.uuid4().hex
            sessions.add(sid)
            result = {"sessionId": sid}
        elif call == "session/prompt" and data.get("sessionId") in sessions:
            # Never echo or act on user input. The two fixtures model different lane types.
            emit({"method": "session/update", "params": {"sessionId": data["sessionId"],
                 "update": {"sessionUpdate": "agent_message_chunk", "content": {"type": "text",
                     "text": "DALVETER ACP FIXTURE " + mode + " PASS (no model or repository access)"}}}})
            result = {"stopReason": "end_turn"}
        elif call == "session/close" and data.get("sessionId") in sessions:
            sessions.remove(data["sessionId"])
            result = {}
        else:
            err = (-32601, "Not supported by offline fixture")
        if err:
            emit({"id": message_id, "error": {"code": err[0], "message": err[1]}})
        else:
            emit({"id": message_id, "result": result})
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 2 or sys.argv[1] not in ("NAVIGATION", "BACKUP"):
        raise SystemExit("Choose a synthetic role: NAVIGATION or BACKUP")
    sys.exit(serve(sys.argv[1]))
