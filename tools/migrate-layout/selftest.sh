#!/bin/sh
# Regression check of the migration tool: runs it on the two hand-written samples (test/orig, test2/orig) and
# compares with the expected rewrites (test/expected, test2/expected).
#   selftest.sh CLASSPATH_FILE [--update]
# CLASSPATH_FILE holds the classpath of the OLD API (see migrate-layout.sh). Prefix with `lourd -c`.
M=$(cd "$(dirname "$0")" && pwd)
CP=$1
[ -r "$CP" ] || { echo "usage: selftest.sh CLASSPATH_FILE [--update]" >&2; exit 2; }
W=$(mktemp -d "${TMPDIR:-/tmp}/migrate-layout-selftest.XXXXXX")
rc=0
for t in test test2; do
	opt=""
	[ $t = test2 ] && opt="--keep-button-expand"
	cp -r "$M/$t/orig" "$W/$t"
	"$M/migrate-layout.sh" --src "$W/$t" --classpath "$CP" --report "$W/$t.md" --base "$W" $opt > "$W/$t.log" 2>&1
	if [ "$2" = "--update" ]; then
		rm -rf "$M/$t/expected"; cp -r "$W/$t" "$M/$t/expected"
	elif ! diff -r "$M/$t/expected" "$W/$t" > "$W/$t.diff"; then
		echo "FAIL $t (see $W/$t.diff)"; rc=1
	else
		echo "ok $t"
	fi
done
[ $rc = 0 ] && rm -rf "$W"
exit $rc
