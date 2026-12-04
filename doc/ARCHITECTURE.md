## Architecture

### Class Hierarchy

```
EwolObject                    -- Base object with naming, parent tracking
  Widget                      -- Base widget (position, size, focus, events: WidgetEvent / onX / subscribe, shortcuts)
    CompoundWidget            -- Built from a part of its own (protected setPart / getPart): no setContent / add / remove
      SingleContainer         -- Single child widget container: the part is the application's (content / getContent / clearContent)
        ScrollView            -- Scrollable single-child container with scrollbars (grows and stretches by default)
      AbstractBox             -- The look of a box (border/padding/margin/color/radius drawing) around a part of its own
        Box                   -- A container of one child with that look (content(w), Box.panel(child))
          Button              -- Clickable button (contains a sub-widget, typically Label)
          Popup               -- A frame over the window, an Overlay (show / close(CloseResult) / onClose)
            Dialog            -- Structured dialog (title bar + content + footer buttons), confirm / alert / prompt
              PromptDialog    -- A dialog that asks for a text (Dialog.prompt); refuses setContent (a dialog)
        TextField             -- Text input field
        Section               -- Grouping container with border, legend, optional icon and checkbox (add(w...) fills its body)
        Select                -- Dropdown / ComboBox
        ColorPicker           -- A button showing a color, opens the ColorPickerDialog
        CheckMark, RadioMark  -- The marks of CheckBox and RadioButton
      CheckBox                -- Checkbox (CheckMark + Label composite)
      Form                    -- Rows of a label and its field (final: holds a private Grid)
      NumberField             -- A number: its entry and its step buttons, in a row of its own
      RadioGroup<T>           -- Exclusive selection: one radio per value of type T, in a row or a column of its own
    MultiContainer                -- Multiple children container
      LinearLayout                   -- Linear layout (HORIZONTAL or VERTICAL, a runtime property)
        Row                          -- LinearLayout that starts horizontal (Row.create / Row.of)
        Column                       -- LinearLayout that starts vertical (Column.create / Column.of)
    Window                   -- Top-level window (has subWidget + popUp stack + NotificationManager)
    Overlay                   -- The interface of every overlay: show(), show(Window), close(CloseResult), onClose
    CloseResult               -- How an overlay closed: CONFIRMED (an action ran) or CANCELLED
    Label                     -- Text display
    Slider                    -- Value slider with range (cached track + dynamic cursor)
    Image              -- Image display widget
    Icon                      -- SVG icon display with color customization
    SplitPane                 -- Resizable split panel (two children)
    RadioButton               -- Radio button (RadioMark + arbitrary Widget composite)
    ProgressBar               -- Progress indicator (0.0 to 1.0)
    Spacer                    -- Empty space widget (flex() = grow(1), of(size))
    Grid                      -- Rows from the top, columns by weight (extends Widget)
    Stack                     -- Children on top of each other (MultiContainer)
    ScrollableWidget            -- Base for scrollable widgets (scroll management, scrollbars; scrollbarInset() keeps them inside a frame the widget draws)
      ListView<T>             -- A framed list of items of any type: select, activate (rows drawn by the list)
      TreeView                -- Generic tree view with expand/collapse, columns, indent guides
    TreeNode<T>               -- Generic tree data node (parent/children/expanded/leaf)
    TreeColumn                -- Column definition (name, width, renderer)
    TreeCellRenderer          -- Functional interface for rendering a cell
    TreeColumnAction<T>       -- Record for column action events
  meta/
    ColorPickerDialog          -- Color picker dialog (extends Dialog, pure Java)
    colorpicker/              -- Its parts: ColorPlane, ColorStrip, ColorPreview, ColorSwatches, ColorField, HsvColor, ColorHex, RecentColors
    FileChooser               -- File browser dialog (extends Dialog, pure Java)
    SelectPopup               -- Selection popup (frame + SelectList), an Overlay
    Popover                   -- Content with an arrow next to an anchor, in its own layer, an Overlay
    SelectList                -- The rows of a select: one widget drawing the visible rows
    SelectListModel           -- Items, current value, highlight, type-ahead, visible rows
```

