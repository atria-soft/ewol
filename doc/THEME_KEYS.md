# Theme keys: the reference

Generated from `ThemeKeys` by `ReferenceTest`: never edit it by hand, run the tests with `-Dewol.guide.update=true`.
How the values are written: [THEMES.md](THEMES.md). A key not listed here is reported when a theme is read, with the nearest key (`ThemeManager.validate`).

The default is the value of the `light` theme, as written, in the first style that sets it (the number of other styles that set it in brackets); `-` when only a widget's own fallback gives it.

## Every box

Read by `Box` and every box (`Button`, `TextField`, `Select`, `CheckMark`, `Section`, `Dialog.*`, `*.frame`, `Toast`, `Tooltip`...).

| Key | Type | Default | Example | Read by |
|-----|------|---------|---------|---------|
| `background` | color or gradient | `@background` (Window) [+33] | `"linear-gradient(to bottom, #FFFFFF, #E5E7EB)"` | every box |
| `border-color` | color or gradient | `@border` (Panel) [+29] | `"linear-gradient(to bottom, #FFFFFF, #E5E7EB)"` | every box |
| `text-color` | color or gradient | `@text` (Window) [+34] | `"linear-gradient(to bottom, #FFFFFF, #E5E7EB)"` | every box |
| `border-width` | insets | `@border-width` (Panel) [+20] | `[4, 8]` | every box |
| `border-radius` | radius | `@radius-large` (Panel) [+33] | `[6, 6, 0, 0]` | every box |
| `padding` | insets | `@panel-padding` (Panel) [+24] | `[6, 12]` | every box |
| `margin` | insets | `0` (Panel) [+16] | `[4, 8, 12, 8]` | every box |
| `outline-color` | color | `@focus` (Button) [+6] | `"alpha(@primary, 0.5)"` | every box |
| `outline-width` | number | `@outline-width` (Button) [+5] | `2` | every box |
| `outline-offset` | number | `2` (TextField) [+2] | `2` | every box |
| `shadow-color` | color | `@shadow` (SelectPopup.frame) [+5] | `"@shadow"` | every box |
| `shadow-blur` | number | `@shadow-blur` (SelectPopup.frame) [+5] | `12` | every box |
| `shadow-offset` | offset | `@shadow-offset` (SelectPopup.frame) [+5] | `[0, 2]` | every box |
| `glow-color` | color | - | `"alpha(@primary, 0.6)"` | every box |
| `glow-blur` | number | - | `10` | every box |
| `glow-spread` | number | - | `2` | every box |
| `gap` | number | `@label-gap` (CheckBox) [+4] | `8` | CheckBox, RadioButton, Section, Dialog.footer, ColorPicker.swatches |

## Shapes

The contour of a box (THEMES.md, "Shapes"); read in the normal state only.

| Key | Type | Default | Example | Read by |
|-----|------|---------|---------|---------|
| `shape` | text | - | `"hexagon", "polygon(0 0, 100% 0, 50% 100%)"` | every box |
| `corner-shape` | text | - | `"bevel round bevel round"` | every box |

## Images

Images of a box (THEMES.md, "Images"); a path is resolved by `Theme.fileUri`, relative to the theme pack.

| Key | Type | Default | Example | Read by |
|-----|------|---------|---------|---------|
| `border-image` | text | - | `"url(frame.png) 24 fill / 24px round"` | every box |
| `border-image-source` | text | - | `"url(frame-hover.png)"` | every box |
| `border-image-slice` | text | - | `"24 fill"` | every box |
| `border-image-width` | text | - | `"24px"` | every box |
| `border-image-repeat` | text | - | `"round stretch"` | every box |
| `background-image` | text | - | `"url(tile.png)"` | every box |
| `background-size` | text | - | `"cover", "32px"` | every box |
| `background-repeat` | text | - | `"no-repeat"` | every box |
| `background-position` | text | - | `"center", "25% 75%"` | every box |
| `image-rendering` | `auto` \| `smooth` \| `pixelated` \| `crisp-edges` | - | `"crisp-edges"` | every box |

## Text

The font and the effects of a text (THEMES.md, "Text"), inherited: a label takes the value of the nearest style, from its own up, that sets the key.

