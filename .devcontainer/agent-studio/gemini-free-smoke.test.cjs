'use strict';
const { MODEL, URL, eligible, smoke } = require('./gemini-free-smoke.cjs');

async function runTests(assert) {
  let count = 0;
  const now = Date.parse('2026-12-17T18:00:00Z');
  const approval = { checkedAt: new Date(now).toISOString(), tier: 'Free',
    cloudBillingLinked: false, supportedRegion: true, quotaAvailable: true, model: MODEL };
  const key = 'test_not_a_real_key_1234567890';
  let calls = 0;
  const good = { status: 200, ok: true, json: async () => ({
    candidates: [{ finishReason: 'STOP', content: { parts: [{text: 'DALVETER_OK'}] } }]
  }) };
  const request = async (url, init) => {
    assert.equal(url, URL); assert.equal(init.redirect, 'error');
    assert.equal(init.method, 'POST'); assert.equal(init.headers['x-goog-api-key'], key);
    assert.equal(url.includes(key), false);
    const body = JSON.parse(init.body);
    assert.equal(body.generationConfig.thinkingConfig.thinkingLevel, 'minimal');
    assert.equal(Object.hasOwn(body, 'tools'), false);
    assert.equal(body.contents.length, 1);
    assert.equal(body.contents[0].parts[0].text.includes('fun status()'), true);
    calls++; return good;
  };
  const invoke = async patch => smoke({ approval, now, key, request, ...patch });
  for (const invalid of [undefined, {tier:'Paid'}, {cloudBillingLinked:true},
    {cloudBillingLinked:'false'}, {supportedRegion:false}, {quotaAvailable:false}, {model:'gemini-4-carbon'},
    {checkedAt:new Date(now - 900001).toISOString()},
    {checkedAt:new Date(now + 1).toISOString()}, {checkedAt:'unknown'}]) {
    const invalidApproval = invalid && {...approval, ...invalid};
    assert.equal(eligible(invalidApproval, now), false);
    assert.match(await invoke({ approval: invalidApproval }), /^BLOCKED:/); count++;
  }
  assert.match(await invoke({ key: undefined }), /^BLOCKED:/); count++;
  assert.equal(calls, 0);
  assert.match(await invoke({}), /^PASS:/);
  assert.equal(calls, 1); count++;
  for (const status of [401,403,429]) {
    let attempts=0;
    assert.equal(await invoke({ request: async () => { attempts++; return { status }; } }),
      'BLOCKED: HTTP '+status);
    assert.equal(attempts,1); count++;
  }
  assert.equal(await invoke({ request: async () => { throw Error(key); } }), 'FAIL: transport or response'); count++;
  assert.match(await invoke({ request: async () => ({...good,json:async()=>({})}) }), /^FAIL:/); count++;
  return count;
}

module.exports = runTests;
if (require.main === module) {
  const assert = require('node:assert/strict');
  const profile = require('./gemini-opencode-v2.example.json');
  const acp = Object.values(require('./gemini-studio-acp.example.json').agent_servers)[0];
  assert.deepEqual(Object.keys(profile.providers), ['google']);
  assert.equal(profile.model, 'google/' + MODEL);
  assert.equal(profile.providers.google.settings.baseURL, new (require('node:url').URL)(URL).origin + '/v1beta');
  assert.equal(profile.providers.google.settings.apiKey, '{env:DALVETER_GEMINI_FREE_KEY}');
  assert.deepEqual(profile.policies.filter(p => p.action === 'provider.use'),
    [{action:'provider.use',resource:'*',effect:'deny'}]);
  assert.equal(profile.mcp['gemini-docs'].disabled, true);
  assert.equal(profile.mcp['gemini-docs'].oauth, false);
  assert.deepEqual(acp.args, ['acp']);
  assert.equal(acp.use_custom_mcp, false);
  assert.equal(acp.use_idea_mcp, false);
  console.log('OpenCode/MCP and Studio ACP example invariants PASS');
  runTests(assert).then(n => console.log(n+' Gemini mock/gate cases PASS'),
    err => { console.error(err); process.exitCode = 1; });
}
