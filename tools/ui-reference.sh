#!/usr/bin/env bash
# Reference images of the interface of ewol: the safety net of the move of ewol onto the render API (gale/doc/RENDER_R4_EWOL.md,
# lot R4.2). Each scene is a window of 960x540 pixels with a fixed content, theme and scale, the animations off (the clock of the
# one scene that moves is frozen) and no focus but the one a scene gives (src/test/test/atriasoft/ewol/reference,
# UiReferenceApplication), drawn in its own virtual X server (Xvfb) with the software OpenGL of Mesa (llvmpipe): the same pictures
# on every machine, whatever the graphics card. Each scene is drawn twice in a run (three frames apart) and the two pictures must be
# the same, to the pixel.
#
#   tools/ui-reference.sh record  [SCENE...]   draws the scenes into the reference folder (the picture, the mask of its text
#                                              edges, the bounds); each is drawn twice more, in two runs, and the pictures must be equal
#   tools/ui-reference.sh compare [SCENE...]   draws them again into OUTDIR and compares each with its reference: PASS or FAIL per
#                                              scene, a diff image on failure
#   tools/ui-reference.sh selftest             checks the counts and the rule on synthetic pictures (ImageMagick alone)
#
# Without SCENE every scene is played (UI_SCENES narrows the list): buttons_light buttons_dark buttons_medieval form_light
# form_dark form_medieval text images lists popovers dialogs motion tooltip inspector scale_150 glyph author nested_scroll
# layers_main layers_panel drag_ghost zoom theme_images billboard_text. A SCENE that is not one of them is refused before anything
# is deleted or launched.
#
# What passes. A pixel differs when one of its channels (red, green, blue, alpha) differs at all (fuzz 0), each counts once, however
# far apart. Not compare -metric AE: ImageMagick 7 weighs each pixel by its difference there (20 pixels one level apart give 0.026,
# printed as 0).
#   BY DEFAULT: 0 pixel differs, on every scene. This is the rule of the lots that must not move a pixel (R4.2b to R4.2d, and
#   R4.2f to R4.2i but the Vulkan ones): a text edge that moves by one level fails.
#   UI_TEXT_EDGES=1 (opt-in, for lot R4.2e, which changes how the atlas of the text is read; decision Q-R4-12 (c) of
#   gale/doc/RENDER_R4_EWOL.md): the edges of the glyphs of a text, and only they, may differ, within BOUNDS that cannot hide a
#   regression. Everywhere else, 0 pixel. The edges are the mask of the scene (masks/SCENE.png, below), of two kinds:
#     core   the pixels of partial coverage (antialiased): each by at most UI_EDGE_LEVELS levels of 8 bits (default 6, at most 6);
#     ring   the pixels around the core (a filtering that reads the next texel): each by at most 2 levels;
#     the inside of a stroke (full coverage), the background, the backdrop under a veil: 0 pixel, as everywhere else.
#   and, for the pixels of the mask taken together (the bounds of the scene are in text-edges.txt):
#     cap    at most this many pixels of the mask differ at all (at most 25 % of the mask, or more where the measure of a known
#            filtering change, the atlas read by the nearest texel instead of linearly, plus a margin, is above that: the
#            line of the scene says which in gale/doc/RENDER_R4_EWOL.md section 10);
#     over2  at most this many pixels of the mask differ by more than 2 levels;
#     mean   the mean signed difference (current minus reference, over the mask, of each of red, green, blue) is at most 1 level:
#            a colour or an opacity that moves the whole text moves the mean, a filtering that blurs or sharpens does not.
#   A text whose colour moves by 4 levels fails: its strokes are outside the mask (0 pixel), and its mean is off.
# The mask is derived from the render itself, at record time: the scene is drawn once more with the atlas of the fonts turned into a
# black and white one (a texel of a glyph fully covered as soon as it is covered at all; --atlas=binary of the application); the
# pixels that differ from the normal picture are the partial-coverage pixels of the glyphs (and of the shadows, outlines and glows
# built on them, which read the same atlas): the core. The ring is the core grown by one pixel in every direction, less the core.
# A scene whose pop-up blurs the window under its veil (dialogs, motion) has both pictures drawn with an empty window under the veil
# (--empty-backdrop): the blurred text of the content is not an edge of a glyph, it is under the strict rule. The mask is a grey
# picture of the reference folder (masks/SCENE.png: 255 core, 85 ring, 0 elsewhere); its two counts are written in text-edges.txt,
# and a mask that no longer has its counts fails.
#
# Needs a build of the module with its test classes (mvn -o test-compile), Xvfb, ss (iproute2) and ImageMagick 7 (magick).
# Exit status: 0 when every scene passed (or was recorded), 1 otherwise, 2 for a wrong use or a missing tool.
#
# Environment:
#   REF_DIR=DIR       the reference folder (default tools/ui-reference, in the repository: they are committed)
#   OUTDIR=DIR        where compare draws, with the logs and the diff images (default target/ui-reference)
#   UI_TEXT_EDGES=1   the tolerance of the edges of the text (default: none, 0 pixel everywhere)
#   UI_EDGE_LEVELS=N  with UI_TEXT_EDGES=1, the levels a pixel of the core may differ by (default 6, at most 6)
#   UI_TIMEOUT=S      seconds a scene may take before it is killed (default 120)
#   UI_HEAP           heap of the application (default 1g)
#   MAVEN_ARGS        given to the Maven call that writes the classpath (target/ui-reference-cp.txt), once
#   MAVEN_OPTS        the heap of that Maven call (-Xmx512m is added when it has none)
# The pictures do not depend on the machine nor on the session: the locale (C.UTF-8) and the language of the JVM (en, US, UTC) are
# fixed, GDK_SCALE, GDK_DPI_SCALE, J2D_UISCALE, JAVA_TOOL_OPTIONS, _JAVA_OPTIONS and JDK_JAVA_OPTIONS are cleared and the scale of
# Java 2D is 1 (-Dsun.java2d.uiScale=1). The application runs with an empty user folder (OUTDIR/home/SCENE), its own session of
# nothing: the X server is its own (-displayfd, never :99 or :101, checked with ss), there is no session bus (an address to a socket
# that does not exist), no input method, an empty runtime directory, and the software GL only.
# Heavy: run it as `lourd -c tools/ui-reference.sh compare`, its output in a file.
set -u

