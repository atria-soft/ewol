#!/usr/bin/env bash
# The whole window of ewol on the Vulkan device (lot R4.2f of gale/doc/RENDER_R4_EWOL.md): the scenes of the reference images
# (tools/ui-reference, UiReferenceApplication) played headless under -Dgale.backend=vulkan -Dgale.window=headless on lavapipe, with the
# validation layer and its synchronization validation (-Dgale.debug=true), a window of 1 sample (the GL window of Xvfb has 1), and compared
# with the OpenGL references of the folder. Lavapipe only (VK_DRIVER_FILES, implicit layers off): never a real GPU. No X server.
#
#   tools/ui-reference-vulkan.sh [SCENE...]    plays the scenes (without SCENE: all but billboard_text) and compares
#
# What passes, for each scene: the run ends with the status 0 and the two draws of the run are the same, 0 message of the validation layer,
# the alpha of the picture is 255 everywhere (decision Q-R4-17), and the picture differs from the OpenGL reference by at most VK_PIXELS pixels
# (a pixel differs when a channel differs at all) and VK_LEVELS levels. Measured on lavapipe against llvmpipe: 12 scenes at 0 px, 8 at 9 px or less
# (1 level: the edges of the text), buttons_medieval 138 px (19 levels), drag_ghost 126 px (5 levels), theme_images 256 px (168 levels: one-pixel
# lines at the joins of textures sampled by the nearest texel, which fall a texel apart on lavapipe); the bounds below sit just above them.
# billboard_text is the scene of the editors' path of the facade (OpenGL.push), which a Vulkan window refuses: it is not played here.
# Needs a build of the module with its test classes (mvn -o test-compile), ImageMagick 7 (magick), lavapipe and the Khronos validation layer.
# Exit status: 0 when everything passed, 1 otherwise, 2 for a missing tool.
#
# Environment:
#   OUTDIR=DIR        where the pictures and the logs go (default target/ui-reference-vulkan)
#   GALE_VK_ICD=FILE  the lavapipe ICD file (default /usr/share/vulkan/icd.d/lvp_icd.json)
#   UI_TIMEOUT=S      seconds a scene may take before it is killed (default 120)
#   VK_PIXELS=N, VK_LEVELS=N   the default bounds against the reference (12 and 1)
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
KNOWN_SCENES="buttons_light buttons_dark buttons_medieval form_light form_dark form_medieval text images lists popovers dialogs motion tooltip inspector scale_150 glyph author nested_scroll layers_main layers_panel drag_ghost zoom theme_images"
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
# the scenes that differ more, "PIXELS LEVELS" (see the measures above)
bounds() {
	case $1 in
		buttons_medieval) echo "170 25" ;;
		drag_ghost) echo "160 8" ;;
		theme_images) echo "300 180" ;;
		*) echo "$VK_PIXELS $VK_LEVELS" ;;
	esac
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
	setsid timeout -k 5 "$TIMEOUT" "$JAVA" -Xmx1g --enable-native-access=ALL-UNNAMED -Duser.home="$home" -Dewol.lang=en \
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
	read -r count levels <<< "$(differ "$REF_DIR/$scene.png" "$file")"
	read -r max_pixels max_levels <<< "$(bounds "$scene")"
	if [ "$count" != "?" ] && [ "$count" -le "$max_pixels" ] && [ "$levels" -le "$max_levels" ]; then
		echo "PASS     $scene: 0 validation message, alpha 255, $count pixels differ from OpenGL (at most $max_pixels), the largest by $levels levels (at most $max_levels)"
	else
		fail "$scene: $count pixels differ from OpenGL (at most $max_pixels), the largest by $levels levels (at most $max_levels)"
	fi
done
exit "$FAILED"
