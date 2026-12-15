#!/usr/bin/env bash
# Run by './deliver push' (.island/manifest/deliver) once the release VERSION of ewol is pushed: publishes the showcase
# site of that version on GitHub Pages (https://atria-soft.github.io/ewol/).
#
#   ewol/tools/on-release.sh VERSION [--no-install]     (from any folder; again by hand if deliver says it failed)
#
#   --no-install   do not install ewol and the modules below it first (they are in ~/.m2 already)
#
# After a release, 'develop' depends on the next development versions of the modules released with ewol, which are not
# in ~/.m2 yet: ewol and every module it depends on are installed first (no tests), from the workspace root that deliver
# gives in DELIVER_WORKSPACE (default: the folder above the one of ewol). Then tools/site-publish.sh --push --release=VERSION
# captures every entry, writes the pages (they show VERSION, their links to the docs point to the tag vVERSION) and
# pushes the branch gh-pages. The capture is the one of 'develop' just after the release: the code of the tag.
set -u

ROOT=$(cd "$(dirname "$0")/.." && pwd)
version=
install=1
for arg in "$@"; do
	case "$arg" in
		--no-install) install= ;;
		-h | --help)
			awk 'NR > 1 && /^#/ { sub(/^# ?/, ""); print; next } NR > 1 { exit }' "$0"
			exit 0
			;;
		-*) echo "on-release: unknown option $arg" >&2; exit 2 ;;
		*) version=$arg ;;
	esac
done
[ -n "$version" ] || { echo "on-release: give the released version (X.Y.Z)" >&2; exit 2; }

if [ -n "$install" ]; then
	workspace=${DELIVER_WORKSPACE:-$(dirname "$ROOT")}
	[ -f "$workspace/pom.xml" ] || { echo "on-release: no pom.xml in $workspace (the workspace root)" >&2; exit 2; }
	. "$workspace/.island/manifest/java-home.sh"
	echo "on-release: installing ewol and the modules below it..." >&2
	MAVEN_OPTS="${MAVEN_OPTS:--Xmx1g}" /usr/bin/mvn -o -q -f "$workspace/pom.xml" -pl "$(basename "$ROOT")" -am install -DskipTests \
		|| { echo "on-release: the install failed, nothing is published" >&2; exit 1; }
fi
exec "$ROOT/tools/site-publish.sh" --push "--release=$version"
