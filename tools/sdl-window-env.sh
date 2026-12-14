# Sourced by the tools that draw in a window on a virtual X server of their own (site-capture.sh, author-render.sh): the
# environment of the SDL3 window of lot S5.3 of gale/doc/SDL_S5.md, as tools/ui-reference.sh sets it, so that the pictures are
# the ones the AWT window drew (the window of gale is SDL3's since lot S5.4: the pictures changed by the 4 samples Xvfb gives
# SDL, a pointer over the window, and the session bus unless this is set).
#
#   . "$ROOT/tools/sdl-window-env.sh"
#   sdl_window_require TOOL                 before the virtual X server starts: exits 2 without xdotool or libSDL3
#   sdl_window_env TOOL RUNDIR X Y          once DISPLAY is the server's own: the environment, and the pointer parked at X,Y
#   java ... -Dgale.window=sdl -Dgale.gl.samples=1 ...      the options of the JVM (one sample: the canvas of AWT)
#
# RUNDIR is a folder of the caller's own (empty, private): it becomes the XDG_RUNTIME_DIR of the run.

sdl_window_require() {
	command -v xdotool > /dev/null || { echo "$1: 'xdotool' is not installed: it parks the pointer outside the SDL window" >&2; exit 2; }
	ldconfig -p 2> /dev/null | grep -q 'libSDL3\.so\.0' || [ -e /usr/lib/libSDL3.so.0 ] || [ -e /usr/lib64/libSDL3.so.0 ] \
		|| { echo "$1: libSDL3.so.0 is missing (package sdl3): the window of gale is SDL3's" >&2; exit 2; }
}

sdl_window_env() {
	# Nothing of the session of the user is reached: no session bus, no input method, no accessibility bus. The session bus is also found
	# at $XDG_RUNTIME_DIR/bus: a runtime directory of its own, empty. An unset address with DISPLAY set lets libdbus autolaunch a
	# dbus-daemon (on this display), which may outlive the run: an address of its own, to a socket that does not exist.
	unset XMODIFIERS GTK_IM_MODULE QT_IM_MODULE SDL_IM_MODULE
	chmod 700 "$2" && XDG_RUNTIME_DIR=$2 && export XDG_RUNTIME_DIR
	export DBUS_SESSION_BUS_ADDRESS="unix:path=$XDG_RUNTIME_DIR/nobus" DBUS_SYSTEM_BUS_ADDRESS="unix:path=$XDG_RUNTIME_DIR/nosystembus" NO_AT_BRIDGE=1
	# SDL's x11 video driver on the same server, Mesa's vendor files only
	export SDL_VIDEO_DRIVER=x11 SDL_VIDEO_ALLOW_SCREENSAVER=1 __GLX_VENDOR_LIBRARY_NAME=mesa
	EGL_VENDOR=${EGL_VENDOR_FILE:-/usr/share/glvnd/egl_vendor.d/50_mesa.json}
	[ -f "$EGL_VENDOR" ] || { echo "$1: $EGL_VENDOR is missing (package mesa): without it another EGL vendor (NVIDIA) could load a real GPU" >&2; exit 2; }
	export __EGL_VENDOR_LIBRARY_FILENAMES="$EGL_VENDOR"
	# The pointer of the server starts at the middle of the screen, over the window: SDL reports it (enter, then a motion) where AWT's
	# canvas reported nothing. It is parked in a corner of the screen, outside the window.
	xdotool mousemove "$3" "$4" || { echo "$1: the pointer could not be parked outside the window" >&2; exit 2; }
}
