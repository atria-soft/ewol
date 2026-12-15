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
# gives in DELIVER_WORKSPACE (default: the folder above ewol that holds .island/manifest). Then
# tools/site-publish.sh --push --release=VERSION captures every entry, writes the pages (they show VERSION, their links
# to the docs point to the tag vVERSION) and pushes the branch gh-pages.
# The site is made from this checkout ('develop' just after the release): its code and the sources of the site
# (src, samples/src) must be those of the tag vVERSION, without a local change, or nothing is published. To publish
# anyway: tools/site-publish.sh --push --release=VERSION.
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
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "on-release: give the released version X.Y.Z (got '$version')" >&2; exit 2; }

# the checkout is the code of the tag: same sources, no local change, no file git does not know
tag=v$version
cd "$ROOT" || exit 2
git rev-parse -q --verify "refs/tags/$tag" > /dev/null || { echo "on-release: no tag $tag in $ROOT" >&2; exit 2; }
if ! git diff --quiet "$tag" -- src samples/src || [ -n "$(git ls-files --others --exclude-standard -- src samples/src)" ]; then
	echo "on-release: src or samples/src of $ROOT differ from $tag (a commit since, or a local change): nothing is published" >&2
	echo "on-release: publish this checkout anyway with: tools/site-publish.sh --push --release=$version" >&2
	exit 1
fi

if [ -n "$install" ]; then
	workspace=${DELIVER_WORKSPACE:-}
	if [ -z "$workspace" ]; then
		workspace=$(dirname "$ROOT")
		while [ "$workspace" != / ] && [ ! -d "$workspace/.island/manifest" ]; do
			workspace=$(dirname "$workspace")
		done
	fi
	[ -f "$workspace/pom.xml" ] && [ -r "$workspace/.island/manifest/java-home.sh" ] \
		|| { echo "on-release: $workspace is not the workspace root (no pom.xml or .island/manifest/java-home.sh)" >&2; exit 2; }
	. "$workspace/.island/manifest/java-home.sh"
	echo "on-release: installing ewol and the modules below it..." >&2
	# the module of the workspace's aggregator pom is the folder 'ewol', whatever the folder of this checkout is called
	MAVEN_OPTS="${MAVEN_OPTS:--Xmx1g}" /usr/bin/mvn -o -q -f "$workspace/pom.xml" -pl ewol -am install -DskipTests \
		|| { echo "on-release: the install failed, nothing is published" >&2; exit 1; }
fi
exec "$ROOT/tools/site-publish.sh" --push "--release=$version"