| Key | Type | Default | Example | Read by |
|-----|------|---------|---------|---------|
| `font-size` | number | `20` (Label.title) [+5] | `15` | Label, inherited from any style |
| `font-bold` | boolean | `true` (Label.title) [+4] | `true` | Label, inherited from any style |
| `font-family` | text | - | `"url(fonts/medieval.svg), \"FreeSherif\", serif"` | Label, inherited from any style |
| `font-weight` | text | - | `"bold", "600"` | Label, inherited from any style |
| `font-style` | `normal` \| `italic` \| `oblique` | - | `"oblique"` | Label, inherited from any style |
| `letter-spacing` | text | - | `"2px"` | Label, inherited from any style |
| `text-transform` | `none` \| `uppercase` \| `lowercase` | - | `"lowercase"` | Label, inherited from any style |
| `text-shadow` | text | - | `"2px 2px 3px alpha(#000000, 0.6)"` | Label, inherited from any style |
| `-webkit-text-stroke` | text | - | `"2px #3E2804"` | Label, inherited from any style |
| `text-stroke` | text | - | `"1px @text"` | Label, inherited from any style |

## Motion

Transitions between states and the opening of overlays (THEMES.md, "Motion and sound").

| Key | Type | Default | Example | Read by |
|-----|------|---------|---------|---------|
| `transition` | text | `all 120ms ease-out` (Button) | `"background 150ms ease-out, glow-color 300ms"` | every box |
| `transition-property` | text | - | `"background, border-color"` | every box |
| `transition-duration` | text | - | `"150ms, 0.3s"` | every box |
| `transition-timing-function` | text | - | `"ease-out"` | every box |
| `transition-delay` | text | - | `"50ms"` | every box |
| `open-animation` | text | `fade scale(0.96) 120ms ease-out` (Popup) [+5] | `"fade scale(0.96) 150ms ease-out"` | Popup, Dialog, Menu, SelectPopup, Popover, Toast |
| `close-animation` | text | `fade 90ms ease-in` (Popup) [+5] | `"fade 100ms ease-in"` | Popup, Dialog, Menu, SelectPopup, Popover, Toast |

## Sound

The sounds of the interface, played by the application's `SoundPlayer` (a path is resolved by `Theme.fileUri`).

| Key | Type | Default | Example | Read by |
|-----|------|---------|---------|---------|
| `sound-hover` | text | - | `"url(sounds/hover.wav)"` | Button, every box under the pointer |
| `sound-click` | text | - | `"sounds/click.wav"` | Button, MenuItem |
| `sound-open` | text | - | `"url(sounds/open.wav)"` | Popup, Dialog, Menu, SelectPopup, Popover, Toast |
| `sound-close` | text | - | `"url(sounds/close.wav)"` | Popup, Dialog, Menu, SelectPopup, Popover, Toast |
| `sound-error` | text | - | `"none"` | TextField, NumberField |

## Keys of a widget

The keys a widget reads besides the box keys (THEMES.md, "Style keys of the widgets").

