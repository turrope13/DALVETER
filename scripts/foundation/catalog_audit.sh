#!/system/bin/sh
# Strict subset of DALVETER's single-line TOML catalog. Reject unsupported syntax.
# Does not resolve Gradle versions; do not use as a complete TOML parser.
set -eu
[ "$#" -eq 1 ] && [ -s "$1" ] || { echo "usage: $0 nonempty-catalog.toml" >&2; exit 2; }
awk '
BEGIN{OFS="\t"; print "type","alias","coordinate","version","status"}
function err(s){print "ERROR line " NR ": " s > "/dev/stderr"; bad=1}
function trim(s){sub(/^[ \t]+/,"",s);sub(/[ \t]+$/,"",s);return s}
function plain(s){return s ~ /^"[^"\\]*"$/}
function unquote(s){return substr(s,2,length(s)-2)}
function fixed(v){return v ~ /^[A-Za-z0-9][A-Za-z0-9._-]*$/ && tolower(v) !~ /^latest([.]|$)/ && toupper(v) !~ /-SNAPSHOT$/}
function normalized(s){gsub(/[-_]/,".",s);return s}
{
 line=trim($0)
 if(line=="" || line ~ /^#/) next
 if(line ~ /^\[/){
   if(line=="[versions]") section="versions"
   else if(line=="[libraries]") section="libraries"
   else if(line=="[plugins]") section="plugins"
   else {err("unsupported section");section="";next}
   if(sectionSeen[section]++) err("duplicate section")
   next
 }
 if(section==""){err("missing section");next}
 eq=index(line,"=")
 if(eq==0){err("missing equals");next}
 alias=trim(substr(line,1,eq-1)); rhs=trim(substr(line,eq+1))
 if(alias !~ /^[A-Za-z][A-Za-z0-9_-]*$/){err("unsupported alias");next}
 key=section SUBSEP normalized(alias)
 if(aliasSeen[key]++){err("duplicate normalized alias");next}
 if(section=="versions"){
   if(!plain(rhs) || !fixed(unquote(rhs))){err("unsupported or changing version");next}
   versions[alias]=unquote(rhs);next
 }
 if(rhs !~ /^\{[^{}]+\}$/){err("unsupported inline table");next}
 for(k in fields) delete fields[k]
 n=split(substr(rhs,2,length(rhs)-2),tokens,",")
 valid=1
 for(i=1;i<=n;i++){
   token=trim(tokens[i]);eq=index(token,"=")
   if(eq==0){err("invalid inline field");valid=0;continue}
   k=trim(substr(token,1,eq-1));v=trim(substr(token,eq+1))
   coordKey=(section=="libraries"?"module":"id")
   if(k!=coordKey && k!="version" && k!="version.ref"){err("unknown inline field " k);valid=0;continue}
   if(k in fields){err("duplicate inline field " k);valid=0;continue}
   if(!plain(v) || unquote(v)==""){err("invalid inline value");valid=0;continue}
   fields[k]=unquote(v)
 }
 if(!valid)next
 coord=fields[coordKey]
 if(section=="libraries" && coord !~ /^[A-Za-z0-9_.-]+:[A-Za-z0-9_.-]+$/){err("invalid module");next}
 if(section=="plugins" && coord !~ /^[A-Za-z0-9][A-Za-z0-9_.-]*$/){err("invalid plugin id");next}
 if(("version" in fields) && ("version.ref" in fields)){err("two version declarations");next}
 if("version.ref" in fields){
   ref=fields["version.ref"]
   if(!(ref in versions)){err("unknown or forward version ref");next}
   version=versions[ref]
 }else version=fields["version"]
 if(version==""){
   if(section=="plugins"){err("unversioned plugin");next}
   version="-";status="UNRESOLVED_CONSTRAINT"
 }else{
   if(!fixed(version)){err("unsupported or changing version");next}
   status="DECLARED_PIN"
 }
 print section,alias,coord,version,status
 total++
}
END{if(total==0)err("no dependency declarations");if(bad)exit 1}
' "$1"
