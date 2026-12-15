#!/usr/bin/env bash
# Looks at the showcase site of ewol on this machine: serves target/site on 127.0.0.1 with the jwebserver of the JDK.
#
#   ewol/tools/site-serve.sh [--port=N] [--out=DIR]     (from any folder; Ctrl-C stops it)
#
#   --port=N    the port (default 8000)
#   --out=DIR   the folder to serve (default: target/site, where tools/site-capture.sh writes)
#
# When DIR has no index.html, the pages are made from the pictures DIR already holds (tools/site-capture.sh
# --page-only); when it holds no picture either, the tool says to run tools/site-capture.sh first. After a change of a
# template, of a concepts fragment or of the guide, run tools/site-capture.sh --page-only (seconds) and reload.
set -u

ROOT=$(cd "$(dirname "$0")/.." && pwd)
port=8000
out=$ROOT/target/site
for arg in "$@"; do
	case "$arg" in
		--port=*) port=${arg#--port=} ;;
		--out=*) out=${arg#--out=} ;;
		-h | --help)
			awk 'NR > 1 && /^#/ { sub(/^# ?/, ""); print; next } NR > 1 { exit }' "$0"
			exit 0
			;;
		*) echo "site-serve: unknown option $arg" >&2; exit 2 ;;
	esac
done

out=$(readlink -m "$out")
manifest=$ROOT
while [ "$manifest" != / ] && [ ! -r "$manifest/.island/manifest/java-home.sh" ]; do
	manifest=$(dirname "$manifest")
done
if [ -r "$manifest/.island/manifest/java-home.sh" ]; then
	. "$manifest/.island/manifest/java-home.sh"
elif [ ! -x "${JAVA_HOME:-}/bin/java" ]; then
	echo "site-serve: .island/manifest/java-home.sh not found above $ROOT, and no JAVA_HOME set" >&2
	exit 2
fi
[ -x "$JAVA_HOME/bin/jwebserver" ] || { echo "site-serve: $JAVA_HOME has no jwebserver (JDK 18 or later)" >&2; exit 2; }

if [ ! -f "$out/index.html" ]; then
	if compgen -G "$out/img/*.png" > /dev/null; then
		"$ROOT/tools/site-capture.sh" --page-only "--out=$out" || exit 2
	else
		echo "site-serve: $out holds no site and no picture: run tools/site-capture.sh first" >&2
		exit 2
	fi
fi

echo "site-serve: http://127.0.0.1:$port/  (Ctrl-C to stop)"
# the server is a JVM too: a ceiling on its heap
export JAVA_TOOL_OPTIONS="-Xmx256m"
exec "$JAVA_HOME/bin/jwebserver" -b 127.0.0.1 -p "$port" -d "$out"
