/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.compositing.BackgroundImage;
import org.atriasoft.ewol.compositing.BorderImage;
import org.atriasoft.ewol.compositing.Gradient;

/**
 * The keys a style of a theme may set: each with its type, an example and the widgets that read it. A theme is checked
 * against them (an unknown key is reported with the nearest known one, a value of the wrong type with the way to write
 * it), and {@code doc/THEME_KEYS.md} is generated from them ({@link #markdown(Theme)}).
 * <p>
 * A widget of an application that reads keys of its own declares them once, before its theme is read:
 * {@code ThemeKeys.declare("Gauge", "needle-color", ThemeKeys.Type.COLOR)}; else they are reported as unknown.
 */
public final class ThemeKeys {
	/** What a key holds: how it is written, and how its value is checked. */
	public enum Type {
		/** A color: {@code #RRGGBB}, a name, {@code @palette}, {@code mix(...)}, {@code alpha(...)}. */
		COLOR("color", "\"#3B82F6\""),
		/** A color or a gradient. */
		PAINT("color or gradient", "\"linear-gradient(to bottom, #FFFFFF, #E5E7EB)\""),
		/** A number of logical pixels (or a count, a scale), or {@code @metric}. */
		NUMBER("number", "8"),
		/** One number for the four sides, {@code [vertical, horizontal]} or {@code [top, right, bottom, left]}. */
		INSETS("insets", "[4, 8]"),
		/** One number for the four corners, or {@code [topLeft, topRight, bottomRight, bottomLeft]}. */
		RADIUS("radius", "[6, 6, 0, 0]"),
		/** {@code y} (down) or {@code [x, y]}. */
		OFFSET("offset", "[0, 2]"),
		/** {@code true} or {@code false}. */
		BOOLEAN("boolean", "true"),
		/** One word of a list. */
		WORD("word", null),
		/** A text read by its own parser (an image, a font, a shape, a transition, a sound...): checked as it is read. */
		PARSED("text", null);

		private final String label;
		private final String example;

		Type(final String label, final String example) {
			this.label = label;
			this.example = example;
		}

		/** The name of the type, in the reference. */
		public String getLabel() {
			return this.label;
		}
	}

	/**
	 * A key of the styles.
	 * @param name its name, as written in the theme
	 * @param type what it holds
	 * @param example a value, as written in a theme file
	 * @param words the words a {@link Type#WORD} key takes (empty for another type)
	 * @param readers the widgets and styles that read it
	 * @param group the part of the reference where it is described
	 */
	public record Key(
			String name,
			Type type,
			String example,
			List<String> words,
			Set<String> readers,
			String group) {}

	/** The keys, by name, in the order of the reference. */
	private static final Map<String, Key> KEYS = new LinkedHashMap<>();
	/** The names of the keys of the application ({@link #declare}), read without a lock at each fallback of a style. */
	private static final Set<String> APPLICATION_KEYS = ConcurrentHashMap.newKeySet();
	/** The groups of the reference, in order: their title and what they say. */
	private static final Map<String, String> GROUPS = new LinkedHashMap<>();

	private static final String BOX = "Every box";
	private static final String SHAPES = "Shapes";
	private static final String IMAGES = "Images";
	private static final String TEXT = "Text";
	private static final String MOTION = "Motion";
	private static final String SOUND = "Sound";
	private static final String WIDGETS = "Keys of a widget";

	/** The colors of the stock palettes, in the order of the reference, with what each is for. */
	private static final Map<String, String> PALETTE = new LinkedHashMap<>();

	static {
		PALETTE.put("background", "the window, behind everything (a game view's placeholder too)");
		PALETTE.put("surface", "cards, panels, controls: what the text is written on");
		PALETTE.put("surfaceRaised", "what floats over the surface: menus, popups, toasts, dialogs");
		PALETTE.put("surfaceVariant", "quiet fills: secondary buttons, table headers, badges, disabled tracks");
		PALETTE.put("border", "the frame of a surface: cards, separators");
		PALETTE.put("borderControl", "the frame of a button");
		PALETTE.put("borderStrong", "the frame of an entry, a select, a tick, a radio (3:1 on `surface`)");
		PALETTE.put("text", "the text");
		PALETTE.put("textMuted", "secondary text: hints, captions, placeholders");
		PALETTE.put("textDisabled", "the text of a disabled widget");
		PALETTE.put("primary", "the one accent, as a fill (primary button, slider, tick)");
		PALETTE.put("onPrimary", "the text on `primary`");
		PALETTE.put("primaryText", "the accent written on the surfaces (flat buttons, links)");
		PALETTE.put("danger", "a destructive action, as a fill");
		PALETTE.put("onDanger", "the text on `danger`");
		PALETTE.put("dangerText", "the danger color written on the surfaces (an error message)");
		PALETTE.put("success", "a success, as a fill (a toast)");
		PALETTE.put("onSuccess", "the text on `success`");
		PALETTE.put("warning", "a warning, as a fill");
		PALETTE.put("onWarning", "the text on `warning`");
		PALETTE.put("info", "an information, as a fill");
		PALETTE.put("onInfo", "the text on `info`");
		PALETTE.put("focus", "the focus ring");
		PALETTE.put("hover", "the veil of a hovered row or flat button");
		PALETTE.put("pressed", "the veil of a pressed row or flat button");
		PALETTE.put("shade", "what solid fills darken toward when hovered or pressed");
		PALETTE.put("selection", "a selected row, a checked flat button");
		PALETTE.put("selectionStrong", "a selected row of the focused list, the selected text");
		PALETTE.put("disabled", "the fill of a disabled control");
		PALETTE.put("overlay", "the veil behind a dialog");
		PALETTE.put("shadow", "the shadow of the raised surfaces");
		PALETTE.put("scrollbarThumb", "the thumb of a scroll bar");
		PALETTE.put("scrollbarThumbHover", "the thumb of a scroll bar under the pointer");
		PALETTE.put("tooltip", "the card of a tooltip (inverted: dark in light)");
		PALETTE.put("onTooltip", "the text of a tooltip");
		PALETTE.put("folder", "the folder icon of the file chooser");
		PALETTE.put("checkerLight", "the light squares under a transparent color");
		PALETTE.put("checkerDark", "the dark squares under a transparent color");
		PALETTE.put("fileImage", "the icon of an image file");
		PALETTE.put("fileCode", "the icon of a source file");
		PALETTE.put("fileDocument", "the icon of a document");
		PALETTE.put("fileArchive", "the icon of an archive");
		PALETTE.put("fileAudio", "the icon of a sound file");
		PALETTE.put("fileVideo", "the icon of a video file");
	}

	/**
	 * The colors of the stock palettes ({@code light}, {@code dark}) with their role, in the order of the reference: the
	 * names a theme pack sets to recolor ewol. An application's own colors (a game view, a team color) are entries it
	 * adds to its pack's palette, read with {@code ThemeManager.get().color(name)} or {@code @name} in a style.
	 * @return name to role, unmodifiable
	 */
	public static Map<String, String> paletteRoles() {
		return Collections.unmodifiableMap(PALETTE);
	}

