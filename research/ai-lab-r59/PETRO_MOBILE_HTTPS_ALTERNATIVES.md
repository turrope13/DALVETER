# DALVETER: mobile HTTPS alternatives after Tuna timeout (28 Dec 2026)

Read-only research; no provider account creation, endpoint queries, packages, port exposure or deployments.

## Observed state
The ordinary lab's same-PC temporary fixed health probe returned HTTP 200; an independent user's 4G browser returned ERR_TIMED_OUT before a response. PC repeats remained HTTP 200. This does not identify DNS, TLS, ISP, regional routing, provider policy or application cause. An alternate LocalTunnel probe returned HTTP 511/interstitial; not accepted. No permanent public service, broad phone acceptance or all-user availability.

## Candidates, all costs and limits must be confirmed before activation

| Candidate | Official evidence | Decision |
|---|---|---|
| CloudPub | [Client source](https://github.com/ermak-dev/cloudpub) Apache-2.0; [plans](https://cloudpub.ru/plans/) free 250 GB/month, assigned persistent HTTPS subdomain; [auth](https://cloudpub.ru/docs/auth); [EULA](https://cloudpub.ru/eula/) | Best candidate to investigate in Russia. Registration advertises automatic 30-day PRO; do not activate trial. Verify immediate Free availability, public API and Free auth, official Windows artifact hash/signature and no interstitial first. No mobile reachability proof. |
| Пробросс | [Official](https://probross.ru/) 0 ₽, one HTTPS tunnel with permanent subdomain, 5 GB/month, no card, personal projects | Secondary candidate; open source/verified Windows release not established; no installation yet. |
| LocalTunnel | [Project](https://github.com/localtunnel/localtunnel), [issue 405](https://github.com/localtunnel/localtunnel/issues/405), [issue 598](https://github.com/localtunnel/localtunnel/issues/598) | Actual 511 interstitial; not accepted. Do not circumvent anti-abuse controls. |
| Cloudflare Quick Tunnel | [Official](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/) random URL, limited in-flight requests, no production guarantee; named tunnel needs domain | Not permanent zero-cost option without existing infrastructure. Historical [Russia access report](https://blog.cloudflare.com/russian-internet-users-are-unable-to-access-the-open-internet/) is not diagnosis of actual 4G. |
| Tailscale Funnel | [Official](https://tailscale.com/docs/features/tailscale-funnel), [Personal plan](https://tailscale.com/pricing?plan=personal) persistent ts.net address, host overlay, noncommercial plan, throughput limits | No visitor client needed but does not fit user's no-VPN preference; no regional acceptance. |
| ngrok | [Free limits](https://ngrok.com/docs/pricing-limits/free-plan-limits), [regional restrictions](https://ngrok.com/docs/errors/err_ngrok_9040) dev domain, traffic and request limits/warning | No proven Russia reachability, not first choice. |
| frp | [Source](https://github.com/fatedier/frp) Apache-2.0 | Requires own public server/IP; free software does not supply free hosting. |
| fxTunnel | [Pricing](https://fxtun.ru/pricing), [Windows project](https://github.com/mephistofox/fxtun.dev) | Free subdomain not reserved; Windows release unsigned per review, not recommended. |

## Next acceptance
1. Compare one authorized fixed, non-sensitive health response on normal Wi-Fi and mobile 4G; identify DNS/TLS/HTTP/timeout stage without exposing IPs, tokens, private data or backend.
2. Investigate CloudPub only if free plan can be selected without a trial, exact official Windows bytes/source are verified and user authorizes the closed health-only gateway. No unauthenticated Ollama exposure.
3. No public load testing without provider consent; measure local synthetic host capacity separately.
4. App must retain strict global and per-query consent, revocable authorization, no raw private prompt/history, local R59 source/partial status and truthful offline fallback. Stable free mobile access cannot be promised until tested from independent networks and Android.
