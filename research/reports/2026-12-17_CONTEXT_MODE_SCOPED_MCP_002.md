# DALVETER · Context Mode scoped MCP probe 002

[Draft #233](https://github.com/turrope13/DALVETER/pull/233), probe `0da71fb347b470e03cd7af38f46490841dac4516`, one [run 50022584381 / job 154199552323](https://github.com/turrope13/DALVETER/actions/runs/50022584381/job/154199552323), terminal **FAIL**. Original [#229](2026-12-17_CONTEXT_MODE_ISOLATED_MCP_001.md) preserved.

## Observed evidence

- PASS fixed Context Mode 2.2.20 npm tar integrity and server hash, official Node 24.24.0 pinned AMD64 and inspected network-none/nonroot/readonly/capability-dropped container. Synthetic tmpfs only, no checkout/repo/home/credential mounts. `--agent gemini` selects only a process-local cwd resolver; no Gemini CLI, account or provider.
- PASS real local stdio MCP initialize and tool list, scoped pristine empty probe, successful `ctx_index` insertion, and subsequent named `ctx_search` response containing the independent synthetic plaintext marker plus expected source. Logs contain the bounded stage tokens only.
- Unrelated query RPC and tool envelope reached valid semantic-response evaluation; strict no-hits prefix/marker-absent assertion **FAILED**. Response body not logged. No runtime conclusion about which assertion conjunct failed.
- No real agent integration, repository indexing/automation, search-ranking benchmark, inference, measured token savings, package publication/APK/AAB, or further trial.

## Read-only source interpretation

The [published search implementation](https://github.com/mksglu/context-mode/blob/9bfb7cee7bf5ebc8d83eab44e86b128666be2d0a/src/core/tools/search.ts#L399) explicitly distinguishes missing keywords from a missing named source. `page()` checks FTS but tags a zero result for a known explicit `source`; `relevance()` falls back to `orderedRead()` when all query terms miss, and `orderedRead()` returns a success envelope beginning with a source/in-order bytes header and source text. That would explain the unrelated predicate, not a model search bypass or inherently false hit. This is source-derived expected behavior, not a logged response. A valid future FTS experiment would require an explicit ranked Query record for the positive (reject ordered fallback) and a no-`source` unrelated lookup, plus separately assert the named-source fallback shape if desired. Existing named positive proves real indexing and retrieval, not independently the ranked FTS branch, because the same marker could also be carried by ordered fallback. No test rerun or change to #220.
