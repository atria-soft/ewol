# Themes

The look of the widgets (colors, borders, radius, padding) comes from the current theme, in
`org.atriasoft.ewol.theme`. A theme holds a **palette** (named colors: `surface`, `text`, `primary`...),
**metrics** (`radius`, `border-width`, `padding-x`...) and **styles**: per widget, the values of its keys
(`background`, `border-color`, `text-color`...) with **states** (`hover`, `pressed`, `checked`, `focused`,
`disabled`). Two themes are built in: `light` (the default) and `dark`, in `resources/ewol/theme/*.json`.

## Use

```java
ThemeManager.set(Theme.DARK);                         // live: the whole tree restyles, relayouts, redraws
ThemeManager.set(ThemeManager.load(new Uri("DATA", "theme/mine.json", "my-app")));
ThemeManager.signalThemeChanged.connect(theme -> ...); // after each switch
ThemeManager.get().color("primary");                  // a palette color of the current theme
```

`-Dewol.theme=dark` (or a theme Uri) picks the theme at start. The sample `ThemeGallery` shows every
variant and state with a light/dark switch.

`set`, `load`, `defineStyle` and `removeStyle` may be called from any thread: the theme is swapped under a
lock, the `EwolContext` posts the new layout of its window to gale (`requestUpdateSize`), which runs it
serialized with the drawing, and the widgets read their new style when they are drawn. The listeners of
`signalThemeChanged` run on the thread that made the change: if one touches widgets, make the change from
an event callback (gale runs events serialized with the drawing too).
A context disconnects from the signal in `onDestroy` (and the signal holds it weakly).

## What the application sets wins

A value the application sets (`setPropertyColor`, `setPropertyBorderColor`, `setPropertyBorderWidth`,
`setPropertyBorderRadius`, `setPropertyPadding`, `setPropertyMargin`, `Label.setPropertyTextColor`,
`Icon.setPropertyFillColor`, the `Slider` and `ProgressBar` colors, an XML/JSON attribute) wins over the
theme, before and after a switch. Setting `null` gives the property back to the theme. The getters return
the effective value (set, else the theme's). A `Box` whose border color is set draws no theme focus ring.
`DialogSkin` is such a value for dialogs: a dialog without skin follows the theme, `dialog.skin(...)` or
`Dialog.setDefaultSkin(...)` wins, `null` gives it back.

## Variants, states, disabling

```java
Button.create("Save").variant(ButtonVariant.PRIMARY); // DEFAULT, PRIMARY, SECONDARY, FLAT, DANGER
button.checked(true);                                 // the "checked" state (selected item, open menu)
widget.setPropertyDisabled(true);                     // its subtree too: drawn disabled, input ignored
```

States combine; a key takes the value of the first state set among disabled, pressed, hover, checked,
focused, else its base value. A `Label` (and an `Icon` without fill) takes the `text-color` of the closest
widget around it that has one (a label in a primary button is white, in a disabled one gray).

The theme's text colors are made for the theme's backgrounds. When the closest background around a text
or an icon is one the **application** set (`setPropertyColor` on a button or a box) and the application set
no text color (`Label.setPropertyTextColor`, `Icon.setPropertyFillColor`), the theme's text is kept if it
reaches WCAG AA (4.5:1) on that background, else white or near-black (`Contrast.NEAR_BLACK`) is taken,
whichever contrasts more: a dark-grey toolbar button keeps a readable icon in the light theme. A text color
the application set is never changed. A widget that draws a background of the theme in between (a primary
button, an entry) keeps the theme's text.

A `Button` that holds only an `Icon` takes the compact style `Button.icon` (padding 2: a 24 px icon and its
border fit in 30 x 30) when no style is chosen; with a variant (`variant(ButtonVariant.FLAT)`) it keeps the
variant's look with the padding of `Button.icon`. A padding set on the button wins, and a style the
application chose (not a variant) decides its own padding.

## Which style a widget takes

`setPropertyStyle("Button.primary")` (XML attribute `style`) names it; else the implicit style of the widget
if the theme has it (`Button.icon`); else the first style named after the widget's class or a superclass,
**among the classes of ewol only** (`org.atriasoft.ewol.`): `MyButton extends Button` takes `Button`, and an
application class named `Toast`, `Select` or `Dialog` does not silently take ewol's style of that name (it
takes the one of its ewol superclass; `setPropertyStyle` chooses another). A style `A.b` takes the keys of
`A` it does not set, unless it says `"extends"`: `MenuBar.button` extends `Button.flat`.