	static {
		group(BOX, "Read by `Box` and every box (`Button`, `TextField`, `TextArea`, `Select`, `CheckMark`, `Section`, `Dialog.*`, "
				+ "`*.frame`, `Toast`, `Tooltip`...).");
		final String box = "every box";
		paint(BOX, box, "background", "border-color", "text-color");
		key(BOX, box, "border-width", Type.INSETS, null);
		key(BOX, box, "border-radius", Type.RADIUS, null);
		key(BOX, box, "padding", Type.INSETS, "[6, 12]");
		key(BOX, box, "margin", Type.INSETS, "[4, 8, 12, 8]");
		// the focus ring of the themes: around the frame of a box, around the cursor of a slider, on the edges of a list
		final String ring = "every box, Slider, AbstractCellList, TreeView, FileList";
		key(BOX, ring, "outline-color", Type.COLOR, "\"alpha(@primary, 0.5)\"");
		key(BOX, ring, "outline-width", Type.NUMBER, "2");
		key(BOX, ring, "outline-offset", Type.NUMBER, "4");
		key(BOX, box, "shadow-color", Type.COLOR, "\"@shadow\"");
		key(BOX, box, "shadow-blur", Type.NUMBER, "12");
		key(BOX, box, "shadow-offset", Type.OFFSET, null);
		key(BOX, box, "glow-color", Type.COLOR, "\"alpha(@primary, 0.6)\"");
		key(BOX, box, "glow-blur", Type.NUMBER, "10");
		key(BOX, box, "glow-spread", Type.NUMBER, "2");
		key(BOX, "CheckBox, RadioButton, Switch, KeyField, Section, Dialog.footer, ColorPicker.swatches, Spinner, Chip, Rating, PinInput, Calendar, Chart, Sunburst, Timer, FileUpload, FileUpload.row, Toolbar",
				"gap",
				Type.NUMBER, "8");

		group(SHAPES, "The contour of a box (THEMES.md, \"Shapes\"); read in the normal state only.");
		key(SHAPES, box, Theme.SHAPE_KEY, Type.PARSED, "\"hexagon\", \"polygon(0 0, 100% 0, 50% 100%)\"");
		key(SHAPES, box, Theme.CORNER_SHAPE_KEY, Type.PARSED, "\"bevel round bevel round\"");

		group(IMAGES, "Images of a box (THEMES.md, \"Images\"); a path is resolved by `Theme.fileUri`, relative to the "
				+ "theme pack.");
		key(IMAGES, box, BorderImage.KEY, Type.PARSED, "\"url(frame.png) 24 fill / 24px round\"");
		key(IMAGES, box, BorderImage.SOURCE_KEY, Type.PARSED, "\"url(frame-hover.png)\"");
		key(IMAGES, box, BorderImage.SLICE_KEY, Type.PARSED, "\"24 fill\"");
		key(IMAGES, box, BorderImage.WIDTH_KEY, Type.PARSED, "\"24px\"");
		key(IMAGES, box, BorderImage.REPEAT_KEY, Type.PARSED, "\"round stretch\"");
		key(IMAGES, box, BackgroundImage.KEY, Type.PARSED, "\"url(tile.png)\"");
		key(IMAGES, box, BackgroundImage.SIZE_KEY, Type.PARSED, "\"cover\", \"32px\"");
		key(IMAGES, box, BackgroundImage.REPEAT_KEY, Type.PARSED, "\"no-repeat\"");
		key(IMAGES, box, BackgroundImage.POSITION_KEY, Type.PARSED, "\"center\", \"25% 75%\"");
		words(IMAGES, box, Theme.IMAGE_RENDERING_KEY, "auto", "smooth", "pixelated", "crisp-edges");

		group(TEXT, "The font and the effects of a text (THEMES.md, \"Text\"), inherited: a label takes the value of the "
				+ "nearest style, from its own up, that sets the key.");
		final String text = "Label, inherited from any style";
		key(TEXT, text, "font-size", Type.NUMBER, "15");
		key(TEXT, text, "font-bold", Type.BOOLEAN, null);
		key(TEXT, text, Theme.FONT_FAMILY_KEY, Type.PARSED, "\"url(fonts/medieval.svg), \\\"FreeSherif\\\", serif\"");
		key(TEXT, text, Theme.FONT_WEIGHT_KEY, Type.PARSED, "\"bold\", \"600\"");
		words(TEXT, text, Theme.FONT_STYLE_KEY, "normal", "italic", "oblique");
		key(TEXT, text, Theme.LETTER_SPACING_KEY, Type.PARSED, "\"2px\"");
		words(TEXT, text, Theme.TEXT_TRANSFORM_KEY, "none", "uppercase", "lowercase");
		key(TEXT, text, Theme.TEXT_SHADOW_KEY, Type.PARSED, "\"2px 2px 3px alpha(#000000, 0.6)\"");
		key(TEXT, text, Theme.TEXT_STROKE_KEY, Type.PARSED, "\"2px #3E2804\"");
		key(TEXT, text, Theme.TEXT_STROKE_SHORT_KEY, Type.PARSED, "\"1px @text\"");

		group(MOTION, "Transitions between states and the opening of overlays (THEMES.md, \"Motion and sound\").");
		key(MOTION, box, Transition.KEY, Type.PARSED, "\"background 150ms ease-out, glow-color 300ms\"");
		key(MOTION, box, Transition.PROPERTY_KEY, Type.PARSED, "\"background, border-color\"");
		key(MOTION, box, Transition.DURATION_KEY, Type.PARSED, "\"150ms, 0.3s\"");
		key(MOTION, box, Transition.TIMING_KEY, Type.PARSED, "\"ease-out\"");
		key(MOTION, box, Transition.DELAY_KEY, Type.PARSED, "\"50ms\"");
		final String overlays = "Popup, Dialog, Menu, SelectPopup, Popover, Toast, RadialMenu, CommandPalette, Tour";
		key(MOTION, overlays, OpenAnimation.OPEN_KEY, Type.PARSED, "\"fade scale(0.96) 150ms ease-out\"");
		key(MOTION, overlays, OpenAnimation.CLOSE_KEY, Type.PARSED, "\"fade 100ms ease-in\"");
		key(MOTION, "Carousel", OpenAnimation.SLIDE_KEY, Type.PARSED, "\"slide 300ms ease-in-out\", \"none\"");
		key(MOTION, "Accordion", OpenAnimation.SLIDE_KEY, Type.PARSED, "\"slide 200ms ease-out\", \"none\"");
		key(MOTION, "Drawer, Drawer.veil", OpenAnimation.SLIDE_KEY, Type.PARSED, "\"slide 220ms ease-out\", \"none\"");
		key(MOTION, "Sidebar", OpenAnimation.SLIDE_KEY, Type.PARSED, "\"slide 200ms ease-out\", \"none\"");

		group(SOUND, "The sounds of the interface, played by the application's `SoundPlayer` (a path is resolved by "
				+ "`Theme.fileUri`).");
		key(SOUND, "Button, every box under the pointer", SoundPlayer.HOVER_KEY, Type.PARSED, "\"url(sounds/hover.wav)\"");
		key(SOUND, "Button, MenuItem", SoundPlayer.CLICK_KEY, Type.PARSED, "\"sounds/click.wav\"");
		key(SOUND, overlays, SoundPlayer.OPEN_KEY, Type.PARSED, "\"url(sounds/open.wav)\"");
		key(SOUND, overlays, SoundPlayer.CLOSE_KEY, Type.PARSED, "\"url(sounds/close.wav)\"");
		key(SOUND, "TextField, TextArea, NumberField", SoundPlayer.ERROR_KEY, Type.PARSED, "\"none\"");

		group(WIDGETS, "The keys a widget reads besides the box keys (THEMES.md, \"Style keys of the widgets\").");
		colors("SvgLabel, ege's LabLabel (the color file color/Label.json)", "foreground");
		colors("TextField, TextArea, ListView", "placeholder-color");
		colors("TextField, TextArea, CodeBlock, Console", "selection-color");
		colors("TextField, TextArea", "selection-text-color");
		colors("TextField, TextArea, CodeBlock, Slider, ColorPicker.plane, ColorPicker.strip", "cursor-color");
		key(WIDGETS, "TextField", "password-char", Type.PARSED, "\"•\", \"*\"");
		key(WIDGETS, "TextField", "reveal-size", Type.NUMBER, "16");
		key(WIDGETS, "Form", "required-mark", Type.PARSED, "\" *\"");
		words(WIDGETS, "Popup, Dialog, CommandPalette, ConsoleDropDown", "placement", "center", "top-left", "top", "top-right", "left",
				"right", "bottom-left", "bottom", "bottom-right");
		key(WIDGETS, "Popup, Dialog, CommandPalette, ConsoleDropDown", "window-margin", Type.INSETS, "20");
		key(WIDGETS, "Dialog, Drawer.veil (a pop-up with a veil)", "backdrop-blur", Type.NUMBER, "8, 0");
		colors("CodeBlock", "token-keyword", "token-type", "token-constant", "token-string", "token-number", "token-comment",
				"token-annotation", "token-operator", "token-punctuation", "highlight-color", "gutter-color", "gutter-line-color",
				"line-number-color", "line-number-active-color", "title-text-color", "button-color", "button-done-color",
				"button-text-color");
		for (final String kind : new String[] { "keyword", "type", "constant", "string", "number", "comment", "annotation",
				"operator", "punctuation" }) {
			key(WIDGETS, "CodeBlock", "token-" + kind + "-bold", Type.BOOLEAN, "true");
		}
		key(WIDGETS, "CodeBlock", "code-padding", Type.NUMBER, "8");
		key(WIDGETS, "CodeBlock", "button-radius", Type.NUMBER, "4");
		key(WIDGETS, "CodeBlock", "button-padding", Type.NUMBER, "8");
		key(WIDGETS, "CodeBlock", "button-gap", Type.NUMBER, "6");
		key(WIDGETS, "CodeBlock", "title-padding", Type.NUMBER, "6");
		colors("CheckMark", "check-color");
		colors("RadioMark", "ring-color", "ring-fill", "dot-color", "halo-color");
		key(WIDGETS, "RadioMark", "ring-width", Type.NUMBER, "2");
		key(WIDGETS, "RadioMark", "dot-scale", Type.NUMBER, "0.5");
		key(WIDGETS, "RadioMark", "focus-offset", Type.NUMBER, "2");
		colors("SwitchMark", "knob-color");
		key(WIDGETS, "SwitchMark", "track-width", Type.NUMBER, "36");
		key(WIDGETS, "SwitchMark", "track-height", Type.NUMBER, "20");
		key(WIDGETS, "Spinner", "size", Type.NUMBER, "24");
		key(WIDGETS, "Spinner", "stroke-width", Type.NUMBER, "3");
		key(WIDGETS, "Spinner", "arc-length", Type.NUMBER, "100");
		key(WIDGETS, "Spinner", "period", Type.NUMBER, "900");
		colors("Spinner", "arc-color", "track-color");
		key(WIDGETS, "Chip", "close-size", Type.NUMBER, "14");
		key(WIDGETS, "TabView.bar", "side-min-width", Type.NUMBER, "80");
		key(WIDGETS, "TabView.bar", "side-max-width", Type.NUMBER, "220");
		key(WIDGETS, "TabView.tab", "gap", Type.NUMBER, "6");
		key(WIDGETS, "TabView.tab", "icon-size", Type.NUMBER, "16");
		key(WIDGETS, "TabView.tab", "close-size", Type.NUMBER, "14");
		key(WIDGETS, "TabView.tab", "font-size", Type.NUMBER, "12");
		key(WIDGETS, "Breadcrumb", "separator-text", Type.PARSED, "\"chevron\", \"/\"");
		key(WIDGETS, "Breadcrumb.item", "gap", Type.NUMBER, "6");
		key(WIDGETS, "Accordion.header", "gap", Type.NUMBER, "8");
		key(WIDGETS, "Pagination", "gap", Type.NUMBER, "4");
		key(WIDGETS, "Stepper", "circle-size", Type.NUMBER, "28");
		key(WIDGETS, "Stepper", "line-width", Type.NUMBER, "2");
		key(WIDGETS, "Stepper", "line-length", Type.NUMBER, "24");
		key(WIDGETS, "Stepper", "gap", Type.NUMBER, "8");
		key(WIDGETS, "Timeline", "dot-size", Type.NUMBER, "12");
		key(WIDGETS, "Timeline", "icon-dot-size", Type.NUMBER, "24");
		key(WIDGETS, "Timeline", "line-width", Type.NUMBER, "2");
		key(WIDGETS, "Timeline", "gap", Type.NUMBER, "12");
		key(WIDGETS, "Timeline", "item-gap", Type.NUMBER, "16");
		key(WIDGETS, "Timeline", "item-width", Type.NUMBER, "180");
		key(WIDGETS, "Timeline", "dash", Type.NUMBER, "4");
		key(WIDGETS, "Tour", "spot-padding", Type.NUMBER, "6");
		key(WIDGETS, "Tour", "spot-radius", Type.NUMBER, "6");
		key(WIDGETS, "Tour", "card-width", Type.NUMBER, "320");
		key(WIDGETS, "Tour", "move-animation", Type.NUMBER, "200");
		key(WIDGETS, "Tour", "arrow-size", Type.NUMBER, "8");
		key(WIDGETS, "Tour", "dot-size", Type.NUMBER, "8");
		key(WIDGETS, "Tour", "dots-padding", Type.NUMBER, "4");
		key(WIDGETS, "Tour", "dot-idle-opacity", Type.NUMBER, "0.3");
		key(WIDGETS, "Tour", "section-gap", Type.NUMBER, "8");
		key(WIDGETS, "Drawer", "size", Type.NUMBER, "320");
		key(WIDGETS, "FloatingPanel", "animation-duration", Type.NUMBER, "160");
		key(WIDGETS, "Sidebar", "width", Type.NUMBER, "256");
		key(WIDGETS, "Sidebar", "rail-width", Type.NUMBER, "56");
		key(WIDGETS, "Sidebar.floating", "rail-width", Type.NUMBER, "72");
		key(WIDGETS, "Sidebar.inset", "rail-width", Type.NUMBER, "64");
		key(WIDGETS, "Sidebar", "min-width", Type.NUMBER, "160");
		key(WIDGETS, "Sidebar", "max-width", Type.NUMBER, "480");
		key(WIDGETS, "Sidebar", "breakpoint", Type.NUMBER, "720");
		key(WIDGETS, "Sidebar.item", "gap", Type.NUMBER, "8");
		colors("Chart", "series-0", "series-1", "series-2", "series-3", "series-4", "series-5", "series-6", "series-7",
				"axis-color", "grid-color", "title-color", "hidden-color", "crosshair-color", "highlight-color",
				"tooltip-background", "tooltip-color");
		key(WIDGETS, "Chart", "min-width", Type.NUMBER, "200");
		key(WIDGETS, "Chart", "min-height", Type.NUMBER, "140");
		key(WIDGETS, "Chart", "line-width", Type.NUMBER, "2");
		key(WIDGETS, "Chart", "point-radius", Type.NUMBER, "3");
		key(WIDGETS, "Chart", "area-opacity", Type.NUMBER, "0.18");
		key(WIDGETS, "Chart", "bar-width", Type.NUMBER, "0.7");
		key(WIDGETS, "Chart", "swatch-size", Type.NUMBER, "10");
		key(WIDGETS, "Chart", "tooltip-padding", Type.NUMBER, "8");
		key(WIDGETS, "Chart", "tooltip-radius", Type.NUMBER, "6");
		key(WIDGETS, "Chart", "grow-duration", Type.NUMBER, "300");
		colors("Sunburst", "series-0", "series-1", "series-2", "series-3", "series-4", "series-5", "series-6", "series-7",
				"highlight-color", "tooltip-background", "tooltip-color", "separator-color", "centre-color", "shade-color",
				"label-dark", "label-light");
		key(WIDGETS, "Sunburst", "min-width", Type.NUMBER, "240");
		key(WIDGETS, "Sunburst", "min-height", Type.NUMBER, "240");
		key(WIDGETS, "Sunburst", "ring-gap", Type.NUMBER, "2");
		key(WIDGETS, "Sunburst", "centre-share", Type.NUMBER, "0.22");
		key(WIDGETS, "Sunburst", "separator-width", Type.NUMBER, "1.5");
		key(WIDGETS, "Sunburst", "shade-step", Type.NUMBER, "0.16");
		key(WIDGETS, "Sunburst", "label-padding", Type.NUMBER, "3");
		key(WIDGETS, "Sunburst", "label-min-size", Type.NUMBER, "8");
		key(WIDGETS, "Sunburst", "zoom-duration", Type.NUMBER, "300");
		key(WIDGETS, "Sunburst", "tooltip-padding", Type.NUMBER, "8");
		key(WIDGETS, "Sunburst", "tooltip-radius", Type.NUMBER, "6");
		key(WIDGETS, "Sunburst", "tooltip-gap", Type.NUMBER, "10");
		colors("ImageCropper", "shade-color", "frame-color", "handle-color", "handle-border-color", "grid-color", "image-tint");
		key(WIDGETS, "ImageCropper", "min-width", Type.NUMBER, "240");
		key(WIDGETS, "ImageCropper", "min-height", Type.NUMBER, "180");
		key(WIDGETS, "ImageCropper", "handle-size", Type.NUMBER, "10");
		key(WIDGETS, "ImageCropper", "handle-hit", Type.NUMBER, "18");
		key(WIDGETS, "ImageCropper", "frame-width", Type.NUMBER, "2");
		key(WIDGETS, "ImageCropper", "max-zoom", Type.NUMBER, "16");
		key(WIDGETS, "ImageCropper", "rotate-ring", Type.NUMBER, "30");
		key(WIDGETS, "ImageCropper", "controls-gap", Type.NUMBER, "8");
		key(WIDGETS, "ImageCropper", "controls-offset", Type.NUMBER, "4");
		colors("SignaturePad", "pen-color", "baseline-color", "hint-color");
		key(WIDGETS, "SignaturePad", "min-width", Type.NUMBER, "240");
		key(WIDGETS, "SignaturePad", "min-height", Type.NUMBER, "120");
		key(WIDGETS, "SignaturePad", "pen-width", Type.NUMBER, "2.5");
		key(WIDGETS, "SignaturePad", "baseline-width", Type.NUMBER, "1");
		key(WIDGETS, "SignaturePad", "baseline-position", Type.NUMBER, "0.3");
		key(WIDGETS, "SignaturePad", "baseline-inset", Type.NUMBER, "12");
		key(WIDGETS, "SignaturePad", "hint-gap", Type.NUMBER, "8");
		colors("MapView", "tile-tint", "placeholder-color", "marker-color", "marker-border-color", "label-color", "label-background",
				"track-color", "scale-color", "attribution-color", "attribution-background");
		key(WIDGETS, "MapView", "min-width", Type.NUMBER, "320");
		key(WIDGETS, "MapView", "min-height", Type.NUMBER, "240");
		key(WIDGETS, "MapView", "marker-size", Type.NUMBER, "14");
		key(WIDGETS, "MapView", "track-width", Type.NUMBER, "4");
		key(WIDGETS, "MapView", "scale-width", Type.NUMBER, "100");
		key(WIDGETS, "MapView", "attribution-font-size", Type.NUMBER, "11");
		key(WIDGETS, "MapView", "label-padding", Type.NUMBER, "3");
		key(WIDGETS, "MapView", "marker-border-width", Type.NUMBER, "2");
		key(WIDGETS, "MapView", "scale-margin", Type.NUMBER, "6");
		key(WIDGETS, "MapView", "scale-line-width", Type.NUMBER, "2");
		key(WIDGETS, "MapView", "scale-tick", Type.NUMBER, "6");
		key(WIDGETS, "Rating", "star-size", Type.NUMBER, "20");
		colors("Rating", "star-color", "empty-color", "hover-color");
		key(WIDGETS, "Avatar", "size", Type.NUMBER, "40");
		key(WIDGETS, "Avatar", "status-size", Type.NUMBER, "10");
		key(WIDGETS, "Avatar, AvatarGroup", "ring-width", Type.NUMBER, "2");
		colors("Avatar, AvatarGroup", "ring-color");
		colors("Avatar", "color-0", "color-1", "color-2", "color-3", "color-4", "color-5", "status-online", "status-away",
				"status-busy", "status-offline");
		key(WIDGETS, "AvatarGroup", "overlap", Type.NUMBER, "6");
		key(WIDGETS, "PinInput.cell, Calendar.day, Calendar.weekday, Calendar.week, Calendar.choice", "cell-width", Type.NUMBER,
				"40");
		key(WIDGETS, "PinInput.cell, Calendar.day, Calendar.weekday, Calendar.week, Calendar.choice", "cell-height",
				Type.NUMBER, "48");
		key(WIDGETS, "Skeleton", "period", Type.NUMBER, "1500");
		colors("Skeleton", "highlight");
		key(WIDGETS, "Skeleton", "shimmer-width", Type.NUMBER, "0.5");
		key(WIDGETS, "Skeleton", "line-height", Type.NUMBER, "14");
		key(WIDGETS, "Skeleton", "line-gap", Type.NUMBER, "8");
		key(WIDGETS, "Skeleton", "last-line-width", Type.NUMBER, "60");
		colors("QrCode", "dark-color", "light-color", "message-color");
		key(WIDGETS, "QrCode", "module-size", Type.NUMBER, "3");
		key(WIDGETS, "QrCode", "quiet-zone", Type.NUMBER, "4");
		key(WIDGETS, "QrCode", "radius", Type.NUMBER, "0");
		key(WIDGETS, "QrCode", "font-size", Type.NUMBER, "14");
		key(WIDGETS, "Section", "legend", Type.BOOLEAN, "true");
		colors("Slider, ProgressBar", "track-color", "fill-color");
		colors("Slider", "cursor-border-color", "marker-color", "focus-ring-color");
		key(WIDGETS, "ProgressBar, ColorPicker.strip", "bar-height", Type.NUMBER, "8");
		key(WIDGETS, "ProgressBar", "stripe-width", Type.NUMBER, "0.3");
		key(WIDGETS, "ProgressBar", "stripe-period", Type.NUMBER, "1400");
		key(WIDGETS, "ProgressBar", "font-size", Type.NUMBER, "11");
		key(WIDGETS, "ProgressBar", "label-gap", Type.NUMBER, "6");
		key(WIDGETS, "ProgressBar", "label-padding", Type.NUMBER, "4");
		key(WIDGETS, "ProgressBar", "dash-length", Type.NUMBER, "8");
		key(WIDGETS, "ProgressCircle", "font-size", Type.NUMBER, "10");
		colors("ProgressBar", "label-color", "label-fill-color");
		key(WIDGETS, "ProgressCircle", "size", Type.NUMBER, "40");
		key(WIDGETS, "ProgressCircle", "stroke-width", Type.NUMBER, "4");
		key(WIDGETS, "ProgressCircle", "arc-length", Type.NUMBER, "100");
		key(WIDGETS, "ProgressCircle", "period", Type.NUMBER, "1000");
		colors("ProgressCircle", "arc-color", "track-color", "label-color");
		key(WIDGETS, "AngleSlider", "size", Type.NUMBER, "96");
		key(WIDGETS, "AngleSlider", "ring-width", Type.NUMBER, "6");
		key(WIDGETS, "AngleSlider", "handle-size", Type.NUMBER, "18");
		key(WIDGETS, "AngleSlider", "handle-border-width", Type.NUMBER, "2");
		key(WIDGETS, "AngleSlider", "font-size", Type.NUMBER, "16");
		colors("AngleSlider", "track-color", "arc-color", "handle-color", "handle-border-color", "label-color");
		key(WIDGETS, "RadialMenu", "inner-radius", Type.NUMBER, "56");
		key(WIDGETS, "RadialMenu", "outer-radius", Type.NUMBER, "150");
		key(WIDGETS, "RadialMenu", "gap", Type.NUMBER, "4");
		key(WIDGETS, "RadialMenu", "edge-margin", Type.NUMBER, "8");
		key(WIDGETS, "RadialMenu", "icon-size", Type.NUMBER, "28");
		key(WIDGETS, "RadialMenu", "font-size", Type.NUMBER, "13");
		key(WIDGETS, "RadialMenu", "center-font-size", Type.NUMBER, "15");
		key(WIDGETS, "RadialMenu", "hint-font-size", Type.NUMBER, "11");
		colors("RadialMenu", "slice-color", "slice-hover-color", "slice-disabled-color", "label-color", "label-hover-color",
				"label-disabled-color", "center-color", "center-label-color", "hint-color", "sub-mark-color");
		colors("ScrollView, ScrollableWidget, ListView, SelectList, MultiSelectList, CommandList, TextArea, CodeBlock", "track", "thumb", "thumb-hover", "thumb-drag");
		colors("AbstractCellList, ListView, TreeView, FileList, SelectList, MultiSelectList, CommandList, PlacesList, PathBar", "text");
		colors("AbstractCellList, TreeView", "background1", "background2");
		colors("AbstractCellList, ListView, TreeView, FileList, SelectList, PlacesList", "selected");
		colors("ListView, FileList, SelectList, MultiSelectList, CommandList, PlacesList, PathBar", "hover");
		colors("ListView, SelectList, MultiSelectList, CommandList, PlacesList", "selected-text");
		key(WIDGETS, "ListView, FileList, SelectList, MultiSelectList, CommandList, PlacesList", "row-height", Type.NUMBER, "30");
		key(WIDGETS, "ListView, PlacesList", "row-radius", Type.NUMBER, "4");
		colors("TreeView", "chevron", "headerBg", "headerText", "headerSeparator", "indentGuide", "indentGuideHover",
				"hover", "empty-text");
		colors("Table", "check-color");
		key(WIDGETS, "Table", "check-size", Type.NUMBER, "14");
		key(WIDGETS, "Table", "check-border", Type.NUMBER, "1");
		key(WIDGETS, "Table", "check-radius", Type.NUMBER, "2");
		colors("Toolbar.separator", "line-color");
		key(WIDGETS, "Toolbar.separator", "line-width", Type.NUMBER, "1");
		key(WIDGETS, "Toolbar.separator", "space", Type.NUMBER, "7");
		key(WIDGETS, "Toolbar.separator", "length", Type.NUMBER, "16");
		key(WIDGETS, "Toolbar.separator", "inset", Type.NUMBER, "2");
		colors("StatusBar.grip", "grip-color");
		key(WIDGETS, "StatusBar.grip", "size", Type.NUMBER, "14");
		key(WIDGETS, "StatusBar.grip", "dot-size", Type.NUMBER, "2");
		key(WIDGETS, "StatusBar.grip", "dot-gap", Type.NUMBER, "4");
		key(WIDGETS, "TreeView", "indent", Type.NUMBER, "20");
		key(WIDGETS, "TreeView", "sort-arrow-size", Type.NUMBER, "10");
		key(WIDGETS, "TreeView", "sort-arrow-gap", Type.NUMBER, "6");
		colors("FileList, PathBar", "text-muted");
		colors("FileList", "header-text", "header-text-hover", "header-line", "empty-icon", "icon-folder", "icon-file",
				"icon-text", "icon-image", "icon-code", "icon-document", "icon-archive", "icon-audio", "icon-video");
		key(WIDGETS, "FileList", "header-height", Type.NUMBER, "28");
		colors("SelectList, MultiSelectList", "check");
		key(WIDGETS, "SelectList, MultiSelectList, CommandList", "max-rows", Type.NUMBER, "8");
		colors("MultiSelectList", "match", "group-text", "disabled-text", "pointer-hover");
		key(WIDGETS, "MultiSelectList, CommandList", "padding-x", Type.NUMBER, "10");
		key(WIDGETS, "MultiSelectList, CommandList", "icon-gap", Type.NUMBER, "8");
		key(WIDGETS, "MultiSelectList", "indent", Type.NUMBER, "14");
		colors("CommandList", "match", "category-text", "badge", "badge-text", "empty-text");
		key(WIDGETS, "CommandList", "min-width", Type.NUMBER, "320");
		key(WIDGETS, "CommandList", "icon-size", Type.NUMBER, "16");
		key(WIDGETS, "CommandList", "badge-font-size", Type.NUMBER, "11");
		key(WIDGETS, "CommandList", "badge-padding", Type.NUMBER, "4");
		key(WIDGETS, "CommandList", "badge-padding-y", Type.NUMBER, "2");
		key(WIDGETS, "CommandList", "badge-gap", Type.NUMBER, "3");
		key(WIDGETS, "CommandList", "badge-min-width", Type.NUMBER, "18");
		key(WIDGETS, "CommandList", "badge-radius", Type.NUMBER, "3");
		key(WIDGETS, "CommandPalette", "width-percent", Type.NUMBER, "50");
		key(WIDGETS, "CommandPalette", "max-width", Type.NUMBER, "640");
		colors("Console", "debug-color", "info-color", "warn-color", "error-color", "input-color", "prompt-color",
				"new-color", "new-text-color");
		key(WIDGETS, "Console", "prompt", Type.PARSED, "\"$ \", \"> \"");
		key(WIDGETS, "Console", "log-padding", Type.NUMBER, "6");
		key(WIDGETS, "Console", "drop-down-height", Type.NUMBER, "33");
		key(WIDGETS, "Console", "new-padding-x", Type.NUMBER, "8");
		key(WIDGETS, "Console", "new-padding-y", Type.NUMBER, "3");
		key(WIDGETS, "MultiSelect", "chip-gap-x", Type.NUMBER, "4");
		key(WIDGETS, "MultiSelect", "chip-gap-y", Type.NUMBER, "4");
		key(WIDGETS, "TagsInput", "chip-gap-x", Type.NUMBER, "4");
		key(WIDGETS, "TagsInput", "chip-gap-y", Type.NUMBER, "4");
		key(WIDGETS, "TagsInput", "max-suggestions", Type.NUMBER, "8");
		key(WIDGETS, "FileChooser.tree", "width", Type.NUMBER, "240");
		colors("PlacesList", "title", "icon");
		colors("PathBar", "separator");
		key(WIDGETS, "PathBar, MenuItem", "height", Type.NUMBER, "28");
		add(WIDGETS, "Every widget (states read)", CursorNames.KEY, Type.WORD, "\"pointer\"", CursorNames.names());
		colors("SplitPane", "separator", "separator-hover", "separator-drag");
		key(WIDGETS, "SplitPane", "separator-line", Type.NUMBER, "1");
		key(WIDGETS, "SplitPane", "separator-line-active", Type.NUMBER, "3");
		colors("PropertyGrid", "name-color", "stripe-color", "separator-color", "section-background", "section-text-color",
				"section-chevron-color", "axis-x-color", "axis-y-color", "axis-z-color", "modified-color", "handle-color",
				"handle-hover-color");
		key(WIDGETS, "PropertyGrid", "name-share", Type.NUMBER, "40");
		key(WIDGETS, "PropertyGrid", "row-padding", Type.NUMBER, "3");
		key(WIDGETS, "PropertyGrid", "handle-width", Type.NUMBER, "3");
		key(WIDGETS, "PropertyGrid", "handle-hit-width", Type.NUMBER, "3");
		key(WIDGETS, "PropertyGrid", "font-size", Type.NUMBER, "13");
		key(WIDGETS, "PropertyGrid", "min-width", Type.NUMBER, "240");
		key(WIDGETS, "PropertyGrid", "name-gap", Type.NUMBER, "3");
		key(WIDGETS, "PropertyGrid", "editor-gap", Type.NUMBER, "4");
		key(WIDGETS, "PropertyGrid", "editor-min-width", Type.NUMBER, "20");
		key(WIDGETS, "PropertyGrid", "column-min-width", Type.NUMBER, "60");
		key(WIDGETS, "PropertyGrid", "separator-width", Type.NUMBER, "1");
		key(WIDGETS, "PropertyGrid", "name-min-width", Type.NUMBER, "24");
		key(WIDGETS, "PropertyGrid", "text-indent", Type.NUMBER, "22");
		key(WIDGETS, "PropertyGrid", "chevron-size", Type.NUMBER, "4");
		key(WIDGETS, "PropertyGrid", "chevron-width", Type.NUMBER, "1.5");
		key(WIDGETS, "PropertyGrid", "chevron-x", Type.NUMBER, "10");
		colors("Resizable", "grip", "grip-hover", "grip-drag");
		key(WIDGETS, "Resizable", "grip-size", Type.NUMBER, "8");
		key(WIDGETS, "Resizable", "grip-length", Type.NUMBER, "28");
		key(WIDGETS, "Resizable", "grip-thickness", Type.NUMBER, "3");
		colors("ShortcutBadge", "badge-background", "badge-border-color", "badge-text-color");
		colors("MenuSeparator", "line-color");
		words(WIDGETS, "MenuItem", "shortcut-style", "keys", "text");
		key(WIDGETS, "MenuBar.button", "font-size", Type.NUMBER, "12");
		key(WIDGETS, "Tooltip", "max-width", Type.NUMBER, "320");
		key(WIDGETS, "DragGhost", "ghost-gap", Type.NUMBER, "12");
		key(WIDGETS, "DragGhost", "threshold", Type.NUMBER, "4");
		key(WIDGETS, "DragGhost", "opacity", Type.NUMBER, "0.75");
		key(WIDGETS, "DragGhost", "return-time", Type.NUMBER, "0.2");
		colors("DragGhost", "ok-color", "refused-color", "line-color");
		key(WIDGETS, "DragGhost", "frame-width", Type.NUMBER, "2");
		key(WIDGETS, "DragGhost", "line-width", Type.NUMBER, "2");
		key(WIDGETS, "DragGhost", "scroll-zone", Type.NUMBER, "24");
		key(WIDGETS, "DragGhost", "scroll-speed", Type.NUMBER, "600");
		colors("Toast", "accent-color");
		key(WIDGETS, "ColorPicker.plane, ColorPicker.preview, ColorPicker.well, DateInput.segment", "min-width", Type.NUMBER,
				"160");
		key(WIDGETS, "DatePicker, DateInput", "field-width", Type.NUMBER, "170");
		key(WIDGETS, "ColorPicker.plane, ColorPicker.preview, ColorPicker.well", "min-height", Type.NUMBER, "160");
		key(WIDGETS, "ColorPicker.plane, ColorPicker.strip", "cursor-radius", Type.NUMBER, "7");
		colors("ColorPicker.plane, ColorPicker.strip", "cursor-halo");
		colors("ColorPicker.preview, ColorPicker.well", "divider-color");
		colors("ColorPicker.preview, ColorPicker.well, ColorPicker.swatches", "hover-color");
		colors("ColorPicker.checker", "checker-light", "checker-dark");
		key(WIDGETS, "ColorPicker.checker", "checker-size", Type.NUMBER, "6");
		for (int iii = 1; iii <= 10; iii++) {
			colors("ColorPicker.swatches", "swatch-" + iii);
		}
		key(WIDGETS, "ColorPicker.swatches", "size", Type.NUMBER, "22");
		colors("ColorPicker.swatches", "empty-color", "selected-color");
	}

