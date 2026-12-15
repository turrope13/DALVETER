#!/system/bin/sh
# Checks declared catalog coverage only; does not approve redistribution.
set -eu
[ "$#" -eq 2 ] || { echo "usage: $0 catalog.tsv registry.tsv" >&2; exit 2; }
[ -s "$1" ] && [ -s "$2" ] || { echo "missing or empty input" >&2; exit 2; }
awk -F '\t' '
BEGIN {OFS="\t"}
function err(s){print "ERROR: " s > "/dev/stderr"; bad=1}
FNR==1 {
 if (NR==1) {
   if ($0!="type\talias\tcoordinate\tversion\tstatus") err("catalog header")
 } else {
   if ($0!="alias\tcoordinate\tversion\tlicense\tevidence_status\tsource") err("registry header")
 }
 next
}
NR==FNR {
 if(NF!=5 || $2=="" || $3=="" || $4==""){err("invalid catalog row " FNR);next}
 if($2 in coord){err("duplicate catalog alias " $2);next}
 coord[$2]=$3; ver[$2]=$4; total++; next
}
{
 if(NF!=6 || $1=="" || $2=="" || $3=="" || $4=="" || $5=="" || $6==""){err("invalid registry row " FNR);next}
 a=$1
 if(seen[a]++){err("duplicate registry alias " a);next}
 if(!(a in coord)){err("unexpected registry alias " a);next}
 if($2!=coord[a] || $3!=ver[a]){err("stale coordinate/version " a);next}
 if($5=="POM_METADATA"){
   if($4=="UNKNOWN" || $3=="-" || $6 !~ /^https:\/\//){err("missing metadata evidence " a);next}
 }else if($5=="PENDING"){
   if($4!="UNKNOWN"){err("pending row claims a license " a);next}
 }else{err("invalid evidence status " a);next}
 count[$5]++
}
END {
 for(a in coord) if(!(a in seen))err("missing registry alias " a)
 if(total==0)err("empty catalog")
 print "declared_aliases",total+0
 print "pom_metadata",count["POM_METADATA"]+0
 print "pending",count["PENDING"]+0
 print "redistribution_approved",0
 if(bad) exit 1
 print "coverage","PASS"
}' "$1" "$2"
