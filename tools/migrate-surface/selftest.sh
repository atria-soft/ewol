#!/bin/sh
# Regression check of the migration tool: runs it on the hand-written sample (test/orig) and compares with the
# expected rewrites (test/expected).
#   selftest.sh CLASSPATH_FILE [--update]
# CLASSPATH_FILE holds the classpath of the OLD API (see migrate-surface.sh). Prefix with `lourd -c`.
# test/orig is attributed against the old ewol (it must compile there); the expected files are not compiled (the
# UNDECIDED sites are left as they were). --update rewrites test/expected from the current output: read the diff.
M=$(cd "$(dirname "$0")" && pwd)
CP=$1
[ -r "$CP" ] || { echo "usage: selftest.sh CLASSPATH_FILE [--update]" >&2; exit 2; }
W=$(mktemp -d "${TMPDIR:-/tmp}/migrate-surface-selftest.XXXXXX")
rc=0
cp -r "$M/test/orig" "$W/test"
"$M/migrate-surface.sh" --src "$W/test" --classpath "$CP" --report "$W/test.md" --base "$W" > "$W/test.log" 2>&1 || { echo "FAIL tool (see $W/test.log)"; exit 1; }
if [ "$2" = "--update" ]; then
	rm -rf "$M/test/expected"; cp -r "$W/test" "$M/test/expected"
	cp "$W/test.md" "$M/test/expected-report.md"
	echo "updated"
elif ! diff -r "$M/test/expected" "$W/test" > "$W/test.diff"; then
	echo "FAIL test (see $W/test.diff)"; rc=1
elif ! diff "$M/test/expected-report.md" "$W/test.md" > "$W/report.diff"; then
	echo "FAIL report (see $W/report.diff)"; rc=1
else
	echo "ok test"
fi
[ $rc = 0 ] && rm -rf "$W"
exit $rc