	private ThemeKeys() {}

	private static void group(final String title, final String description) {
		GROUPS.put(title, description);
	}

	private static void key(final String group, final String reader, final String name, final Type type,
			final String example) {
		add(group, reader, name, type, example, List.of());
	}

	private static void paint(final String group, final String reader, final String... names) {
		for (final String name : names) {
			add(group, reader, name, Type.PAINT, null, List.of());
		}
	}

	private static void colors(final String reader, final String... names) {
		for (final String name : names) {
			add(WIDGETS, reader, name, Type.COLOR, null, List.of());
		}
	}

	private static void words(final String group, final String reader, final String name, final String... words) {
		add(group, reader, name, Type.WORD, "\"" + words[words.length - 1] + "\"", List.of(words));
	}

	private static synchronized void add(final String group, final String reader, final String name, final Type type,
			final String example, final List<String> words) {
		final Key previous = KEYS.get(name);
		final Set<String> readers = new LinkedHashSet<>();
		if (previous != null) {
			readers.addAll(previous.readers());
		}
		for (final String one : reader.split(",")) {
			readers.add(one.trim());
		}
		if (previous != null) {
			KEYS.put(name, new Key(name, previous.type(), previous.example(), previous.words(),
					Collections.unmodifiableSet(readers), previous.group()));
			return;
		}
		KEYS.put(name, new Key(name, type, example != null ? example : type.example, words,
				Collections.unmodifiableSet(readers), group));
		if (APPLICATION.equals(group)) {
			APPLICATION_KEYS.add(name);
		}
	}

