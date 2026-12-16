# Context Mode — verified setup reference

Upstream: https://github.com/mksglu/context-mode/tree/09b0c66492674f670892beef0a42a48c5300d0a6
Inspected package.json: context-mode 2.2.20, Node >=24.15.0.
License: [Elastic-2.0](license-evidence/mksglu__context-mode.txt).
Upstream README recommends OpenCode 2: `opencode plugin add context-mode`; for 1.19: `opencode plugin context-mode --global`. Verify agent and Node versions before executing. These commands may retrieve newer releases; audit the exact package version and integrity before installation.
Check using `opencode mcp list --standalone` (2) or `opencode mcp list --pure` (1.19), then /ctx-doctor inside the agent. Use a disposable runner and isolate configuration from user credentials. Do not run an agent with paid model access, automatic billing, or unrestricted repo writes. No evidence of installation or token savings yet.
