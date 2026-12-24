"""Crash recovery for agent state (§4/§12): RUNNING -> QUEUED, preserve history."""
import time
import task_queue

def recover_stale(stale_running_s: int = 3600) -> list:
    con = task_queue.connect()
    now = time.time()
    rows = con.execute("""SELECT id, attempts, updated_utc FROM tasks
        WHERE status='RUNNING'""").fetchall()
    recovered = []
    for r in rows:
        if now - (r["updated_utc"] or 0) > stale_running_s:
            attempts = r["attempts"] + 1
            new_status = "QUEUED" if attempts < 3 else "FAILED"
            task_queue.update(con, r["id"], status=new_status, attempts=attempts,
                              error="recovered from stale RUNNING")
            recovered.append((r["id"], new_status))
    # WAITING -> QUEUED when deps now satisfied happens naturally via claim_next
    con.close()
    return recovered

if __name__ == "__main__":
    print("recovered:", recover_stale())
