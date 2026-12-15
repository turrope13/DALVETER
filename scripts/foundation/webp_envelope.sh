#!/system/bin/sh
# Verify one packaged WebP RIFF envelope, not compressed image decoding.
set -eu
[ "$#" -eq 1 ] || exit 2
f=$1
[ -f "$f" ] && [ ! -L "$f" ] || { echo "NOT_REGULAR $f" >&2; exit 1; }
size=$(wc -c < "$f")
[ "$size" -ge 20 ] && [ "$size" -le 500000 ] || { echo "SIZE_POLICY $f" >&2; exit 1; }
bytes=$(od -An -v -tu1 -N20 "$f") || exit 1
printf '%s\n' "$bytes" | awk -v size="$size" '
{for(i=1;i<=NF;i++) b[++n]=$i}
END{
 if(n!=20 || b[1]!=82 || b[2]!=73 || b[3]!=70 || b[4]!=70 || b[9]!=87 || b[10]!=69 || b[11]!=66 || b[12]!=80) exit 1
 riff=b[5]+256*b[6]+65536*b[7]+16777216*b[8]
 if(riff+8!=size || riff%2!=0)exit 1
 if(b[13]!=86 || b[14]!=80 || b[15]!=56 || (b[16]!=32 && b[16]!=76 && b[16]!=88))exit 1
 chunk=b[17]+256*b[18]+65536*b[19]+16777216*b[20]
 if(chunk==0 || 20+chunk+(chunk%2)>size)exit 1
 if(b[16]==88 && chunk!=10)exit 1
}' || { echo "INVALID_RIFF_ENVELOPE $f" >&2; exit 1; }
echo "PASS $size"