	/**
	 * Declare a key that a widget of the application reads, so that a theme setting it is not reported (and the key
	 * has a type to be checked against). A key ewol has already gets one more reader.
	 * @param reader the widget or the style that reads it
	 * @param name the key
	 * @param type what it holds
	 */
	public static synchronized void declare(final String reader, final String name, final Type type) {
		// a key known already keeps its group and its type, and gets one more reader
		add(APPLICATION, reader, name, type, null, List.of());
	}

	/** The group of the keys an application declares: out of the generated reference. */
	private static final String APPLICATION = "Keys of the application";

	/**
	 * Whether a widget or a style is known to read keys ({@link #declare}): a class of the application that declares
	 * keys for a style named after it expects the theme to have that style.
	 * @param reader the widget or the style, as given to {@link #declare}
	 * @return true when it reads a key
	 */
	public static synchronized boolean hasReader(final String reader) {
		for (final Key key : KEYS.values()) {
			if (key.readers().contains(reader)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * @param name a key
	 * @return true when only the application reads it ({@link #declare}), not a widget of ewol; without a lock (read at
	 *         each fallback of a style, every frame)
	 */
	static boolean isApplicationKey(final String name) {
		return APPLICATION_KEYS.contains(name);
	}

	/**
	 * A key of the styles.
	 * @param name its name
	 * @return the key, null when no widget reads it
	 */
	public static synchronized Key get(final String name) {
		return KEYS.get(name);
	}

	/** Every key, in the order of the reference. */
	public static synchronized Collection<Key> all() {
		return List.copyOf(KEYS.values());
	}

	/**
	 * The nearest of some names to a misspelt one: at most 2 edits away (1 for a short name), the closest first.
	 * @param name the name as written
	 * @param known the names it may be
	 * @return the nearest, null when none is near
	 */
	public static String nearest(final String name, final Collection<String> known) {
		final String lower = name.toLowerCase(Locale.ROOT);
		final int limit = name.length() <= 4 ? 1 : 2;
		String best = null;
		int bestDistance = Integer.MAX_VALUE;
		for (final String candidate : known) {
			final int distance = distance(lower, candidate.toLowerCase(Locale.ROOT));
			if (distance <= limit && distance < bestDistance) {
				best = candidate;
				bestDistance = distance;
			}
		}
		return best;
	}

	/** The edits (insert, delete, replace, swap of two neighbours) from one text to another. */
	static int distance(final String first, final String second) {
		final int[][] cost = new int[first.length() + 1][second.length() + 1];
		for (int iii = 0; iii <= first.length(); iii++) {
			cost[iii][0] = iii;
		}
		for (int jjj = 0; jjj <= second.length(); jjj++) {
			cost[0][jjj] = jjj;
		}
		for (int iii = 1; iii <= first.length(); iii++) {
			for (int jjj = 1; jjj <= second.length(); jjj++) {
				final int same = first.charAt(iii - 1) == second.charAt(jjj - 1) ? 0 : 1;
				int best = Math.min(Math.min(cost[iii - 1][jjj] + 1, cost[iii][jjj - 1] + 1), cost[iii - 1][jjj - 1] + same);
				if (iii > 1 && jjj > 1 && first.charAt(iii - 1) == second.charAt(jjj - 2)
						&& first.charAt(iii - 2) == second.charAt(jjj - 1)) {
					best = Math.min(best, cost[iii - 2][jjj - 2] + 1);
				}
				cost[iii][jjj] = best;
			}
		}
		return cost[first.length()][second.length()];
	}

	/**
	 * What is wrong with a key of a style: unknown (with the nearest known key), else nothing.
	 * @param name the key
	 * @return the problem, null when the key is known
	 */
	static String unknownKey(final String name) {
		if (get(name) != null) {
			return null;
		}
		final List<String> names;
		synchronized (ThemeKeys.class) {
			names = new ArrayList<>(KEYS.keySet());
		}
		final String near = nearest(name, names);
		return near != null ? "unknown key, did you mean '" + near + "'?"
				: "unknown key (the keys are in doc/THEME_KEYS.md; a widget of the application declares its own with "
						+ "ThemeKeys.declare)";
	}

	/**
	 * What is wrong with the value of a key, once resolved: the way to write it, null when it is right (or the key is
	 * unknown, or read by its own parser).
	 * @param name the key
	 * @param raw the value as written
	 * @param value the value resolved (a Color, a Float, a Boolean, a String, a list...)
	 * @return the problem, null when the value fits the key
	 */
	static String wrongValue(final String name, final Object raw, final Object value) {
		final Key key = get(name);
		if (key == null || value == null) {
			return null;
		}
		final String written = written(raw);
		return switch (key.type()) {
			case COLOR -> value instanceof Color ? null
					: "'" + written + "' is not a color, write '#RRGGBB', a color name, '@name' of the palette, "
							+ "'mix(a, b, 0.5)' or 'alpha(c, 0.5)'";
			case PAINT -> value instanceof Color || value instanceof Gradient ? null
					: "'" + written + "' is not a color nor a gradient, write '#RRGGBB', '@name' or "
							+ "'linear-gradient(#A, #B)'";
			case NUMBER -> value instanceof Float ? null : notANumber(written, "8");
			case INSETS -> numbers(value, 1, 2, 4) ? null
					: notANumber(written, "8, [4, 8] or [4, 8, 4, 8] (top, right, bottom, left)");
			case RADIUS -> numbers(value, 1, 4) ? null
					: notANumber(written, "6 or [6, 6, 0, 0] (top left, top right, bottom right, bottom left)");
			case OFFSET -> numbers(value, 1, 2) ? null : notANumber(written, "2 (down) or [1, 2] (right, down)");
			case BOOLEAN -> value instanceof Boolean ? null
					: "'" + written + "' is not a boolean, write true or false (no quotes)";
			// a word its own parser has read already (font-style, image-rendering become a Boolean): accepted by it
			case WORD -> !(value instanceof final String word) || key.words().contains(word.trim().toLowerCase(Locale.ROOT))
					? null
					: wrongWord(written, key.words());
			case PARSED -> null;
		};
	}

	/**
	 * The end of the problem of a word a key does not take: {@code ", did you mean 'uppercase'?"}.
	 * @param name the key
	 * @param text the word written
	 * @return the hint, "" when the key takes no list of words or none is near
	 */
	static String wordHint(final String name, final String text) {
		final Key key = get(name);
		if (key == null || key.words().isEmpty() || text == null) {
			return "";
		}
		final String written = text.trim().toLowerCase(Locale.ROOT);
		final String near = nearest(written, key.words());
		return near != null && !near.equals(written) ? ", did you mean '" + near + "'?" : "";
	}

	/** A raw value as a theme file writes it: {@code 12} not {@code 12.0}, a list in brackets. */
	private static String written(final Object raw) {
		if (raw instanceof final String text) {
			return text.trim();
		}
		if (raw instanceof final Float number && number == Math.rint(number) && Math.abs(number) < 1e9f) {
			return String.valueOf(number.longValue());
		}
		if (raw instanceof final List<?> list) {
			final List<String> out = new ArrayList<>(list.size());
			for (final Object element : list) {
				out.add(written(element));
			}
			return "[" + String.join(", ", out) + "]";
		}
		return String.valueOf(raw);
	}

	private static String wrongWord(final String written, final List<String> words) {
		final String near = nearest(written, words);
		return "'" + written + "' is not one of " + String.join(", ", words)
				+ (near != null ? ", write '" + near + "'" : "");
	}

	private static String notANumber(final String written, final String how) {
		final String lower = written.toLowerCase(Locale.ROOT);
		if (lower.endsWith("px")) {
			final String bare = written.substring(0, written.length() - 2).trim();
			if (isNumber(bare)) {
				return "'" + written + "' is not a number, write " + bare + " (logical pixels, no unit, no quotes)";
			}
		}
		if (isNumber(written)) {
			return "'" + written + "' is a text, write " + written + " (no quotes)";
		}
		return "'" + written + "' is not a number, write " + how + ", or '@metric'";
	}

	private static boolean isNumber(final String text) {
		try {
			Float.parseFloat(text);
			return true;
		} catch (final NumberFormatException ex) {
			return false;
		}
	}

	private static boolean numbers(final Object value, final int... counts) {
		if (value instanceof Float) {
			return true;
		}
		if (!(value instanceof final List<?> list) || !list.stream().allMatch(Float.class::isInstance)) {
			return false;
		}
		for (final int count : counts) {
			if (list.size() == count) {
				return true;
			}
		}
		return false;
	}

	/**
	 * The reference of the keys (doc/THEME_KEYS.md): per group, each key with its type, its value in a theme (the
	 * styles that set it there), an example and the widgets that read it.
	 * @param theme the theme whose values are given as the defaults (the light theme)
	 * @return the Markdown text
	 */
	public static String markdown(final Theme theme) {
		final StringBuilder out = new StringBuilder();
		out.append("# Theme keys: the reference\n\n");
		out.append("Generated from `ThemeKeys` by `ReferenceTest`: never edit it by hand, run the tests with ");
		out.append("`-Dewol.guide.update=true`.\n");
		out.append("Generated by `guide` (GuideExamplesTest/ReferenceTest with -Dewol.guide.update=true): ");
		out.append("on a conflict take either side and regenerate.\nHow the values are written: [THEMES.md](THEMES.md). ");
		out.append("A key not listed here is reported when a theme is read, with the nearest key (`ThemeManager.validate`).\n\n");
		out.append("The default is the value of the `").append(theme.getName());
		out.append("` theme, as written, in the first style that sets it (the number of other styles that set it in ");
		out.append("brackets); `-` when only a widget's own fallback gives it.\n");
		final List<Theme> stock = List.of(Theme.builtin(Theme.LIGHT), Theme.builtin(Theme.DARK));
		out.append("\n## Palette\n\nThe colors of the stock themes (");
		out.append(String.join(", ", stock.stream().map(each -> "`" + each.getName() + "`").toList()));
		out.append("), as each one writes them. A theme pack recolors ewol by setting these names; a ");
		out.append("color of the application (a game view, a team) is a name it adds to its own palette. None is ");
		out.append("meant for a 3D scene: a game view's placeholder takes `background`.\n\n");
		out.append("| Name | Role |");
		for (final Theme each : stock) {
			out.append(' ').append(each.getName()).append(" |");
		}
		out.append("\n|------|------|");
		for (int iii = 0; iii < stock.size(); iii++) {
			out.append("------|");
		}
		out.append('\n');
		for (final Map.Entry<String, String> color : PALETTE.entrySet()) {
			out.append("| `").append(color.getKey()).append("` | ").append(color.getValue()).append(" |");
			for (final Theme each : stock) {
				out.append(' ').append(paletteValue(each, color.getKey())).append(" |");
			}
			out.append('\n');
		}
		final List<Key> keys = new ArrayList<>(all());
		for (final Map.Entry<String, String> group : GROUPS.entrySet()) {
			out.append("\n## ").append(group.getKey()).append("\n\n").append(group.getValue()).append("\n\n");
			out.append("| Key | Type | Default | Example | Read by |\n|-----|------|---------|---------|---------|\n");
			for (final Key key : keys) {
				if (!key.group().equals(group.getKey())) {
					continue;
				}
				final String type = key.type() == Type.WORD ? "`" + String.join("` \\| `", key.words()) + "`"
						: key.type().getLabel();
				out.append("| `").append(key.name()).append("` | ").append(type).append(" | ")
						.append(defaultOf(theme, key.name())).append(" | `").append(key.example().replace("|", "\\|"))
						.append("` | ").append(String.join(", ", key.readers())).append(" |\n");
			}
		}
		return out.toString();
	}

	/** A palette entry of a theme as written, in code quotes; "-" for none. */
	private static String paletteValue(final Theme theme, final String colorName) {
		final Object raw = theme.rawPaletteValue(colorName);
		return raw == null ? "-" : "`" + written(raw).replace("|", "\\|") + "`";
	}

	/** The value of a key in a theme: the first style that sets it in its base, else in a state; "-" for none. */
	private static String defaultOf(final Theme theme, final String key) {
		String first = null;
		int others = 0;
		for (final String style : theme.styleNames()) {
			final StyleDefinition definition = theme.definition(style);
			Object raw = definition.getProperties().get(key);
			if (raw == null) {
				for (final int state : StyleState.PRIORITY) {
					raw = definition.getStateProperties(state).get(key);
					if (raw != null) {
						break;
					}
				}
			}
			if (raw == null) {
				continue;
			}
			if (first == null) {
				first = "`" + written(raw).replace("|", "\\|") + "` (" + style + ")";
			} else {
				others++;
			}
		}
		if (first == null) {
			return "-";
		}
		return others == 0 ? first : first + " [+" + others + "]";
	}
}
