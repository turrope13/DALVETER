# DALVETER Arena Gateway, stage 001

Status: mock only. Budget used: 0 ₽. Live calls, credentials, project context upload, and model leaderboard: NOT_RUN.

The official API and OpenCode guides document OpenAI-compatible API `https://api.arena.ai/v1`, model ID `arena-auto`, and Anthropic compatibility at `https://api.arena.ai`. A valid workspace key is required. Auto reports the router identity, not the backend model. Do not rank named providers using Auto results. Availability and rate limits must come from the entitled workspace; respect 402 and 429 without automatically switching to a paid model.

No guaranteed generally available free API quota was established. Promotional credits can be limited to Auto or all models and expire in one year or sooner. Direct model selection does not use Auto-only credits. The limited Private Model Program has separate terms and broader rights to submitted content; don't opt in or submit project files. Under the main terms excess balance can still be invoiced, so positive credit and disabled auto-recharge alone are not a hard no-spend guarantee.

The official setup.sh was fetched as plain text, SHA-256 `9fe5cc28e5535bc2319cc7c2991f4cf8e284c167e2c04c2859efd10d8aa1a7e3`. Inspection found browser/key provisioning, a shared token, and writes to global tool configs for OpenCode, Pi, Claude Code and potentially Codex. The script was not run and is not included. Prefer isolated manual config only after the owner confirms eligibility, credential authorization, explicit payload scope, eligible promotional balance and a verifiable hard zero-paid cap.

The local lab now emits deterministic receipts for three fixed synthetic tasks. It has no provider transport, arbitrary prompts, credential reader, command executor or repo uploader. Five offline tests passed, including a CLI run with networks and subprocesses denied. No Arena client was connected. Next stage: connect these receipts to the existing isolated queue contract, keeping provider execution blocked pending the prerequisites; add a separate audited design-token import schema that accepts data only.

Official sources: [API](https://platform.arena.ai/docs/api), [OpenCode](https://platform.arena.ai/docs/opencode), [funding and limits errors](https://platform.arena.ai/docs/errors), [terms](https://platform.arena.ai/terms), [private model terms](https://platform.arena.ai/private-model-program-terms).
