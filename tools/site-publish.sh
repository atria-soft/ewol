#!/usr/bin/env bash
# Publishes the showcase site of ewol (GitHub Pages): makes it with tools/site-capture.sh, copies it into a worktree of the
# branch gh-pages (target/gh-pages) and commits it there. The pictures live on that branch only, never on develop.
#
#   ewol/tools/site-publish.sh [--push] [--no-capture] [--release=V] [SITE-CAPTURE OPTIONS...]     (from any folder)
#
#   --push         push gh-pages to origin after the commit (without it, the branch is only committed here)
#   --no-capture   publish what target/site already holds
#   --release=V    the site of the release V (tools/on-release.sh, run by 'deliver push'): the pages show V and their
#                  links to the docs point to the tag vV
#
# The branch is created empty (orphan, with a .nojekyll file) the first time. Each publication is one commit
# "[DOC] Showcase site for ewol VERSION" that replaces the whole content of the branch. A second run that makes the
# same site (same version, same pictures) commits nothing. The other options go to site-capture.sh.
set -u

ROOT=$(cd "$(dirname "$0")/.." && pwd)
push=
capture=1
release=
args=()
for arg in "$@"; do
	case "$arg" in
		--push) push=1 ;;
		--no-capture) capture= ;;
		--release=*) release=${arg#--release=}; args+=("--version=$release" "--ref=v$release") ;;
		-h | --help)
			awk 'NR > 1 && /^#/ { sub(/^# ?/, ""); print; next } NR > 1 { exit }' "$0"
			exit 0
			;;
		*) args+=("$arg") ;;
	esac
done

SITE="$ROOT/target/site"
TREE="$ROOT/target/gh-pages"
if [ -n "$capture" ]; then
	"$ROOT/tools/site-capture.sh" --out="$SITE" ${args[@]+"${args[@]}"} || {
		echo "site-publish: the capture failed, nothing is published" >&2
		exit 1
	}
fi
[ -f "$SITE/index.html" ] || { echo "site-publish: $SITE/index.html does not exist, run without --no-capture" >&2; exit 1; }
VERSION=${release:-$(cat "$ROOT/version.txt" 2> /dev/null || echo unknown)}

cd "$ROOT" || exit 1
# the worktree of gh-pages: the branch is made orphan the first time
if [ ! -d "$TREE" ]; then
	git worktree prune
	if git show-ref --verify --quiet refs/heads/gh-pages; then
		git worktree add "$TREE" gh-pages > /dev/null || exit 1
	elif git ls-remote --exit-code --heads origin gh-pages > /dev/null 2>&1; then
		git fetch -q origin gh-pages && git worktree add -b gh-pages "$TREE" origin/gh-pages > /dev/null || exit 1
	else
		git worktree add --detach "$TREE" > /dev/null || exit 1
		(cd "$TREE" && git checkout -q --orphan gh-pages && git rm -rfq . 2> /dev/null; find . -mindepth 1 -maxdepth 1 ! -name .git -exec rm -rf {} +)
	fi
fi
(
	cd "$TREE" || exit 1
	# the branch holds the site and nothing else
	find . -mindepth 1 -maxdepth 1 ! -name .git -exec rm -rf {} +
	cp -r "$SITE"/. .
	# only the pictures the pages name: an older capture (a theme or an entry gone since) leaves its files in $SITE
	pruned=0
	for picture in img/*; do
		[ -f "$picture" ] || continue
		grep -qF "\"$picture\"" site.json ./*.html || { rm -f "$picture"; pruned=$((pruned + 1)); }
	done
	[ "$pruned" -eq 0 ] || echo "site-publish: $pruned pictures no page names are left out"
	touch .nojekyll
	git add -A
	if git diff --cached --quiet; then
		echo "site-publish: nothing changed since the last publication"
	else
		git commit -q -m "[DOC] Showcase site for ewol $VERSION" && echo "site-publish: committed on gh-pages: $(git log --oneline -1)"
	fi
) || exit 1
if [ -n "$push" ]; then
	git push origin gh-pages || exit 1
else
	echo "site-publish: not pushed (--push pushes gh-pages to origin); the branch is in $TREE"
fi
