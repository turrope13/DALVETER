# DALVETER: zero-budget online Qwen acceptance (28 Dec 2026)

Scope: product-side acceptance guidance, not deployment or a claim that a public service is running. No endpoint, credentials, personal records or model weights included.

## Confirmed Tuna plan facts (official sources inspected 28 Dec 2026)

- [Pricing](https://tuna.am/pricing/): free plan is intended for small personal projects; one concurrent HTTP tunnel and one assigned persistent subdomain. Advertised tunnel time/traffic/speed are unlimited, but this is not a capacity or availability guarantee. Own domain/name, TCP and advanced traffic policy are paid.
- [HTTP documentation](https://tuna.am/docs/tunnels/http/): the assigned free subdomain is persistent for the account and explicitly selected for reuse; it is not a custom-domain SLA. First browser visit warning may occur; API clients are described as unaffected.
- [Restrictions](https://tuna.am/docs/restrictions/): per address/edge average 100 requests/s, burst 700, then 429 and Retry-After 1. 250 concurrent HTTP/2 streams are not the number of simultaneous model requests. Inactive data timeout 3h; no model throughput guarantee. No external load test without written consent.
- [Terms](https://tuna.am/en/tos/), especially §§7.3–7.6,17,18.4,19.7,22.7: third-party use within plan permitted, paid access/resale requires prior written approval; free plan as-is, no uptime guarantee, can change/discontinue; fair-use and inactivity limits; not intended for critical life/health reliance.
- [Acceptable use](https://tuna.am/en/aup/), §§3.4,4.1: own apps permitted; no excessive load, restriction bypass or third-party proxy.
- [Security](https://tuna.am/docs/security/): HTTP TLS terminates at the provider; HTTP traffic content may be seen in transit there. End-to-end TCP option is paid. Inspector behavior and retention must be assessed before use.

## Decision

Use an opt-in bounded application gateway for public R59 identifiers only, never raw personal questions, history, location, diary, private records, credential material or admin interfaces. Ollama must remain loopback-only. Do not treat free assigned address as availability, identity or auth proof. Cloud consent and one-shot per-query authorization must be observed before any external operation, with sticky revocation and no stale persistence. Public source ID and catalog revision only; render local sources and editorial status. Model match does not establish a fact.

Graceful offline fallback is mandatory: if the PC/tunnel/model/authorization is unavailable or the queue is full, return the existing local R59 answer with clear status. Do not advertise unlimited public access. Home hardware, RAM, CPU/GPU, ISP, uptime, electricity and rate-limited queue are distinct from the tunnel plan.

## Before any generally available rollout

1. Confirm account's assigned persistent address and inspect official terms; no embedded shared secrets.
2. Enforce typed request schema, bounded payload, revocable short-lived device-bound permit and replay/capacity limits, no raw private content.
3. Prove consent revocation before send and after result, safe offline fallback, no private reads/egress, stable source/revision, actual Android build and Keystore.
4. Measure sustainable bounded local synthetic host capacity, worst-case queue latency, thermal/memory headroom and restart. Do not load test public Tuna without consent.
5. Verify independent mobile network and physical Android when available, including disabled consent, offline, timeout, rate limit, wrong signature and restart.
6. Maintain zero paid service budget; electricity and ISP are existing operating costs, not free guaranteed compute.

Actual state: narrow Qwen taxonomy matching has independent local 300/300 exact evidence (private authorized runner 52233402492), not free dialogue or whole-article verification. Gate/codec acceptance in Petro is separate; real public launch and Android integration are not yet accepted. This guidance does not authorize or change any live endpoint.
