# Themes: the reference

How to switch the theme and give a widget a style: [GUIDE.md](GUIDE.md#12-themes-and-styles). This file is the
reference: the palette, the states, the theme file and the style keys of each widget.

The look of the widgets (colors, borders, radius, padding) comes from the current theme, in
`org.atriasoft.ewol.theme`. A theme holds a **palette** (named colors: `surface`, `text`, `primary`...),
**metrics** (`radius`, `border-width`, `padding-x`...) and **styles**: per widget, the values of its keys
(`background`, `border-color`, `text-color`...) with **states** (`hover`, `pressed`, `checked`, `focused`,
`disabled`). Two themes are built in: `light` (the default) and `dark`, in `resources/ewol/theme/*.json`.

**Unit.** Every length of a theme (`padding`, `margin`, `border-width`, `border-radius`, `gap`, `outline-width`,
`outline-offset`, `shadow-blur`, `shadow-offset`, `font-size`, the metrics) is in **logical pixels**, multiplied by
the UI scale (`Ewol.setUiScale`, GUIDE.md §3). `Style.insets(...)` and `Style.radius(...)` return `Insets` and
`BorderRadius` in logical pixels.

## Use

```java
ThemeManager.set(Theme.DARK);                         // live: the whole tree restyles, relayouts, redraws
ThemeManager.set(ThemeManager.load(new Uri("DATA", "theme/mine.json", "my-app")));
final Subscription sub = ThemeManager.onChange(this, (final MyView self, final Theme theme) -> self.refresh()); // after each switch
ThemeManager.get().color("primary");                  // a palette color of the current theme
```

`-Dewol.theme=dark` (or a theme Uri) picks the theme at start. The sample `ThemeGallery` (`samples/`) shows every
variant and state with a light/dark switch.

`set`, `load`, `defineStyle` and `removeStyle` may be called from any thread: the theme is swapped under a
lock, the `EwolContext` posts the new layout of its window to gale (`requestLayout`), which runs it
serialized with the drawing, and the widgets read their new style when they are drawn. The listeners of
`ThemeManager.onChange` run on the thread that made the change: if one touches widgets, make the change on the
UI thread (an event callback, or `Ewol.runLater(...)`: GUIDE.md §11).
The owner is held weakly and passed back to the listener, so the listener does not keep it alive; the listener goes
with its owner, or earlier with `sub.unsubscribe()`.

## Following the light or dark preference of the system

```java
ThemeManager.followSystem();                           // light while the system is light, dark when it goes dark
ThemeManager.followSystem(myLightTheme, myDarkTheme);  // the same, with the themes of the application
ThemeManager.stopFollowingSystem();                    // or sub.unsubscribe(), or ThemeManager.set(...) / reset()
```

The call returns at once and asks nothing on the calling thread (a desktop service that hangs must not freeze the UI):
the current theme stays until the first answer, which comes within a few milliseconds, then each change of the system
(the user switches the desktop, the sun sets) is applied. A daemon thread asks the system every 3 seconds (a subprocess
of a few milliseconds, cut after 3 seconds) and hands each change to the UI thread (`Ewol.runLater`). A tool that is
installed but fails or hangs puts the portal aside for a minute (the other portal tools would wait on the same service)
and `gsettings` answers meanwhile. The watcher stops with the subscription, with
`stopFollowingSystem()`, and as soon as the application chooses a theme itself (`set`, `load`, `reset`):
`isFollowingSystem()` tells whether it runs.

| Platform | Where the preference is read (the first source that answers wins) |
|----------|-------------------------------------------------------------------|
| Linux | the freedesktop portal, key `org.freedesktop.appearance color-scheme` (1 dark, 2 light, 0 no preference) through `gdbus`, else `busctl`, else `dbus-send`; else `gsettings get org.gnome.desktop.interface color-scheme` (`prefer-dark`, `prefer-light`, `default`); else the `gtk-theme` of `gsettings`, dark when its name contains "dark"; else light |
| macOS | `defaults read -g AppleInterfaceStyle` (`Dark`) |
| Windows | the registry value `AppsUseLightTheme` |
| Other, or no tool | light |

No Java dependency is needed: a missing tool only moves to the next source. `ThemeManager.setSystemProbe(probe)` gives
another source (a `SystemThemeProbe`: `isDark()`), which is how the tests drive it, and `setSystemPollPeriod(...)`
changes the period. The Showcase has a "System" entry in its theme choice. `Theme.DARK` or a theme pack
chosen with `set` or `load` ends the following.

## What the application sets wins

A value the application sets (`setBackground`, `setBorderColor`, `setBorderWidth`,
`setCornerRadius`, `setPadding`, `setMargin`, `Label.setTextColor`,
`Icon.setTint`, the `Slider` and `ProgressBar` colors) wins over the
theme, before and after a switch. Setting `null` gives the property back to the theme. The getters return
the effective value (set, else the theme's). A `Box` whose border color is set draws no theme focus ring.
`DialogSkin` is such a value for dialogs: a dialog without skin follows the theme, `dialog.skin(...)` or
`Dialog.setDefaultSkin(...)` wins, `null` gives it back.

## Variants, states, disabling

```java
Button.create("Save").variant(ButtonVariant.PRIMARY); // DEFAULT, PRIMARY, SECONDARY, FLAT, DANGER
button.checked(true);                                 // the "checked" state (selected item, open menu)
widget.setDisabled(true);                              // its subtree too: drawn disabled, input ignored
```

States combine; a key takes the value of the first state set among disabled, invalid, drop-refused, drop-ok,
pressed, hover, checked, focused, else its base value. `drop-ok` and `drop-refused` are set on a drop target while a
drag is held over it (it takes the payload, or it does not): a style can give a background or a border to each. Every widget is in `hover` while the pointer is over it (and over a widget inside it),
unless it is disabled: a `hover` state works on any style. A `Label` (and an `Icon` without fill) takes the `text-color` of the closest
widget around it that has one (a label in a primary button is white, in a disabled one gray).

The theme's text colors are made for the theme's backgrounds. When the closest background around a text
or an icon is one the **application** set (`setBackground` on a button or a box) and the application set
no text color (`Label.setTextColor`, `Icon.setTint`), the theme's text is kept if it
reaches WCAG AA (4.5:1) on that background, else white or near-black (`Contrast.NEAR_BLACK`) is taken,
whichever contrasts more: a dark-grey toolbar button keeps a readable icon in the light theme. A text color
the application set is never changed. A widget that draws a background of the theme in between (a primary
button, an entry) keeps the theme's text.

A `Button` that holds only an `Icon` takes the compact style `Button.icon` (padding 2: a 24 px icon and its
border fit in 30 x 30) when no style is chosen; with a variant (`variant(ButtonVariant.FLAT)`) it keeps the
variant's look with the padding of `Button.icon`. A padding set on the button wins, and a style the
application chose (not a variant) decides its own padding.

## Ready-made templates

Styles of the theme with a factory, so that a screen reads in a few lines (both themes have them):

```java
Column.of(
        Label.title("Settings"),                       // Label.title: 20, bold
        Label.muted("Changes apply at once"),          // Label.muted: the muted text color
        Box.panel(Column.of(                      // Panel: a card (surface, 1 px border, radius, padding 16)
                Label.heading("Appearance"),           // Label.heading: 15, bold
                Button.primary("Save", () -> save()),  // Button.primary
                Button.danger("Reset", () -> reset())  // Button.danger
        ).gap(8))
).gap(12).padding(16);
```

A template is a style like another: its values come from the theme (`Panel` takes `surface`, `border`,
`radius-large` and the metric `panel-padding`), a theme file or `ThemeManager.defineStyle` changes it for the
whole application, and a value set on the widget (`panel.padding(4)`, `label.setFontSize(12)`) wins.
`Label` reads `font-size` (a number, in the unit of `setFontSize`, from its style or, inherited, from the
widgets around it; the size set on the label wins, 0 or absent means the system size) and `font-bold` (a flag of
its own style). `getFontSize()` gives the size set on the label (0 when the theme decides),
`getEffectiveFontSize()` the size it draws with. The text is measured with
that font, so the label's size follows a switch of theme. The space between the tick (or the dot) and the text
of a `CheckBox` / `RadioButton` is the `gap` of the styles of that name, from the metric `label-gap`.

## Which style a widget takes

`setStyleName("Button.primary")` (or `style("Button.primary")`) names it; else the implicit style of the widget
if the theme has it (`Button.icon`); else the first style named after the widget's class or a superclass, by its
simple name:

1. A class of ewol takes the style of its name: `Button`, `Box`.
2. A class of the application takes the style named after it when the theme (a theme file of the application) or
   the application (`ThemeManager.defineStyle("Lamp", ...)`) has it: `Lamp extends Widget` takes `Lamp`, with no
   `setStyleName`. Never a name ewol gives one of its own widgets (a style of the built-in themes): an application
   class named `Toast`, `Select` or `Dialog` does not silently take ewol's style of that name.
3. Else the style of its first ewol superclass: `MyButton extends Button` takes `Button`; else `Widget`.

The style of an application class **replaces** the one of its ewol superclass, it does not add to it: a `MyButton`
style that keeps the look of a button says so, `StyleDefinition.create().extend("Button")` (`"extends": "Button"` in a
theme file). An application class that falls back on its superclass's style is logged once at debug level (its style
may come later), a warning only when it declared keys with `ThemeKeys.declare` for a style named like a widget of
ewol (never taken: rename it and use `setStyleName`); a key of the application read with nothing in the style is
logged once per style and key (debug: the widget may be drawn before the application defines its style). A style `A.b` takes the keys of `A` it does not set, unless it says
`"extends"`: `MenuBar.button` extends `Button.flat`.

## An application style ("template")

```java
ThemeManager.defineStyle("cta", StyleDefinition.create()
        .extend("Button.primary")
        .set("background", "@success")
        .set(StyleState.HOVER, "background", "mix(@base, @shade, 0.12)"));
button.setStyleName("cta");
```

Application styles survive a theme switch and follow the palette of the new theme. `removeStyle` drops one.

## Theme file

```json
{
	"name": "mine",
	"extends": "dark",                     // a built-in name, or a Uri
	"palette": { "primary": "#7C3AED" },   // only what changes
	"metrics": { "radius": 6 },
	"styles": {
		"Button": { "border-radius": "@radius-large" },
		"cta": { "extends": "Button.primary", "background": "@success",
			"states": { "hover": { "background": "mix(@base, @shade, 0.12)" } } }
	}
}
```

**The forms a style value takes** (a key takes the ones that fit its type: [Style keys](#style-keys-of-the-widgets)):

- a color: `#RGB`, `#RGBA`, `#RRGGBB`, `#RRGGBBAA` (hex), or a CSS color name in any case (`red`, `aliceblue`);
- `transparent` or `none`: no color at all (alpha 0);
- `@name`: a palette entry, else a metric of the same name (`@primary`, `@radius-large`); an unknown name is logged;
- `@base`: the value of the same key in the base of the style (the default state, or the style it extends); it is
  meant for a state (`"hover": { "background": "mix(@base, #FFFFFF, 0.15)" }`) and has no value when the style has
  none for that key: the problem names it;
- `mix(a, b, ratio)`: the color `a` toward `b`, ratio 0 to 1; each of `a` and `b` is any color form above, a
  gradient mixes with a color stop by stop;
- `alpha(color, factor)`: the color with its alpha multiplied by factor (0 to 1);
- `linear-gradient(...)` and `radial-gradient(...)`: gradients, whose stops are any color form ([Gradients](#gradients-glows-offset-shadows));
- a number: `4`, `0.5`, in logical pixels for a size; a metric through `@name`;
- an inset (`padding`, `margin`, `border-width`): `n`, `[vertical, horizontal]` or `[top, right, bottom, left]`; a
  radius: `n` or `[topLeft, topRight, bottomRight, bottomLeft]`;
- a text: a word of a list (`uppercase`), a duration (`120ms`, `0.2s`), a `url(path)` of a file; see each key.

Comments and trailing commas are allowed. A theme
that `extends` another keeps its styles, so a palette alone makes a new theme (`dark.json`).

**A style of the same name merges, it does not replace** (the CSS cascade): `"Button": { "text-color": "#123" }` in
a theme that extends `light` changes the text color of `Button` and keeps every other key of light's `Button`, in the
base and in each state (a `"hover"` block adds to light's `hover` block key by key). A key can be changed, not
removed: to drop a look, set the key to its neutral value (`"background": "transparent"`, `"border-width": 0`). A
style's own `"extends"` in the new theme wins over the old one. The same rule holds for the styles an application adds
with `ThemeManager.defineStyle` over a style of the theme.

### Gradients, glows, offset shadows

The `background` and the `border-color` of a box take a gradient, written as in CSS:

- `linear-gradient([direction,] color [n%], color [n%], ...)`: the direction is `to bottom` (the default), `to right`,
  a corner (`to top left`: as in CSS, the middle line joins the two other corners whatever the proportions of the
  box), or an angle (`45deg`, `0.25turn`, `1.57rad`; 0 goes up, clockwise);
- `radial-gradient([circle | ellipse,] color [n%], ...)`: from the center to the farthest corner, an ellipse of the
  proportions of the box by default;
- a stop without a position is spread between its neighbours; two stops at the same position make a hard edge
  (`linear-gradient(to right, @a 50%, @b 50%)`); colors mix premultiplied (a transparent stop does not darken);
- `mix(...)` and `alpha(...)` apply to each stop: `"hover": { "background": "mix(@base, #FFFFFF, 0.15)" }` lightens a
  gradient; a widget that draws no gradient (and the contrast check of a text) takes its middle color.

`glow-color`, `glow-blur`, `glow-spread` light a box all around (a shadow that is not offset, grown by `spread`);
`shadow-offset` is `y` (down) or `[x, y]` (right, down). Both are drawn in the `margin` of the box, like the shadow.
The Showcase shows them all on its "Shapes and borders" page.

### Shapes

A box gets a shape other than the rounded rectangle from two keys. The shape gets the same fill, border, gradient,
shadow, glow and focus ring, and the pointer only hits inside it:

- `corner-shape`: the kind of the corners, `round` (the default), `bevel` (cut straight), `notch` (a square step),
  `scoop` (a quarter circle cut in), `squircle` (a superellipse) or `square`; one value for the four corners, or four
  (`"bevel round bevel round"` or a list), top left, top right, bottom right, bottom left as in CSS. The size of each
  corner is its `border-radius`.
- `shape`: the whole contour, which replaces `corner-shape`:
  - a preset: `hexagon`, `octagon`, `diamond`, `arrow-right`, `arrow-left`, `chevron-right`, `chevron-left`, `banner`,
    `ribbon`, or `none`;
  - `polygon(x y, x y, ...)`: three points or more, in `%` of the box, in pixels (`12px`, or a plain number), or
    `calc(100% - 20px)`; y goes down as in CSS; a leading `nonzero` or `evenodd` is accepted and ignored;
  - `path('M ... Z')`: an SVG path (`M L H V C S Q T A Z`, absolute or relative), flattened, then stretched from its
    bounds to the box; only its largest closed subpath is kept (no holes).

The shape keys ignore states: they are read in the normal state (as `border-radius`), so a `shape` set in `hover`
alone does nothing; a contour that changed under the pointer would move the hit test. A polygon whose edges cross
is refused. A broken value is logged (`Theme 'name', style 'key': the reason`) and the box keeps its rounded rectangle.
A concave shape is filled correctly; its sharp points are blunted by the miter limit of the border and the shadow.
A shaped box costs nothing per frame: its contour is built when the display is rebuilt, and a plain rounded rectangle
keeps its fast path. The Showcase shows them on its "Shapes and borders" page, section "Esoteric shapes".

### Images

A box takes images as in CSS. An image is `url(path)`: a path with a group (`DATA:/ui/frame.png`,
`THEME:x.png?lib=ewol`) is read as is, a bare path (`frame.png`) is in `DATA`, or in the folder of a theme pack
(next section). Every path of a theme (images, fonts, sounds, icons) goes through `Theme.fileUri`, the single
resolver. Images are PNG (or anything `javax.imageio` reads).

- `border-image: url(frame.png) 24 fill / 24px round` draws a frame cut in nine (9-slice). The four corners keep
  their size, the sides and the middle stretch or tile.
  - The slice (`24`, or `24 16 24 16` top, right, bottom, left) is in pixels of the image (no `%`).
  - `fill` also draws the middle; without it the middle is the `background`.
  - The width after `/` is in logical pixels, scaled with the interface (`24px`, or a plain number; four values
    allowed). It defaults to the slice.
  - The repeat is `stretch` (the default), `repeat` (whole tiles from the middle, cut at the ends) or `round` (tiles
    resized to fit a whole number of them). Two values set the horizontal sides first, then the vertical ones.
  - The longhands are `border-image-source`, `border-image-slice`, `border-image-width` and `border-image-repeat`.
    They cascade as in CSS, layer by layer: the base style, then each active state from the weakest to the
    strongest (`focused`, `checked`, `hover`, `pressed`, `drop-ok`, `drop-refused`, `invalid`, `disabled`). Within a layer a longhand wins over
    the shorthand; a later layer's shorthand resets every longhand of the layers before it. So a state can change
    only the image, `"hover": { "border-image-source": "url(frame-hover.png)" }`, or remove the frame,
    `"hover": { "border-image": "none" }`, even when the base set it with longhands.
  - The slice is required: unlike CSS, there is no default `100%` (the whole image in each corner). A source
    without a slice draws no frame and keeps the plain border.
  - The frame replaces the border (`border-color`, `border-width`) and ignores `border-radius` and `shape`, as in
    CSS. `padding` still places the content, so give it at least the width of the frame.
- `background-image: url(tile.png)` draws inside the contour of the box: round corners, `corner-shape` and `shape`
  clip it. It lies over the `background` color and under the border.
  - `background-size`: `auto` (the size of the image, in logical pixels), `cover`, `contain`, `W H` or a single
    `W` (`16px`, `50%`; the other side keeps the proportions).
  - `background-repeat`: `repeat` (the default), `no-repeat`, `repeat-x`, `repeat-y`.
  - `background-position`: `center`, `left top`, `right bottom`, `25% 75%`, `10px 20px`. It places the first tile,
    from the border box.
- `image-rendering: pixelated` (or `crisp-edges`) samples the nearest pixel, for pixel art. `auto` (the default)
  smooths.

`url(...)` takes quotes or none. `none` removes an image a parent style set. A broken value (a missing slice, a
`%` slice, `space`, an outset, an unknown word) is logged with its theme, style and key, and dropped. An image that
does not load draws nothing: the box keeps its `background` color (and, for a `border-image`, has no border).

A theme also gives its own icons, in an `"icons"` section beside `"styles"`. Each entry maps a name to an SVG,
written as a `url(...)` or a path: `"icons": { "check": "url(icons/tick.svg)", "close": "DATA:/icons/x.svg" }`. A
name the theme does not give is ewol's own (`THEME:icon/NAME.svg?lib=ewol`). An icon is still tinted with the text
color of the widget (the `text-color` of the item for a `MenuItem`, its disabled color when the item is off): an icon
is a black shape, which the widget recolors, so an icon of ewol or of a theme keeps one color and shows in every theme.
`Icon`, `CheckMark` and `MenuItem` take the icons of the theme; an `Icon` and a `CheckMark`
change theirs when the theme changes. The icons are inherited through `extends`.

The Showcase shows all of this on its "Images in themes" page: a wooden frame, a parchment card, stone buttons
with a hover and a pressed state, and tiled backgrounds in a rounded, a hexagonal and a star-shaped box. The images
of that page come from `samples/src/resources/test-ewol/data/gen-theme-images.py`.

### Text

A theme gives a text its font and its effects with the keys of CSS. They are inherited as in CSS: a label takes the
value of the nearest widget, from itself up, whose style sets the key, so the style of a button gives its font and
its shadow to the label inside. `Label.getEffectiveFontName()` names the font a label draws with (`url(its URI)` for a
file of a theme, else the registered name, else the font of the configuration).

```json
"Label.game": {
	"font-family": "url(fonts/medieval.svg), \"FreeSherif\", serif",
	"font-size": 40,
	"letter-spacing": "2px",
	"text-transform": "uppercase",
	"text-color": "linear-gradient(#FFF3B0, #F2C14E 45%, #B07A1A 55%, #6E4708)",
	"-webkit-text-stroke": "2px #3E2804",
	"text-shadow": "2px 2px 3px alpha(#000000, 0.6)"
}
```

| Key | Values |
|-----|--------|
| `font-family` | A list tried in order: a registered font name (`FreeSans`, quoted or not), `url(path)` (an SVG font, resolved by `Theme.fileUri`), or a generic name: `sans-serif` (FreeSans), `serif`, `cursive`, `fantasy` (FreeSherif), `monospace` (FreeMono), `system-ui` (the configured font). A missing file is logged and skipped, a name that is not registered too (a warning, once per name); nothing usable gives the configured font. |
| `font-weight` | `normal`, `bold`, `bolder`, `lighter`, or `100` to `1000` (600 and more is bold). Same as `font-bold`, which it overrides. |
| `font-style` | `normal`, `italic`, `oblique` |
| `letter-spacing` | `3px` (or `3`), `normal`: room after each letter, the last one too. It is in logical pixels and counts in the size. |
| `text-transform` | `uppercase`, `lowercase`, `none`: the case the letters are drawn and measured in; the text itself is kept. |
| `text-shadow` | `x y [blur] [color]`, several separated by commas; the first one is on top. Without a color, the shadow takes the text color. `none` removes them. An emboss is a pair: `-1px -1px 0 alpha(#FFFFFF, 0.8), 1px 1px 1px alpha(#000000, 0.6)`. |
| `-webkit-text-stroke` (or `text-stroke`) | `width [color]`: an outline around the letters. `none` or `0` removes it. Either name overrides the other: the one set in the nearer layer (a state before the base, the widget before its parents) wins. |
| `text-color` | A color, or a `linear-gradient(...)` / `radial-gradient(...)` over the text. |

The layout keys (`font-family`, `font-weight`, `font-style`, `letter-spacing`, `text-transform`) are read in the base
style, never in a state: a hover must not move the layout. `text-shadow`, the stroke and a gradient `text-color` may
change in a state.

Differences from CSS:

- **Fonts are SVG fonts.** ewol reads SVG fonts (`<font>` with `<glyph>`), not TTF or WOFF. Convert a TTF with
  fontTools (`SVGPathPen`), and give a right `cap-height`, because esvg sizes the glyphs from it. A font under the
  SIL Open Font License with a Reserved Font Name must be renamed once converted.
- **The outline lies outside the letters,** painted under them (`paint-order: stroke` in CSS terms). CSS centers it
  on the contour and paints it over the fill.
- **The effects keep room around the text.** A label is clipped to its box, so it grows by the reach of the effects
  of its base style (stroke + 1.5 × blur, plus the offset), the same on both sides so that a centered text stays
  centered. An effect of a state draws in that room: give the base an effect as large as the state's. The atlas of
  the font keeps room for the largest effect of every state, so a glow on hover loads nothing when the pointer comes
  and goes.
- **The reach of an effect is capped:** stroke + 1.5 × blur past 47 px on the screen is drawn cut down to it (the
  room of the atlas), and the theme logs a warning.
- **A shadow is clipped where it lands:** in a scrolled view, the shader cuts the text, its outline and its shadows
  at the edge of the view.
- **A gradient spans the text box,** not the line box. A `linear-gradient` follows its stops exactly at any angle
  (each glyph is cut along the lines of the stops); a `radial-gradient` is interpolated from the corners of each glyph.
  A markup color (`<color=...>`) wins over the gradient. On a background the application set
  (`Box.setBackground`), each stop is made readable as a plain `text-color` is.
- `font-size` is inherited, as in CSS: a label takes its own style's, else the nearest one of the widgets around it
  (the base of their styles).
- **A broken font never stops the application:** a font whose lines come out more than 4 times its size (a wrong
  `cap-height`), or a file that is not an SVG font esvg can read, is logged once and refused; the next font of the
  `font-family`, else the font of the configuration, draws the text. A font registered after the theme is read is
  picked at its next use.

A text without effects is drawn as before, in one pass from its plain atlas. A text with effects loads the same font
with empty room around each glyph (another atlas), then draws each shadow, the outline, then the text from the same
vertices: one pass more per effect, nothing rebuilt per frame. A broken value is logged as
`Theme '...', style 'key': ...` and dropped.

The Showcase shows them on its "Text in themes" page (`--page=text`): an outlined game title, an embossed one, a gold
gradient, buttons in a theme font, spaced capitals and a fallback. Its font is MedievalSharp (SIL Open Font License
1.1), converted and renamed `Showcase Medieval` (`samples/src/resources/test-ewol/data/showcase-medieval.svg`, with
its license beside it).

### Motion and sound

A theme animates the change of state of a box (hover, press, focus, check) with the `transition` of CSS, the opening
and the closing of the overlays with two keys of ewol, and names the sounds of the interface. ewol plays no sound
itself: the application gives a player (`ThemeManager.setSoundPlayer`, see the guide, "Themes and styles").

```json
"Button": {
	"transition": "background 150ms ease-out, glow-color 300ms, text-color 150ms",
	"sound-hover": "url(sounds/hover.wav)",
	"sound-click": "sounds/click.wav",
	"states": {
		"hover": { "background": "linear-gradient(90deg, #4A7, #3A9)", "glow-color": "alpha(@primary, 0.6)" },
		"disabled": { "sound-hover": "none", "transition": "none" }
	}
},
"Dialog": {
	"open-animation": "fade scale(0.96) 150ms ease-out",
	"close-animation": "fade 100ms ease-in",
	"sound-open": "url(sounds/open.wav)",
	"sound-close": "url(sounds/close.wav)"
}
```

| Key | Values |
|-----|--------|
| `transition` | `property duration [easing] [delay]`, several separated by commas, or `none`. The property is a key (`background`, `border-color`, `text-color`, `shadow-color`, `shadow-blur`, `shadow-offset`, `glow-color`, `glow-blur`, `glow-spread`, `outline-color`, `outline-width`, `outline-offset`; `knob` on a `SwitchMark`: the slide of its knob), `all`, or a group of CSS: `background-color`, `color`, `border`, `shadow` (or `box-shadow`), `glow`, `outline`. A duration is `150ms`, `0.2s`, or a number of milliseconds. |
| `transition-property`, `transition-duration`, `transition-timing-function`, `transition-delay` | The longhands of CSS, comma-separated lists repeated to the number of properties. In a layer a longhand wins over the shorthand; the shorthand of a stronger layer (a state) resets the longhands of the weaker ones. |
| easing | `linear`, `ease` (the default), `ease-in`, `ease-out`, `ease-in-out`, `cubic-bezier(x1, y1, x2, y2)` (x1 and x2 in 0..1). |
| `open-animation` | `[fade] [scale(n)] duration [easing]`, or `none`: an overlay comes in faded from 0 and/or scaled from `n` (0.95: a little smaller), around the center of its frame. On the style of the overlay: `Popup`, `Dialog`, `Menu`, `SelectPopup`, `Popover`, `Toast`. |
| `close-animation` | The same, played backwards when it closes; without one the `open-animation` is played backwards. |
| `slide-animation` | On the `Carousel` style (and `Accordion`, for the height of a section: `slide 200ms ease-out`): `slide duration [easing]`, or `none`. The slide that comes in pushes the other one out, from the side it comes from (`slide 300ms ease-in-out` in the default themes); `none`, or the animations turned off (`ThemeManager.setAnimations(false)`), shows the new slide at once. |
| `sound-click`, `sound-hover`, `sound-open`, `sound-close`, `sound-error` | `url(path)` or a bare path (resolved by `Theme.fileUri`, as the images and fonts), or `none` (a state silences the sound of the base). |

How it moves:

- **The transition of the new state** runs, as in CSS: a `hover` with `transition: background 300ms` and a base with
  `150ms` take 300 ms to come in and 150 ms to go. A box can set its own, which wins in every state:
  `button.transition("background 500ms ease-in-out")` (`AbstractBox.setTransition`).
- **Colors mix with their alpha** (a color against none fades out in its own hue); **gradients mix stop by stop**
  when they have the same kind and number of stops, a plain color against a gradient is that color at each stop;
  other pairs jump at half way, as CSS does for what it cannot mix. Numbers (blur, spread, width, offset) move.
- **The layout never moves:** padding, margin, border width, radius, font and size change at once. Images (a
  `border-image`, a `background-image`, an icon) switch at once too.
- **Turned back half way** (the pointer leaves before the end), the transition starts from the value shown then: no
  jump.
- **It ends on the target exactly,** and asks for frames only while it runs: an idle interface draws nothing.
- `ThemeManager.setAnimations(false)` turns every animation off (each change is instant, an overlay shows at once);
  a test without a screen (`HeadlessUi`) starts with them off, so that what it reads does not depend on time.
- An overlay that closes leaves at once (its listeners hear it, it takes no input) and is drawn a little longer while
  it fades out. Its fade multiplies the alpha of everything it draws; its scale moves the drawing, not the layout.

When the sounds play: `sound-hover` once each time the pointer enters the box (not at each move), `sound-click` on
the release that triggers the action of a button (or its key: Enter, space), `sound-open` and `sound-close` when an
overlay opens and closes (even with the animations off), `sound-error` when a field becomes invalid. Without a
player (the default) nothing plays; an exception of the player is logged, never thrown.

The Showcase shows them on its "Motion and sound" page (`--page=motion`): slow buttons, a glow coming in, a moving
gradient, a dialog and a popover opening, and a small player of the samples that logs what it plays.

## Theme packs

A theme with files of its own (frames, a font, sounds) is a pack: a folder holding `theme.json` and its files, or a
`.zip` of the same tree (`theme.json` at its root or in its single folder).

```
medieval/
  theme.json            "extends": "dark", "Panel": { "border-image": "url(images/wood-frame.png) 24 fill / 24px" }
  images/  fonts/  sounds/
```

- **A pack shipped with the application lives in the resources** (so in the jar): `myapp/data/theme/medieval/`,
  `Uri.setApplication(Main.class, "myapp/")` once at start, then `ThemeManager.load(new Uri("DATA",
  "theme/medieval"))`. Its files become `DATA:theme/medieval/...` URIs, read from the jar through the same
  application class (tested with a pack in a jar on a class loader of its own, `ThemePackTest`). A `DATA:` pack that
  is not found says to call `Uri.setApplication`. Never turn a resource into a `Path`: it fails inside a jar.
- A pack on the disk (a mod the user drops, a pack being drawn) is read with `ThemeManager.load(Path)`: a folder, a
  `.zip`, or the `.json` itself. A zip is read from the disk only (`FILE:`), never from the jar.
- Either call reads the pack and switches in one call; every widget restyles itself.
- In a pack, a bare `url(path)` and a bare icon path are relative to the folder of `theme.json`; a leading `/` is
  the root of the pack, `..` goes up; a path with a group (`DATA:`, `THEME:`) is read as is. The styles an
  application adds keep their own paths in `DATA`.
- `"extends"` takes a stock theme (`"dark"`) or another pack (`"../wood"`, `"FILE:/x/wood"`): each keeps the files
  of its own folder.
- A zip is unpacked into a temporary folder (removed at exit); an entry going out of it is refused.
- A pack that can not be read leaves the theme as it was (the error is logged); the Showcase ships the reference pack
  `samples/src/resources/test-ewol/data/theme/medieval` (wood, stone and parchment frames, the MedievalSharp font
  under the OFL with its license, gold titles, short transitions, sounds), its switch "Medieval" or
  `--theme=medieval`. Its images come from `data/gen-theme-images.py` (deterministic).

## Validation

A theme never stops the program: each problem is logged when its value is first read, with its fix, and the value
is dropped (the widget keeps its fallback). A problem inherited by several styles is told once.

- An unknown key or section: `Button 'border-radus': unknown key, did you mean 'border-radius'?` (edit distance),
  or a pointer to [THEME_KEYS.md](THEME_KEYS.md) when nothing is near.
- A wrong value names what to write: `'12' is not a color, write '#RRGGBB' ...`, `'120sec' is not a duration,
  write '120s'`, `'2px'`: write `2`; a word out of its list gives the nearest (`uppercas` ->
  `uppercase`).
- `theme.validate()` reads every style and checks that each file (image, font, sound, icon) exists, then returns the
  whole list (empty: clean); `ThemeManager.validate(Path|Uri)` does it for a pack without switching (a pack that can
  not be read gives one problem). The stock themes and the medieval pack validate clean (`ThemeValidationTest`).
- A key read only by a widget of the application is declared once, `ThemeKeys.declare("MyGauge", "my-key", ThemeKeys.Type.COLOR)`,
  so that it is not reported.

Every key, its type, the value of the light theme and the widgets that read it: [THEME_KEYS.md](THEME_KEYS.md),
generated from `ThemeKeys` by `ReferenceTest` (it fails when the file is behind the code).

## Style keys of the widgets

| Style | Keys |
|-------|------|
| `Window` | `background`, `text-color` |
| `Label` (`Label.muted`, `Label.title`, `Label.heading`, `Label.error`) | `text-color` (a color or a gradient), `font-size`, `font-bold`, and the text keys inherited from any style ("Text": `font-family`, `font-weight`, `font-style`, `letter-spacing`, `text-transform`, `text-shadow`, `-webkit-text-stroke`) (the others are read through the legacy color file) |
| `CheckBox`, `RadioButton`, `Switch` | `gap` (pixels between the indicator and the text) |
| `Box` and every box (`Button*`, `TextField`, `TextArea`, `Select`, `CheckMark`, `SwitchMark`, `KeyField`, `Section`, `ColorPicker`, `Dialog.*`, `*.frame`) | `background`, `border-color`, `border-width`, `border-radius`, `padding`, `margin`, `outline-color`, `outline-width`, `outline-offset`, `text-color`, `shadow-color`, `shadow-blur`, `shadow-offset`, `glow-color`, `glow-blur`, `glow-spread`, `shape`, `corner-shape`, `border-image` (`-source`, `-slice`, `-width`, `-repeat`), `background-image`, `background-size`, `background-repeat`, `background-position`, `image-rendering` (`background` and `border-color` take a gradient; a legend `Section` and the shadow of `Dialog` ignore the shape; `ProgressBar` is not a box and takes no image) |
| `TextField` | + `placeholder-color`, `cursor-color`, `selection-color`, `selection-text-color`, `password-char` (the dot of a password, its first character: `•`), `reveal-size` (16: the eye of a revealable password), `gap` (pixels between the text and the eye) |
| `TextField.reveal` (the eye of a revealable password, an icon) | `text-color` (the default themes: `@textMuted`) |
| `Form` | `required-mark` (" *": written after the label of a required field) |
| `Popup`, `Dialog` | `placement` (where the modal sits in the window: `center` (the default), `top-left`, `top`, `top-right`, `left`, `right`, `bottom-left`, `bottom`, `bottom-right`), `window-margin` (pixels kept to the edges of the window, kept on resize). Both are the fallback of what the code sets (`placement(...)`, `windowMargin(...)`): the code wins (GUIDE.md §8, "Where a dialog sits"). `Dialog` also has `backdrop-blur` (see "Blurred backdrop" below the table) |
| `TextArea` (extends `TextField`) | the keys of a `TextField` (its states too: `hover`, `focused`, `invalid`, `disabled`; `sound-error`), + `track`, `thumb`, `thumb-hover`, `thumb-drag` of its scrollbar, which lies in the right `padding`, against the border (the default themes: those of `Scrollbar`). A pack that restyles `TextField` restyles the text areas too |
| `CheckMark` / `RadioMark` | + `check-color` / `ring-color`, `ring-fill`, `dot-color`; the `invalid` state (a `CheckBox` or a `RadioGroup` that `Form.error` marks) gives the border of the box, or the ring, the danger color. A `RadioMark` also has `ring-width` (2), `dot-scale` (0.5: the dot's radius, a part of the ring's) and `halo-color` (a disc that fills the `padding` around the ring, the default themes give it to `hover` only), and `focus-offset` (2: how far the focus ring lies out of the frame, replacing `outline-offset`). The ring fills the frame inside the `padding`; checked, its colours and the dot's are those without `hover` and `pressed` (they outrank `checked`), so a hovered radio keeps its accent. The transition item `dot` (`"dot 140ms ease-out"`) grows the dot of the radio the user chooses and shrinks the one it leaves; none when the animations are off or the code sets the value |
| `SwitchMark` (the track of a `Switch`, a box) | + `knob-color` (per state: `disabled` greys it), `track-width` (36), `track-height` (20): the size inside the border, the knob a circle of the inner height (the `padding` is the room around it); `checked` is the state on (the default themes: a `@primary` track), `pressed`, `hover` (it outranks `checked`: the default themes give it a glow, not a background, so a hovered switch still shows it is on), `focused` (the outline), `invalid`, `disabled`. The transition item `knob` (`"knob 150ms ease-out"`) slides the knob, `all` too; none when the animations are off or the code sets the value |
| `KeyField` (a box) | the box keys; + `gap` (pixels between the key caps, which are `ShortcutBadge`s); `checked` is the state that waits for a key (the default themes: the focus border and a tint of the accent; `hover` is dropped while it waits), `invalid` while a refused key's message shows (in `Label.error`); the prompt is a `Label`, the empty value a `Label.muted` |
| `Spinner` (a busy sign; not a box) | `size` (24: the square of the ring), `stroke-width` (3), `arc-length` (100: degrees of the arc), `period` (900: milliseconds of a turn), `arc-color`, `track-color` (the faint ring, also the whole sign with the animations off), `gap` (pixels between the ring and the text) |
| `Badge`, `Badge.primary`, `Badge.danger`, `Badge.success`, `Badge.warning` (boxes) | the box keys and `font-size`, `font-bold`; a pill (`border-radius`) at least as wide as high; the variants change `background`, `text-color` and `border-width` only (the palette roles `primary`/`onPrimary`, `danger`/`onDanger`, `success`/`onSuccess`, `warning`/`onWarning`) |
| `CodeBlock` (a box, extends `TextArea`; its scrolled text takes the same style) | the box keys (`padding` is 0: the block pads its text by `code-padding`) and `font-family` (`monospace`, FreeMono); `code-padding` (8: the margin round the text and the gutter); the colours of the kinds of token `token-keyword`, `token-type`, `token-constant`, `token-string`, `token-number`, `token-comment`, `token-annotation`, `token-operator`, `token-punctuation` (the plain text is `text-color`); `token-<kind>-bold` (a boolean for each kind, true for `keyword` and `type` in the stock themes: the bold face of the font when it keeps the width of the regular one, else the run drawn twice 1 px apart, so the columns keep their grid); `selection-color`, `highlight-color` (a highlighted line), `gutter-color`, `gutter-line-color`, `line-number-color`, `line-number-active-color` (a highlighted line), `title-text-color` (the language label of the title bar), `button-color`, `button-done-color` (the Copy button, and while it says "Copied"), `button-text-color`; the sizes of the Copy button `button-radius` (4), `button-padding` (8, on each side of the word), `button-gap` (6, from the corner) and of the title bar `title-padding` (6, above and below its text); the scrollbar keys of `TextArea`; the states of a `TextArea` |
| `Chip` (a box), `Chip.close` (its cross, an icon) | the box keys; + `gap` (pixels between the text and the cross), `close-size` (14); the states `hover` (the border), `checked` (a selected chip: the default themes fill it with `primary`), `focused`, `disabled`; `Chip.close` sets the cross's `text-color` |
| `Rating` (a box without a frame) | the box keys; + `star-size` (20), `gap` (2: pixels between the stars), `star-color` (what is given), `empty-color` (the rest), `hover-color` (the preview under the pointer); the states `focused` (the ring), `disabled`. The stars are drawn: no image. The medieval pack of the samples gives them a gold of its own |
| `Chart` (a box without a frame, `org.atriasoft.ewol.widget.chart`) | the box keys (`gap` (8): the room between the legend, the titles, the labels and the plot; `font-size` (12) of every text); + `series-0` to `series-7` (the colors of the series, by rank, when a series has none: the dark theme gives lighter ones, the medieval pack inks and dyes with gold first), `text-color` (the labels of the axes), `title-color` (the titles of the axes and the legend), `hidden-color` (a hidden series in the legend), `axis-color` (the zero line and the left edge), `grid-color` (the lines of the ticks), `crosshair-color`, `highlight-color` (laid over the bars under the crosshair: a dark shade in the light theme, a light one in the dark theme), `tooltip-background` and `tooltip-color` (the box of the values); `min-width` (200), `min-height` (140), `line-width` (2), `point-radius` (3), `area-opacity` (0.18: the fill under a line), `bar-width` (0.7: the share of a category its bars take), `swatch-size` (10), `tooltip-padding` (8), `tooltip-radius` (6), `grow-duration` (300 ms: the values growing in when the shape of the data changes, with the animations on); the state `focused` (the ring) |
| `ImageCropper` (a box, `org.atriasoft.ewol.widget.media`) | the box keys (a `padding` of 4 around the view); + `shade-color` (dims what is outside the frame), `frame-color` (the edge of the frame), `handle-color` and `handle-border-color` (the eight handles), `grid-color` (the thirds, shown while dragging), `image-tint` (the color the picture is multiplied by: white shows it as it is, the `disabled` state dims it), `text-color` and `font-size` (14) of the message without an image; `min-width` (240), `min-height` (180), `handle-size` (10), `handle-hit` (18: how close a pointer grabs a handle), `frame-width` (2), `max-zoom` (16), `rotate-ring` (30: how far beyond a corner of the frame a drag turns the image); the states `focused` (the ring) and `disabled` (the picture dimmed, the shade, the frame and the handles grey) |
| `MapView` (a box, `org.atriasoft.ewol.widget.map`) | the box keys (the frame: `background`, `border-*`, a `padding` of 0); + `placeholder-color` (under the tiles not there yet), `tile-tint` (multiplies the tiles: white shows them as they are), `marker-color`, `marker-border-color` and `marker-size` (14: the diameter of a dot), `label-color`, `label-background` and `font-size` (13) of the labels, `track-color` and `track-width` (4) of the lines, `scale-color` and `scale-width` (100: the greatest length of the scale bar), `attribution-color`, `attribution-background` and `attribution-font-size` (11); `label-padding` (3: around a label, the attribution and the scale), `marker-border-width` (2), `scale-margin` (6: from the edge), `scale-line-width` (2) and `scale-tick` (6) of the scale bar; `min-width` (320), `min-height` (240); the states `focused` (the ring) and `disabled` (the tiles dimmed); its two zoom buttons have the style `MapView.button` (a `Button`) |
| `SignaturePad` (a box, `org.atriasoft.ewol.widget.media`) | the box keys (the paper: `background`, `border-*`); the cursor `crosshair`; + `pen-color` and `pen-width` (2.5), `baseline-color`, `baseline-width` (1), `baseline-position` (0.3: the height of the line, as a share of the pad from the bottom), `baseline-inset` (12: the room at each end), `hint-color`, `hint-gap` (8: above the line) and `font-size` (14) of the hint; `min-width` (240), `min-height` (120); the states `hover`, `focused` (the border and the ring) and `disabled` (the paper, the ink and the hint grey) |
| `QrCode` (not a box, `org.atriasoft.ewol.widget.qr`) | `dark-color` (the modules) and `light-color` (the square under them, quiet zone included): always dark on light, at least 7:1 (tested in each theme: black on white, near black on near white in the dark theme, ink on parchment in the medieval pack); `module-size` (3: the side of a module at the least size; a larger room gives larger modules, always whole pixels), `quiet-zone` (4: the margin in modules, unless `quietZone(int)` sets it), `radius` (0: the corners of the light square; always 0 when the quiet zone is 0, so that the corners of the finder patterns do not stick out), `message-color` (`@textDisabled`) and `font-size` (14) of the messages (a text too long, a widget too small for the code) |
| `Avatar`, `Avatar.small`, `Avatar.large` (boxes), `Avatar.more` (the "+N" one) | the box keys and `font-size`, `font-bold`; + `size` (40: the diameter; the box stays square), `border-radius` (999: a disc), `color-0` to `color-5` (the colors a name chooses from, stable for a name; `Avatar` only, the text on them is `text-color`), `status-size` (10), `status-online`, `status-away`, `status-busy`, `status-offline` (the dot), `ring-width` (2) and `ring-color` (the ring that cuts the dot from the disc). A picture is the style's `background-image` clipped by `border-radius`. `Avatar.more` and its sizes change `background` and `text-color` only |
| `AvatarGroup` (not a box) | `overlap` (6: how far an avatar lies over the previous one), `ring-width` (2) and `ring-color` (the border the group puts on each avatar, so that they read apart) |
| `ButtonGroup` (not a box) | none: the buttons keep their own `Button` style (`Button.primary`, `Button.flat`...); the group zeroes the inner corners and removes the doubled border |
| `InputGroup` (not a box), `InputGroup.addon` (a box: the text or icon part) | `InputGroup`: `border-radius` (the corners of the ring) and the `focused` state's `outline-color`, `outline-width`, `outline-offset` (the ring around all the parts; the parts draw none of their own). `InputGroup.addon`: the box keys and `text-color` (the default themes: a quiet fill, the border of a `TextField`) |
| `PinInput` (not a box), `PinInput.cell` (a box: one character) | `PinInput`: `gap` (8: pixels between the boxes). `PinInput.cell`: the box keys and `font-size`, `font-bold`; + `cell-width` (40), `cell-height` (48); the states `checked` (a box with a character), `focused` (the box the next character goes to, while the code has the focus), `invalid` (`invalid(true)` on the code), `disabled` |
| `Calendar` (a box), `Calendar.nav` (the month buttons, a `Button.flat`), `Calendar.title` (the month and year buttons) | `Calendar`: the box keys and `gap` (4: pixels between the header, the weekdays and the days). The other styles are cells: `Calendar.weekday` (the names of the days: `cell-width` 36, `cell-height` 26, the box keys, `font-size`, `font-bold`), `Calendar.week` (the week numbers, extends `weekday`), `Calendar.week.header` (the empty corner over them: `cell-height` 26, as a weekday) |
| `Calendar.day`, `Calendar.choice` (a day; an item of the list of months or years) | the box keys, `font-size`, `font-bold`, `cell-width` (36; 64 for a `choice`), `cell-height` (36; 40), the states `hover`, `pressed`, `focused` (the day the keys act on: its outline). The kind of a day is a style, so that the fill of the chosen day keeps under the pointer: `.other` (a day of the next or previous month: dimmed), `.today` (a ring), `.range` (between the two days of a range), `.selected` (the accent fill), `.forbidden` (greyed, no hover); `Calendar.day.selected` and `Calendar.choice.selected`, and so on |
| `DatePicker`, `DateInput` (boxes: the frame of the field), `DateInput.segment` (one of the day, month, year), `DateField.button` (the clear and the calendar buttons) | `DatePicker`/`DateInput`: the box keys as a `TextField`, the states `hover`, `focused`, `invalid` (a date out of the rules, a typed date that does not exist, `invalid(true)`), `disabled`; + `field-width` (170 and 190: the least width of the field). `DateInput.segment`: the box keys and `min-width` (24: the least width of a segment, the year takes 1.7 times it); `.empty` (the placeholder: `@textMuted`) and `.active` (the segment the keys act on: its `background`). `DateField.button`: a `Button.flat` |
| `Skeleton`, `Skeleton.circle` (a disc) | `background` (the grey), `highlight` (the band that moves across, at the `shimmer-width` fraction of the shape: 0.5), `period` (1500: milliseconds of a pass), `border-radius`; for lines of text: `line-height` (14), `line-gap` (8), `last-line-width` (60: percent of the width). With the animations off the shape stays `background` |
| `Section` (its title: `Section.title`, a label style) | + `legend` (`false`: a card with its title inside, `true`: the title in the border), `gap` (pixels between the title and the content) |
| `TabView.bar`, `TabView.page` (boxes) | the strip of the tabs (the default themes: a line under it; the widgets of its slots `afterTabs` and `barEnd` keep their own styles) and the frame around the pages |
| `TabView.bar` (number keys) | `side-min-width`, `side-max-width`: the width of a bar at the left or at the right is its widest tab between the two (a longer text is cut with an ellipsis and shown whole in a tooltip) |
| `TabView.tab` (a `Button` style) | the box keys per state: `checked` is the tab of the page shown (the default themes: a `@primary` line under it), `hover`, `pressed`, `focused`, `disabled`; number keys `gap` (between the icon, the text and the cross), `icon-size` (the icon of a tab), `close-size` (its close cross), `font-size` (the text of a tab, 12 in the stock themes) |
| `TabView.close` (a `Widget` style) | the close cross of a closable tab: it takes the text colour of the tab |
| `TabView.bar.bottom`, `TabView.tab.bottom` | the bar and the tabs under the pages (`tabsAt(BOTTOM)`): they inherit the two above, the default themes turn their lines over |
| `TabView.bar.left`, `TabView.tab.left`, `TabView.page.left`, `TabView.bar.right`, `TabView.tab.right`, `TabView.page.right` | the bar and the tabs on a side (`tabsAt(LEFT)`, `tabsAt(RIGHT)`): the line of the bar is on the side of the pages and the tab shown joins them; the page frame keeps its room on the side of the bar |
| `Carousel` (a box) | + `slide-animation` ("Motion and sound"); its `focused` state draws the outline |
| `Carousel.arrow`, `Carousel.dot` (`Button` styles) | the arrows (an icon button) and the dots (`checked`: the slide shown) |
| `Accordion` (a box without a frame) | the box keys; + `slide-animation` ("Motion and sound": the height of a section that opens or closes) |
| `Accordion.header` (a `Button.flat` style) | a line under the header; + `gap` (8: between the icon, the title and the chevron); the states `hover`, `pressed`, `checked` (the section is open: the default themes color the title with `primaryText`), `focused`, `disabled`. Its chevron is an icon that takes the `text-color` |
| `Accordion.body` (a box) | the frame around the content of a section: the box keys (the default themes: no border, a `padding` of 8 12 12 12) |
| `Breadcrumb` (a box without a frame) | the box keys; + `separator-text` (`"chevron"`: an icon, or a text such as `"/"`) |
| `Breadcrumb.item` (a `Button.flat` style) | a link: the box keys per state (`hover`, `pressed`, `focused`); + `gap` (6: between the icon and the text of an item); also the style of the "…" button |
| `Breadcrumb.current` (a `Button.flat` style) | the last item, the place of the user: no link, the `text-color` of the text; `Breadcrumb.separator` (extends `Widget`) is the text between two items, `text-color` |
| `Pagination` (a box without a frame) | the box keys; + `gap` (pixels between the buttons: 4) |
| `Pagination.page` (a `Button.flat` style) | the page buttons and the arrows: the box keys; `checked` is the current page (the default themes fill it with `primary`), `focused`, `disabled` |
| `Pagination.ellipsis`, `Pagination.summary` (extend `Widget`) | the "…" between pages and the "Page 3 of 20" of the compact mode: `text-color` |
| `Stepper` (a box without a frame) | the box keys; + `circle-size` (the diameter of the circle of a step: 28), `line-width` (2), `line-length` (the least length of a line between two steps: 24), `gap` (8: the room around a step's text) |
| `Stepper.step` (a `Button.flat` style), `Stepper.step.error` | a step (the circle and its texts): `text-color` per state (`hover`, `checked`: the current step, `focused`, `disabled`); `.error` is the step in error |
| `Stepper.circle` and `.current`, `.done`, `.error`, `.disabled` (boxes) | the circle: `background`, `text-color` (the number, the icon), `border-color`; its radius is half the `circle-size` of `Stepper` (a disc whatever the size) |
| `Stepper.line`, `Stepper.line.done`, `Stepper.line.spacer` | the line between two steps (`background`, `@borderStrong` by default as `Timeline.line`: 3:1 on the surface, `@border` is too faint), the one after a step that is done (`@primary`), and the invisible indent of the vertical form |
| `Tour`, `Tour.card`, `Tour.veil` | the overlay of a guided tour (`Tour` is a box without a frame), the card of a step and the veil over the window. `Tour` takes `open-animation` (`fade 150ms ease-out`) and `close-animation` (`fade 100ms ease-in`): the veil, the card and the arrow fade together, and not at all when the animations are off. The `border-color` of `Tour.card` is also the stroke of the arrow, which stands on the veil: it reaches 3:1 against the veil over the window (`@text` in light, `@borderStrong` in dark and medieval; `@border`, 1.3:1, would vanish) |
| `Timeline` (a box without a frame) | the box keys; + `dot-size` (the diameter of the dot of an item: 12), `icon-dot-size` (of a dot that holds an icon: 24), `line-width` (2), `gap` (between the line and the texts: 12), `item-gap` (between two items: 16), `item-width` (the column of a horizontal timeline and the widest text of a vertical one: 180) and `dash` (the dashes of the line to the pending item: 4) |
| `Timeline.dot` and `.primary`, `.success`, `.warning`, `.danger`, `.pending` (boxes) | the dot of an item by tone (`Timeline.dot` is the neutral one): `background`, `border-color` and `border-width` (the ring), `text-color` (its icon); its radius is half the dot: a disc. `.pending` is hollow, and its ring is what pulses. The neutral fill is `@surface` (not `@surfaceVariant`, the hover background of `Timeline.item`, where it would vanish). A theme whose accent is lost on its ground overrides the tones: the medieval pack draws `.primary` and the ring of `.pending` in its gold (the dark red is 2:1 on the dark wood) |
| `Timeline.line`, `Timeline.line.pending` | the line between two dots (`background`, `@borderStrong` by default: 3:1 on the surface, `@border` is too faint), and the dashed one that leads to the pending item |
| `Timeline.label`, `Timeline.title`, `Timeline.description` (text styles) | the label (a date), the title and the description of an item: `text-color`, `font-size` |
| `Timeline.item` (a box) | an item of an activatable timeline: `background` in the `hover` state, `border-radius`, and the `focused` outline (`outline-color`, `outline-width`, `outline-offset`) of the focus ring around the item of the cursor |
| `Stepper.description` (extends `Widget`) | the line under the label of a step: `text-color`, `font-size` |
| `Drawer` (a box: the panel) | the box keys; + `size` (the length of the panel across the window: 320), `slide-animation` ("Motion and sound"); `Drawer.veil` (the dimmed backdrop of the `over` mode: its `background` and `backdrop-blur`) |
| `Sidebar` (a box: the panel, `plain` variant) | the box keys; + `width` (256), `rail-width` (the collapsed width: 56), `min-width` (160), `max-width` (480), `breakpoint` (the window width under which it becomes a drawer: 720), `slide-animation` (the collapse, "Motion and sound") |
| `Sidebar.floating`, `Sidebar.inset` (the other two variants) | the keys of `Sidebar`: `floating` is a raised card with a `margin`, a `border-radius` and a shadow (`rail-width` 72); `inset` has no border or background (`rail-width` 64) and its page (`Sidebar.inset.content`) is the card |
| `Sidebar.content` (the page beside the panel), `Sidebar.header`, `Sidebar.footer`, `Sidebar.groupLabel` (the label of a group, a muted `Label`) | the box keys |
| `Sidebar.item` (a box: a row) | the box keys; + `gap` (pixels between the icon, the label, the badge and the chevron: 8); states `hover`, `checked` (the active item), `focused` |
| `Sidebar.sub` (the sub-items of a folder), `Sidebar.action` (the button shown on hover), `Sidebar.trigger` (the collapse button) | the box keys; `Sidebar.action` and `Sidebar.trigger` extend `Button` |
| `Slider` | `track-color`, `fill-color`, `cursor-color`, `cursor-border-color`, `marker-color`; in the `focused` state `outline-color`, `outline-width`, `outline-offset` (the focus ring around the cursor, as the ring of a box) and `focus-ring-color` (a halo filled behind the cursor; none in the default themes) |
| `ProgressBar` | `track-color`, `fill-color`, `border-color`, `border-radius`, `bar-height` (8); the moving stripe of an indeterminate bar: `stripe-width` (0.3: its share of the bar), `stripe-period` (1400: milliseconds to cross the bar once; there and back is two periods), `dash-length` (8: the dashes of the still pattern); the value written in or beside the bar: `font-size` (11), `label-gap` (6), `label-padding` (4: inside the bar), `label-color` (beside it or over the empty track), `label-fill-color` (over the fill; a bar thinner than its text uses `label-color`); the state `disabled` |
| `ProgressBar.small`, `ProgressBar.large` (`ProgressBar.size(ProgressSize...)`) | `bar-height` (4 and 16) and `font-size` (9 and 12): they inherit `ProgressBar`. The size is kept apart from the style of the application: `style("Upload").size(LARGE)` takes `Upload.large` if the theme defines it, else `ProgressBar.large` (the same for `ProgressCircle`) |
| `ProgressCircle` (a round progress; not a box) | the keys of the `Spinner` (`size` (40: the square), `stroke-width` (4), `arc-length` (100: degrees of a wait), `period` (1000), `arc-color`, `track-color`), + `font-size` (10) and `label-color` (the value in the middle); the state `disabled` |
| `ProgressCircle.small`, `ProgressCircle.large` | `size` (24 and 72), `stroke-width` (3 and 6), `font-size` (9 and 16) |
| `AngleSlider` (a dial; a box without a frame) | the box keys; + `size` (96: the square), `ring-width` (6), `handle-size` (18: the diameter of the handle), `font-size` (16), `track-color` (the ring), `arc-color` (the ring up to the value), `handle-color`, `handle-border-color`, `handle-border-width` (2), `label-color` (the value in the middle); states `focused` (the outline), `disabled` |
| `RadialMenu` (a ring of choices round the pointer; a pop-up) | the box key `background` is the dim behind the ring (`@overlay`; transparent for none), `open-animation` and `close-animation` as the other overlays; + `inner-radius` (56: the dead zone), `outer-radius` (150), `gap` (4: the width of the gap between two slices, the same from the inner edge to the outer one, and between the slices and the dead zone), `edge-margin` (8: room kept to the window edges), `icon-size` (28), `font-size` (13: the labels), `center-font-size` (15) and `hint-font-size` (11) in the dead zone, `slice-color`, `slice-hover-color` (the slice under the pointer or the keys), `slice-disabled-color`, `label-color`, `label-hover-color`, `label-disabled-color` (the label and the icon, tinted), `center-color` (the dead zone), `center-label-color`, `hint-color`, `sub-mark-color` (the mark on a slice that opens a sub-ring) |
| `CommandPalette` (the Ctrl+K search; a pop-up, `org.atriasoft.ewol.widget.command`) | the box keys (the frame: `background`, `border-*`, `border-radius`, `padding`, `margin`, the shadow), `placement` (`top`) and `window-margin` as a pop-up, `open-animation` and `close-animation`; + `width-percent` (50: its width in percent of the window) and `max-width` (640). The field is a `TextField`; the rows are the style `CommandList` |
| `Console` (a log and a command line; `org.atriasoft.ewol.widget.console`) | the box keys (the frame), `font-family` (`monospace`), `font-size`, `text-color` (the default text), `debug-color`, `info-color`, `warn-color`, `error-color`, `input-color` (the echo of a typed line), `prompt-color`, `prompt` (the text in front of an input line, `"> "`), `selection-color` (the selected lines), `new-color` and `new-text-color` (the mark "N new lines"), `log-padding` (6) and `drop-down-height` (33: percent of the window, as a drop-down). The prompt of the input row is the style `ConsolePrompt` (a `Label`) and the line the style `ConsoleInput` (a `TextField` with no frame) |
| `PropertyGrid` (rows of typed properties; `org.atriasoft.ewol.widget.property`) | `name-share` (the percentage of the width the names take, 40; the user moves the split), `row-padding`, `name-color`, `modified-color` (the name of a row that differs from its default, drawn bold), `stripe-color` (the odd rows), `separator-color` (the line between the columns), `section-background`, `section-text-color`, `section-chevron-color`, `axis-x-color`, `axis-y-color`, `axis-z-color` (the letters of a vector), `handle-color`, `handle-hover-color`, `handle-width` (the drawn width of the handle that moves the split, 3) and `handle-hit-width` (the distance from the split, on each side, where the mouse takes the handle, 3), `font-size` (13, the names and the section titles), `min-width` (240, the narrowest grid), `name-gap` (3) and `editor-gap` (4) (the room around the split), `editor-min-width` (20), `column-min-width` (60, the narrowest column a drag leaves), `separator-width` (1), `name-min-width` (24), `text-indent` (22, where a section title starts), `chevron-size` (4), `chevron-width` (1.5) and `chevron-x` (10) (the section arrow) |
| `ConsoleDropDown` (the frame of a drop-down console, a pop-up) | the box keys, `placement` (`top`) and `window-margin` (0); the slide follows the animation setting |
| `CommandList` (the rows of a `CommandPalette`, extends `SelectList`) | `text`, `hover` (the highlighted row), `selected-text` (its text), `match` (the letters the search matched), `category-text` (the category before the title), `badge` and `badge-text` (the key caps of a shortcut), `empty-text` ("No command found"), `row-height` (34), `max-rows` (8), `min-width` (320), `padding-x` (12), `icon-gap` (8), `icon-size` (16), `badge-font-size` (11), the key caps `badge-padding` (4), `badge-padding-y` (2), `badge-gap` (3), `badge-min-width` (18) and `badge-radius` (3), `border-radius`, `font-size`, and the `track` / `thumb` of the scrollbar |
| `Timer` | `gap` (pixels between the time and the buttons); the time is a label of the style `Timer.time` (`text-color`, `font-size`, `font-bold`), `Timer.ended` once a countdown has ended; its buttons keep the `Button` styles |
| `ScrollView`, `ScrollableWidget` (`Scrollbar`) | `track`, `thumb`, `thumb-hover`, `thumb-drag` |
| `AbstractCellList`, `ListFileSystem` (no widget, the name of the legacy color file `color/ListFileSystem.json`) | `text`, `background1`, `background2`, `selected` (stronger in the `focused` state; the legacy file reads the normal state) |
| `ListView` | `background`, `border-color` (`@focus` in the `focused` state), `border-width`, `border-radius`, `padding` (between the frame and the rows), `text`, `placeholder-color`, `hover`, `selected` (stronger in the `focused` state), `selected-text`, `row-height` (30), `row-radius`, `font-size` (0: the system's), and the scrollbar keys of `ScrollableWidget` |
| `TreeView` | `text`, `background1`, `background2`, `selected` (stronger in the `focused` state), `chevron`, `headerBg`, `headerText`, `headerSeparator` (`indentGuide` if none), `indentGuide`, `indentGuideHover`, `indent` (the width of one level, logical pixels, 20), `sort-arrow-size` (the width of the arrow of a sorted column, 10), `sort-arrow-gap` (the room around it, 6: it follows the text, and precedes it in a right-aligned column), `hover` (the row under the pointer of a flat list, a `Table`), `empty-text` (the text of an empty list) |
| `Table` (extends `TreeView`) | the keys of `TreeView`, and for the editable cells `check-color` (the check mark of a bool cell) and `check-size` (its side in pixels); a theme styles the table apart from a tree with `Table` |
| `Table.editor` (extends `TextField`) | the text editor laid over a cell: no margin, a small padding, the focus colour as border; its state `invalid` (the text is refused) draws the border in the error colour |
| `Toolbar`, `Toolbar.vertical` (boxes) | the box keys (a `border-width` on the side of the content: the bottom of a horizontal strip, the right of a vertical one); + `gap` (the space between two items, 2) |
| `Toolbar.button` (extends `Button.flat`) | the keys of a flat button; the state `checked` is a toggle that is on, `disabled` an item that is off |
| `Toolbar.separator` | `line-color` (the line between two groups of items), `line-width` (1), `space` (the room it takes along the strip, 7), `length` (its least length across the strip, 16), `inset` (the room kept at both ends of the line, 2) |
| `StatusBar` (a box), `StatusBar.section` (a box) | the box keys; a section has a line on its left (`border-width`) except the first of a side, a `padding` and a `text-color` |
| `StatusBar.grip` | `grip-color` (the dots of the corner of the window, dragged to resize it), `size` (the square it takes, 14), `dot-size` (2), `dot-gap` (the step between two dots, 4) |
| `FileList` (the file chooser's list) | `background`, `text`, `text-muted`, `header-text`, `header-text-hover`, `header-line`, `hover`, `selected` (its `focused` state when the list has the focus), `row-height`, `header-height`, `border-radius` (of the hover and selection), `empty-icon`, `icon-folder`, `icon-file`, `icon-text`, `icon-image`, `icon-code`, `icon-document`, `icon-archive`, `icon-audio`, `icon-video` (palette `folder`, `fileImage`, `fileCode`, `fileDocument`, `fileArchive`, `fileAudio`, `fileVideo`) |
| `SelectList` (the rows of a `Select`'s list, in the `SelectPopup.frame`) | `text`, `hover` (the highlighted row), `selected` and `selected-text` (the row of the current value), `check` (its check mark), `row-height` (32), `max-rows` (rows shown before it scrolls, 8), `border-radius` (of the rows), `font-size` (0: the system's), and the scrollbar keys of `ScrollableWidget` |
| `MultiSelect` (a box, extends `Select`), `MultiSelect.arrow`, `MultiSelect.clear` (its two icons, extend `Select.arrow`) | the keys of `Select` (its states too); `chip-gap-x` / `chip-gap-y` (the room between two chips of a line, and between two lines: 4); the chips keep their own `Chip` style, `Chip.icon` (the icon before a chip's text, extends `Widget`) |
| `TagsInput` (a field of free text tags, extends `TextField`: its states too, `invalid` shows a refused text), `TagsInput.chip` (a tag, extends `Chip`), `TagsInput.list` (the suggestions, extends `MultiSelectList`) | the keys of `TextField`; `chip-gap-x` / `chip-gap-y` (the room between two chips of a line, and between two lines: 4); `max-suggestions` (the most rows of the list of suggestions: 8); the list takes the keys of `MultiSelectList` |
| `MultiSelectList` (the rows of a `MultiSelect`'s list, in the `SelectPopup.frame`; extends `SelectList`) | `text`, `hover` (the row highlighted by the keys or a click: `@selection`), `selected-text` (a chosen row), `check`, `row-height` (32), `max-rows` (8), `border-radius`, `font-size` and the scrollbar keys, as `SelectList`; + `pointer-hover` (a row only under the mouse, lighter than `hover`: `@hover`), `match` (the background of the part of a label the search matched, `alpha(@primary, 0.28)` in the default themes), `group-text` (the title rows, `@textMuted`), `disabled-text` (a disabled option, `@textDisabled`); `padding-x` (the room left and right of a row, 10), `icon-gap` (between an icon or the check and its label, 8), `indent` (before the options of a group, 14); the empty text ("No result") takes `group-text` |
| `PlacesList` (its sidebar) | `background`, `border-radius`, `text`, `title`, `icon`, `hover`, `selected`, `selected-text`, `row-height`, `row-radius` |
| `PathBar` (its path) | `background`, `border-color`, `border-width`, `border-radius`, `text` (the folder shown), `text-muted`, `separator`, `hover`, `height` |
| `Resizable` (not a box) | `grip`, `grip-hover` (hovered or focused), `grip-drag` (the colors of the bars on the edges and the dots of the corners), `grip-size` (8: the band of an edge that the pointer takes, in logical pixels; a corner is a square of twice that), `grip-length` (28: the bar of an edge), `grip-thickness` (3) |
| `SplitPane` | `separator`, `separator-hover`, `separator-drag`, `separator-line` and `separator-line-active` (the width of the line drawn in the middle of the separator, at rest and under the mouse; the whole separator by default) |
| `MenuBar`, `MenuItem`, `MenuSeparator`, `ShortcutBadge` | `background`, `border-color` / `text-color`, `badge-*` / `line-color` |
| `MenuBar.button` (a `Button` style) | the box keys per state, `checked` for the menu open; number key `font-size` (the text of a menu title, 12 in the stock themes) |
| `MenuItem` | + `height` (of a row, 28 by default), `border-radius` (of the hover), `shortcut-style` (`text`: "Ctrl+N" in `badge-text-color`, `keys`: one key cap per key, the default) |
| `Tooltip` (the card of `widget.tooltip(...)`, a box style), `Tooltip.text` (its text) | the box keys (`background` is the palette `tooltip`, `text-color` the `onTooltip`: inverted, so the dark theme gets a light card); + `max-width` (pixels at which the text wraps, 320); `Tooltip.text`: `font-size` (12), `text-color` |
| `Dialog` (the veil) | `background`, `backdrop-blur` (8: see "Blurred backdrop" below); `shadow-*` are those of the frame, drawn over the veil (none with a skin) |
| `Dialog.footer` | + `gap` (pixels between the footer's widgets, none with a skin) |
| `Toast` (`Toast.info`, `Toast.warning`, `Toast.error`) | the box keys; + `accent-color` (the icon of the kind); `Toast.description`, `Toast.close`: `text-color` |
| `DragGhost` (a box: the chip that follows the pointer in a drag and drop; `DragGhost.text`: its text) | the box keys (`border-color` is `@borderStrong`, neutral: a coloured border would read as the ok or refused frame); + `ghost-gap` (12: pixels between the pointer and the chip), `threshold` (4: pixels the pointer moves before a press becomes a drag), `opacity` (0.75: of the ghost), `return-time` (0.2: seconds the ghost takes to go back when nobody took the drop, 0 with the motion off), `ok-color` (`@focus`) and `refused-color` (`@danger`) (the frame the window draws around a drop target that takes / refuses the drag; `@focus`, not `@primary`, so that a theme whose primary is red, the medieval one, keeps the two apart), `frame-width` (2), `line-color` (`@focus`), `line-width` (2: where a list or a tree inserts the drop), `scroll-zone` (24: pixels from the edge of a list or a tree where the drag scrolls it), `scroll-speed` (600: pixels per second). A drop target's own style can set `drop-ok` and `drop-refused` states |
| `FloatingPanel` (a box: the frame of a floating panel) | the box keys (`margin` is the room of the shadow, outside the bounds of the panel: 4, 8, 12, 8); + `animation-duration` (160: milliseconds of the minimise and maximise, 0 or the motion off: none) |
| `FloatingPanel.header` / `FloatingPanel.header-inactive` (boxes: the title bar of the panel in front / of the others; `mouse-cursor: move` is the pointer over it), `FloatingPanel.title` / `FloatingPanel.title-inactive` (their text), `FloatingPanel.button` (the minimise, maximise and close buttons, a `Button.flat`), `FloatingPanel.body` (a box: the content) | the box keys, the text keys, the button keys |
| `FileUpload` (a box: the zone, the list of the files and the refused ones) | the box keys (none drawn by default); + `gap` (8: pixels between the zone, the list and the refused files; half of it between two rows) |
| `FileUpload.zone` (a box: the drop zone) | the box keys; the `hover`, `focused` (keyboard), `drop-ok`, `drop-refused` and `disabled` states set `border-color` and `background`; `mouse-cursor` (`pointer`) |
| `FileUpload.row` (a box: a file of the list), `FileUpload.remove` (its remove button, a `Button.flat`) | the box keys, the button keys |
| `NumberField` | `outline-color`, `outline-width`, `outline-offset`, `border-radius` in the `focused` state: the focus ring of the whole input (entry and steps), drawn when its entry has the focus; the `invalid` state (a typed number out of the range, not a number) gives the ring its color |
| `ColorPicker.plane` (the saturation/value square) | `border-color`, `border-width`, `border-radius` (the `focused` state is the keyboard focus), `min-width`, `min-height` (of the square), `cursor-radius` (of the ring, also the room around the square), `cursor-color` (the ring), `cursor-halo` (the dark lines on its sides) |
| `ColorPicker.strip` (the hue and alpha strips) | `border-color`, `border-width`, `border-radius`, `bar-height`, `cursor-radius`, `cursor-color`, `cursor-halo` |
| `ColorPicker.preview` (old \| new), `ColorPicker.well` (the color inside a `ColorPicker` button) | `border-color`, `border-width`, `border-radius`, `divider-color` (between the halves), `hover-color` (over the old half under the mouse), `min-width`, `min-height` |
| `ColorPicker.checker` | `checker-light`, `checker-dark`, `checker-size`: the checkerboard under a transparent color (palette `checkerLight`, `checkerDark`) |
| `ColorPicker.swatches` | `swatch-1`... `swatch-10` (the palette: text, accents and surface of the theme), `size` (height of a cell), `gap`, `border-color`, `border-radius`, `empty-color` (a free cell of the recent colors), `hover-color`, `selected-color` |

**Blurred backdrop.** A pop-up with a veil (`Dialog`, `Drawer.veil`) blurs the window under it when its style
has `backdrop-blur` (logical pixels, the radius of a gaussian as in the CSS `backdrop-filter: blur()`; 0 or no key:
the plain veil). The veil's `background` is drawn over the blurred window, so a frosted glass keeps the dim of the
theme. The window is drawn once when the pop-up opens (at a quarter of its size, then blurred on the processor),
and again only when the window is resized, the theme changes, or what lies under the pop-up is built again (at most
every 300 ms): nothing per frame. Only the top pop-up with a blur gets it; a `Popup` without a veil, a menu and a
popover never blur. Without OpenGL (headless, a test, another backend) the veil is plain. A window that holds a
3D view (an ege scene) under the dialog keeps the plain veil (a WARN in the log): the scene draws in a pass of
its own, which cannot open inside the capture.

**The mouse cursor.** Every style may set `mouse-cursor` (a word of the CSS `cursor` property: `default`, `pointer`, `text`, `wait`, `crosshair`, `help`, `move`, `grab`, `grabbing`, `not-allowed`, `col-resize`, `row-resize`, `nwse-resize`, `nesw-resize`, `n-resize`, `s-resize`, `e-resize`, `w-resize`, `ne-resize`, `nw-resize`, `se-resize`, `sw-resize`, `none`), and it is read in the states: the default themes give `pointer` to `Button` (and so to every style that extends it), `CheckBox`, `RadioButton`, `Switch`, `Select`, `MenuItem`, `Rating` and `Slider` (`grabbing` in its `pressed` state), `text` to `TextField` (and so to `TextArea` and the entry of a `NumberField`). A widget whose style has none shows the arrow, a disabled one the arrow unless its `disabled` layer sets one; the cursor the code gives (`cursor(Cursor)`) wins over the style (GUIDE.md §5, "The mouse cursor").

Other named styles: `Button.icon|primary|secondary|flat|danger`, `Label.muted|title|heading|error`, `Panel` (a card, also a
`Box`), `Select.arrow`,
`SelectPopup.frame`, `NumberField.entry|down|up` (and `NumberField.entry.alone`, the entry of a field with no step button, `SpinPosition.NONE_NONE`: the margin and the round corners of a text field), `Dialog` (the veil),
`Dialog.frame|header|title|content|footer|close|error`, `Popover.frame`, `Tooltip|Tooltip.text`, `MenuBar.button`, `Menu.frame`,
`FileChooser.tool|preview|thumbnail|previewName|error`, `FileChooser.tree` (the folder tree: a `TreeView`, `width`, its width in
logical pixels when the chooser opens, and `indent`, 12: narrower levels so a deep path leaves room for the names).

### The built-in look

- **Rhythm.** Spacing goes by 4 (`spacing`); a control is 32 pixels high (buttons, entries, selects, number
  inputs); radii are `radius-small` 4 (menu rows, ticks), `radius` 6 (controls), `radius-medium` 8 (popups),
  `radius-large` 10 (cards, dialogs, toasts). Entries and selects take `input-padding-x`/`-y`.
- **Palette.** A neutral ramp (`background` < `surface` <= `surfaceRaised`, which is `@surface` in light and a
  step toward the text in dark), `border` for frames of surfaces, `borderControl` (a step from `border` toward
  `text`) for controls, `borderStrong` (3:1 on `surface`) for the frame of an entry or a select; one accent
  (`primary`), and `primaryText` when it is written on a surface; `dangerText` is the danger color written as text
  (an error message). A theme that extends a built-in one and
  changes `surface` or `border` gets its popups and control frames in tune.
  Every text color reaches WCAG AA on the surface it is written on (`ThemeTest` checks it).
  Every color of the palette, its role and its light and dark values: [THEME_KEYS.md](THEME_KEYS.md#palette)
  (generated from `ThemeKeys.paletteRoles()`). There is no color for a 3D scene or a game view: its placeholder
  (before the first frame) takes `background`; a color of the application is an entry it adds to its own palette
  (`"palette": { "sceneSky": "#20304A" }`, then `ThemeManager.get().color("sceneSky")` or `@sceneSky` in a style).
- **States.** Hover and pressed darken (or lighten in dark) the background a little and the border more;
  checked is a tint of the accent; the frame keeps its color in the `focused` state: the focus is a ring.
- **The focus ring: one mechanism.** Every focusable widget shows the keyboard focus with the outline keys
  (`outline-color` `@focus`, `outline-width` `@outline-width`) set in its `focused` state, never with a look of its
  own. A control (every `Button` variant, `CheckMark`, `RadioMark`, `SwitchMark`, `Chip`, `Rating`, `ColorPicker`,
  `Carousel`) has the ring **outside** its frame, `outline-offset` `@focus-ring-offset` (4): a gap of the background
  between the frame and the ring, so a filled control (a primary button, a switch that is on) still shows it. An
  entry, a select and a key field keep their halo at offset 2 in their `margin`. A tab draws it **on** its frame
  (offset 0: the tabs touch each other); a list, a tree and a file list on the frame of their view (offset 0), with a
  stronger `selected`; a `Slider` around its cursor (`cursor-border-color` and the outline keys of its `focused`
  state, drawn on the cursor's frame). A ring outside the frame takes no room in the layout (as a CSS outline): it is
  drawn over the rest of the window, so a control held tight (a box in a row, a button at the edge of a dialog, two
  buttons that touch) shows the whole ring; only a scrolled view still cuts it at its edge. A theme that wants
  another ring changes the palette entry `focus` or the metric `focus-ring-offset`. The `RadioMark` is the exception:
  its frame holds the halo of the hover (`padding` 3), so its ring sits at its own `focus-offset` (2 in the stock
  themes; it replaces `outline-offset` for this widget), which does not follow `focus-ring-offset` (a theme value has
  no arithmetic to take the padding off); a theme that changes the metric sets the `focus-offset` of the `RadioMark`
  style too.
- **Focus ring and the pointer.** The `focused` state of a `Button`, a `CheckMark`, a `RadioMark`, a `SwitchMark`,
  a `Chip`, a `Rating`, a `ColorPicker`, a `Carousel`, a tab, a `Select` and a `Slider` is set when the focus came
  from the keyboard or the code, not from a click (the ring tells the keyboard user where the keys go). A text field
  keeps its frame and a list its selection whatever gave the focus.
- **Elevation.** A raised surface (`SelectPopup.frame`, `Menu.frame`, `Popover.frame`, `Toast`, the
  dialog) casts a soft shadow (`shadow-color` `@shadow`, `shadow-blur`, `shadow-offset` down): it is drawn
  inside the `margin` of the box (a widget draws only in its own rectangle), so these styles have a margin
  of `[4, 8, 12, 8]` and the popups place their frame, not their margin, against what opens them. The shadow
  is a few triangles built with the rest of the box, when it is redrawn: nothing is done per frame.
  Clicks go to the frame only: one in the shadow around a menu or a select list closes it, one in the margin
  of a toast goes to what is under it.

The old color files `THEME:/color/<Name>.json?lib=ewol` are served by the theme: `ResourceColorFile`
reads the keys of style `<Name>` and follows a switch (ege's `LabLabel`, eMapFactory's lists). The old
`color/ListFileSystem.json` was dark whatever the rest; it now follows the theme, so the file lists are
light in the light theme. An application that wants dark lists sets the dark theme (or defines the style
`ListFileSystem` with `ThemeManager.defineStyle`).

## A custom widget

Its style is the one named after its class ("Which style a widget takes" above): `ThemeManager.defineStyle("Lamp",
...)` or a style `Lamp` of a theme file, and `ThemeKeys.declare("Lamp", "lamp-color", ThemeKeys.Type.COLOR)` for each
key of its own (the theme checks its value instead of reporting an unknown key). The guide's "Your own widget" has a
tested example.

Read the theme where you draw, after `consumeRedraw()`, which returns true once after each switch:
`getStyle().color("background", getStyleState(), Color.WHITE)`. Disabled, hover and focus come from the base widget
(`isHovered()`: no input code for it). The states are `int` flags of `StyleState`: override
`getStyleState(boolean disabled)` to add `PRESSED`/`CHECKED`/`INVALID`, as
`return super.getStyleState(disabled) | (this.on ? StyleState.CHECKED : 0);`, and test one with
`(getStyleState() & StyleState.HOVER) != 0`. Override `onThemeChange()` to drop a cache built from theme values.
A color the widget does not own (a gradient, a channel color) stays in the widget.