### Key Packages

| Package | Description |
|---------|-------------|
| `org.atriasoft.ewol` | Main entry point (`Ewol`: `init`, `run`, `runLater`, `every`, `setUiScale`, `isDebug`), `Padding`, `DrawProperty` |
| `org.atriasoft.ewol.widget` | All widgets, and `Alignment` (where a widget sits in its slot; replaces the `Gravity` classes) |
| `org.atriasoft.ewol.widget.meta` | Composite widgets (`FileChooser`, `SelectPopup`, `ColorPickerDialog`) |
| `org.atriasoft.ewol.widget.menu` | Menu system (`Menu`, `MenuItem`, `MenuBar`, `MenuSeparator`, `ShortcutBadge`) |
| `org.atriasoft.ewol.widget.notification` | Toast notification system (`NotificationManager`, `Toast`, `ToastType`, `ToastConfig`) |
| `org.atriasoft.ewol.context` | `EwolApplication`, `EwolContext`, `InputManager` |
| `org.atriasoft.ewol.object` | `EwolObject`, `ObjectManager` |
| `org.atriasoft.ewol.event` | `WidgetEvent` (the events of the widgets), `Subscription`, `EventInput`, `EventEntry`, `EventShortCut`, `EventTime` |
| `org.atriasoft.ewol.compositing` | Rendering: `CompositingText`, `CompositingImage`, `CompositingSVG`, `CompositingGC`, `CompositingDrawing` |
| `org.atriasoft.ewol.resource` | `ResourceColorFile`, `ResourceFontSvg`, `ResourceTexturedFont` |
| `org.atriasoft.ewol.internal` | Internal: `WidgetInternals` (the bridge to the internals of a widget for the context, the overlays of other packages and the tests), `UiLoop` (the UI thread, the tasks of `runLater`, the timers of `every`, the frame tick of ewol's widgets), `OwnerListeners`, `JsonHelper` (the JSON of the themes, the color files and the translations) |


## File Structure

```
ewol/
  src/main/org/atriasoft/ewol/
    Ewol.java                    -- Main entry point: init(), run(), runLater(), every(), UI scale, debug flag
    DrawProperty.java            -- Drawing clipping properties
    Padding.java                 -- Padding record
    context/
      EwolApplication.java       -- Application lifecycle interface
      EwolContext.java           -- Main context (extends GaleApplication)
      InputManager.java          -- Mouse/touch input routing
    widget/                      -- All widget classes
      ListView.java              -- A list of items of any type (onSelect, onActivate)
      TreeView.java              -- Generic tree view (expand/collapse, columns, indent guides)
      TreeNode.java              -- Generic tree data node
      TreeColumn.java            -- Column definition
      TreeCellRenderer.java      -- Functional interface for cell rendering
      TreeColumnAction.java      -- Record for column action events
      meta/                      -- Composite widgets (FileChooser, SelectPopup, ColorPickerDialog)
      menu/                      -- Menu system (Menu, MenuItem, MenuBar, MenuSeparator, ShortcutBadge, ShortcutFormatter)
      notification/              -- Toast notification system (NotificationManager, Toast, ToastType, ToastConfig)
    object/
      EwolObject.java            -- Base object with ID, name, parent
      ObjectManager.java         -- Lifecycle management
    event/                       -- WidgetEvent, Subscription, input event types
    internal/                    -- WidgetInternals (bridge), UiLoop (UI thread, runLater, every, frame tick), OwnerListeners, JsonHelper
    compositing/                 -- Rendering primitives
    resource/                    -- Resource loaders (fonts, colors, configs)
  samples/                       -- Example applications
  src/resources/ewol/            -- Built-in resources (shaders, icons, color configs)
```
