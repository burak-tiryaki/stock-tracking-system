#!/bin/sh
set -eu
cd "$(dirname "$0")"
: "${STORE_PASSWORD:?Set STORE_PASSWORD to at least eight characters}"
mkdir -p target/demo
javac --release 21 -d target/demo src/main/java/com/stocktracking/Shop.java src/main/java/com/stocktracking/Commands.java
if [ "${1:-}" = demo ]; then
 while IFS= read -r line; do printf '%s\n' admin "$STORE_PASSWORD" "$line"; done <demo.txt | java -cp target/demo com.stocktracking.Commands
else
 java -cp target/demo com.stocktracking.Commands
fi
