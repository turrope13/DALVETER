#!/system/bin/sh
# N-way read-only file/hash planner. Base and >=2 complete same-ancestor manifests.
# 0 no detected conflict, 2 invalid input, 3 conflict. Never applies a plan.
set -eu
[ "$#" -ge 3 ] && [ "$#" -le 33 ] || { echo "usage: $0 base.sha256 branch1.sha256 branch2.sha256 [branch3...]" >&2; exit 2; }
export LC_ALL=C
HERE=$(CDPATH='' cd -- "$(dirname -- "$0")" && pwd)
TMP=$(mktemp -d "${TMPDIR:-$HERE}/dv-multi.XXXXXX")
trap 'rm -rf -- "$TMP"' EXIT
trap 'exit 2' HUP INT TERM
base=$1; shift
validate(){
 sh "$HERE/manifest_merge_plan.sh" "$1" "$1" "$1" >/dev/null || exit 2
}
validate "$base"
awk '{print "0\t" substr($0,69) "\t" substr($0,1,64)}' "$base" > "$TMP/input"
i=0
for f do
 i=$((i+1))
 validate "$f"
 awk -v i="$i" '{print i "\t" substr($0,69) "\t" substr($0,1,64)}' "$f" >> "$TMP/input"
done
status=0
awk -F '\t' -v branches="$i" '
BEGIN{OFS="\t"}
{paths[$2]=1; h[$1 SUBSEP $2]=$3}
function get(i,p){return ((i SUBSEP p) in h)?h[i SUBSEP p]:"-"}
END{
 for(p in paths){
  b=get(0,p); selected=b; n=0; conflict=0; changed=""
  for(i=1;i<=branches;i++){
   v=get(i,p)
   if(v==b)continue
   changed=(n==0?i:changed "," i);n++
   if(n==1)selected=v
   else if(selected!=v)conflict=1
  }
  if(conflict){s="CONFLICT";selected="?";bad=1}
  else if(n==0)s="UNCHANGED"
  else if(n==1)s="ONE_CHANGE"
  else s="SAME_CHANGE"
  print p,s,b,selected,(n?changed:"-")
  if(selected!="-" && selected!="?"){
   low=tolower(p)
   if((low in files) && files[low]!=p){print "MERGED_CASE_CONFLICT " p " / " files[low] > "/dev/stderr";bad=1}
   files[low]=p
   len=split(p,a,"/")
   for(j=1;j<len;j++){
    prefix=(j==1?a[j]:prefix "/" a[j]); k=tolower(prefix)
    if((k in dirs) && dirs[k]!=prefix){print "MERGED_DIRECTORY_CASE_CONFLICT " prefix " / " dirs[k] > "/dev/stderr";bad=1}
    dirs[k]=prefix
   }
  }
 }
 for(k in files)if(k in dirs){print "MERGED_FILE_DIRECTORY_CONFLICT " files[k] > "/dev/stderr";bad=1}
 if(bad)exit 3
}' "$TMP/input" > "$TMP/output" || status=$?
[ "$status" -eq 0 ] || [ "$status" -eq 3 ] || exit 2
printf 'path\tstatus\tbase\tproposed\tchanged_branches\n'
sort "$TMP/output"
exit "$status"