## An application style ("template")

```java
ThemeManager.defineStyle("cta", StyleDefinition.create()
        .extend("Button.primary")
        .set("background", "@success")
        .set(StyleState.HOVER, "background", "mix(@base, @shade, 0.12)"));
button.setPropertyStyle("cta");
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

Values: `#RGB[A]`/`#RRGGBB[AA]`, a color name, `transparent`; `@name` (palette, then metric); in a state,
`@base` is the base value of the same key; `mix(a, b, t)` and `alpha(c, a)`; numbers. Insets (`padding`,
`margin`, `border-width`) are `n`, `[vertical, horizontal]` or `[top, right, bottom, left]`; a radius is
`n` or `[topLeft, topRight, bottomRight, bottomLeft]`. Comments and trailing commas are allowed. A theme
that `extends` another keeps its styles, so a palette alone makes a new theme (`dark.json`).

## Style keys of the widgets

| Style | Keys |
|-------|------|
| `Windows` | `background`, `text-color` |
| `Box` and every box (`Button*`, `Entry`, `Select`, `Tick`, `FieldSet`, `ColorPicker`, `Dialog.*`, `*.frame`) | `background`, `border-color`, `border-width`, `border-radius`, `padding`, `margin`, `outline-color`, `outline-width`, `text-color` |
| `Entry` | + `placeholder-color`, `cursor-color`, `selection-color`, `selection-text-color` |
| `Tick` / `RadioIndicator` | + `check-color` / `ring-color`, `ring-fill`, `dot-color` |
| `Slider` | `track-color`, `fill-color`, `cursor-color`, `cursor-border-color`, `marker-color` |
| `ProgressBar` | `track-color`, `fill-color`, `border-color`, `border-radius` |
| `ScrollView`, `WidgetScrolled` (`Scrollbar`) | `track`, `thumb`, `thumb-hover`, `thumb-drag` |
| `WidgetList`, `ListFileSystem` | `text`, `background1`, `background2`, `selected` |
| `TreeView` (`TreeFileSystem`: + `folder`) | `text`, `background1`, `background2`, `selected`, `chevron`, `headerBg`, `headerText`, `indentGuide`, `indentGuideHover` |
| `SplitPane` | `separator`, `separator-hover`, `separator-drag` |
| `MenuBar`, `MenuItem`, `MenuSeparator`, `ShortcutBadge` | `background`, `border-color` / `text-color`, `badge-*` / `line-color` |
| `Toast.info`, `Toast.warning`, `Toast.error` | `background`, `border-color`, `text-color` |

Other named styles: `Button.icon|primary|secondary|flat|danger`, `Label.muted`, `Label.title`, `Select.arrow`,
`SelectPopup.frame|item`, `NumberInput.entry|down|up`, `ColorPicker.preview`, `Dialog` (the veil),
`Dialog.frame|header|content|footer|close`, `Popover.frame`, `MenuBar.button`, `MenuPopup.frame`.

The old color files `THEME:/color/<Name>.json?lib=ewol` are served by the theme: `ResourceColorFile`
reads the keys of style `<Name>` and follows a switch (ege's `LabLabel`, eMapFactory's lists). The old
`color/ListFileSystem.json` was dark whatever the rest; it now follows the theme, so the file lists are
light in the light theme. An application that wants dark lists sets the dark theme (or defines the style
`ListFileSystem` with `ThemeManager.defineStyle`).

## A custom widget

Read the theme where you draw, after `needRedraw()`, which returns true once after each switch:
`getStyle().color("background", getStyleState(), Color.WHITE)`. Override `getStyleState(boolean disabled)`
(call `super`) to add `StyleState.HOVER`/`PRESSED`/`CHECKED`, and `onThemeChange()` to drop a cache built
from theme values.
A color the widget does not own (a gradient, a channel color) stays in the widget.
