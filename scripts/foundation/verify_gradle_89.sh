#!/system/bin/sh
# SHA-256 values published at https://gradle.org/release-checksums/ for Gradle 8.9.
set -eu
[ "$#" -eq 2 ] || { echo "usage: $0 gradle-8.9-bin.zip gradle-wrapper.jar" >&2; exit 2; }
verify(){
  [ -f "$1" ] && [ -r "$1" ] || { echo "$3 MISSING" >&2; return 1; }
  result=$(sha256sum "$1") || return 1
  actual=${result%% *}
  if [ "$actual" != "$2" ]; then
    echo "$3 MISMATCH actual=$actual expected=$2" >&2
    return 1
  fi
  echo "$3 MATCH sha256=$actual"
}
verify "$1" d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab gradle-8.9-bin.zip
verify "$2" 498495120a03b9a6ab5d155f5de3c8f0d986a449153702fb80fc80e134484f17 gradle-wrapper.jar
