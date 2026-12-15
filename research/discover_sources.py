#!/usr/bin/env python3
"""Read-only discovery of candidate upstream tools; never downloads or executes their code."""
import json
import os
from pathlib import Path
from urllib.parse import urlencode
from urllib.request import Request,urlopen

QUERIES={
    "offline navigation":"android offline navigation language:Kotlin stars:>50 archived:false",
    "outdoor sensors":"android compass sensor language:Kotlin stars:>20 archived:false",
    "weather":"android weather offline language:Kotlin stars:>50 archived:false",
    "android quality":"android kotlin static analysis stars:>50 archived:false",
}
def collect():
    existing={x["repository"].lower() for x in json.loads(Path("research/SOURCE_REGISTRY.json").read_text())}
    found={}
    for category,query in QUERIES.items():
        url="https://api.github.com/search/repositories?"+urlencode({"q":query,"sort":"stars","order":"desc","per_page":8})
        headers={"Accept":"application/vnd.github+json","User-Agent":"DALVETER-source-discovery","X-GitHub-Api-Version":"2022-11-28"}
        token=os.environ.get("GH_TOKEN")
        if token:
            headers["Authorization"]="Bearer "+token
        with urlopen(Request(url,headers=headers),timeout=20) as response:
            payload=json.loads(response.read(2_000_000))
        if payload.get("incomplete_results"):
            print("WARNING: incomplete search results for "+category)
        for item in payload["items"]:
            name=item["full_name"]
            if name.lower() in existing or name.lower() in found or item.get("archived") or item.get("private"):
                continue
            found[name.lower()]={"repository":name,"category":category,"url":item["html_url"],
                "license_hint":(item.get("license") or {}).get("spdx_id"),"stars":item["stargazers_count"],
                "updated_at":item["updated_at"],"status":"candidate_unverified"}
    print(json.dumps({"scope":"public metadata only; license hints are not clearance","candidates":list(found.values())},ensure_ascii=False,indent=2))
if __name__=="__main__":
    collect()
