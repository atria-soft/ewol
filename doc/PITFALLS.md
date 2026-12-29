# Pitfalls of ewol's internals (for who modifies ewol)

Problems met while developing ewol, so that they are not met again. The pitfalls of an application are in
[GUIDE.md](GUIDE.md#18-pitfalls).

### Event system

- **`getWidgetAtPos()` controls who receives events.** If an overlay widget returns `this` for the entire window, it intercepts ALL mouse events and the widget tree below receives nothing. For overlay layers that should be transparent to events (e.g. managed popovers), return `null` from `getWidgetAtPos()`.

- **`InputManager` sends `KeyStatus.leave` when the mouse exits the *target widget* bounds, not the parent.** If a `SingleContainer` wraps a `Label`, leaving the `Label` triggers a `leave` event even if the mouse is still inside the `SingleContainer`. Always check if the mouse is still inside the parent before closing on `leave`:
  ```java
  if (event.status() == KeyStatus.leave) {
      final Vector2f relPos = relativePosition(event.pos());
      if (isInsideTrigger(relPos)) {
          return; // Still inside — don't close
      }
      // Actually left
  }
  ```

- **`systemEventInput()` bubbles up from child to parent.** Override `systemEventInput()` (not `onEventInput()`) to observe events passing through a SingleContainer without consuming them. Call `super.systemEventInput(event)` to let the child handle normally.

- **A key reaches the focused widget through its parents, the outermost first** (`Widget.systemEventEntry` asks the parent before itself). A container that overrides `onEventEntry` therefore sees a key before the widget that has the focus and takes it from it: Enter would never reach an `TextField` that validates. For a key that the focused widget should have first (`Dialog` and Enter), override `systemEventEntry` and offer it bottom-up before `super`.

- **Enter in an `TextField` goes on to the dialog's primary button, once the entry validated.** `TextField` emits `SUBMIT` (`onSubmit`) and returns "not taken" (unless `consumeEnter()` was called by a listener, or `submitPassesToDialog(false)`), so `Dialog` presses the primary button after it. Never wire `onSubmit` to the action of the primary button (the action would run twice: `FileChooser` and `ColorPickerDialog` used to); a field whose value had to be corrected (`NumberField` out of range, a bad hex code) calls `consumeEnter()` so that the user sees the correction before confirming.

- **A key held down arrives as `KeyStatus.down` with `EventEntry.repeat() == true`.** A widget that acts once (a dialog's Enter and Escape, a button) must ignore the repeats, or holding Enter confirms the dialog the first press opened; text editing and list navigation keep them.

- **Tab never reached the application** (under the AWT window, removed by lot S5.6 of gale; the SDL3 window hands it over as it is): AWT kept Tab and Shift+Tab (Control held or not) for its own focus traversal, its keyboard focus manager consumed them before the key listener of gale's canvas. gale had to turn it off on the canvas (`setFocusTraversalKeysEnabled(false)`); dementia emptied the default traversal keys of the whole JVM (`Dementia.releaseFocusTraversalKeys`, removed). Tab then arrives as a `CHARACTER` `'\t'`.

- **Tab moves the focus only when nobody used it, and only from a tab stop** (or from a pop-up itself, a dialog just opened). A focusable widget is no tab stop by default (`tabStop(false)` by default): a game view that has the focus and leaves Tab unused gets it, the focus does not jump to a button of the HUD. A form widget of an application asks for it (`tabStop(true)`). A widget that holds widgets outside `SingleContainer`/`MultiContainer` must give them in `getChildren()` and be their parent (`setParent(this)`): the traversal walks down the children and up the parents, a stop whose parents never reach the scope is passed over. A widget whose children make one stop (a `RadioGroup`) overrides `collectTabStops`. Nothing focused (or the window itself): Tab moves nothing unless the window has `tabFromNothing(true)`; a closed dialog gives the focus back to the widget that had it before. `FocusTraversalTest` checks the order, the wrap, the dialog scope and the focus given back, the skipped widgets, a stop disabled by the commit of the field, the scroll, the radio group, the entry that keeps Tab and the game view.

- **A removed pop-up must not keep the focus.** `WidgetManager.focusGet()` only holds a weak reference: after a dialog is destroyed, the keys still reached it (Enter pressed its button a second time). `Window` now gives the focus back to the widget that had it before the pop-up opened, or to the pop-up on top, when the one that had it leaves. A pop-up that is not shown, or destroyed, takes no key, and `close()` runs once (a late key or click does not close it again).

- **A pop-up outside click is lost unless the pop-up answers `getWidgetAtPos`.** `SingleContainer.getWidgetAtPos` gives the content whatever the position, a sizer gives `null` outside its children, so a click on the veil around a dialog box has no target and no `onEventInput` runs. `Popup` returns `this` for a position outside its frame when `closeOnOutsideClick` is on.

- **`TextField` used to delete its selected text on Enter** (the selection was removed before Enter was looked at): a save dialog that opens with the base name selected validated `.emap`. Enter validates the value as it is.

- **A managed popover receives no mouse event** (`getWidgetAtPos` returns `null`), so a `leave` of the trigger onto it is never followed by another event: waiting for one keeps it open forever. `PopoverTrigger` polls the pointer (`EwolContext.getMousePosition()`) while the popover is open. An unmanaged popover that closes on neither an outside click nor a leave must not return `this` for the whole window: it would block everything under it.

- **The wheel reaches the parents before the widget under the mouse** (`systemEventInput` goes up first): a widget that takes the wheel only when it has the focus (`Slider`, `NumberField`) overrides `systemEventInput`, handles it before `super`, and consumes the release too. Gale sends `inputId` 5 for a notch up and 4 for a notch down.

- **`inputId == 0` means cursor movement** (no button pressed). Use this to detect hover enter/leave.

### Layout and positioning

- **A widget has no room: it is 0x0, or it stays small.** The model is one: `grow(weight)` takes the free space along the parent's axis, `stretch()` fills across it, `align(...)` places it in its slot, and **nothing propagates up** (a `Column` of growing children does not grow itself; the old `expand` propagation, `expandIfFree` and `lockExpand` are gone). A `Button` or a `Label` has `grow(0)` and no stretch: it is at its natural size. Fix: give the widget `grow()` or `stretch()`, and the container that must fill its parent `grow()` or `stretch()` too. With `-Dewol.debug=true` (or `-ea`) a widget laid out at 0x0 while it has content logs one warning, with where it was created, and `HeadlessUi.show` fails on a widget the layout cuts. Details: GUIDE.md §3.

- **A widget sits at the wrong place in its slot.** `align(...)` is the child's; the container's own `align` places the group when nothing grows and is the default of its children (`Row` LEFT, `Column` TOP_LEFT, `Grid` LEFT, `Box`/`Stack`/`Window`/`Dialog`/`Popup` CENTER). There is no `gravity` any more. Fix: set `align(Alignment.X)` on the child, or on the container.

- **A `ScrollView`, list or tree that is 0x0.** It used to need `expand(true, true)`; it now grows and stretches by default, with a natural size of its content up to 100 logical px. If one is 0x0, its parent hands it no room (a `Row` with no width of its own, a parent that does not grow): see the entry above.

- **A `Grid` form is upside down, or its columns do not share the width.** The old `Gird` went bottom-up and took `add(col, row, w)`. `Grid` goes top-down: `add(w, row, column)` or `addRow(...)`, row 0 at the top. The free width goes to the columns by weight, none by default: `columns(0, 1)` makes the second column take it, and its widgets need `stretch()` to fill the cell.

- **A size is too small or too large at another UI scale.** A size in pixels of the screen was mixed with a logical one. Every public size is a `float` in logical pixels, multiplied by `Ewol.setUiScale`; inside a custom widget the layout works in pixels of the screen, so a length of your own goes through `px(logical)` (ARCHITECTURE.md, "Writing a widget inside ewol"). `widthPercent` / `heightPercent` are a percent of the slot the parent hands out, never of the window.

- **A text 63.7 px wide is cut by a pixel.** Sizes are rounded up to whole pixels (64), never down; a custom `measure` that truncates loses the last glyph.

- **Widget children use absolute coordinates.** Calling `setOrigin()` on a parent Box without calling `onLayout()` moves the box background but NOT its children. Always call `onLayout()` after `setOrigin()` to propagate position changes to children (both are protected: a widget does it for itself, a container moves a child with `placeChild(child, origin, size)`, which lays it out).

- **`onLayout()` is heavy** — it triggers full layout recalculation (`measure()` etc.). For per-frame position updates (e.g. follow-mouse), create a fast path that only recalculates the position, arrow, and hit-box without full relayout. See `Popover.relocateToAnchor()`.

- **A layout container lays each child out once, in its own share.** `MultiContainer.onLayout()` gives every child the whole container (right for `Stack`): a subclass that places its children itself must not call it first (`LinearLayout` did; its `ScrollView` clamped its offset to that taller viewport, and the scroll jumped by the footer's height at each relayout). `LinearLayoutTest` checks it.

- **A request lays out what changed, not the window** (`LayoutPass`, run once a frame between the timers and the drawing). `requestLayout()` notes the widget; it is measured again with all it holds, and its parent only when what the parent reads of it changed (least and largest sizes, `grow`, `stretch`, `align`, percents, visibility), up to the first ancestor that keeps its size. Then what was measured, or whose rectangle changed, is placed; the rest is skipped. So:
  - a setter that changes what `measure()` gives **must** call `requestLayout()`: the next change of any other widget no longer repairs it. `-Dewol.layout.check=true` makes each frame of `HeadlessUi` compare the places with a layout of the whole window, and names the widget; `-Dewol.layout.whole=true` puts the whole layout back at each request, to compare;
  - a container measures and places its children with `measureChild`/`placeChild`/`placeChildInSlot` (in ewol `LayoutPass.measure`/`place`), never `child.measure()`: the skip is there. One that needs the size of the children it hides uses `LayoutPass.measureEvenHidden` and overrides `measuresHidden()`;
  - a widget whose `measure()` or `onLayout()` throws keeps the size it had, the others are laid out, and the error goes out of the layout at its end; the widget is tried again when it, or something under it, asks;
  - `measure()` and `onLayout()` do not call `requestLayout()`, nor a setter that does with a new value each time: the widget is laid out again at once, 8 times at most, then at every frame. In debug the log names it, once;
  - a container may measure a widget that it does not hold (a panel that reads the size of the one beside it): the parent of that widget is told too. It is not told by itself when that widget changes, as it is not above it: whoever changes the widget calls `requestLayout()` on the container that reads it;
  - a container with a `measure()`, an `onLayout()` or a `layoutInSlot()` of its own is always told of a change under it, as it may read a widget several levels down; the plain containers of `LayoutPass.PLAIN` are not, so a class goes in that list only when it reads its direct children alone, by what `State.noteWanted` compares;
  - a hidden widget is neither measured, nor placed, nor built: `setVisible(true)` asks for all of it. It is measured once ahead all the same, in the frames that follow the first layout it is in the window for, a few milliseconds at each (again after another theme, UI scale or language, or a `style()` or a font size of its own): a measure loads the fonts, about 100 ms for a size nothing else shows, and the click that opens a panel must not wait for it.

- **A widget made for an overlay layer asks the window for a layout.** `Label.setText` and `SingleContainer.setContent` call `requestLayout()`, which comes back as `Window.layoutLayers()` and the layer's `onWindowChangeSize`: a layer that rebuilds its widgets there loops for ever (the tooltip did, hundreds of cards a second). Place what exists in `onWindowChangeSize`, build only when showing, and for widgets that are not in the tree override `requestLayout()` to do nothing (`TooltipManager`'s cards).

- **Popup stack triggers `onLayout()` on ALL widgets** (main widget + all popups). Don't use the pop-up stack (`overlay.show()`, `Window.showPopup()`) for lightweight overlays. Use a dedicated layer (like `PopoverManager`) instead.

### Widget reuse

- **An overlay can be shown again.** `close()` takes it out of the window without destroying it: `show()` brings it
  back with its content, its state and its listeners (a color picker starts from its current color, a prompt hides its
  last message). `dispose()` is for good: a destroyed overlay throws when shown. Build the content again for each
  opening only when it must show the state of now (the items of a menu, a tooltip): `MenuBar.menu(name, () ->
  Menu.create()...)`, `.popoverContent(() -> new Label("Fresh content"))`.

### Rendering

- **The scope of a widget is `UiFrame`'s.** `Widget.drawInClip()` sets the projection and the camera of the widget inside `UiFrame.push()` / `pop()`, and `OverlayMotion.setViewPort()` sets the viewport (the clip, truncated to whole pixels, with its scissor) through `UiFrame.viewport` OUTSIDE push/pop: the viewport persists after the method returns, so clip overlays with `displayProp.withLimit()` (see the `SelectPopup` pattern). The compositings (the shapes since lot R4.2c, the images and the icons since R4.2d, the texts since R4.2e: every compositing) read the scope of `UiFrame` and nothing else: a widget that keeps its own matrices and draws compositings misdraws. (History: gale's OpenGL facade, whose matrices the compositings read before, was deleted at lot R4.6h.) The same rule explains the skip: while a pass of another owner that nothing can interrupt is open (a 3D view that is drawing), a draw that uses the scope of its widget is skipped, with one warning for the whole process, since that scope is not the view's (`UiFrame.skippedDrawCount()` counts them); only the draws that bring their own projection and camera (the background and the text of `CompositingText.drawMatrix`) land in the pass of the view, and `UiFrame.pass()` throws there.

- **A 3D view takes its rectangle and its target from `UiFrame`.** `UiFrame.widgetRect()` is the absolute rectangle of the widget being drawn, `clipRect()` what its parents leave of it, `target()` where ewol draws at that point: the window, or the off-screen target of a pop-up's veil (`ewol.backdrop`). A view that places itself at `(0, 0, size)` is right only at the corner of the window (the defect `Ege3DSceneWidget` had until R4.2g), and one that opens its own pass on the window is refused under a veil ("beginPass: pass 'ewol.backdrop' is open"). `ViewPass.openInUi(rect, clip)` does both. The depth of the off-screen target is reserved for the views: ewol's own segments there have no depth.
- **A widget that throws in `onDraw` leaves the matrix stack balanced** (`Widget.drawInClip`, `ScrollableWidget`), and a pop-up whose backdrop fails once is not tried again for that pop-up (`Backdrop`, one stack in the log). Since lot R4.6f there is no hand-off to gale's OpenGL facade (`FacadeHandOff` and `DrawsThroughFacade` are gone, the facade itself since R4.6h): every widget, the 3D views included, draws through `UiFrame` and the render API.

- **`ewol.text.depth` tests `LEQUAL` and writes nothing** (Q-R4-20, lot R4.6f; it was `LESS` with the write, the legacy depth of the facade). `CompositingText.drawMatrix(.., true)` draws the label of a 3D view: the scene in front hides it, it hides nothing drawn after it, and the quads of two glyphs that overlap at a join no longer hide each other's pixels (with `LESS` and the write the second failed the test: 11 pixels on OpenGL, most of the 68 levels between llvmpipe and lavapipe; with effects the pass of the shadow wrote the depth that the outline and the text then failed). `drawDepth` does not test depth: it draws through `ewol.text` (`CompositingText.java:158`). Under Vulkan the label is now at the gap of the text without depth (`tools/ui-shapes-check.sh`: 269 pixels by 2 levels against OpenGL), not 68 levels. The check asserts that the depth test changes nothing of a label that nothing hides, and that it acts on one that something hides (an occluder: a pass on the window that clears the depth over the left half of the box of the label before it is drawn: the label is gone there, the same elsewhere; `-Dui.shapes.labelOccluder`).

  **A rule for the callers: draw the labels after every shape of the view, the far ones first.** A label writes no depth, so a shape drawn after it shows over it even when the shape is behind (the pixels of the label are overwritten, the depth test of the shape has nothing to refuse). A caller that has several labels or shapes keeps the labels while it draws the shapes, then draws them once its last shape is drawn, sorted by view depth, the farthest first, so that the nearest label is on top (the editors: `BillboardLabels` in eMapFactory and eMapFactoryZeroK, flushed at the end of `ToolMapHeight.onDraw`). The same holds for anything that ewol draws with `drawMatrix(.., true)`.

- **Layer order in `Window.systemDraw()`** (bottom to top): Main widget → Popup stack → Popover layer → Toast notifications → Tooltip. New overlay layers must be drawn in the correct order.

- **Split static and dynamic rendering.** For widgets with expensive backgrounds (gradients, track shapes), split into a cached background `CompositingGC` (regenerated only on resize) and a lightweight cursor/fill overlay (regenerated every frame). See `ColorPlane` (gradient + cursor) and `Slider` (track + cursor/fill) for the pattern.

- **Cache resource data.** `Uri.getAllDataString()` has no internal cache — it reads from classpath every call. Cache the result in a field (see `CheckMark.cachedSvgData`).

### Resources (gale `create()`/`keep()`/`release()`)

- **Widgets have no destruction step.** A widget taken out of the tree can be put back (a window set again, an overlay shown again), so it dies only when the garbage collector collects it. Never release a resource because a widget left its parent.
- **Give each resource you create or keep to an owner** (`OwnedResources`): it is released exactly once, when the owner replaces it (`releaseOwned`), when the owner knows it is dead (`releaseAll`), otherwise when the owner is collected (a `Cleaner`). A reachable owner, thus one still drawn, is never collected.
- **Compositings own their resources** (vertex array, program, texture, font) through `own(...)`. `Compositing.release()` frees them at once when the layer is drawn no more (a replaced layer, a HUD rebuilt); it draws nothing afterwards. Widgets use `Widget.own(...)` (color files...).
- **Factories with a cache keep the shared resource** (`keepExisting(name, Type.class)`, which throws `IllegalStateException` on a name of another type): one `release()` per `create()`. Do not call `new ResourceColorFile(...)`: it registers a duplicate, use `ResourceColorFile.create(...)`.

### SingleContainer

- **A widget is in one place.** Any container that takes a widget (`setContent`, `add`, the `SingleContainer(Widget)` constructor, which sets the parent) takes it out of the container it was in (`Widget.setParent` → `detachChild`): build a new widget for a second place, never share one. A `null` child is refused (`IllegalArgumentException`, before anything changes: `add(a, null, b)` adds nothing); `clearContent()` empties a single-child container.
- **Do not loop over a live child list while adding its widgets elsewhere.** `getChildren()` of a container is its own list: each widget added to another container leaves it during the loop (a `ConcurrentModificationException`, or every other widget skipped). Copy it first, `for (final Widget child : new ArrayList<>(sizer.getChildren()))`; `setChildren(list)` copies the list it is given itself.
- **A widget keeps its listeners; setters never emit.** `onX(listener)` adds a listener kept as long as the widget (each call adds one more: wire once, not on each refresh); `subscribe(Cls.X, listener)` returns the `Subscription` to remove it. Only the user's input emits: code that calls `setValue`, `setChecked`, `setSelectedIndex`... updates what depends on the value itself (GUIDE.md §5).
