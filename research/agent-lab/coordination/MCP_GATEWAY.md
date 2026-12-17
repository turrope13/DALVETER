# DALVETER AI MCP Gateway v0.1

Local, offline-first MCP stdio server on the existing coordinator ledger. No dependencies beyond Python 3; no outbound inference, shell tool, API keys, browser scraping, billing or Android packaging.

## Operator setup

From this directory, with a private database outside the checkout:

```sh
python3 orchestrator.py --db "$HOME/dalveter-lab.sqlite" seed initial-queue.json
python3 mcp_gateway.py --db "$HOME/dalveter-lab.sqlite" client-config --client copilot
```

Save the output privately (absolute local paths), merge the server entry into the official client settings only after reviewing it, never overwrite existing settings. Copilot CLI supports a session-only configuration with `--additional-mcp-config`; inspect the installed client's help for the filename syntax. Gemini CLI and Qwen Code use settings.json mcpServers; current OpenCode uses mcp.servers. Generate their fragments with --client gemini, qwen, opencode. These configuration fragments are NOT model authorization or proof of entitlement. Do not start hosted clients before confirming regional availability, billing disabled, official account authorization and sufficient remaining quota. Keep client tool approvals and sandbox enabled. No SDK/API token is required for the gateway itself.

The server supports initialize, initialized notification, ping, tools/list and tools/call (JSON-RPC newline-framed stdio, protocol 2025-11-25/2025-06-18/2025-03-26). No HTTP listener. Default is read-only: aggregate status, provider catalog, and task packet limited to a startup-bound provider's assigned task; no source or evidence strings. Unknown and blocked agents cannot obtain packets.

For sole trusted operator only, optionally generate a reservation config with `copilot-config --agent gemini --allow-reserve`. Do not distribute this config to provider clients: the operator is acting as coordinator, not impersonating a model. The existing ledger atomically enforces quota expiry, >10% remaining, slot budget, per-provider and global caps, disjoint file scopes and dependencies. Reservation is NOT execution; it requires independently verified operator attestation and never starts a client. No quota-writing or acceptance tool is exposed. A client able to run arbitrary local programs outside this gateway is not confined by this gateway; keep the private ledger and credentials protected by OS sandbox/permissions.

## Provider adapter states

- Copilot / Gemini / Qwen Code / OpenCode: generate protocol-compatible read-only configuration fragments. Copilot authorization and actual model quotas remain unverified.
- Antigravity: blocked by existing availability hold; usage probe recorded as operator-only metadata; no config guessed, no regional workaround.
- Codex, Claude: official CLI discovery metadata only; no authorization or invocation.
- Other registry providers: manual coordination only, including DeepSeek, Grok, Arena, Mistral, Dot. No claim that all have free API or CLI access.
- OpenCode local pilot: prior quality restriction applies; no automatic assignment or tool execution by local model. Qwen Code retired legacy free OAuth is not re-enabled.
- Raw quota probe output and credentials never go into GitHub or MCP. Manual attestations are not live provider responses. Before any inference, independently verify quotas across shared windows and disabled overage. Unknown quotas, cost and region block inference; automated inference is intentionally absent.
- Context Mode: maximum 24,000 UTF-8 bytes per metadata packet, zero source bytes, no conversations. Actual Context Mode MCP is NOT_RUN here. No claimed token savings.

## Validation and official specifications

`python3 -m unittest discover -s research/agent-lab/coordination -p 'test_*.py' -v` from repository root; existing public-only limited Actions workflow automatically runs the tests. No network model test or credential required. Test launches a real stdio child through generated config (not the vendor CLI). 

- https://modelcontextprotocol.io/specification/2025-11-25/basic/transports
- https://modelcontextprotocol.io/specification/2025-11-25/basic/lifecycle
- https://docs.github.com/en/copilot/how-tos/copilot-cli/customize-copilot/add-mcp-servers
- https://docs.github.com/en/copilot/reference/copilot-cli-reference/cli-command-reference
- https://geminicli.com/docs/tools/mcp-server/
- https://qwenlm.github.io/qwen-code-docs/en/developers/tools/mcp-server/
- https://opencode.ai/docs/mcp-servers/
- https://antigravity.google/docs
