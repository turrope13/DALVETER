function fileTitle(url){
 if(typeof url!=="string")throw Error("missing original URL");
 const m=/^https:\/\/upload\.wikimedia\.org\/wikipedia\/commons\/([a-f0-9])\/([a-f0-9]{2})\/([^/?#]+)$/.exec(url);
 if(!m||m[2][0]!==m[1])throw Error("unsupported source path");
 const name=decodeURIComponent(m[3]).replace(/_/g," ").normalize("NFC");
 if(!name.trim()||name.length>255||/[\x00-\x1f\x7f/\\|#?]/.test(name)||!/\.(?:jpe?g|png|webp|tiff?)$/i.test(name))throw Error("unsafe title");
 return "File:"+name;
}

function buildPlan(queue,batchSize=10){
 if(!Number.isInteger(batchSize)||batchSize<1||batchSize>20)throw Error("invalid batch size");
 if(!Array.isArray(queue.records))throw Error("missing records");
 const seen=new Set(), titles=new Map(), rejected=[];
 for(const r of queue.records){
   if(typeof r.id!=="string"||!r.id||seen.has(r.id))throw Error("duplicate or invalid ID");
   seen.add(r.id);
   if(!["pending","partial_source","unavailable","hold_disputed","attribution_review"].includes(r.status))continue;
   try{const title=fileTitle(r.originalUrl);if(!titles.has(title))titles.set(title,[]);titles.get(title).push({id:r.id,declaredAuthor:r.declaredAuthor,declaredLicense:r.declaredLicense});}catch(e){rejected.push({id:r.id,reason:e.message});}
 }
 const items=[...titles.entries()].map(([title,records])=>({title,records}));
 const batches=[];
 for(let i=0;i<items.length;i+=batchSize){
   const rows=items.slice(i,i+batchSize);
   const query={action:"query",format:"json",formatversion:"2",prop:"imageinfo",iiprop:"extmetadata|sha1|url|timestamp",iiextmetadatafilter:"Artist|LicenseShortName|LicenseUrl|Attribution|Restrictions",titles:rows.map(x=>x.title).join("|")};
   batches.push({id:"batch-"+String(batches.length+1).padStart(3,"0"),url:"https://commons.wikimedia.org/w/api.php?"+Object.entries(query).map(([k,v])=>encodeURIComponent(k)+"="+encodeURIComponent(v)).join("&"),items:rows});
 }
 return {scope:"offline plan; no request sent; meaningful user agent/contact and serial rate limits required",batches,rejected};
}

function inspectResponse(batch,response){
 if(!response||response.error||response.continue||response.warnings||!Array.isArray(response.query?.pages))throw Error("invalid, warned or incomplete API response");
 const canonical=s=>typeof s==="string"?s.replace(/_/g," ").normalize("NFC"):null;
 const pages=new Map();
 for(const p of response.query.pages){const key=canonical(p.title);if(!key||pages.has(key))throw Error("duplicate or invalid response title");pages.set(key,p);}
 const aliases=new Map();for(const n of (response.query.normalized||[])){const from=canonical(n.from),to=canonical(n.to);if(!from||!to||aliases.has(from))throw Error("invalid normalization");aliases.set(from,to);}
 const get=(m,key)=>typeof m?.[key]?.value==="string"?m[key].value.slice(0,4096):null;
 return batch.items.flatMap(item=>{
 const key=canonical(item.title);const page=pages.get(aliases.get(key)||key);
 const image=page&&!page.missing&&!page.invalid&&Array.isArray(page.imageinfo)&&page.imageinfo.length===1?page.imageinfo[0]:null;
 const meta=image?.extmetadata;
 const artist=get(meta,"Artist"),license=get(meta,"LicenseShortName"),url=get(meta,"LicenseUrl"),attribution=get(meta,"Attribution"),restrictions=get(meta,"Restrictions");
 return item.records.map(r=>({id:r.id,title:item.title,status:!image?"missing_or_unresolved":!artist||!license||!url?"metadata_incomplete":"manual_review_required",declaredAuthor:r.declaredAuthor,declaredLicense:r.declaredLicense,observed:{artistRaw:artist,licenseRaw:license,licenseUrlRaw:url,attributionRaw:attribution,restrictionsRaw:restrictions,sha1:typeof image?.sha1==="string"?image.sha1:null,timestamp:typeof image?.timestamp==="string"?image.timestamp:null},note:"Untrusted API metadata; do not render HTML or automatically approve, download images or modify credits."}));
 });
}

if(typeof module!=="undefined"){module.exports={fileTitle,buildPlan,inspectResponse};if(require.main===module){const fs=require("node:fs");try{const [mode,a,b]=process.argv.slice(2);const read=p=>JSON.parse(fs.readFileSync(p,"utf8"));let out;if(mode==="plan"&&a&&!b)out=buildPlan(read(a));else if(mode==="inspect"&&a&&b)out=inspectResponse(read(a),read(b));else throw Error("Usage: node commons_batch.cjs plan queue.json | inspect batch.json response.json");console.log(JSON.stringify(out,null,2));}catch(e){console.error(e.message);process.exitCode=2;}}}
