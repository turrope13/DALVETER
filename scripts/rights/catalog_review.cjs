/* Offline bridge from the CURRENT catalog to the verified RIGHTS 013 batch tool. */
'use strict';
const fs = require('node:fs');
const path = require('node:path');
const { buildPlan } = require('./commons_batch.cjs');
function buildQueue(credits, history) {
  if (!credits || typeof credits !== 'object' || Array.isArray(credits) || !Array.isArray(history)) throw Error('Invalid catalog or history');
  const prior = new Map();
  for (const r of history) {
    if (!r || typeof r.asset !== 'string' || prior.has(r.asset)) throw Error('Invalid or duplicate historical asset');
    prior.set(r.asset, r);
  }
  const records = [], seen = new Set();
  for (const [article, cover] of Object.entries(credits)) {
    if (!cover || typeof cover !== 'object' || (cover.gallery !== undefined && !Array.isArray(cover.gallery))) throw Error('Invalid photo record');
    for (const photo of [cover, ...(cover.gallery || [])]) {
      if (!photo || typeof photo !== 'object') throw Error('Invalid photo');
      const {assetPath, sha256, sourceUrl, originalUrl, author, license} = photo;
      if (typeof sha256 !== 'string' || !/^[a-f0-9]{64}$/.test(sha256) || assetPath !== `knowledge/photos/${sha256}.webp` || seen.has(assetPath)) throw Error('Invalid or duplicate asset');
      if (![sourceUrl, originalUrl, author, license].every(v => typeof v === 'string' && v.trim())) throw Error('Incomplete photo metadata');
      const source = new URL(sourceUrl);
      if (source.origin !== 'https://commons.wikimedia.org' || source.username || source.password) throw Error('Invalid Commons source');
      seen.add(assetPath);
      const old = prior.get(assetPath);
      records.push({ id: assetPath, articleId: article, assetPath, sha256, sourceUrl, originalUrl, declaredAuthor: author, declaredLicense: license, status: 'pending', historicalMetadata: old ? {review:old.review, sourceMatches:old.source===sourceUrl, licenseMatches:old.declaredLicense===license, evidenceSha256:old.evidenceSha256 || null} : null });
    }
  }
  if (!records.length) throw Error('Empty photo catalog');
  return { scope: 'Current declared photo metadata; pending independent rights review; no clearance', records };
}
function planCatalog(credits, history) {
  const queue = buildQueue(credits, history);
  const plan = buildPlan(queue);
  const planned = plan.batches.flatMap(b => b.items.flatMap(i => i.records.map(r => r.id)));
  const all = [...planned, ...plan.rejected.map(r => r.id)];
  if (all.length !== queue.records.length || new Set(all).size !== all.length || queue.records.some(r => !all.includes(r.id))) throw Error('Incomplete plan');
  return {queue, plan, counts: {records:queue.records.length, planned:planned.length, rejected:plan.rejected.length, batches:plan.batches.length}};
}
module.exports = {buildQueue, planCatalog};
if (require.main === module) {
  try {
    const [output] = process.argv.slice(2);
    if (!output || process.argv.length !== 3) throw Error('Usage: node catalog_review.cjs NEW_OUTPUT_DIRECTORY');
    const root = path.resolve(__dirname, '../../..');
    const read = p => JSON.parse(fs.readFileSync(path.join(root,p),'utf8'));
    const result = planCatalog(read('APPLICATION/app/src/main/assets/knowledge/photo-credits.json'),read('LICENSES/commons_review.json'));
    // Refuse to overwrite an existing audit; no edits to source credits.
    fs.mkdirSync(output);
    fs.writeFileSync(path.join(output,'queue.json'),JSON.stringify(result.queue,null,2)+'\n',{flag:'wx'});
    fs.writeFileSync(path.join(output,'plan.json'),JSON.stringify(result.plan,null,2)+'\n',{flag:'wx'});
    console.log(JSON.stringify(result.counts));
  } catch(e) {console.error(e.message); process.exitCode=2;}
}
