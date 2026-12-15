#!/system/bin/sh
# Read-only three-way manifest planner. All inputs are complete SHA256 manifests.
# Exit 0: no manifest conflict; 3: conflict; 2: invalid input. No merge performed.
set -eu
[ "$#" -eq 3 ] || { echo "usage: $0 base.sha256 left.sha256 right.sha256" >&2; exit 2; }
export LC_ALL=C
TMP=$(mktemp -d "${TMPDIR:-$(dirname "$0")}/dv-plan.XXXXXX")
trap 'rm -rf -- "$TMP"' EXIT
trap 'exit 2' HUP INT TERM
normalize(){
 [ -f "$2" ] && [ -s "$2" ] || return 2
 awk -v label="$1" '
 function err(m){print label " row " NR ": " m > "/dev/stderr";bad=1}
 {
  h=substr($0,1,64);p=substr($0,69)
  if(length(h)!=64 || h !~ /^[0-9a-f]+$/ || substr($0,65,4)!="  ./" || length(p)>1024 || p !~ /^[A-Za-z0-9_.\/-]+$/){err("invalid record");next}
  n=split(p,a,"/"); good=1
  for(i=1;i<=n;i++){
   k=toupper(a[i]);sub(/[.].*$/,"",k)
   if(a[i]=="" || a[i]=="." || a[i]==".." || a[i] ~ /[.]$/ || length(a[i])>255 || k ~ /^(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])$/){good=0;break}
  }
  if(!good || n>32){err("unsafe path");next}
  low=tolower(p)
  if(seen[low]++){err("duplicate or case alias");next}
  for(i=1;i<n;i++){
   prefix=(i==1?a[i]:prefix "/" a[i]); k=tolower(prefix)
   if((k in dirs) && dirs[k]!=prefix){err("directory case alias")}
   dirs[k]=prefix
  }
  paths[low]=p
  print label "\t" p "\t" h
 }
 END{for(k in paths)if(k in dirs)err("file/directory conflict");if(NR==0 || bad)exit 2}' "$2"
}
normalize B "$1" > "$TMP/base" || exit 2
normalize L "$2" > "$TMP/left" || exit 2
normalize R "$3" > "$TMP/right" || exit 2
status=0
awk -F '\t' '
BEGIN{OFS="\t"}
{all[$2]=1; hash[$1 SUBSEP $2]=$3}
function get(t,p){return ((t SUBSEP p) in hash)?hash[t SUBSEP p]:"-"}
END{
 for(p in all){
  b=get("B",p);l=get("L",p);r=get("R",p)
  if(l==b && r==b){s="UNCHANGED";m=b}
  else if(l==r){s="SAME_CHANGE";m=l}
  else if(l==b){s="RIGHT_ONLY";m=r}
  else if(r==b){s="LEFT_ONLY";m=l}
  else{s="CONFLICT";m="?";bad=1}
  print p,s,b,l,r,m
  if(m!="-" && m!="?"){
   low=tolower(p)
   if((low in merged) && merged[low]!=p){print "MERGED_CASE_CONFLICT " p " / " merged[low] > "/dev/stderr";bad=1}
   merged[low]=p
   n=split(p,a,"/")
   for(i=1;i<n;i++){
    prefix=(i==1?a[i]:prefix "/" a[i]);k=tolower(prefix)
    if((k in dirs) && dirs[k]!=prefix){print "MERGED_DIRECTORY_CASE_CONFLICT " prefix " / " dirs[k] > "/dev/stderr";bad=1}
    dirs[k]=prefix
   }
  }
 }
 for(k in merged)if(k in dirs){print "MERGED_FILE_DIRECTORY_CONFLICT " merged[k] > "/dev/stderr";bad=1}
 if(bad)exit 3
}' "$TMP/base" "$TMP/left" "$TMP/right" > "$TMP/results" || status=$?
[ "$status" -eq 0 ] || [ "$status" -eq 3 ] || exit 2
printf 'path\tstatus\tbase\tleft\tright\tproposed\n'
sort "$TMP/results"
exit "$status"
