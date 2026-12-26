#!/bin/sh
# sh scripts/sheet.sh out plate "0 1" exercise...   Photographs exercises at the given moments of the rep, four per row.
o=$1; l=$2; ts=$3; shift 3; q=""; rm -f "app/build/$o.png" # never leave an old picture behind if this run fails
for e in "$@"; do for t in $ts; do q="$q app&ex=$e&look=$l&t=$t$MORE"; done; done
W=${W:-360} H=${H:-440} COLS=${COLS:-4} node scripts/three-shot.js app/build/$o.png $q | grep -vE "fps|written"
