#!/bin/sh
# Rewrites the call sites of the old ewol overlay API (popUpWidgetPush, setDefaultButton, handleClose, autoDestroy
# on a dialog, MenuPopup, onValidate, getNotification...) to the lot 5 model (one Overlay contract: show(),
# show(window), close(), close(CloseResult), onClose(Consumer<CloseResult>)). The README is the header of
# MigrateOverlays.java.
#
#   migrate-overlays.sh --src DIR... [--sourcepath DIR...] --classpath FILE --report FILE
#                       [--exclude SUFFIX...] [--dry-run] [--base DIR] [--batch N]
#
# The sources are attributed against the OLD API: FILE holds a ':' separated classpath with the classes of
# ewol before lot 5 (commit 1140499) and, for code that extends ege widgets, of ege built against it, plus every
# dependency (`mvn -o -q dependency:build-classpath -Dmdep.outputFile=cp.txt` in the repository, then put the old
# ewol classes first). To get those classes without touching ~/.m2:
#   git -C ewol worktree add /tmp/ewol-old 1140499 && (cd /tmp/ewol-old && MAVEN_OPTS=-Xmx1g lourd -c mvn -o -q compile)
# and use /tmp/ewol-old/target/classes. Each UNDECIDED site of the report is fixed by hand, each NOTE checked.
# Prefix with `lourd -c` on the shared workstation. selftest.sh checks the tool on a hand-written sample.
HERE=$(cd "$(dirname "$0")" && pwd)
if [ -n "$JAVA_HOME" ]; then
	JAVA="$JAVA_HOME/bin/java"
else
	JAVA=java
fi
exec "$JAVA" -Xmx512m -XX:+UseSerialGC "$HERE/MigrateOverlays.java" "$@"
