#!/usr/bin/env bash
# The whole window of ewol on the Vulkan device (lot R4.2f of gale/doc/RENDER_R4_EWOL.md): the scenes of the reference images
# (tools/ui-reference, UiReferenceApplication) played headless under -Dgale.backend=vulkan -Dgale.window=headless on lavapipe, with the
# validation layer and its synchronization validation (-Dgale.debug=true), a window of 1 sample (the GL window of Xvfb has 1), and compared
# with the OpenGL references of the folder. Lavapipe only (VK_DRIVER_FILES, implicit layers off): never a real GPU. No X server.
#
#   tools/ui-reference-vulkan.sh [SCENE...]    plays the scenes (without SCENE: all) and compares
#
# What passes, for each scene: the run ends with the status 0 and the two draws of the run are the same, 0 message of the validation layer,
# the alpha of the picture is 255 everywhere (decision Q-R4-17), and the picture differs from the OpenGL reference by at most VK_PIXELS pixels
# (a pixel differs when a channel differs at all) and VK_LEVELS levels. Measured on lavapipe against llvmpipe: 12 scenes at 0 px, 8 at 9 px or less
# (1 level: the edges of the text), and three scenes whose differences are single rows and columns, bounded region by region below
# (buttons_medieval 138 px, drag_ghost 126 px, theme_images 256 px: the causes are stated there).
# billboard_text (the label of the editors under a perspective, drawMatrix(projection, camera, model, depth)) is played here since lot R4.6f: the
# facade path it needed is gone. Measured on lavapipe against llvmpipe: 13 pixels, 1 level (the edges of the glyphs), with the depth of ewol.text.depth.
# Needs a build of the module with its test classes (mvn -o test-compile), ImageMagick 7 (magick), lavapipe and the Khronos validation layer.
# Exit status: 0 when everything passed, 1 otherwise, 2 for a missing tool.
#
# Environment:
#   OUTDIR=DIR        where the pictures and the logs go (default target/ui-reference-vulkan)
#   GALE_VK_ICD=FILE  the lavapipe ICD file (default /usr/share/vulkan/icd.d/lvp_icd.json)
#   UI_TIMEOUT=S      seconds a scene may take before it is killed (default 120)
#   VK_PIXELS=N, VK_LEVELS=N   the default bounds against the reference (12 and 1), and for the rest of a scene with regions: its own (0 and 0)
set -u
cd "$(dirname "$0")/.." || exit 2
ROOT=$(pwd)
[ -n "${JAVA_HOME:-}" ] || . ../.island/manifest/java-home.sh
command -v magick > /dev/null || { echo "ui-reference-vulkan: ImageMagick 7 ('magick') is not installed" >&2; exit 2; }
LAVAPIPE=${GALE_VK_ICD:-/usr/share/vulkan/icd.d/lvp_icd.json}
[ -f "$LAVAPIPE" ] || { echo "ui-reference-vulkan: $LAVAPIPE is missing (package vulkan-swrast)" >&2; exit 2; }
[[ "$(basename "$LAVAPIPE")" == lvp_icd* ]] || { echo "ui-reference-vulkan: $LAVAPIPE is not lavapipe's ICD: never a real GPU" >&2; exit 2; }
[ -f /usr/share/vulkan/explicit_layer.d/VkLayer_khronos_validation.json ] \
	|| { echo "ui-reference-vulkan: the validation layer is missing (package vulkan-validation-layers)" >&2; exit 2; }
[ -d target/test-classes/test/atriasoft/ewol/reference ] || { echo "ui-reference-vulkan: the test classes are not built (mvn -o test-compile)" >&2; exit 2; }
CP_FILE=target/ui-reference-cp.txt
if [ ! -f "$CP_FILE" ] || [ pom.xml -nt "$CP_FILE" ]; then
	MAVEN_OPTS="${MAVEN_OPTS:--Xmx512m}" /usr/bin/mvn -o -q dependency:build-classpath -Dmdep.outputFile="$CP_FILE" -Dmdep.includeScope=test \
		${MAVEN_ARGS:-} && touch "$CP_FILE" || { echo "ui-reference-vulkan: the classpath could not be written" >&2; exit 2; }
