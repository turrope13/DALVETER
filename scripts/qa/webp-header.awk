# Input: first 30 bytes as unsigned decimal tokens from od.
# Variables: size (actual file length), limit (pixel budget).
# Header-only review; not a decoder or full RIFF validator.
function u16(i) { return b[i]+256*b[i+1] }
function u24(i) { return u16(i)+65536*b[i+2] }
function u32(i) { return u24(i)+16777216*b[i+3] }
function invalid() { print "INVALID\t0\t0\t0"; exit 2 }
{ for(i=1;i<=NF;i++) { if($i !~ /^[0-9]+$/ || $i>255 || n>=30) bad=1; else b[++n]=$i+0 } }
END {
  if(bad || n<25 || size<25 || limit<1) invalid()
  if(b[1]!=82 || b[2]!=73 || b[3]!=70 || b[4]!=70 || b[9]!=87 || b[10]!=69 || b[11]!=66 || b[12]!=80) invalid()
  if(u32(5)+8!=size || size%2!=0 || b[13]!=86 || b[14]!=80 || b[15]!=56) invalid()
  c=u32(17)
  if(20+c+c%2>size) invalid()
  if(b[16]==32) {
    if(n<30 || c<10 || b[21]%2!=0 || b[24]!=157 || b[25]!=1 || b[26]!=42) invalid()
    w=b[27]+256*(b[28]%64); h=b[29]+256*(b[30]%64)
  } else if(b[16]==76) {
    if(c<5 || b[21]!=47 || int(b[25]/32)!=0) invalid()
    w=1+b[22]+256*(b[23]%64)
    h=1+int(b[23]/64)+4*b[24]+1024*(b[25]%16)
  } else if(b[16]==88) {
    if(n<30 || c!=10 || b[22] || b[23] || b[24] || b[21]>=64 || b[21]%2) invalid()
    w=1+u24(25); h=1+u24(28)
    if(w*h>4294967295) invalid()
  } else invalid()
  if(!w || !h) invalid()
  printf "%s\t%d\t%d\t%.0f\n", (w*h>limit?"OVER_BUDGET":"OK"),w,h,4*w*h
  if(w*h>limit) exit 1
}
