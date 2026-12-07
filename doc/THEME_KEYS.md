# Theme keys: the reference

Generated from `ThemeKeys` by `ReferenceTest`: never edit it by hand, run the tests with `-Dewol.guide.update=true`.
How the values are written: [THEMES.md](THEMES.md). A key not listed here is reported when a theme is read, with the nearest key (`ThemeManager.validate`).

The default is the value of the `light` theme, as written, in the first style that sets it (the number of other styles that set it in brackets); `-` when only a widget's own fallback gives it.

## Palette

The colors of the stock themes (`light`, `dark`), as each one writes them. A theme pack recolors ewol by setting these names; a color of the application (a game view, a team) is a name it adds to its own palette. None is meant for a 3D scene: a game view's placeholder takes `background`.

| Name | Role | light | dark |
|------|------|------|------|
| `background` | the window, behind everything (a game view's placeholder too) | `#F4F5F7` | `#111318` |
| `surface` | cards, panels, controls: what the text is written on | `#FFFFFF` | `#1A1D23` |
| `surfaceRaised` | what floats over the surface: menus, popups, toasts, dialogs | `@surface` | `mix(@surface, @text, 0.045)` |
| `surfaceVariant` | quiet fills: secondary buttons, table headers, badges, disabled tracks | `#EEF0F3` | `#262A32` |
| `border` | the frame of a surface: cards, separators | `#DFE3E8` | `#2E333B` |
| `borderControl` | the frame of a button | `mix(@border, @text, 0.09)` | `mix(@border, @text, 0.09)` |
| `borderStrong` | the frame of an entry, a select, a tick, a radio (3:1 on `surface`) | `#8C95A1` | `#6B7480` |
| `text` | the text | `#1C2128` | `#E8EAED` |
| `textMuted` | secondary text: hints, captions, placeholders | `#5B6470` | `#A3ABB6` |
| `textDisabled` | the text of a disabled widget | `#A1A8B2` | `#5E6571` |
| `primary` | the one accent, as a fill (primary button, slider, tick) | `#2563EB` | `#2563EB` |
| `onPrimary` | the text on `primary` | `#FFFFFF` | `#FFFFFF` |
| `primaryText` | the accent written on the surfaces (flat buttons, links) | `mix(@primary, @text, 0.15)` | `#7AB0FF` |
| `danger` | a destructive action, as a fill | `#DC2626` | `#DC2626` |
| `onDanger` | the text on `danger` | `#FFFFFF` | `#FFFFFF` |
| `dangerText` | the danger color written on the surfaces (an error message) | `#B91C1C` | `#F87171` |
| `success` | a success, as a fill (a toast) | `#15803D` | `#15803D` |
| `onSuccess` | the text on `success` | `#FFFFFF` | `#FFFFFF` |
| `warning` | a warning, as a fill | `#B45309` | `#B45309` |
| `onWarning` | the text on `warning` | `#FFFFFF` | `#FFFFFF` |
| `info` | an information, as a fill | `#2563EB` | `#2563EB` |
| `onInfo` | the text on `info` | `#FFFFFF` | `#FFFFFF` |
| `focus` | the focus ring | `#2563EB` | `#60A5FA` |
| `hover` | the veil of a hovered row or flat button | `alpha(@text, 0.05)` | `alpha(@text, 0.07)` |
| `pressed` | the veil of a pressed row or flat button | `alpha(@text, 0.10)` | `alpha(@text, 0.12)` |
| `shade` | what solid fills darken toward when hovered or pressed | `#000000` | `#000000` |
| `selection` | a selected row, a checked flat button | `alpha(@primary, 0.12)` | `alpha(@primary, 0.24)` |
| `selectionStrong` | a selected row of the focused list, the selected text | `alpha(@primary, 0.24)` | `alpha(@primary, 0.45)` |
| `disabled` | the fill of a disabled control | `#F1F3F5` | `#1E2127` |
| `overlay` | the veil behind a dialog | `alpha(#0F172A, 0.40)` | `alpha(#000000, 0.60)` |
| `shadow` | the shadow of the raised surfaces | `alpha(#0F172A, 0.16)` | `alpha(#000000, 0.45)` |
| `scrollbarThumb` | the thumb of a scroll bar | `#C5CAD1` | `#454B55` |
| `scrollbarThumbHover` | the thumb of a scroll bar under the pointer | `#9AA2AD` | `#6B7480` |
| `tooltip` | the card of a tooltip (inverted: dark in light) | `#1F2937` | `#E8EAED` |
| `onTooltip` | the text of a tooltip | `#F9FAFB` | `#111318` |
| `folder` | the folder icon of the file chooser | `#D9A21B` | `#D9A21B` |
| `checkerLight` | the light squares under a transparent color | `#FFFFFF` | `#5A606A` |
| `checkerDark` | the dark squares under a transparent color | `#CDD1D7` | `#3B4048` |
| `fileImage` | the icon of an image file | `#16A34A` | `#4ADE80` |
| `fileCode` | the icon of a source file | `#7C3AED` | `#A78BFA` |
| `fileDocument` | the icon of a document | `#2563EB` | `#60A5FA` |
| `fileArchive` | the icon of an archive | `#C2410C` | `#FB923C` |
| `fileAudio` | the icon of a sound file | `#DB2777` | `#F472B6` |
| `fileVideo` | the icon of a video file | `#DC2626` | `#F87171` |

## Every box

Read by `Box` and every box (`Button`, `TextField`, `TextArea`, `Select`, `CheckMark`, `Section`, `Dialog.*`, `*.frame`, `Toast`, `Tooltip`...).

| Key | Type | Default | Example | Read by |
|-----|------|---------|---------|---------|
| `background` | color or gradient | `@background` (Window) [+112] | `"linear-gradient(to bottom, #FFFFFF, #E5E7EB)"` | every box |
| `border-color` | color or gradient | `@border` (Panel) [+65] | `"linear-gradient(to bottom, #FFFFFF, #E5E7EB)"` | every box |
| `text-color` | color or gradient | `@text` (Window) [+104] | `"linear-gradient(to bottom, #FFFFFF, #E5E7EB)"` | every box |
| `border-width` | insets | `@border-width` (Panel) [+80] | `[4, 8]` | every box |
| `border-radius` | radius | `@radius-large` (Panel) [+88] | `[6, 6, 0, 0]` | every box |
| `padding` | insets | `@panel-padding` (Panel) [+100] | `[6, 12]` | every box |
| `margin` | insets | `0` (Panel) [+62] | `[4, 8, 12, 8]` | every box |
| `outline-color` | color | `@focus` (Button) [+29] | `"alpha(@primary, 0.5)"` | every box, Slider, AbstractCellList, TreeView, FileList |
| `outline-width` | number | `@outline-width` (Button) [+31] | `2` | every box, Slider, AbstractCellList, TreeView, FileList |
| `outline-offset` | number | `@focus-ring-offset` (Button) [+29] | `4` | every box, Slider, AbstractCellList, TreeView, FileList |
| `shadow-color` | color | `@shadow` (SelectPopup.frame) [+9] | `"@shadow"` | every box |
| `shadow-blur` | number | `@shadow-blur` (SelectPopup.frame) [+9] | `12` | every box |
| `shadow-offset` | offset | `@shadow-offset` (SelectPopup.frame) [+9] | `[0, 2]` | every box |
| `glow-color` | color | `alpha(@text, 0.18)` (SwitchMark) | `"alpha(@primary, 0.6)"` | every box |
| `glow-blur` | number | `4` (SwitchMark) | `10` | every box |
| `glow-spread` | number | `1` (SwitchMark) | `2` | every box |
| `gap` | number | `@label-gap` (CheckBox) [+22] | `8` | CheckBox, RadioButton, Switch, KeyField, Section, Dialog.footer, ColorPicker.swatches, Spinner, Chip, Rating, PinInput, Calendar, Chart, Timer, FileUpload, FileUpload.row, Toolbar, Breadcrumb.item, Accordion.header, Pagination, Stepper, Sidebar.item, RadialMenu |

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
| `font-size` | number | `20` (Label.title) [+28] | `15` | Label, inherited from any style, ProgressBar, ProgressCircle, AngleSlider, RadialMenu |
| `font-bold` | boolean | `true` (Label.title) [+15] | `true` | Label, inherited from any style |
| `font-family` | text | `monospace` (CodeBlock) | `"url(fonts/medieval.svg), \"FreeSherif\", serif"` | Label, inherited from any style |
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
| `transition` | text | `all 120ms ease-out` (Button) [+1] | `"background 150ms ease-out, glow-color 300ms"` | every box |
| `transition-property` | text | - | `"background, border-color"` | every box |
| `transition-duration` | text | - | `"150ms, 0.3s"` | every box |
| `transition-timing-function` | text | - | `"ease-out"` | every box |
| `transition-delay` | text | - | `"50ms"` | every box |
| `open-animation` | text | `fade scale(0.96) 120ms ease-out` (Popup) [+6] | `"fade scale(0.96) 150ms ease-out"` | Popup, Dialog, Menu, SelectPopup, Popover, Toast, RadialMenu |
| `close-animation` | text | `fade 90ms ease-in` (Popup) [+7] | `"fade 100ms ease-in"` | Popup, Dialog, Menu, SelectPopup, Popover, Toast, RadialMenu |
| `slide-animation` | text | `slide 200ms ease-out` (Accordion) [+4] | `"slide 300ms ease-in-out", "none"` | Carousel, Accordion, Drawer, Drawer.veil, Sidebar |

## Sound

The sounds of the interface, played by the application's `SoundPlayer` (a path is resolved by `Theme.fileUri`).

| Key | Type | Default | Example | Read by |
|-----|------|---------|---------|---------|
| `sound-hover` | text | - | `"url(sounds/hover.wav)"` | Button, every box under the pointer |
| `sound-click` | text | - | `"sounds/click.wav"` | Button, MenuItem |
| `sound-open` | text | - | `"url(sounds/open.wav)"` | Popup, Dialog, Menu, SelectPopup, Popover, Toast, RadialMenu |
| `sound-close` | text | - | `"url(sounds/close.wav)"` | Popup, Dialog, Menu, SelectPopup, Popover, Toast, RadialMenu |
| `sound-error` | text | - | `"none"` | TextField, TextArea, NumberField |

## Keys of a widget

The keys a widget reads besides the box keys (THEMES.md, "Style keys of the widgets").

| Key | Type | Default | Example | Read by |
|-----|------|---------|---------|---------|
| `foreground` | color | `@text` (Label) | `"#3B82F6"` | SvgLabel, ege's LabLabel (the color file color/Label.json) |
| `placeholder-color` | color | `@textMuted` (TextField) [+1] | `"#3B82F6"` | TextField, TextArea, ListView |
| `selection-color` | color | `@selectionStrong` (TextField) [+1] | `"#3B82F6"` | TextField, TextArea, CodeBlock |
| `selection-text-color` | color | `@text` (TextField) | `"#3B82F6"` | TextField, TextArea |
| `cursor-color` | color | `@text` (TextField) [+3] | `"#3B82F6"` | TextField, TextArea, CodeBlock, Slider, ColorPicker.plane, ColorPicker.strip |
| `password-char` | text | `•` (TextField) | `"•", "*"` | TextField |
| `reveal-size` | number | `16` (TextField) | `16` | TextField |
| `required-mark` | text | - | `" *"` | Form |
| `placement` | `center` \| `top-left` \| `top` \| `top-right` \| `left` \| `right` \| `bottom-left` \| `bottom` \| `bottom-right` | - | `"bottom-right"` | Popup, Dialog |
| `window-margin` | insets | - | `20` | Popup, Dialog |
| `backdrop-blur` | number | `8` (Dialog) [+1] | `8, 0` | Dialog, Drawer.veil (a pop-up with a veil) |
| `token-keyword` | color | `#6F42C1` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `token-type` | color | `#0E7490` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `token-constant` | color | `#9A3412` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `token-string` | color | `#0A7B3E` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `token-number` | color | `#B45309` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `token-comment` | color | `#5F6B7A` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `token-annotation` | color | `#9D174D` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `token-operator` | color | `#374151` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `token-punctuation` | color | `#4B5563` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `highlight-color` | color | `alpha(@primary, 0.12)` (CodeBlock) [+1] | `"#3B82F6"` | CodeBlock, Chart |
| `gutter-color` | color | `alpha(#000000, 0.035)` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `gutter-line-color` | color | `@border` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `line-number-color` | color | `@textMuted` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `line-number-active-color` | color | `@text` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `title-text-color` | color | `@textMuted` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `button-color` | color | `mix(@surface, @text, 0.10)` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `button-done-color` | color | `alpha(@success, 0.28)` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `button-text-color` | color | `@text` (CodeBlock) | `"#3B82F6"` | CodeBlock |
| `code-padding` | number | `8` (CodeBlock) | `8` | CodeBlock |
| `button-radius` | number | `4` (CodeBlock) | `4` | CodeBlock |
| `button-padding` | number | `8` (CodeBlock) | `8` | CodeBlock |
| `button-gap` | number | `6` (CodeBlock) | `6` | CodeBlock |
| `title-padding` | number | `6` (CodeBlock) | `6` | CodeBlock |
| `check-color` | color | `@onPrimary` (CheckMark) | `"#3B82F6"` | CheckMark |
| `ring-color` | color | `@borderStrong` (RadioMark) [+2] | `"#3B82F6"` | RadioMark, Avatar, AvatarGroup |
| `ring-fill` | color | `@surface` (RadioMark) | `"#3B82F6"` | RadioMark |
| `dot-color` | color | `@primary` (RadioMark) | `"#3B82F6"` | RadioMark |
| `knob-color` | color | `@onPrimary` (SwitchMark) | `"#3B82F6"` | SwitchMark |
| `track-width` | number | `36` (SwitchMark) | `36` | SwitchMark |
| `track-height` | number | `20` (SwitchMark) | `20` | SwitchMark |
| `size` | number | `24` (Spinner) [+10] | `24` | Spinner, Drawer, Avatar, ProgressCircle, AngleSlider, StatusBar.grip, ColorPicker.swatches |
| `stroke-width` | number | `3` (Spinner) [+3] | `3` | Spinner, ProgressCircle |
| `arc-length` | number | `100` (Spinner) [+1] | `100` | Spinner, ProgressCircle |
| `period` | number | `900` (Spinner) [+2] | `900` | Spinner, Skeleton, ProgressCircle |
| `arc-color` | color | `@primary` (Spinner) [+2] | `"#3B82F6"` | Spinner, ProgressCircle, AngleSlider |
| `track-color` | color | `alpha(@primary, 0.2)` (Spinner) [+4] | `"#3B82F6"` | Spinner, Slider, ProgressBar, ProgressCircle, AngleSlider |
| `close-size` | number | `14` (Chip) | `14` | Chip |
| `separator-text` | text | `chevron` (Breadcrumb) | `"chevron", "/"` | Breadcrumb |
| `circle-size` | number | `28` (Stepper) | `28` | Stepper |
| `line-width` | number | `2` (Chart) [+3] | `2` | Stepper, Chart, Toolbar.separator, DragGhost |
| `line-length` | number | `24` (Stepper) | `24` | Stepper |
| `animation-duration` | number | `160` (FloatingPanel) | `160` | FloatingPanel |
| `width` | number | `240` (FileChooser.tree) [+1] | `256` | Sidebar, FileChooser.tree |
| `rail-width` | number | `56` (Sidebar) [+2] | `56` | Sidebar, Sidebar.floating, Sidebar.inset |
| `min-width` | number | `200` (Chart) [+7] | `160` | Sidebar, Chart, ImageCropper, SignaturePad, ColorPicker.plane, ColorPicker.preview, ColorPicker.well, DateInput.segment |
| `max-width` | number | `480` (Sidebar) [+1] | `480` | Sidebar, Tooltip |
| `breakpoint` | number | `720` (Sidebar) | `720` | Sidebar |
| `series-0` | color | `#2563EB` (Chart) | `"#3B82F6"` | Chart |
| `series-1` | color | `#EA580C` (Chart) | `"#3B82F6"` | Chart |
| `series-2` | color | `#16A34A` (Chart) | `"#3B82F6"` | Chart |
| `series-3` | color | `#DC2626` (Chart) | `"#3B82F6"` | Chart |
| `series-4` | color | `#7C3AED` (Chart) | `"#3B82F6"` | Chart |
| `series-5` | color | `#0891B2` (Chart) | `"#3B82F6"` | Chart |
| `series-6` | color | `#CA8A04` (Chart) | `"#3B82F6"` | Chart |
| `series-7` | color | `#DB2777` (Chart) | `"#3B82F6"` | Chart |
| `axis-color` | color | `@borderStrong` (Chart) | `"#3B82F6"` | Chart |
| `grid-color` | color | `alpha(@borderStrong, 0.22)` (Chart) [+1] | `"#3B82F6"` | Chart, ImageCropper |
| `title-color` | color | `@text` (Chart) | `"#3B82F6"` | Chart |
| `hidden-color` | color | `@textDisabled` (Chart) | `"#3B82F6"` | Chart |
| `crosshair-color` | color | `alpha(@text, 0.45)` (Chart) | `"#3B82F6"` | Chart |
| `tooltip-background` | color | `@tooltip` (Chart) | `"#3B82F6"` | Chart |
| `tooltip-color` | color | `@onTooltip` (Chart) | `"#3B82F6"` | Chart |
| `min-height` | number | `140` (Chart) [+5] | `140` | Chart, ImageCropper, SignaturePad, ColorPicker.plane, ColorPicker.preview, ColorPicker.well |
| `point-radius` | number | `3` (Chart) | `3` | Chart |
| `area-opacity` | number | `0.18` (Chart) | `0.18` | Chart |
| `bar-width` | number | `0.7` (Chart) | `0.7` | Chart |
| `swatch-size` | number | `10` (Chart) | `10` | Chart |
| `tooltip-padding` | number | `8` (Chart) | `8` | Chart |
| `tooltip-radius` | number | `6` (Chart) | `6` | Chart |
| `grow-duration` | number | `300` (Chart) | `300` | Chart |
| `shade-color` | color | `alpha(#000000, 0.55)` (ImageCropper) | `"#3B82F6"` | ImageCropper |
| `frame-color` | color | `#FFFFFF` (ImageCropper) | `"#3B82F6"` | ImageCropper |
| `handle-color` | color | `#FFFFFF` (ImageCropper) [+1] | `"#3B82F6"` | ImageCropper, AngleSlider |
| `handle-border-color` | color | `alpha(#000000, 0.65)` (ImageCropper) [+1] | `"#3B82F6"` | ImageCropper, AngleSlider |
| `image-tint` | color | `#FFFFFF` (ImageCropper) | `"#3B82F6"` | ImageCropper |
| `handle-size` | number | `10` (ImageCropper) [+1] | `10` | ImageCropper, AngleSlider |
| `handle-hit` | number | `18` (ImageCropper) | `18` | ImageCropper |
| `frame-width` | number | `2` (ImageCropper) [+1] | `2` | ImageCropper, DragGhost |
| `max-zoom` | number | `16` (ImageCropper) | `16` | ImageCropper |
| `pen-color` | color | `@text` (SignaturePad) | `"#3B82F6"` | SignaturePad |
| `baseline-color` | color | `alpha(@borderStrong, 0.7)` (SignaturePad) | `"#3B82F6"` | SignaturePad |
| `hint-color` | color | `@textMuted` (SignaturePad) [+1] | `"#3B82F6"` | SignaturePad, RadialMenu |
| `pen-width` | number | `2.5` (SignaturePad) | `2.5` | SignaturePad |
| `baseline-width` | number | `1` (SignaturePad) | `1` | SignaturePad |
| `baseline-position` | number | `0.3` (SignaturePad) | `0.3` | SignaturePad |
| `baseline-inset` | number | `12` (SignaturePad) | `12` | SignaturePad |
| `hint-gap` | number | `8` (SignaturePad) | `8` | SignaturePad |
| `star-size` | number | `20` (Rating) | `20` | Rating |
| `star-color` | color | `#E9A400` (Rating) | `"#3B82F6"` | Rating |
| `empty-color` | color | `mix(@border, @borderStrong, 0.5)` (Rating) [+1] | `"#3B82F6"` | Rating, ColorPicker.swatches |
| `hover-color` | color | `#F6C23E` (Rating) [+2] | `"#3B82F6"` | Rating, ColorPicker.preview, ColorPicker.well, ColorPicker.swatches |
| `status-size` | number | `10` (Avatar) [+2] | `10` | Avatar |
| `ring-width` | number | `2` (Avatar) [+4] | `2` | Avatar, AvatarGroup, AngleSlider |
| `color-0` | color | `@primary` (Avatar) | `"#3B82F6"` | Avatar |
| `color-1` | color | `@success` (Avatar) | `"#3B82F6"` | Avatar |
| `color-2` | color | `@warning` (Avatar) | `"#3B82F6"` | Avatar |
| `color-3` | color | `@danger` (Avatar) | `"#3B82F6"` | Avatar |
| `color-4` | color | `mix(@primary, @danger, 0.5)` (Avatar) | `"#3B82F6"` | Avatar |
| `color-5` | color | `mix(@primary, @success, 0.5)` (Avatar) | `"#3B82F6"` | Avatar |
| `status-online` | color | `@success` (Avatar) | `"#3B82F6"` | Avatar |
| `status-away` | color | `@warning` (Avatar) | `"#3B82F6"` | Avatar |
| `status-busy` | color | `@danger` (Avatar) | `"#3B82F6"` | Avatar |
| `status-offline` | color | `@textDisabled` (Avatar) | `"#3B82F6"` | Avatar |
| `overlap` | number | `6` (AvatarGroup) | `6` | AvatarGroup |
| `cell-width` | number | `40` (PinInput.cell) [+7] | `40` | PinInput.cell, Calendar.day, Calendar.weekday, Calendar.week, Calendar.choice |
| `cell-height` | number | `48` (PinInput.cell) [+8] | `48` | PinInput.cell, Calendar.day, Calendar.weekday, Calendar.week, Calendar.choice |
| `highlight` | color | `mix(@surfaceVariant, @surface, 0.75)` (Skeleton) | `"#3B82F6"` | Skeleton |
| `shimmer-width` | number | `0.5` (Skeleton) | `0.5` | Skeleton |
| `line-height` | number | `14` (Skeleton) | `14` | Skeleton |
| `line-gap` | number | `8` (Skeleton) | `8` | Skeleton |
| `last-line-width` | number | `60` (Skeleton) | `60` | Skeleton |
| `legend` | boolean | `false` (Section) | `true` | Section |
| `fill-color` | color | `@primary` (Slider) [+1] | `"#3B82F6"` | Slider, ProgressBar |
| `cursor-border-color` | color | `@primary` (Slider) | `"#3B82F6"` | Slider |
| `marker-color` | color | `alpha(@textMuted, 0.55)` (Slider) | `"#3B82F6"` | Slider |
| `focus-ring-color` | color | - | `"#3B82F6"` | Slider |
| `bar-height` | number | `8` (ProgressBar) [+3] | `8` | ProgressBar, ColorPicker.strip |
| `stripe-width` | number | `0.3` (ProgressBar) | `0.3` | ProgressBar |
| `stripe-period` | number | `1400` (ProgressBar) | `1400` | ProgressBar |
| `label-gap` | number | `6` (ProgressBar) | `6` | ProgressBar |
| `label-padding` | number | `4` (ProgressBar) | `4` | ProgressBar |
| `dash-length` | number | `8` (ProgressBar) | `8` | ProgressBar |
| `label-color` | color | `@text` (ProgressBar) [+3] | `"#3B82F6"` | ProgressBar, ProgressCircle, AngleSlider, RadialMenu |
| `label-fill-color` | color | `@onPrimary` (ProgressBar) | `"#3B82F6"` | ProgressBar |
| `handle-border-width` | number | `2` (AngleSlider) | `2` | AngleSlider |
| `inner-radius` | number | `56` (RadialMenu) | `56` | RadialMenu |
| `outer-radius` | number | `150` (RadialMenu) | `150` | RadialMenu |
| `edge-margin` | number | `8` (RadialMenu) | `8` | RadialMenu |
| `icon-size` | number | `28` (RadialMenu) | `28` | RadialMenu |
| `center-font-size` | number | `15` (RadialMenu) | `15` | RadialMenu |
| `hint-font-size` | number | `11` (RadialMenu) | `11` | RadialMenu |
| `slice-color` | color | `alpha(@surfaceRaised, 0.94)` (RadialMenu) | `"#3B82F6"` | RadialMenu |
| `slice-hover-color` | color | `@primary` (RadialMenu) | `"#3B82F6"` | RadialMenu |
| `slice-disabled-color` | color | `alpha(@surfaceVariant, 0.70)` (RadialMenu) | `"#3B82F6"` | RadialMenu |
| `label-hover-color` | color | `@onPrimary` (RadialMenu) | `"#3B82F6"` | RadialMenu |
| `label-disabled-color` | color | `@textDisabled` (RadialMenu) | `"#3B82F6"` | RadialMenu |
| `center-color` | color | `alpha(@surface, 0.96)` (RadialMenu) | `"#3B82F6"` | RadialMenu |
| `center-label-color` | color | `@text` (RadialMenu) | `"#3B82F6"` | RadialMenu |
| `sub-mark-color` | color | `@textMuted` (RadialMenu) | `"#3B82F6"` | RadialMenu |
| `track` | color | `transparent` (TextArea) [+1] | `"#3B82F6"` | ScrollView, ScrollableWidget, ListView, SelectList, MultiSelectList, TextArea, CodeBlock |
| `thumb` | color | `@scrollbarThumb` (TextArea) [+1] | `"#3B82F6"` | ScrollView, ScrollableWidget, ListView, SelectList, MultiSelectList, TextArea, CodeBlock |
| `thumb-hover` | color | `@scrollbarThumbHover` (TextArea) [+1] | `"#3B82F6"` | ScrollView, ScrollableWidget, ListView, SelectList, MultiSelectList, TextArea, CodeBlock |
| `thumb-drag` | color | `mix(@scrollbarThumbHover, @text, 0.25)` (TextArea) [+1] | `"#3B82F6"` | ScrollView, ScrollableWidget, ListView, SelectList, MultiSelectList, TextArea, CodeBlock |
| `text` | color | `@text` (SelectList) [+6] | `"#3B82F6"` | AbstractCellList, ListView, TreeView, FileList, SelectList, MultiSelectList, PlacesList, PathBar |
| `background1` | color | `@surface` (AbstractCellList) [+1] | `"#3B82F6"` | AbstractCellList, TreeView |
| `background2` | color | `mix(@surface, @text, 0.025)` (AbstractCellList) [+1] | `"#3B82F6"` | AbstractCellList, TreeView |
| `selected` | color | `@selection` (SelectList) [+6] | `"#3B82F6"` | AbstractCellList, ListView, TreeView, FileList, SelectList, PlacesList |
| `hover` | color | `@hover` (SelectList) [+5] | `"#3B82F6"` | ListView, FileList, SelectList, MultiSelectList, PlacesList, PathBar, TreeView |
| `selected-text` | color | `@primaryText` (SelectList) [+2] | `"#3B82F6"` | ListView, SelectList, MultiSelectList, PlacesList |
| `row-height` | number | `32` (SelectList) [+3] | `30` | ListView, FileList, SelectList, MultiSelectList, PlacesList |
| `row-radius` | number | `@radius-small` (ListView) [+1] | `4` | ListView, PlacesList |
| `chevron` | color | `@textMuted` (TreeView) | `"#3B82F6"` | TreeView |
| `headerBg` | color | `@surfaceVariant` (TreeView) | `"#3B82F6"` | TreeView |
| `headerText` | color | `@textMuted` (TreeView) | `"#3B82F6"` | TreeView |
| `headerSeparator` | color | - | `"#3B82F6"` | TreeView |
| `indentGuide` | color | `@border` (TreeView) | `"#3B82F6"` | TreeView |
| `indentGuideHover` | color | `@primary` (TreeView) | `"#3B82F6"` | TreeView |
| `empty-text` | color | `@textMuted` (TreeView) | `"#3B82F6"` | TreeView |
| `line-color` | color | `@border` (Toolbar.separator) [+2] | `"#3B82F6"` | Toolbar.separator, MenuSeparator, DragGhost |
| `space` | number | `7` (Toolbar.separator) | `7` | Toolbar.separator |
| `length` | number | `16` (Toolbar.separator) | `16` | Toolbar.separator |
| `inset` | number | `2` (Toolbar.separator) | `2` | Toolbar.separator |
| `grip-color` | color | `@borderStrong` (StatusBar.grip) | `"#3B82F6"` | StatusBar.grip |
| `dot-size` | number | `2` (StatusBar.grip) | `2` | StatusBar.grip |
| `dot-gap` | number | `4` (StatusBar.grip) | `4` | StatusBar.grip |
| `indent` | number | `14` (MultiSelectList) [+2] | `20` | TreeView, MultiSelectList |
| `sort-arrow-size` | number | `10` (TreeView) | `10` | TreeView |
| `sort-arrow-gap` | number | `6` (TreeView) | `6` | TreeView |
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
| `check` | color | `@primaryText` (SelectList) | `"#3B82F6"` | SelectList, MultiSelectList |
| `max-rows` | number | `8` (SelectList) | `8` | SelectList, MultiSelectList |
| `match` | color | `alpha(@primary, 0.28)` (MultiSelectList) | `"#3B82F6"` | MultiSelectList |
| `group-text` | color | `@textMuted` (MultiSelectList) | `"#3B82F6"` | MultiSelectList |
| `disabled-text` | color | `@textDisabled` (MultiSelectList) | `"#3B82F6"` | MultiSelectList |
| `padding-x` | number | `10` (MultiSelectList) | `10` | MultiSelectList |
| `icon-gap` | number | `8` (MultiSelectList) | `8` | MultiSelectList |
| `chip-gap-x` | number | `4` (MultiSelect) | `4` | MultiSelect |
| `chip-gap-y` | number | `4` (MultiSelect) | `4` | MultiSelect |
| `title` | color | `@textMuted` (PlacesList) | `"#3B82F6"` | PlacesList |
| `icon` | color | `@textMuted` (PlacesList) | `"#3B82F6"` | PlacesList |
| `separator` | color | `mix(@textMuted, @surface, 0.3)` (PathBar) [+1] | `"#3B82F6"` | PathBar, SplitPane |
| `height` | number | `32` (PathBar) [+1] | `28` | PathBar, MenuItem |
| `mouse-cursor` | `default` \| `pointer` \| `text` \| `wait` \| `crosshair` \| `help` \| `move` \| `grab` \| `grabbing` \| `not-allowed` \| `col-resize` \| `row-resize` \| `nwse-resize` \| `nesw-resize` \| `n-resize` \| `s-resize` \| `e-resize` \| `w-resize` \| `ne-resize` \| `nw-resize` \| `se-resize` \| `sw-resize` \| `none` | `pointer` (Button) [+13] | `"pointer"` | Every widget (states read) |
| `separator-hover` | color | `@borderStrong` (SplitPane) | `"#3B82F6"` | SplitPane |
| `separator-drag` | color | `@primary` (SplitPane) | `"#3B82F6"` | SplitPane |
| `separator-line` | number | `1` (SplitPane) | `1` | SplitPane |
| `separator-line-active` | number | `3` (SplitPane) | `3` | SplitPane |
| `grip` | color | `@borderStrong` (Resizable) | `"#3B82F6"` | Resizable |
| `grip-hover` | color | `@primaryText` (Resizable) | `"#3B82F6"` | Resizable |
| `grip-drag` | color | `@primary` (Resizable) | `"#3B82F6"` | Resizable |
| `grip-size` | number | `8` (Resizable) | `8` | Resizable |
| `grip-length` | number | `28` (Resizable) | `28` | Resizable |
| `grip-thickness` | number | `3` (Resizable) | `3` | Resizable |
| `badge-background` | color | `@surfaceVariant` (MenuItem) | `"#3B82F6"` | ShortcutBadge |
| `badge-border-color` | color | `@border` (MenuItem) | `"#3B82F6"` | ShortcutBadge |
| `badge-text-color` | color | `@textMuted` (MenuItem) | `"#3B82F6"` | ShortcutBadge |
| `shortcut-style` | `keys` \| `text` | `text` (MenuItem) | `"text"` | MenuItem |
| `ghost-gap` | number | `12` (DragGhost) | `12` | DragGhost |
| `threshold` | number | `4` (DragGhost) | `4` | DragGhost |
| `opacity` | number | `0.75` (DragGhost) | `0.75` | DragGhost |
| `return-time` | number | `0.2` (DragGhost) | `0.2` | DragGhost |
| `ok-color` | color | `@focus` (DragGhost) | `"#3B82F6"` | DragGhost |
| `refused-color` | color | `@danger` (DragGhost) | `"#3B82F6"` | DragGhost |
| `scroll-zone` | number | `24` (DragGhost) | `24` | DragGhost |
| `scroll-speed` | number | `600` (DragGhost) | `600` | DragGhost |
| `accent-color` | color | `@info` (Toast.info) [+2] | `"#3B82F6"` | Toast |
| `field-width` | number | `170` (DatePicker) [+1] | `170` | DatePicker, DateInput |
| `cursor-radius` | number | `9` (ColorPicker.plane) [+1] | `7` | ColorPicker.plane, ColorPicker.strip |
| `cursor-halo` | color | `alpha(#000000, 0.5)` (ColorPicker.plane) [+1] | `"#3B82F6"` | ColorPicker.plane, ColorPicker.strip |
| `divider-color` | color | `alpha(#000000, 0.2)` (ColorPicker.preview) [+1] | `"#3B82F6"` | ColorPicker.preview, ColorPicker.well |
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
| `selected-color` | color | `@primary` (ColorPicker.swatches) | `"#3B82F6"` | ColorPicker.swatches |