MODE=${1:-}
case "$MODE" in
	record | compare | selftest) shift ;;
	*)
		sed -n '2,/^set -u$/{/^set -u$/!p}' "$0" | sed 's/^# \{0,1\}//'
		exit 2
		;;
esac

# The bounds of the tolerance of the text edges (UI_TEXT_EDGES=1), that nobody raises by an environment variable: a ring pixel moves by
# at most RING_LEVELS levels, the mean signed difference over the mask is at most MEAN_LEVELS levels, nothing is allowed elsewhere.
RING_LEVELS=2
MEAN_LEVELS=1
MAX_EDGE_LEVELS=6
OUTSIDE=0

# differ REFERENCE CURRENT DIFF: prints "COUNT LEVELS". COUNT is the number of pixels of which a channel (red, green, blue or alpha)
# differs at all, each pixel counted once however far apart; LEVELS is the largest difference of a channel, in levels of 8 bits.
# Writes DIFF (the reference faded, the different pixels in red). Returns 1 with the reason when the two pictures cannot be compared
# (unreadable, not the same size). Each picture is read as red, green, blue and alpha (a grey picture as red = green = blue, no alpha
# as opaque), its four channels side by side; the difference of the two is cut back into four, whose maximum is the largest
# difference of a channel of each pixel; the threshold keeps the pixels above 0, the mean of the mask times the area counts them.
differ() {
	local sizes out count levels
	sizes=$(magick identify -format '%wx%h ' "$1" "$2" 2>&1) || { echo "cannot compare: $(head -1 <<< "$sizes")"; return 1; }
	read -r -a sizes <<< "$sizes"
	if [ ${#sizes[@]} -ne 2 ] || [ "${sizes[0]}" != "${sizes[1]}" ]; then
		echo "cannot compare: the pictures are ${sizes[*]}"
		return 1
	fi
	out=$(magick \( "$1" -colorspace sRGB -alpha set -separate +append \) \
		\( "$2" -colorspace sRGB -alpha set -separate +append \) \
		-compose difference -composite -crop 4x1@ +repage -evaluate-sequence max -precision 16 \
		-format 'levels=%[fx:round(maxima*255)]\n' -write info: \
		-threshold 0 -format 'count=%[fx:round(mean*w*h)]\n' -write info: \
		-background red -alpha shape \( "$1" -colorspace sRGB -alpha off -fill white -colorize 75% \) +swap \
		-compose over -composite "$3" 2>&1) || { echo "cannot compare: $(head -1 <<< "$out")"; return 1; }
	count=$(sed -n 's/^count=\([0-9][0-9]*\)$/\1/p' <<< "$out")
	levels=$(sed -n 's/^levels=\([0-9][0-9]*\)$/\1/p' <<< "$out")
	if [ -z "$count" ] || [ -z "$levels" ]; then
		echo "cannot compare: $(head -1 <<< "$out")"
		return 1
	fi
	echo "$count $levels"
}

# diffmap REFERENCE CURRENT FILE: writes FILE (a MIFF picture of floats) of which each pixel is the largest difference of a channel
# of the two pictures, from 0 to 1 (levels / 255): what differ measures, kept to count the pixels by region.
# Returns 1 with the reason when the two pictures cannot be compared.
diffmap() {
	local sizes out
	sizes=$(magick identify -format '%wx%h ' "$1" "$2" 2>&1) || { echo "cannot compare: $(head -1 <<< "$sizes")"; return 1; }
	read -r -a sizes <<< "$sizes"
	if [ ${#sizes[@]} -ne 2 ] || [ "${sizes[0]}" != "${sizes[1]}" ]; then
		echo "cannot compare: the pictures are ${sizes[*]}"
		return 1
	fi
	out=$(magick \( "$1" -colorspace sRGB -alpha set -separate +append \) \
		\( "$2" -colorspace sRGB -alpha set -separate +append \) \
		-compose difference -composite -crop 4x1@ +repage -evaluate-sequence max "miff:$3" 2>&1) || { echo "cannot compare: $(head -1 <<< "$out")"; return 1; }
}

# count_in MAP REGION: how many pixels of the white of REGION (8-bit grey) differ at all in MAP (diffmap)
count_in() {
	magick "$1" "$2" -compose multiply -composite -threshold 0 -format '%[fx:round(mean*w*h)]' info:
}

# count_over2 MAP REGION: how many pixels of the white of REGION differ by more than 2 levels in MAP
count_over2() {
	magick "$1" "$2" -compose multiply -composite -threshold 1% -format '%[fx:round(mean*w*h)]' info:
}

# largest_in MAP REGION: the largest difference, in levels, in the white of REGION
largest_in() {
	magick "$1" "$2" -compose multiply -composite -format '%[fx:round(maxima*255)]' info:
}

# mask_pixels REGION: the number of white pixels of a region (8-bit grey)
mask_pixels() {
	magick "$1" -colorspace Gray -threshold 50% -format '%[fx:round(mean*w*h)]' info:
}

# regions MASK DIR: writes DIR/any.png, core.png, ring.png and outside.png (8-bit grey, white = in) from a mask (255 core, 85 ring)
regions() {
	magick "$1" -colorspace Gray -threshold 0 -depth 8 "$2/any.png" \
		&& magick "$1" -colorspace Gray -threshold 80% -depth 8 "$2/core.png" \
		&& magick "$2/any.png" "$2/core.png" -compose difference -composite -depth 8 "$2/ring.png" \
		&& magick "$2/any.png" -negate -depth 8 "$2/outside.png"
}

# mask_counts MASK: prints "CORE RING", the pixels of each kind of a mask
mask_counts() {
	local core any
	core=$(magick "$1" -colorspace Gray -threshold 80% -format '%[fx:round(mean*w*h)]' info:) || return 1
	any=$(magick "$1" -colorspace Gray -threshold 0 -format '%[fx:round(mean*w*h)]' info:) || return 1
	echo "$core $((any - core))"
}

# channel_sums PICTURE REGION: the sums of the levels of red, green and blue over the white of REGION
channel_sums() {
	magick "$1" -alpha off -colorspace sRGB \( "$2" -colorspace Gray -alpha off \) -compose multiply -composite -precision 16 \
		-format '%[fx:mean.r*w*h*255] %[fx:mean.g*w*h*255] %[fx:mean.b*w*h*255]' info:
}

# mean_shift REFERENCE CURRENT REGION: the mean signed difference (current minus reference) over the white of REGION, in levels: the
# largest of the three channels, in absolute value, with 3 decimals; 0 for an empty region
mean_shift() {
	local before after count
	before=$(channel_sums "$1" "$3") || return 1
	after=$(channel_sums "$2" "$3") || return 1
	count=$(mask_pixels "$3") || return 1
	awk -v a="$before" -v b="$after" -v n="$count" 'BEGIN { split(a, x, " "); split(b, y, " "); m = 0
		if (n > 0) for (i = 1; i <= 3; i++) { d = (y[i] - x[i]) / n; if (d < 0) d = -d; if (d > m) m = d }
		printf "%.3f", m }'
}

# make_mask NORMAL BINARY FILE: writes FILE (8-bit grey: 255 core, 85 ring, 0 elsewhere). The core is the pixels where the picture of
# the binary atlas differs from the normal one (the partial coverage of the glyphs, as drawn); the ring is the core grown by one pixel
# in every direction, less the core. Returns 1 with the reason when the pictures cannot be compared.
make_mask() {
	local work
	work=$(mktemp -d) || return 1
	if ! diffmap "$1" "$2" "$work/map.miff" > "$work/err"; then
		cat "$work/err"
		rm -rf "$work"
		return 1
	fi
	magick "$work/map.miff" -threshold 0 -colorspace Gray -depth 8 "$work/core.png" \
		&& magick "$work/core.png" -morphology Dilate Square:1 -depth 8 "$work/grown.png" \
		&& magick "$work/grown.png" "$work/core.png" -compose difference -composite -threshold 50% -depth 8 "$work/ring.png" \
		&& magick "$work/core.png" \( "$work/ring.png" -evaluate Multiply 0.333333 \) -compose plus -composite -colorspace Gray -depth 8 "$3" \
		|| { rm -rf "$work"; return 1; }
	rm -rf "$work"
}

# verdict NAME REFERENCE CURRENT MASK CAP OVER2 DIFF: prints PASS or FAIL with the counts, and writes DIFF on failure; 0 when passed.
# Without the tolerance of the text edges (TOLERANCE=0, the default) no pixel may differ. With it:
#   outside the mask: at most OUTSIDE pixels (0); in the core: each by at most EDGE levels; in the ring: each by at most RING_LEVELS;
#   in the mask: at most CAP pixels differ, at most OVER2 by more than 2 levels, and the mean signed difference is at most MEAN_LEVELS.
verdict() {
	local name=$1 reference=$2 current=$3 mask=$4 cap=$5 over2cap=$6 diff=$7 work result total largest
	local inside outside outlevels corelevels ringlevels over2 shift reasons=""
	work=$(mktemp -d) || return 2
	if ! result=$(differ "$reference" "$current" "$diff"); then
		echo "FAIL     $name ($result)"
		rm -rf "$work"
		return 1
	fi
	read -r total largest <<< "$result"
	if [ "$total" -eq 0 ]; then
		echo "PASS     $name (0 pixels differ)"
		rm -f "$diff"
		rm -rf "$work"
		return 0
	fi
	if [ "$TOLERANCE" -eq 0 ]; then
		echo "FAIL     $name ($total pixels differ, largest difference $largest levels, none allowed: UI_TEXT_EDGES=1 tolerates the text edges): $diff"
		rm -rf "$work"
		return 1
	fi
	if ! diffmap "$reference" "$current" "$work/map.miff" > /dev/null || ! regions "$mask" "$work"; then
		echo "FAIL     $name (the difference could not be measured)"
		rm -rf "$work"
		return 1
	fi
	inside=$(count_in "$work/map.miff" "$work/any.png")
	outside=$(count_in "$work/map.miff" "$work/outside.png")
	outlevels=$(largest_in "$work/map.miff" "$work/outside.png")
	corelevels=$(largest_in "$work/map.miff" "$work/core.png")
	ringlevels=$(largest_in "$work/map.miff" "$work/ring.png")
	over2=$(count_over2 "$work/map.miff" "$work/any.png")
	shift=$(mean_shift "$reference" "$current" "$work/any.png")
	rm -rf "$work"
	[ "$outside" -le "$OUTSIDE" ] || reasons="$reasons; $outside pixels outside the text edges, up to $outlevels levels ($OUTSIDE allowed)"
	[ "$corelevels" -le "$EDGE" ] || reasons="$reasons; the core moves by $corelevels levels ($EDGE allowed)"
	[ "$ringlevels" -le "$RING_LEVELS" ] || reasons="$reasons; the ring moves by $ringlevels levels ($RING_LEVELS allowed)"
	[ "$inside" -le "$cap" ] || reasons="$reasons; $inside pixels of the mask differ ($cap allowed)"
	[ "$over2" -le "$over2cap" ] || reasons="$reasons; $over2 pixels of the mask differ by more than 2 levels ($over2cap allowed)"
	awk -v s="$shift" -v m="$MEAN_LEVELS" 'BEGIN { exit !(s > m) }' && reasons="$reasons; the mean signed difference is $shift levels ($MEAN_LEVELS allowed)"
	local measures="$total pixels differ: $inside in the mask (at most $cap), $over2 over 2 levels (at most $over2cap), core up to $corelevels levels of $EDGE, ring up to $ringlevels of $RING_LEVELS, mean $shift of $MEAN_LEVELS, $outside elsewhere"
	if [ -z "$reasons" ]; then
		echo "PASS     $name ($measures)"
		rm -f "$diff"
		return 0
	fi
	echo "FAIL     $name ($measures)${reasons}: $diff"
	return 1
}

# selftest: differ, the mask and verdict on synthetic pictures; 0 when every count is right.
selftest() {
	local dir failed=0 i
	dir=$(mktemp -d) || return 2
	EDGE=6
	TOLERANCE=1
	# selftest_case NAME REFERENCE CURRENT EXPECTED: EXPECTED is "COUNT LEVELS", or "cannot" for a refusal
	selftest_case() {
		local got
		got=$(differ "$dir/$2" "$dir/$3" "$dir/diff.png")
		if [ "$got" = "$4" ] || { [ "$4" = cannot ] && [[ "$got" == "cannot compare: "* ]]; }; then
			echo "ok    $1: $got"
		else
			echo "FAIL  $1: '$got', expected '$4'"
			failed=1
		fi
	}
	# selftest_verdict NAME EXPECTED REFERENCE CURRENT CAP OVER2: EXPECTED is the status (0 or 1) of verdict, whose line is shown
	selftest_verdict() {
		local name=$1 expected=$2 got status
		got=$(verdict t "$dir/$3" "$dir/$4" "$dir/mask.png" "$5" "$6" "$dir/vdiff.png")
		status=$?
		if [ "$status" -eq "$expected" ]; then
			echo "ok    $name: $got"
		else
			echo "FAIL  $name: status $status, expected $expected: $got"
			failed=1
		fi
	}
	(
		cd "$dir" || exit 1
		magick -size 64x32 xc:'#0080FE' base.png
		magick base.png +antialias -fill '#0180FE' -draw 'point 0,3 point 1,3 point 2,3' one3.png
		magick base.png +antialias -fill '#0A80FE' -draw 'point 1,3' ten1.png
		magick base.png +antialias -fill '#FF80FE' -draw 'point 1,1 point 2,2' far2.png
		magick -size 64x32 xc:'#0080FE' -fill '#0480FE' +antialias -draw 'point 40,20 point 41,20' core4.png
		magick base.png +antialias -fill '#0480FE' -draw 'point 40,20 point 41,20 point 5,25' core4_out.png
		magick base.png +antialias -fill '#0880FE' -draw 'point 40,20' core8.png
		magick base.png +antialias -fill '#0280FE' -draw 'point 40,20 point 42,20' core2.png
		magick base.png +antialias -fill '#0280FE' -draw 'point 37,17' ring2.png
		magick base.png +antialias -fill '#0380FE' -draw 'point 37,17' ring3.png
		magick base.png +antialias -fill '#0480FE' -draw 'point 40,20 point 41,20 point 42,20 point 43,20' core4x4.png
		# the mask: a core of 6 x 5 pixels (38..43, 18..22), its ring of 1 pixel around: 255 core, 85 ring
		magick -size 64x32 xc:black -fill white -draw 'rectangle 38,18 43,22' -colorspace Gray -depth 8 core.png
		magick core.png -morphology Dilate Square:1 -depth 8 grown.png
		magick grown.png core.png -compose difference -composite -threshold 50% -depth 8 ring.png
		magick core.png \( ring.png -evaluate Multiply 0.333333 \) -compose plus -composite -colorspace Gray -depth 8 mask.png
		# every pixel of the core moves by 2 levels (a colour of the text that moves, never "a filtering")
		magick base.png \( core.png -threshold 50% -evaluate Multiply 0.00784313 \) -compose plus -composite -depth 8 shifted.png
		magick -size 63x32 xc:'#0080FE' narrow.png
		magick -size 64x32 xc:'#808080' alpha128.png
		magick alpha128.png +antialias -fill '#818181' -draw 'point 0,0 point 1,0 point 2,0 point 3,0 point 4,0' alpha129.png
		magick base.png alpha128.png -alpha off -compose CopyAlpha -composite translucent.png
		magick base.png alpha129.png -alpha off -compose CopyAlpha -composite translucent5.png
		magick -size 64x32 xc:'#808080' -type grayscale grey.png
		magick -size 64x32 xc:'#808080' -type truecolor greyrgb.png
		magick -size 1500x1000 xc:'#0080FE' wide.png
		magick -size 1500x1000 xc:'#0080FF' wide1.png
		# the mask of the text edges: the normal picture, then the same with two pixels that the binary atlas moved
		magick base.png +antialias -fill '#FFFFFF' -draw 'point 40,20 point 41,20' glyph_bin.png
	) || { echo "FAIL  the synthetic pictures could not be made"; rm -rf "$dir"; return 1; }
	selftest_case "the same picture" base.png base.png "0 0"
	selftest_case "3 pixels 1 level apart" base.png one3.png "3 1"
	selftest_case "1 pixel 10 levels apart" base.png ten1.png "1 10"
	selftest_case "2 pixels 255 levels apart" base.png far2.png "2 255"
	selftest_case "5 pixels 1 level apart in alpha" translucent.png translucent5.png "5 1"
	selftest_case "opaque against alpha 128" base.png translucent.png "2048 127"
	selftest_case "a grey picture against the same in colour" grey.png greyrgb.png "0 0"
	selftest_case "1500000 pixels 1 level apart" wide.png wide1.png "1500000 1"
	selftest_case "pictures of two sizes" base.png narrow.png cannot
	selftest_case "a missing picture" base.png missing.png cannot
	# the mask: the pixels where the binary picture differs from the normal one are the core (2), the ring is the 10 around them
	if make_mask "$dir/base.png" "$dir/glyph_bin.png" "$dir/derived.png"; then
		i=$(mask_counts "$dir/derived.png")
		local ring_level core_level
		ring_level=$(magick "$dir/derived.png" -format '%[fx:round(p{39,20}.r*255)]' info:)
		core_level=$(magick "$dir/derived.png" -format '%[fx:round(p{40,20}.r*255)]' info:)
		if [ "$i" = "2 10" ] && [ "$ring_level" = 85 ] && [ "$core_level" = 255 ]; then
			echo "ok    the mask of 2 pixels side by side: core and ring $i, levels $core_level and $ring_level"
		else
			echo "FAIL  the mask has core and ring '$i' (levels $core_level and $ring_level), '2 10' and 255 and 85 expected"
			failed=1
		fi
	else
		echo "FAIL  the mask could not be made"
		failed=1
	fi
	# the rule, with the tolerance: the core of 6 x 5 = 30 pixels, its ring 8 x 7 - 30 = 26 pixels, 56 pixels in all
	selftest_verdict "the same picture" 0 base.png base.png 20 5
	selftest_verdict "3 pixels 1 level apart, outside the mask" 1 base.png one3.png 20 5
	selftest_verdict "2 pixels 4 levels apart in the core" 0 base.png core4.png 20 5
	selftest_verdict "the same, the mask allows 1 pixel only" 1 base.png core4.png 1 5
	selftest_verdict "2 pixels 4 levels apart in the core and 1 outside" 1 base.png core4_out.png 20 5
	selftest_verdict "1 pixel 8 levels apart in the core (6 allowed)" 1 base.png core8.png 20 5
	selftest_verdict "1 pixel 2 levels apart in the ring" 0 base.png ring2.png 20 5
	selftest_verdict "1 pixel 3 levels apart in the ring (2 allowed)" 1 base.png ring3.png 20 5
	selftest_verdict "4 pixels 4 levels apart in the core, 2 pixels allowed over 2 levels" 1 base.png core4x4.png 20 2
	selftest_verdict "2 pixels 4 levels apart in the core, 2 pixels allowed over 2 levels" 0 base.png core4.png 20 2
	selftest_verdict "2 pixels 2 levels apart in the core (no pixel over 2 levels)" 0 base.png core2.png 20 0
	selftest_verdict "the whole core moves by 2 levels: the mean is off" 1 base.png shifted.png 56 0
	selftest_verdict "pictures of two sizes" 1 base.png narrow.png 20 5
	EDGE=4
	selftest_verdict "2 pixels 4 levels apart in the core, UI_EDGE_LEVELS=4" 0 base.png core4.png 20 5
	EDGE=3
	selftest_verdict "2 pixels 4 levels apart in the core, UI_EDGE_LEVELS=3" 1 base.png core4.png 20 5
	EDGE=6
	TOLERANCE=0
	selftest_verdict "the same picture, no tolerance" 0 base.png base.png 20 5
	selftest_verdict "2 pixels 4 levels apart in the core, no tolerance (the default)" 1 base.png core4.png 20 5
	TOLERANCE=1
	# the diff image: red where the pixels differ, the faded reference elsewhere
	differ "$dir/base.png" "$dir/one3.png" "$dir/diff.png" > /dev/null
	i=$(magick "$dir/diff.png" -format '%[fx:p{0,3}.r==1 && p{0,3}.g==0 && p{0,3}.b==0 && p{20,3}.g>0.5 ? 1 : 0]' info: 2>&1)
	if [ "$i" = 1 ]; then echo "ok    the diff image"; else echo "FAIL  the diff image ($i)"; failed=1; fi
	rm -rf "$dir"
	[ "$failed" -eq 0 ] && echo "selftest: every count is right" || echo "selftest: FAILED"
	return "$failed"
}

command -v magick > /dev/null || { echo "ui-reference: 'magick' (ImageMagick 7) is not installed" >&2; exit 2; }
TOLERANCE=0
[ "${UI_TEXT_EDGES:-}" != 1 ] || TOLERANCE=1
if [ -n "${UI_TEXT_EDGES:-}" ] && [ "${UI_TEXT_EDGES}" != 1 ]; then
	echo "ui-reference: UI_TEXT_EDGES is 1 (the tolerance of the text edges) or unset, not '${UI_TEXT_EDGES}'" >&2
	exit 2
fi
if [ -n "${UI_EDGE_LEVELS:-}" ] && [ "$TOLERANCE" -eq 0 ]; then
	echo "ui-reference: UI_EDGE_LEVELS has no effect without UI_TEXT_EDGES=1 (no pixel may differ by default)" >&2
	exit 2
fi
EDGE=${UI_EDGE_LEVELS:-$MAX_EDGE_LEVELS}
[[ "$EDGE" =~ ^[0-9]+$ ]] && [ "$EDGE" -le "$MAX_EDGE_LEVELS" ] || { echo "ui-reference: UI_EDGE_LEVELS is a whole number of levels, at most $MAX_EDGE_LEVELS, not '$EDGE'" >&2; exit 2; }
if [ "$MODE" = selftest ]; then
	selftest
	exit $?
fi
# The scenes of UiReferenceScenes: the only names that are ever launched, or used in a path.
KNOWN_SCENES="buttons_light buttons_dark buttons_medieval form_light form_dark form_medieval text images lists popovers dialogs motion tooltip inspector scale_150 glyph author nested_scroll layers_main layers_panel drag_ghost zoom theme_images billboard_text"
SCENES=("$@")
[ ${#SCENES[@]} -gt 0 ] || read -r -a SCENES <<< "${UI_SCENES:-$KNOWN_SCENES}"
[ ${#SCENES[@]} -gt 0 ] || { echo "ui-reference: no scene to play" >&2; exit 2; }
for scene in "${SCENES[@]}"; do
	if ! [[ "$scene" =~ ^[a-z0-9_]+$ ]] || [[ " $KNOWN_SCENES " != *" $scene "* ]]; then
		echo "ui-reference: unknown scene '$scene' (scenes: $KNOWN_SCENES)" >&2
		exit 2
	fi
done
command -v Xvfb > /dev/null || { echo "ui-reference: 'Xvfb' is not installed" >&2; exit 2; }
# the display is checked to be ours with ss: without it nothing says that the server is not somebody else's
command -v ss > /dev/null || { echo "ui-reference: 'ss' (iproute2) is not installed: it proves that the X display is our own" >&2; exit 2; }
# the scenes are drawn in the SDL3 window (lot S5.3 of gale/doc/SDL_S5.md): the pointer of X is parked outside it (below)
command -v xdotool > /dev/null || { echo "ui-reference: 'xdotool' is not installed: it parks the pointer outside the SDL window" >&2; exit 2; }
ldconfig -p 2> /dev/null | grep -q 'libSDL3\.so\.0' || [ -e /usr/lib/libSDL3.so.0 ] || [ -e /usr/lib64/libSDL3.so.0 ] \
	|| { echo "ui-reference: libSDL3.so.0 is missing (package sdl3)" >&2; exit 2; }

ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT" || exit 2
manifest=$ROOT
while [ "$manifest" != / ] && [ ! -r "$manifest/.island/manifest/java-home.sh" ]; do
	manifest=$(dirname "$manifest")
done
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
	:
elif [ -r "$manifest/.island/manifest/java-home.sh" ]; then
	. "$manifest/.island/manifest/java-home.sh"
else
	echo "ui-reference: no JAVA_HOME set, and .island/manifest/java-home.sh not found above $ROOT" >&2
	exit 2
fi
# Nothing of the machine or of the session reaches a picture: the locale and the language of the JVM are fixed, the scale of the
# screen is 1, and no option of the environment is added to the JVM (JAVA_TOOL_OPTIONS and the like).
export LC_ALL=C.UTF-8 LANG=C.UTF-8 TZ=UTC
unset LANGUAGE GDK_SCALE GDK_DPI_SCALE QT_SCALE_FACTOR QT_AUTO_SCREEN_SCALE_FACTOR J2D_UISCALE JAVA_TOOL_OPTIONS _JAVA_OPTIONS JDK_JAVA_OPTIONS
if [ ! -d target/test-classes/test/atriasoft/ewol/reference ]; then
	echo "ui-reference: the test classes are not built (mvn -o test-compile)" >&2
	exit 2
fi
CP_FILE=target/ui-reference-cp.txt
if [ ! -f "$CP_FILE" ] || [ pom.xml -nt "$CP_FILE" ]; then
	echo "ui-reference: writing the classpath ($CP_FILE)..." >&2
	# a heap for Maven: its own ceiling is added when MAVEN_OPTS has none
	case "${MAVEN_OPTS:-}" in
		*-Xmx* | *MaxRAMPercentage*) ;;
		*) export MAVEN_OPTS="${MAVEN_OPTS:-} -Xmx512m" ;;
	esac
	(/usr/bin/mvn -o -q dependency:build-classpath -Dmdep.outputFile="$CP_FILE" && touch "$CP_FILE") \
		|| { echo "ui-reference: the classpath could not be written" >&2; exit 2; }
fi
REF_DIR=${REF_DIR:-tools/ui-reference}
OUT=${OUTDIR:-target/ui-reference}
TIMEOUT=${UI_TIMEOUT:-120}
[[ "$TIMEOUT" =~ ^[0-9]+$ ]] || { echo "ui-reference: UI_TIMEOUT is a number of seconds, not '$TIMEOUT'" >&2; exit 2; }
mkdir -p "$REF_DIR/masks" "$OUT"
REF_DIR=$(cd "$REF_DIR" && pwd)
OUT=$(cd "$OUT" && pwd)
JAVA=$JAVA_HOME/bin/java
EDGES_FILE="$REF_DIR/text-edges.txt"

# Xvfb picks a free display itself and writes its number: safe for parallel runs, and never one of somebody else's (:99, :101).
DISPLAY_FILE=$(mktemp)
Xvfb -displayfd 3 -screen 0 "1280x720x24" -ac +extension GLX +render -noreset -nolisten tcp 3> "$DISPLAY_FILE" 2> "$OUT/xvfb.log" &
XVFB_PID=$!
RUN_PID=
cleanup() {
	trap - EXIT INT TERM HUP
	if [ -n "$RUN_PID" ]; then
		kill -- "-$RUN_PID" 2> /dev/null
		sleep 1
		kill -9 -- "-$RUN_PID" 2> /dev/null
	fi
	kill "$XVFB_PID" 2> /dev/null
	rm -f "$DISPLAY_FILE"
}
trap cleanup EXIT
trap 'exit 130' INT TERM HUP
for _ in $(seq 50); do
	[ -s "$DISPLAY_FILE" ] && break
	sleep 0.1
done
[ -s "$DISPLAY_FILE" ] || { echo "ui-reference: Xvfb did not start (see $OUT/xvfb.log)" >&2; exit 2; }
DISPLAY_NUMBER=$(tr -d '[:space:]' < "$DISPLAY_FILE")
case "$DISPLAY_NUMBER" in
	99 | 101) echo "ui-reference: Xvfb took the display :$DISPLAY_NUMBER, which is not ours to use" >&2; exit 2 ;;
esac
# the display is ours: its socket is held by the Xvfb we started
if ! ss -xlp 2> /dev/null | grep -F "/tmp/.X11-unix/X$DISPLAY_NUMBER " | grep -q "pid=$XVFB_PID,"; then
	echo "ui-reference: the socket of the display :$DISPLAY_NUMBER is not held by our Xvfb (pid $XVFB_PID)" >&2
	exit 2
fi
export DISPLAY=":$DISPLAY_NUMBER"
unset WAYLAND_DISPLAY
# The same pictures on every machine: the software OpenGL of Mesa, never the graphics card.
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe LP_NUM_THREADS=${LP_NUM_THREADS:-4}
# Nothing of the session of the user is reached: no session bus, no input method, no accessibility bus. The session bus is also found at
# $XDG_RUNTIME_DIR/bus: a runtime directory of its own, empty. An unset address with DISPLAY set lets libdbus autolaunch a dbus-daemon
# (on this display), which may outlive the run: an address of its own, to a socket that does not exist, so that nothing connects and
# nothing is launched.
unset XMODIFIERS GTK_IM_MODULE QT_IM_MODULE SDL_IM_MODULE
mkdir -p "$OUT/xdg" && chmod 700 "$OUT/xdg" && XDG_RUNTIME_DIR=$(cd "$OUT/xdg" && pwd) && export XDG_RUNTIME_DIR
export DBUS_SESSION_BUS_ADDRESS="unix:path=$XDG_RUNTIME_DIR/nobus" DBUS_SYSTEM_BUS_ADDRESS="unix:path=$XDG_RUNTIME_DIR/nosystembus" NO_AT_BRIDGE=1
# The scenes are drawn in the SDL3 window with its own OpenGL context (the references were drawn in AWT's: the same pictures, to the pixel):
# SDL's x11 video driver on the same Xvfb, Mesa's vendor files only, and the samples of the AWT canvas the references were drawn with (1:
# Xvfb gives SDL 4, UI_GL_SAMPLES changes it).
export SDL_VIDEO_DRIVER=x11 SDL_VIDEO_ALLOW_SCREENSAVER=1 __GLX_VENDOR_LIBRARY_NAME=mesa
EGL_VENDOR=${EGL_VENDOR_FILE:-/usr/share/glvnd/egl_vendor.d/50_mesa.json}
[ -f "$EGL_VENDOR" ] || { echo "$(basename "$0" .sh): $EGL_VENDOR is missing (package mesa): without it another EGL vendor (NVIDIA) could load a real GPU" >&2; exit 2; }
export __EGL_VENDOR_LIBRARY_FILENAMES="$EGL_VENDOR"
# The pointer of the X server starts at the middle of the screen, over the window: SDL reports it (enter, then a motion) where AWT's canvas
# reported nothing. It is parked in the corner of the screen (1280x720), outside the window.
xdotool mousemove 1279 719 || { echo "ui-reference: the pointer could not be parked outside the window" >&2; exit 2; }

# draw SCENE FILE [OPTION...]: draws the scene into FILE (twice in the run, equal); 0 when it did. The options are those of the
# application (--atlas=binary, --empty-backdrop).
draw() {
	local scene=$1 file=$2 log="$OUT/$1.log" home="$OUT/home/$1"
	shift 2
	rm -rf "$home" "$file"
	mkdir -p "$home"
	setsid timeout -k 5 "$TIMEOUT" "$JAVA" "-Xmx${UI_HEAP:-1g}" --enable-native-access=ALL-UNNAMED -Djava.awt.headless=true -Duser.home="$home" -Dewol.lang=en \
		-Duser.language=en -Duser.country=US -Duser.timezone=UTC -Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8 -Dsun.java2d.uiScale=1 \
		-Dgale.backend=gl -Dgale.window=sdl "-Dgale.gl.samples=${UI_GL_SAMPLES:-1}" -Dslf4j.internal.verbosity=WARN "-Dlogback.configurationFile=$ROOT/samples/src/resources/showcase-logback.xml" \
		-cp "target/test-classes:target/classes:$(cat "$CP_FILE")" \
		test.atriasoft.ewol.reference.UiReferenceApplication "$scene" "$file" "$@" > "$log" 2>&1 &
	RUN_PID=$!
	wait "$RUN_PID"
	local status=$?
	kill -- "-$RUN_PID" 2> /dev/null
	RUN_PID=
	if [ "$status" -ne 0 ]; then
		echo "  the scene ended with the status $status (see $log)" >&2
		grep -m1 "^FAIL" "$log" >&2
		return 1
	fi
	if [ ! -s "$file" ]; then
		echo "  no picture was written (see $log)" >&2
		return 1
	fi
	# the pictures are the ones of llvmpipe: a graphics card (or another driver) draws other pixels
	if ! grep -q "^ui-reference-run: GL_RENDERER=.*llvmpipe" "$log"; then
		echo "  the scene was not drawn by llvmpipe: $(grep -m1 '^ui-reference-run: GL_RENDERER=' "$log" || echo 'no GL_RENDERER line') (see $log)" >&2
		return 1
	fi
	if grep -q "Exception\|Error:\|ERROR" "$log"; then
		echo "  errors in $log:" >&2
		grep -n "Exception\|Error:\|ERROR" "$log" | head -3 >&2
		return 1
	fi
	return 0
}

# The bounds of the text edges of a scene: the line "SCENE CORE RING CAP OVER2" of text-edges.txt (nothing when it is not listed)
recorded_edges() {
	[ -f "$EDGES_FILE" ] || return 0
	awk -v scene="$1" '$1 == scene && $0 !~ /^#/ { print $2, $3, $4, $5 }' "$EDGES_FILE"
}

# set_edges SCENE CORE RING CAP OVER2: writes the line of the scene in text-edges.txt (the lines sorted by scene, the same in every locale)
set_edges() {
	local scene=$1 tmp
	tmp=$(mktemp)
	{
		[ -f "$EDGES_FILE" ] && grep -v "^$scene " "$EDGES_FILE" | grep -v '^#'
		echo "$scene $2 $3 $4 $5"
	} | LC_ALL=C sort -u > "$tmp"
	{
		echo "# The bounds of the tolerance of the edges of the text (UI_TEXT_EDGES=1, tools/ui-reference.sh), by scene: the mask (masks/SCENE.png) has CORE"
		echo "# pixels of partial coverage (each may differ by at most UI_EDGE_LEVELS levels, 6) and RING pixels around them (2 levels); at most CAP of"
		echo "# the pixels of the mask differ, at most OVER2 of them by more than 2 levels. Everything else, the inside of the strokes included, is 0"
		echo "# pixel. record writes CORE and RING from the render and keeps the CAP and OVER2 of a mask that did not change (measured, see"
		echo "# gale/doc/RENDER_R4_EWOL.md section 10), else 25 % and 10 % of the mask."
		echo "# scene core ring cap over2"
		cat "$tmp"
	} > "$EDGES_FILE"
	rm -f "$tmp"
}

# record_scene SCENE: draws the scene (two runs, four draws equal) and its mask, writes them into the reference folder; 0 when it did.
record_scene() {
	local scene=$1 first="$OUT/recorded-$1-1.png" second="$OUT/recorded-$1-2.png" result count levels blurs
	local base binary again mask="$OUT/recorded-$1-mask.png" counts core ring cap over2 old
	local options=()
	if ! draw "$scene" "$first"; then
		echo "FAIL     $scene (not recorded)"
		return 1
	fi
	blurs=$(sed -n 's/^ui-reference-run: BLURS_BACKDROP=//p' "$OUT/$scene.log" | tail -1)
	if ! draw "$scene" "$second"; then
		echo "FAIL     $scene (not recorded)"
		return 1
	fi
	result=$(differ "$first" "$second" "$OUT/diff-recorded-$scene.png") || { echo "FAIL     $scene ($result)"; return 1; }
	read -r count levels <<< "$result"
	if [ "$count" -ne 0 ]; then
		echo "FAIL     $scene (not recorded: two runs differ by $count pixels, up to $levels levels, see $OUT/diff-recorded-$scene.png)"
		return 1
	fi
	rm -f "$OUT/diff-recorded-$scene.png"
	# the mask: the normal atlas and the binary one, each drawn twice in two runs; a pop-up that blurs the window under its veil: with an
	# empty window under it (the blurred text of the content is not an edge of a glyph)
	base=$first
	if [ "$blurs" = true ]; then
		options=(--empty-backdrop)
		base="$OUT/recorded-$scene-empty.png"
		if ! draw "$scene" "$base" "${options[@]}"; then
			echo "FAIL     $scene (not recorded: the picture without the window under the veil was not drawn)"
			return 1
		fi
	fi
	binary="$OUT/recorded-$scene-binary.png"
	again="$OUT/recorded-$scene-binary-2.png"
	if ! draw "$scene" "$binary" --atlas=binary "${options[@]}" || ! draw "$scene" "$again" --atlas=binary "${options[@]}"; then
		echo "FAIL     $scene (not recorded: the picture of the binary atlas was not drawn)"
		return 1
	fi
	result=$(differ "$binary" "$again" "$OUT/diff-recorded-$scene.png") || { echo "FAIL     $scene ($result)"; return 1; }
	read -r count levels <<< "$result"
	if [ "$count" -ne 0 ]; then
		echo "FAIL     $scene (not recorded: two runs of the binary atlas differ by $count pixels, up to $levels levels, see $OUT/diff-recorded-$scene.png)"
		return 1
	fi
	rm -f "$OUT/diff-recorded-$scene.png"
	if ! result=$(make_mask "$base" "$binary" "$mask"); then
		echo "FAIL     $scene (not recorded: the mask of the text edges could not be made: $result)"
		return 1
	fi
	counts=$(mask_counts "$mask") || { echo "FAIL     $scene (not recorded: the mask could not be counted)"; return 1; }
	read -r core ring <<< "$counts"
	cap=$(((core + ring) / 4))
	over2=$(((core + ring) / 10))
	old=$(recorded_edges "$scene")
	if [ -n "$old" ]; then
		local oldcore oldring oldcap oldover2
		read -r oldcore oldring oldcap oldover2 <<< "$old"
		if [ "$oldcore" = "$core" ] && [ "$oldring" = "$ring" ] && [ -n "$oldcap" ] && [ -n "$oldover2" ]; then
			cap=$oldcap
			over2=$oldover2
		fi
	fi
	mv -f "$first" "$REF_DIR/$scene.png"
	mv -f "$mask" "$REF_DIR/masks/$scene.png"
	set_edges "$scene" "$core" "$ring" "$cap" "$over2"
	rm -f "$second" "$binary" "$again"
	[ "$base" = "$first" ] || rm -f "$base"
	echo "RECORDED $scene ($(stat -c %s "$REF_DIR/$scene.png") bytes, four draws equal; text edges: core $core, ring $ring pixels, at most $cap differ, $over2 over 2 levels)"
}

failed=0
echo "ui-reference: Xvfb :$DISPLAY_NUMBER (pid $XVFB_PID, its own), llvmpipe, no session bus; $( [ "$TOLERANCE" -eq 1 ] && echo "text edges: core at most $EDGE levels, ring $RING_LEVELS, mean $MEAN_LEVELS, $OUTSIDE pixels elsewhere" || echo "no tolerance: 0 pixel differs" )"
for scene in "${SCENES[@]}"; do
	if [ "$MODE" = record ]; then
		record_scene "$scene" || failed=1
		continue
	fi
	reference="$REF_DIR/$scene.png"
	if [ ! -s "$reference" ]; then
		echo "FAIL     $scene (no reference: tools/ui-reference.sh record $scene)"
		failed=1
		continue
	fi
	current="$OUT/$scene.png"
	if ! draw "$scene" "$current"; then
		echo "FAIL     $scene (not drawn)"
		failed=1
		continue
	fi
	maskfile="$REF_DIR/masks/$scene.png"
	if [ ! -s "$maskfile" ]; then
		echo "FAIL     $scene (no mask of its text edges: tools/ui-reference.sh record $scene)"
		failed=1
		continue
	fi
	bounds=$(recorded_edges "$scene")
	if [ -z "$bounds" ]; then
		echo "FAIL     $scene (not listed in text-edges.txt: tools/ui-reference.sh record $scene)"
		failed=1
		continue
	fi
	read -r core ring cap over2 <<< "$bounds"
	if [ -z "$over2" ]; then
		echo "FAIL     $scene (text-edges.txt gives '$bounds', 'CORE RING CAP OVER2' expected)"
		failed=1
		continue
	fi
	have=$(mask_counts "$maskfile")
	if [ "$have" != "$core $ring" ]; then
		echo "FAIL     $scene (the mask masks/$scene.png has core and ring '$have', text-edges.txt says '$core $ring': the mask was changed, record it again)"
		failed=1
		continue
	fi
	verdict "$scene" "$reference" "$current" "$maskfile" "$cap" "$over2" "$OUT/diff-$scene.png" || failed=1
done
exit $failed
