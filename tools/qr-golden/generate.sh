#!/bin/bash
# Writes the golden matrices of the QR code tests (src/testResources/qr/*.txt) and the tables of the standard
# (tables.txt) with an independent encoder, Nayuki's qrcodegen in C++.
#
# Needs: g++ and the package qrcodegencpp-cmake (header /usr/include/qrcodegencpp/qrcodegen.hpp,
# lib /usr/lib/libqrcodegencpp.so).
# Run from the root of ewol:   ./tools/qr-golden/generate.sh
# The outputs are committed: the build and the tests never run this script. Run it again only to change the cases
# (in qr-golden.cpp), then look at the diff of src/testResources/qr/.
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/../.." && pwd)"
out="$root/src/testResources/qr"
build="$root/target/qr-golden"

mkdir -p "$build" "$out"
g++ -std=c++17 -O2 -Wall -o "$build/qr-golden" "$here/qr-golden.cpp" -lqrcodegencpp
rm -f "$out"/*.txt
"$build/qr-golden" "$out"