fi
KNOWN_SCENES="buttons_light buttons_dark buttons_medieval form_light form_dark form_medieval text images lists popovers dialogs motion tooltip inspector scale_150 glyph author nested_scroll layers_main layers_panel drag_ghost zoom theme_images billboard_text"
SCENES=("$@")
[ ${#SCENES[@]} -gt 0 ] || read -r -a SCENES <<< "$KNOWN_SCENES"
for scene in "${SCENES[@]}"; do
	[[ " $KNOWN_SCENES " == *" $scene "* ]] || { echo "ui-reference-vulkan: unknown scene '$scene' (scenes: $KNOWN_SCENES)" >&2; exit 2; }
done
REF_DIR=${REF_DIR:-tools/ui-reference}
OUT=${OUTDIR:-target/ui-reference-vulkan}
TIMEOUT=${UI_TIMEOUT:-120}
rm -rf "$OUT"
mkdir -p "$OUT"
OUT=$(cd "$OUT" && pwd)
JAVA=$JAVA_HOME/bin/java
export LC_ALL=C.UTF-8 LANG=C.UTF-8 TZ=UTC
unset LANGUAGE GDK_SCALE GDK_DPI_SCALE J2D_UISCALE JAVA_TOOL_OPTIONS _JAVA_OPTIONS JDK_JAVA_OPTIONS
unset DISPLAY WAYLAND_DISPLAY VK_ICD_FILENAMES VK_ADD_DRIVER_FILES VK_INSTANCE_LAYERS VK_LOADER_LAYERS_ENABLE GALE_VK_ALLOW_GPU
export VK_DRIVER_FILES="$LAVAPIPE"
export VK_LOADER_LAYERS_DISABLE='~implicit~'
export VK_KHRONOS_VALIDATION_VALIDATE_SYNC=true
export LP_NUM_THREADS=${LP_NUM_THREADS:-4}

VK_PIXELS=${VK_PIXELS:-12}
VK_LEVELS=${VK_LEVELS:-1}
# The scenes that differ from OpenGL somewhere, region by region. REGIONS_scene is "NAME|X,Y,W,H/X,Y,W,H|PIXELS|LEVELS;..." (pixels of the
# picture, origin at the top left: at most PIXELS pixels of the rectangles differ, by at most LEVELS levels); REST_scene is "PIXELS LEVELS",
# what is allowed everywhere else (default VK_PIXELS VK_LEVELS: the edges of the text). Measured on lavapipe against llvmpipe (lot R4.2g):
# - buttons_medieval, a single row of pixels (y = 240, x from 212 to 372, in 9 runs of 7 to 26 pixels: 135 pixels, up to 19 levels), and 3
#   isolated pixels at 1 level (296, 228), (541, 163) and (541, 168). The row is the line where the frame of a themed button is cut, at a
#   pixel row the two drivers sample on either side of a texel tie (most likely, as for the seam of theme_images: the measure shows rows
#   and columns of one pixel and nothing else, which a layout or a lost draw would not give);
# - drag_ghost, two rows (y = 183 and y = 214, x from 91 to 153: 63 pixels each, 5 levels), the top and the bottom edge of the ghost of the
#   dragged item, in the same way (most likely: one pixel row, 5 levels of its translucency);
# - theme_images, the joins of textures sampled by the nearest texel: one-pixel lines (columns x = 435 to 500, rows y = 97, 110, 159, 280 and the
#   dotted column x = 407) that fall a texel apart on lavapipe at 2.5 times the size of the image (256 pixels, up to 168 levels). The seam is
#   masked below; outside of the masks the three scenes are identical to OpenGL, to the pixel (0, 0): a missing draw or a moved widget would
#   show there.
REGIONS_buttons_medieval="row|200,239,180,3|140|19;dots|290,226,10,5/538,160,8,12|4|1"
REST_buttons_medieval="0 0"
REGIONS_drag_ghost="top|88,181,70,5/88,212,70,5|130|5"
REST_drag_ghost="0 0"
REST_billboard_text="13 1"
REGIONS_theme_images="seam|434,66,18,37/479,66,23,30/380,96,32,27/332,279,38,3/220,279,94,3/406,183,3,94/589,158,33,3/380,158,10,3|265|170"
REST_theme_images="0 0"

# rects X,Y,W,H/X,Y,W,H ... -> the "-draw" arguments that paint them black, and the rectangles one per line
black_out() {
	local rect x y w h args=()
	for rect in ${1//\// }; do
		IFS=, read -r x y w h <<< "$rect"
		args+=(-draw "rectangle $x,$y $((x + w - 1)),$((y + h - 1))")
	done
	printf '%s\0' "${args[@]}"
}

# region_diff REFERENCE PICTURE RECTS: "COUNT LEVELS" inside the rectangles (the sum of the counts, the largest level)
region_diff() {
	local rect x y w h count=0 levels=0 c l
	for rect in ${3//\// }; do
		IFS=, read -r x y w h <<< "$rect"
		magick "$1" -alpha off -crop "${w}x${h}+${x}+${y}" +repage "$OUT/.a.png"
		magick "$2" -alpha off -crop "${w}x${h}+${x}+${y}" +repage "$OUT/.b.png"
		read -r c l <<< "$(differ "$OUT/.a.png" "$OUT/.b.png")"
		count=$((count + c))
		[ "$l" -gt "$levels" ] && levels=$l
	done
	echo "$count $levels"
}

# rest_diff REFERENCE PICTURE RECTS: "COUNT LEVELS" outside the rectangles (painted black in both)
rest_diff() {
	local args=()
	while IFS= read -r -d '' a; do args+=("$a"); done < <(black_out "$3")
	magick "$1" -alpha off -fill black "${args[@]}" "$OUT/.a.png"
	magick "$2" -alpha off -fill black "${args[@]}" "$OUT/.b.png"
	differ "$OUT/.a.png" "$OUT/.b.png"
}

RUN_PID=
cleanup() {
	trap - EXIT INT TERM HUP
	if [ -n "$RUN_PID" ]; then
		kill -- "-$RUN_PID" 2> /dev/null
		sleep 1
		kill -9 -- "-$RUN_PID" 2> /dev/null
	fi
}
trap cleanup EXIT
trap 'exit 130' INT TERM HUP

FAILED=0
fail() {
	echo "FAIL     $*"
	FAILED=1
}

# differ A B: prints "COUNT LEVELS" (the alpha is not compared: it is checked apart)
differ() {
	local out
	out=$(magick "$1" -alpha off "$2" -alpha off -colorspace sRGB -compose difference -composite -precision 16 \
		-format 'levels=%[fx:round(maxima*255)]\n' -write info: -threshold 0 -format 'count=%[fx:round(mean*w*h)]\n' info: 2>&1) || { echo "? ?"; return 1; }
	echo "$(sed -n 's/^count=//p' <<< "$out") $(sed -n 's/^levels=//p' <<< "$out")"
}

for scene in "${SCENES[@]}"; do
	file="$OUT/$scene.png"
	log="$OUT/$scene.log"
	home="$OUT/home/$scene"
	mkdir -p "$home"
	setsid timeout -k 5 "$TIMEOUT" "$JAVA" -Xmx1g --enable-native-access=ALL-UNNAMED -Djava.awt.headless=true -Duser.home="$home" -Dewol.lang=en \
		-Duser.language=en -Duser.country=US -Duser.timezone=UTC -Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8 -Dsun.java2d.uiScale=1 \
		-Dslf4j.internal.verbosity=WARN "-Dlogback.configurationFile=$ROOT/samples/src/resources/showcase-logback.xml" \
		-Dgale.debug=true -Dgale.backend=vulkan -Dgale.window=headless -Dgale.vk.device=cpu -Dgale.vk.windowSamples=1 -Dgale.vk.pipelineCache=off \
		-cp "target/test-classes:target/classes:$(cat "$CP_FILE")" \
		test.atriasoft.ewol.reference.UiReferenceApplication "$scene" "$file" > "$log" 2>&1 &
	RUN_PID=$!
	wait "$RUN_PID"
	status=$?
	kill -- "-$RUN_PID" 2> /dev/null
	RUN_PID=
	if [ "$status" -ne 0 ] || [ ! -s "$file" ]; then
		fail "$scene: the run ended with the status $status (see $log)"
		continue
	fi
	# the messages of the validation layer (and the errors of gale) reach the log through VkDebugMessenger; the loader's own lines do not count
	messages=$(grep -E "^[0-9:.]+ (WARN|ERROR) +o.a.g.r.v.VkDebugMessenger" "$log" | grep -vc "Loader Message")
	if [ "$messages" != 0 ]; then
		fail "$scene: $messages messages of the validation layer (see $log)"
		continue
	fi
	if [ ! -f "$REF_DIR/$scene.png" ]; then
		fail "$scene: no reference picture $REF_DIR/$scene.png"
		continue
	fi
	not=$(magick "$file" -alpha extract -threshold 99.9% -negate -format '%[fx:round(mean*w*h)]' info:)
	if [ "$not" != 0 ]; then
		fail "$scene: $not pixels with an alpha under 255"
		continue
	fi
	regions_var=REGIONS_$scene
	rest_var=REST_$scene
	read -r max_pixels max_levels <<< "${!rest_var:-$VK_PIXELS $VK_LEVELS}"
	if [ -z "${!regions_var:-}" ]; then
		read -r count levels <<< "$(differ "$REF_DIR/$scene.png" "$file")"
		if [ "$count" != "?" ] && [ "$count" -le "$max_pixels" ] && [ "$levels" -le "$max_levels" ]; then
			echo "PASS     $scene: 0 validation message, alpha 255, $count pixels differ from OpenGL (at most $max_pixels), the largest by $levels levels (at most $max_levels)"
		else
			fail "$scene: $count pixels differ from OpenGL (at most $max_pixels), the largest by $levels levels (at most $max_levels)"
		fi
		continue
	fi
	# region by region: each region within its own bound, and what is outside all of them within the bound of the rest
	summary=
	all=
	ok=1
	IFS=';' read -r -a regions <<< "${!regions_var}"
	for region in "${regions[@]}"; do
		IFS='|' read -r name rects r_pixels r_levels <<< "$region"
		all="$all${all:+/}$rects"
		read -r count levels <<< "$(region_diff "$REF_DIR/$scene.png" "$file" "$rects")"
		summary="$summary $name $count px (at most $r_pixels), $levels levels (at most $r_levels);"
		if [ "$count" = "?" ] || [ "$count" -gt "$r_pixels" ] || [ "$levels" -gt "$r_levels" ]; then
			ok=0
		fi
	done
	read -r count levels <<< "$(rest_diff "$REF_DIR/$scene.png" "$file" "$all")"
	summary="$summary the rest $count px (at most $max_pixels), $levels levels (at most $max_levels)"
	if [ "$count" = "?" ] || [ "$count" -gt "$max_pixels" ] || [ "$levels" -gt "$max_levels" ]; then
		ok=0
	fi
	if [ "$ok" = 1 ]; then
		echo "PASS     $scene: 0 validation message, alpha 255, region by region:$summary"
	else
		fail "$scene: region by region:$summary"
	fi
done
exit "$FAILED"
