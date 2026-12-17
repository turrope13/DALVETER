'use strict';

const MODEL = 'gemini-3.1-flash-lite';
const URL = 'https://generativelanguage.googleapis.com/v1beta/models/' + MODEL + ':generateContent';
const EXPECTED = 'DALVETER_OK';
const MAX_AGE_MS = 15 * 60 * 1000;

function eligible(approval, now) {
  if (!approval || typeof approval !== 'object') return false;
  const checkedAt = Date.parse(approval.checkedAt);
  const age = now - checkedAt;
  return Number.isFinite(age) && age >= 0 && age <= MAX_AGE_MS &&
    approval.tier === 'Free' && approval.cloudBillingLinked === false &&
    approval.supportedRegion === true && approval.quotaAvailable === true && approval.model === MODEL;
}

// Deliberately only supports a fixed, synthetic prompt and one non-retrying request.
async function smoke({ approval, now, key, request }) {
  if (!eligible(approval, now)) return 'BLOCKED: free project / no billing / region not verified';
  if (typeof key !== 'string' || !/^[A-Za-z0-9_-]{25,160}$/.test(key)) {
    return 'BLOCKED: no valid key supplied';
  }
  try {
    const response = await request(URL, {
      method: 'POST',
      headers: { 'content-type': 'application/json', 'x-goog-api-key': key },
      body: JSON.stringify({
        contents: [{ parts: [{ text: "For this synthetic Kotlin expression, fun status() = \"DALVETER_OK\", reply with only the string returned by status(), without quotation marks." }] }],
        generationConfig: { candidateCount: 1, maxOutputTokens: 128, temperature: 0,
          thinkingConfig: { thinkingLevel: 'minimal' } }
      }),
      redirect: 'error'
    });
    if ([401, 403, 429].includes(response.status)) return 'BLOCKED: HTTP ' + response.status;
    if (!response.ok) return 'FAIL: provider request';
    const data = await response.json();
    const candidate = data?.candidates?.[0];
    const parts = candidate?.content?.parts?.filter?.(part => part?.thought !== true);
    const match = candidate?.finishReason === 'STOP' && Array.isArray(parts) &&
      parts.length === 1 &&
      typeof parts[0]?.text === 'string' && parts[0].text.trim() === EXPECTED;
    return match ? 'PASS: Google Gemini answered the synthetic Kotlin task' : 'FAIL: unexpected model response';
  } catch {
    return 'FAIL: transport or response';
  }
}

module.exports = { MODEL, URL, eligible, smoke };

if (require.main === module) {
  const fs = require('node:fs');
  const path = process.argv[2];
  if (!path || process.argv.length !== 3) {
    console.log('BLOCKED: provide a local approval JSON file');
    process.exitCode = 2;
  } else {
    let approval;
    try {
      const info = fs.lstatSync(path);
      if (!info.isFile() || info.size > 4096 || (info.mode & 0o077) !== 0 ||
          (process.getuid && info.uid !== process.getuid())) throw Error();
      approval = JSON.parse(fs.readFileSync(path, 'utf8'));
    } catch { /* refusal is handled before any request */ }
    smoke({ approval, now: Date.now(), key: process.env.DALVETER_GEMINI_FREE_KEY,
      request: (url, init) => fetch(url, { ...init, signal: AbortSignal.timeout(20000) })
    }).then(status => {
      console.log(status);
      process.exitCode = status.startsWith('PASS:') ? 0 : status.startsWith('BLOCKED:') ? 2 : 1;
    });
  }
}