| Key | Type | Default | Example | Read by |
|-----|------|---------|---------|---------|
| `foreground` | color | `@text` (Label) | `"#3B82F6"` | SvgLabel, ege's LabLabel (the color file color/Label.json) |
| `placeholder-color` | color | `@textMuted` (TextField) [+1] | `"#3B82F6"` | TextField, ListView |
| `selection-color` | color | `@selectionStrong` (TextField) | `"#3B82F6"` | TextField |
| `selection-text-color` | color | `@text` (TextField) | `"#3B82F6"` | TextField |
| `cursor-color` | color | `@text` (TextField) [+3] | `"#3B82F6"` | TextField, Slider, ColorPicker.plane, ColorPicker.strip |
| `check-color` | color | `@onPrimary` (CheckMark) | `"#3B82F6"` | CheckMark |
| `ring-color` | color | `@borderStrong` (RadioMark) | `"#3B82F6"` | RadioMark |
| `ring-fill` | color | `@surface` (RadioMark) | `"#3B82F6"` | RadioMark |
| `dot-color` | color | `@primary` (RadioMark) | `"#3B82F6"` | RadioMark |
| `legend` | boolean | `false` (Section) | `true` | Section |
| `track-color` | color | `@border` (Slider) [+1] | `"#3B82F6"` | Slider, ProgressBar |
| `fill-color` | color | `@primary` (Slider) [+1] | `"#3B82F6"` | Slider, ProgressBar |
| `cursor-border-color` | color | `@primary` (Slider) | `"#3B82F6"` | Slider |
| `marker-color` | color | `alpha(@textMuted, 0.55)` (Slider) | `"#3B82F6"` | Slider |
| `focus-ring-color` | color | `alpha(@focus, 0.3)` (Slider) | `"#3B82F6"` | Slider |
| `bar-height` | number | `8` (ProgressBar) [+1] | `8` | ProgressBar, ColorPicker.strip |
| `track` | color | `transparent` (Scrollbar) | `"#3B82F6"` | ScrollView, ScrollableWidget, ListView, SelectList |
| `thumb` | color | `@scrollbarThumb` (Scrollbar) | `"#3B82F6"` | ScrollView, ScrollableWidget, ListView, SelectList |
| `thumb-hover` | color | `@scrollbarThumbHover` (Scrollbar) | `"#3B82F6"` | ScrollView, ScrollableWidget, ListView, SelectList |
| `thumb-drag` | color | `mix(@scrollbarThumbHover, @text, 0.25)` (Scrollbar) | `"#3B82F6"` | ScrollView, ScrollableWidget, ListView, SelectList |
| `text` | color | `@text` (SelectList) [+6] | `"#3B82F6"` | AbstractCellList, ListView, TreeView, FileList, SelectList, PlacesList, PathBar |
| `background1` | color | `@surface` (AbstractCellList) [+1] | `"#3B82F6"` | AbstractCellList, TreeView |
| `background2` | color | `mix(@surface, @text, 0.025)` (AbstractCellList) [+1] | `"#3B82F6"` | AbstractCellList, TreeView |
| `selected` | color | `@selection` (SelectList) [+6] | `"#3B82F6"` | AbstractCellList, ListView, TreeView, FileList, SelectList, PlacesList |
| `hover` | color | `@hover` (SelectList) [+4] | `"#3B82F6"` | ListView, FileList, SelectList, PlacesList, PathBar |
| `selected-text` | color | `@primaryText` (SelectList) [+2] | `"#3B82F6"` | ListView, SelectList, PlacesList |
| `row-height` | number | `32` (SelectList) [+3] | `30` | ListView, FileList, SelectList, PlacesList |
| `row-radius` | number | `@radius-small` (ListView) [+1] | `4` | ListView, PlacesList |
| `chevron` | color | `@textMuted` (TreeView) | `"#3B82F6"` | TreeView |
| `headerBg` | color | `@surfaceVariant` (TreeView) | `"#3B82F6"` | TreeView |
| `headerText` | color | `@textMuted` (TreeView) | `"#3B82F6"` | TreeView |
| `headerSeparator` | color | - | `"#3B82F6"` | TreeView |
| `indentGuide` | color | `@border` (TreeView) | `"#3B82F6"` | TreeView |
| `indentGuideHover` | color | `@primary` (TreeView) | `"#3B82F6"` | TreeView |
| `text-muted` | color | `@textMuted` (FileList) [+1] | `"#3B82F6"` | FileList, PathBar |
| `header-text` | color | `@textMuted` (FileList) | `"#3B82F6"` | FileList |
| `header-text-hover` | color | `@text` (FileList) | `"#3B82F6"` | FileList |
| `header-line` | color | `@border` (FileList) | `"#3B82F6"` | FileList |
| `empty-icon` | color | `mix(@textMuted, @surfaceRaised, 0.4)` (FileList) | `"#3B82F6"` | FileList |
| `icon-folder` | color | `@folder` (FileList) | `"#3B82F6"` | FileList |
| `icon-file` | color | `@textMuted` (FileList) | `"#3B82F6"` | FileList |
| `icon-text` | color | `@textMuted` (FileList) | `"#3B82F6"` | FileList |
| `icon-image` | color | `@fileImage` (FileList) | `"#3B82F6"` | FileList |
| `icon-code` | color | `@fileCode` (FileList) | `"#3B82F6"` | FileList |
| `icon-document` | color | `@fileDocument` (FileList) | `"#3B82F6"` | FileList |
| `icon-archive` | color | `@fileArchive` (FileList) | `"#3B82F6"` | FileList |
| `icon-audio` | color | `@fileAudio` (FileList) | `"#3B82F6"` | FileList |
| `icon-video` | color | `@fileVideo` (FileList) | `"#3B82F6"` | FileList |
| `header-height` | number | `30` (FileList) | `28` | FileList |
| `check` | color | `@primaryText` (SelectList) | `"#3B82F6"` | SelectList |
| `max-rows` | number | `8` (SelectList) | `8` | SelectList |
| `title` | color | `@textMuted` (PlacesList) | `"#3B82F6"` | PlacesList |
| `icon` | color | `@textMuted` (PlacesList) | `"#3B82F6"` | PlacesList |
| `separator` | color | `mix(@textMuted, @surface, 0.3)` (PathBar) [+1] | `"#3B82F6"` | PathBar, SplitPane |
| `height` | number | `32` (PathBar) [+1] | `28` | PathBar, MenuItem |
| `separator-hover` | color | `@borderStrong` (SplitPane) | `"#3B82F6"` | SplitPane |
| `separator-drag` | color | `@primary` (SplitPane) | `"#3B82F6"` | SplitPane |
| `separator-line` | number | `1` (SplitPane) | `1` | SplitPane |
| `separator-line-active` | number | `3` (SplitPane) | `3` | SplitPane |
| `badge-background` | color | `@surfaceVariant` (MenuItem) | `"#3B82F6"` | ShortcutBadge |
| `badge-border-color` | color | `@border` (MenuItem) | `"#3B82F6"` | ShortcutBadge |
| `badge-text-color` | color | `@textMuted` (MenuItem) | `"#3B82F6"` | ShortcutBadge |
| `line-color` | color | `@border` (MenuSeparator) | `"#3B82F6"` | MenuSeparator |
| `shortcut-style` | `keys` \| `text` | `text` (MenuItem) | `"text"` | MenuItem |
| `max-width` | number | `320` (Tooltip) | `320` | Tooltip |
| `accent-color` | color | `@info` (Toast.info) [+2] | `"#3B82F6"` | Toast |
| `min-width` | number | `280` (ColorPicker.plane) [+2] | `160` | ColorPicker.plane, ColorPicker.preview, ColorPicker.well |
| `min-height` | number | `150` (ColorPicker.plane) [+2] | `160` | ColorPicker.plane, ColorPicker.preview, ColorPicker.well |
| `cursor-radius` | number | `9` (ColorPicker.plane) [+1] | `7` | ColorPicker.plane, ColorPicker.strip |
| `cursor-halo` | color | `alpha(#000000, 0.5)` (ColorPicker.plane) [+1] | `"#3B82F6"` | ColorPicker.plane, ColorPicker.strip |
| `divider-color` | color | `alpha(#000000, 0.2)` (ColorPicker.preview) [+1] | `"#3B82F6"` | ColorPicker.preview, ColorPicker.well |
| `hover-color` | color | `alpha(#FFFFFF, 0.25)` (ColorPicker.preview) [+1] | `"#3B82F6"` | ColorPicker.preview, ColorPicker.well, ColorPicker.swatches |
| `checker-light` | color | `@checkerLight` (ColorPicker.checker) | `"#3B82F6"` | ColorPicker.checker |
| `checker-dark` | color | `@checkerDark` (ColorPicker.checker) | `"#3B82F6"` | ColorPicker.checker |
| `checker-size` | number | `6` (ColorPicker.checker) | `6` | ColorPicker.checker |
| `swatch-1` | color | `@text` (ColorPicker.swatches) | `"#3B82F6"` | ColorPicker.swatches |
| `swatch-2` | color | `@textMuted` (ColorPicker.swatches) | `"#3B82F6"` | ColorPicker.swatches |
| `swatch-3` | color | `@danger` (ColorPicker.swatches) | `"#3B82F6"` | ColorPicker.swatches |
| `swatch-4` | color | `@fileArchive` (ColorPicker.swatches) | `"#3B82F6"` | ColorPicker.swatches |
| `swatch-5` | color | `@folder` (ColorPicker.swatches) | `"#3B82F6"` | ColorPicker.swatches |
| `swatch-6` | color | `@success` (ColorPicker.swatches) | `"#3B82F6"` | ColorPicker.swatches |
| `swatch-7` | color | `@primary` (ColorPicker.swatches) | `"#3B82F6"` | ColorPicker.swatches |
| `swatch-8` | color | `@fileCode` (ColorPicker.swatches) | `"#3B82F6"` | ColorPicker.swatches |
| `swatch-9` | color | `@fileAudio` (ColorPicker.swatches) | `"#3B82F6"` | ColorPicker.swatches |
| `swatch-10` | color | `@surface` (ColorPicker.swatches) | `"#3B82F6"` | ColorPicker.swatches |
| `size` | number | `24` (ColorPicker.swatches) | `22` | ColorPicker.swatches |
| `empty-color` | color | `alpha(@text, 0.04)` (ColorPicker.swatches) | `"#3B82F6"` | ColorPicker.swatches |
| `selected-color` | color | `@primary` (ColorPicker.swatches) | `"#3B82F6"` | ColorPicker.swatches |
