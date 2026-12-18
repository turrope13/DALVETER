# DALVETER latest checkpoint

**Дата:** 2026-12-18  
**Ветка:** `arena/f693796a-dalveter`  
**PR:** https://github.com/turrope13/DALVETER/pull/436

## CI

Super Lab Android `50344873032` on `56d5a80`: **SUCCESS**  
(toolchain, compose-sensitive, remainder, android-source-only). No APK.

## This cycle (unpushed until CI finished)

- Reverted unmeasured 0.5B RAM loosening; overhead stays 1.2 GB (2 GB phones still blocked)
- llama.cpp b4445: `n_ubatch = n_batch`; decode walk tests (partial fail poisons, capacity reject)
- GPX import SAX lock aligned with KML (`startDTD`, no external entities)
- Compact GGUF: no new weights without SHA

Host: SUPER_LAB_SESSION_HOST=PASS, 19 native policy assertions.
