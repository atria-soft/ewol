# ewol widget reference

Generated from the code by `ReferenceTest` (`src/test/guide`): do not edit, run the test with
`-Dewol.guide.update=true`. How to use them: doc/GUIDE.md. Every size is a `float` in logical pixels.
A widget has the properties of its bases too (below, then its `extends`). What the framework calls
(the managers, the style lookup, the cursor grab) is public but no API of an application: not listed.

## Bases

### Widget

`org.atriasoft.ewol.widget.Widget`, extends `EwolObject`

| | |
|---|---|
| Build | `new Widget()` |
| Events | `onBlur(Runnable)` (`Widget.BLUR`), `onFocus(Runnable)` (`Widget.FOCUS`) |
| Properties | `align(Alignment)`, `clearMaxSize()`, `clearMinSize()`, `cursor(Cursor)`, `disabled(boolean)`, `focusable(boolean)`, `grow()`, `grow(float)`, `height(float)`, `heightPercent(float)`, `id(String)`, `maxHeight(float)`, `maxSize(float, float)`, `maxWidth(float)`, `minHeight(float)`, `minSize(float, float)`, `minWidth(float)`, `setMaxClickCount(int)`, `setStyleName(String)`, `shortcut(String, Runnable)`, `stretch()`, `stretch(boolean)`, `style(String)`, `tabStop(boolean)`, `tooltip(String)`, `tooltip(String, String)`, `visible(boolean)`, `width(float)`, `widthPercent(float)` |
| Reads | `getAlign()`: `Alignment`, `getChildren()`: `List<Widget>`, `getCursor()`: `Cursor`, `getGrabStatus()`: `boolean`, `getGrow()`: `float`, `getHeight()`: `float`, `getHeightPercent()`: `float`, `getId()`: `String`, `getInheritedTextColor()`: `Color`, `getKeyboardRepeat()`: `boolean`, `getMaxClickCount()`: `int`, `getMaxHeight()`: `float`, `getMaxWidth()`: `float`, `getMeasuredMaxSize()`: `Vector2f`, `getMeasuredMinSize()`: `Vector2f`, `getMinHeight()`: `float`, `getMinWidth()`: `float`, `getOrigin()`: `Vector2f`, `getSize()`: `Vector2f`, `getSourceLocation()`: `StackTraceElement`, `getStyle()`: `Style`, `getStyleName()`: `String`, `getTooltip()`: `String`, `getTooltipTitle()`: `String`, `getWidth()`: `float`, `getWidthPercent()`: `float`, `getWindow()`: `Window`, `isDisabled()`: `boolean`, `isFocusable()`: `boolean`, `isFocused()`: `boolean`, `isHovered()`: `boolean`, `isRedrawNeeded()`: `boolean`, `isSelfDisabled()`: `boolean`, `isStretch()`: `boolean`, `isTabStop()`: `boolean`, `isVisible()`: `boolean` |
| Actions | `canShowTooltip()`: `boolean`, `dispose()`, `every(Duration, Runnable)`: `Subscription`, `hasTooltip()`: `boolean`, `relativePosition(Vector2f)`: `Vector2f`, `releaseFocus()`: `boolean`, `requestFocus()`, `requestFocus(FocusCause)`, `requestLayout()`, `requestRedraw()`, `requestRedrawTree()`, `subscribe(WidgetEvent<V>, Consumer<? super V>)`: `Subscription`, `subscribe(WidgetEvent<Void>, Runnable)`: `Subscription` |

### AbstractBox

`org.atriasoft.ewol.widget.AbstractBox`, abstract, extends `CompoundWidget`

| | |
|---|---|
| Properties | `background(Color)`, `border(float, Color)`, `borderColor(Color)`, `borderWidth(float)`, `cornerRadius(float...)`, `margin(float)`, `margin(float, float)`, `margin(float, float, float, float)`, `padding(float)`, `padding(float, float)`, `padding(float, float, float, float)`, `setBorderWidth(Insets)`, `setCornerRadius(BorderRadius)`, `setMargin(Insets)`, `setPadding(Insets)`, `transition(String)` |
| Reads | `getBackground()`: `Color`, `getBackgroundGradient()`: `Gradient`, `getBorderColor()`: `Color`, `getBorderGradient()`: `Gradient`, `getBorderWidth()`: `Insets`, `getBorderWidthPx()`: `Insets`, `getCornerRadius()`: `BorderRadius`, `getCornerRadiusPx()`: `BorderRadius`, `getMargin()`: `Insets`, `getMarginPx()`: `Insets`, `getPadding()`: `Insets`, `getPaddingPx()`: `Insets`, `getTransition()`: `Transition` |

### SingleContainer

`org.atriasoft.ewol.widget.SingleContainer`, extends `CompoundWidget`

| | |
|---|---|
| Build | `new SingleContainer()`, `new SingleContainer(Widget)` |
| Properties | `content(Widget)` |
| Reads | `getContent()`: `Widget` |
| Actions | `clearContent()` |

### MultiContainer

`org.atriasoft.ewol.widget.MultiContainer`, extends `Widget`

| | |
|---|---|
| Properties | `add(Widget...)`, `insert(int, Widget)`, `setChildren(List<Widget>)` |
| Actions | `clear()`, `remove(Widget)`, `replace(Widget, Widget)` |

### LinearLayout

`org.atriasoft.ewol.widget.LinearLayout`, extends `MultiContainer`

| | |
|---|---|
| Build | `new LinearLayout()`, `new LinearLayout(LinearLayout.DisplayMode)` |
| Properties | `gap(float)`, `padding(float)`, `setMode(LinearLayout.DisplayMode)` |
| Reads | `getGap()`: `float`, `getMode()`: `LinearLayout.DisplayMode`, `getPadding()`: `float` |

## Widgets

### Window

`org.atriasoft.ewol.widget.Window`, extends `Widget`

| | |
|---|---|
| Build | `new Window()`, `Window.create(String)` |
| Properties | `content(Widget)`, `notificationManager(NotificationManager)`, `size(float, float)`, `tabFromNothing(boolean)`, `title(String)` |
| Reads | `getContent()`: `Widget`, `getDragManager()`: `DragManager`, `getFloatingPanels()`: `List<FloatingPanel>`, `getPopoverManager()`: `PopoverManager`, `getPopupCount()`: `int`, `getTitle()`: `String`, `getTooltipManager()`: `TooltipManager`, `getWidgetInspector()`: `WidgetInspector`, `isTabFromNothing()`: `boolean` |
| Actions | `clearContent()`, `closePopup(Widget)`: `boolean`, `closeTopPopup()`, `isPopup(Widget)`: `boolean`, `notifications()`: `NotificationManager`, `releaseBackdrop()`, `showPopup(Widget)` |

### Row

`org.atriasoft.ewol.widget.Row`, extends `LinearLayout`

| | |
|---|---|
| Build | `new Row()`, `Row.create()`, `Row.of(Widget...)` |

### Column

`org.atriasoft.ewol.widget.Column`, extends `LinearLayout`

| | |
|---|---|
| Build | `new Column()`, `Column.create()`, `Column.of(Widget...)` |

### Grid

`org.atriasoft.ewol.widget.Grid`, extends `Widget`

| | |
|---|---|
| Build | `new Grid()`, `Grid.create()` |
| Properties | `add(Widget, int, int)`, `addRow(Widget...)`, `columnWidth(int, float)`, `columns(float...)`, `gap(float)`, `gap(float, float)`, `padding(float)`, `rowHeight(float)`, `setColumnWeights(float...)` |
| Reads | `getColumnCount()`: `int`, `getRowCount()`: `int` |
| Actions | `clear()`, `getAt(int, int)`: `Widget`, `put(Widget, int, int)`, `remove(Widget)`, `removeAt(int, int)`: `Widget` |

### Stack

`org.atriasoft.ewol.widget.Stack`, extends `MultiContainer`

| | |
|---|---|
| Build | `new Stack()`, `Stack.create()` |

### Box

`org.atriasoft.ewol.widget.Box`, extends `AbstractBox`

| | |
|---|---|
| Build | `new Box()`, `new Box(Widget)`, `Box.panel()`, `Box.panel(Widget)` |
| Properties | `content(Widget)` |
| Reads | `getContent()`: `Widget` |
| Actions | `clearContent()` |

### ScrollView

`org.atriasoft.ewol.widget.ScrollView`, extends `SingleContainer`

| | |
|---|---|
| Build | `new ScrollView()`, `ScrollView.create()` |
| Properties | `setScrollOffset(Vector2f)`, `showHorizontal(boolean)`, `showVertical(boolean)` |
| Reads | `getScrollOffset()`: `Vector2f`, `isShowHorizontal()`: `boolean`, `isShowVertical()`: `boolean` |
| Actions | `scrollToBottom()`, `scrollToLeft()`, `scrollToRight()`, `scrollToShow(Widget)`, `scrollToTop()` |

### SplitPane

`org.atriasoft.ewol.widget.SplitPane`, final, extends `Widget`

| | |
|---|---|
| Build | `new SplitPane()`, `new SplitPane(SplitPane.Orientation)`, `SplitPane.create()`, `SplitPane.horizontal()`, `SplitPane.vertical()` |
| Value | `getSplitPosition()`: `float` |
| Events | `onChange(Consumer<Float>)` (`SplitPane.CHANGE`) |
| Properties | `first(Widget)`, `minSizes(float, float)`, `orientation(SplitPane.Orientation)`, `second(Widget)`, `separatorSize(float)`, `setMinFirstSize(float)`, `setMinSecondSize(float)`, `splitPosition(float)` |
| Reads | `getFirst()`: `Widget`, `getMinFirstSize()`: `float`, `getMinSecondSize()`: `float`, `getOrientation()`: `SplitPane.Orientation`, `getSecond()`: `Widget`, `getSeparatorSize()`: `float`, `getSplitPosition()`: `float` |

### Resizable

`org.atriasoft.ewol.widget.Resizable`, final, extends `SingleContainer`

| | |
|---|---|
| Build | `new Resizable()`, `new Resizable(Widget)`, `Resizable.create()`, `Resizable.of(Widget)` |
| Events | `onResize(Consumer<Resizable.Resize>)` (`Resizable.RESIZE`) |
| Properties | `edges(Resizable.Edge...)`, `gripVisible(boolean)`, `setEdges(Collection<Resizable.Edge>)` |
| Reads | `getEdges()`: `Set<Resizable.Edge>`, `isGripVisible()`: `boolean`, `isResizing()`: `boolean` |

### Section

`org.atriasoft.ewol.widget.Section`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new Section(String)`, `Section.create(String)` |
| Value | `isChecked()`: `boolean` |
| Events | `onCheckedChange(Consumer<Boolean>)` (`Section.CHECKED_CHANGE`) |
| Properties | `add(Widget...)`, `checkable(boolean)`, `checked(boolean)`, `icon(String)`, `title(String)` |
| Reads | `getTitle()`: `String`, `isCheckable()`: `boolean`, `isChecked()`: `boolean` |

### TabView

`org.atriasoft.ewol.widget.TabView`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new TabView()`, `TabView.create()` |
| Events | `onChange(IntConsumer)` (`TabView.CHANGE`) |
| Properties | `afterTabs(Widget)`, `barEnd(Widget)`, `select(int)`, `setSelectedIndex(int)`, `setTabText(int, String)`, `tab(String, Widget)`, `tabDisabled(int, boolean)`, `tabsAtBottom(boolean)` |
| Reads | `getAfterTabs()`: `Widget`, `getBarEnd()`: `Widget`, `getSelectedIndex()`: `int`, `getTabCount()`: `int`, `isTabsAtBottom()`: `boolean` |
| Actions | `addTab(String, Widget)`, `getTabText(int)`: `String`, `isTabDisabled(int)`: `boolean`, `removeTab(int)` |

### Carousel

`org.atriasoft.ewol.widget.Carousel`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new Carousel()`, `Carousel.create()` |
| Events | `onChange(IntConsumer)` (`Carousel.CHANGE`) |
| Properties | `autoPlay(Duration)`, `select(int)`, `setSelectedIndex(int)`, `slide(Widget)`, `wrap(boolean)` |
| Reads | `getAutoPlay()`: `Duration`, `getSelectedIndex()`: `int`, `getSlideCount()`: `int`, `isWrap()`: `boolean` |
| Actions | `addSlide(Widget)`, `next()`, `previous()`, `removeSlide(int)` |

### Accordion

`org.atriasoft.ewol.widget.Accordion`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new Accordion()`, `Accordion.create()` |
| Events | `onToggle(BiConsumer<Integer, Boolean>)` (`Accordion.TOGGLE`), `onToggle(Consumer<Accordion.Toggle>)` (`Accordion.TOGGLE`) |
| Properties | `allowAllClosed(boolean)`, `multiple(boolean)`, `section(String, String, Widget)`, `section(String, Widget)`, `setOpen(int, boolean)`, `setSectionDisabled(int, boolean)` |
| Reads | `getSectionCount()`: `int`, `isAllowAllClosed()`: `boolean`, `isMultiple()`: `boolean` |
| Actions | `addSection(String, String, Widget)`, `addSection(String, Widget)`, `isOpen(int)`: `boolean`, `isSectionDisabled(int)`: `boolean` |

### Breadcrumb

`org.atriasoft.ewol.widget.Breadcrumb`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new Breadcrumb()`, `Breadcrumb.create()` |
| Events | `onSelect(IntConsumer)` (`Breadcrumb.SELECT`) |
| Properties | `items(List<Breadcrumb.Item>)` |
| Reads | `getCollapsedCount()`: `int`, `getItems()`: `List<Breadcrumb.Item>` |

### Pagination

`org.atriasoft.ewol.widget.Pagination`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new Pagination()`, `Pagination.create()` |
| Events | `onPageChange(IntConsumer)` (`Pagination.PAGE_CHANGE`), `onPageSize(IntConsumer)` (`Pagination.PAGE_SIZE`) |
| Properties | `compact(boolean)`, `page(int)`, `pageCount(int)`, `pageSizes(List<Integer>)`, `setPageSize(int)`, `showFirstLast(boolean)`, `siblingCount(int)` |
| Reads | `getPage()`: `int`, `getPageCount()`: `int`, `getPageSize()`: `int`, `getSiblingCount()`: `int`, `isCompact()`: `boolean`, `isShowFirstLast()`: `boolean` |

### Stepper

`org.atriasoft.ewol.widget.Stepper`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new Stepper()`, `Stepper.create()` |
| Events | `onStepSelect(IntConsumer)` (`Stepper.STEP_SELECT`) |
| Properties | `linear(boolean)`, `setCurrent(int)`, `setStepState(int, StepState)`, `step(String)`, `step(String, String)`, `step(String, String, String)`, `vertical(boolean)` |
| Reads | `getCurrent()`: `int`, `getStepCount()`: `int`, `isLinear()`: `boolean`, `isVertical()`: `boolean` |
| Actions | `addStep(String, String, String)`, `getStepState(int)`: `StepState`, `next()`, `previous()` |

### Drawer

`org.atriasoft.ewol.widget.Drawer`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new Drawer()` |
| Events | `onClose(Runnable)` (`Drawer.CLOSE`), `onOpen(Runnable)` (`Drawer.OPEN`) |
| Properties | `closeOnBackdrop(boolean)`, `content(Widget)`, `mode(DrawerMode)`, `open(boolean)`, `panel(Widget)`, `panelFraction(float)`, `panelSize(float)`, `setShowCloseButton(boolean)`, `side(DrawerSide)` |
| Reads | `getContent()`: `Widget`, `getMode()`: `DrawerMode`, `getPanel()`: `Widget`, `getPanelFraction()`: `float`, `getPanelSize()`: `float`, `getSide()`: `DrawerSide`, `isCloseOnBackdrop()`: `boolean`, `isOpen()`: `boolean`, `isShowCloseButton()`: `boolean` |
| Actions | `hamburger()`: `Button` |

### Sidebar

`org.atriasoft.ewol.widget.Sidebar`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new Sidebar()` |
| Events | `onCollapse(Consumer<Boolean>)` (`Sidebar.COLLAPSE`), `onResize(Consumer<Float>)` (`Sidebar.RESIZE`), `onSelect(Consumer<String>)` (`Sidebar.SELECT`) |
| Properties | `active(String)`, `add(SidebarGroup...)`, `add(SidebarItem...)`, `breakpoint(float)`, `collapsed(boolean)`, `content(Widget)`, `footer(Widget)`, `header(Widget)`, `panelWidth(float)`, `setCollapseShortcut(String)`, `setResizable(boolean)`, `side(DrawerSide)`, `variant(SidebarVariant)`, `widthRange(float, float)` |
| Reads | `getActive()`: `String`, `getBreakpoint()`: `float`, `getCollapseShortcut()`: `String`, `getContent()`: `Widget`, `getFooter()`: `Widget`, `getGroups()`: `List<SidebarGroup>`, `getHeader()`: `Widget`, `getPanelWidth()`: `float`, `getRailWidth()`: `float`, `getSide()`: `DrawerSide`, `getVariant()`: `SidebarVariant`, `isCollapsed()`: `boolean`, `isDrawerOpen()`: `boolean`, `isNarrow()`: `boolean`, `isResizable()`: `boolean` |
| Actions | `findItem(String)`: `SidebarItem`, `trigger()`: `Button` |

### SidebarGroup

`org.atriasoft.ewol.widget.SidebarGroup`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new SidebarGroup()`, `new SidebarGroup(String)`, `SidebarGroup.create(String)` |
| Properties | `add(SidebarItem...)`, `setLabel(String)` |
| Reads | `getItems()`: `List<SidebarItem>`, `getLabel()`: `String` |

### SidebarItem

`org.atriasoft.ewol.widget.SidebarItem`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new SidebarItem(String)`, `new SidebarItem(String, String)`, `SidebarItem.create(String, String)` |
| Properties | `action(String, Runnable)`, `add(SidebarItem...)`, `badge(int)`, `badgeText(String)`, `expanded(boolean)`, `key(String)`, `setIconName(String)`, `setLabel(String)` |
| Reads | `getKey()`: `String`, `getLabel()`: `String`, `getRow()`: `Widget`, `getSubItems()`: `List<SidebarItem>`, `isActive()`: `boolean`, `isExpanded()`: `boolean` |

### Spacer

`org.atriasoft.ewol.widget.Spacer`, extends `Widget`

| | |
|---|---|
| Build | `new Spacer()`, `Spacer.create()`, `Spacer.flex()`, `Spacer.of(float)` |
| Properties | `background(Color)` |
| Reads | `getBackground()`: `Color` |

### Label

`org.atriasoft.ewol.widget.Label`, extends `Widget`

| | |
|---|---|
| Build | `new Label()`, `new Label(String)`, `Label.create(String)`, `Label.error(String)`, `Label.heading(String)`, `Label.muted(String)`, `Label.title(String)` |
| Value | `getText()`: `String` |
| Events | `onClick(Runnable)` (`Label.CLICK`) |
| Properties | `autoTranslate(boolean)`, `fontSize(float)`, `markup(String)`, `text(String)`, `textColor(Color)` |
| Reads | `getDisplayedText()`: `String`, `getEffectiveFontSize()`: `float`, `getFontSize()`: `float`, `getText()`: `String`, `getTextColor()`: `Color`, `isAutoTranslate()`: `boolean`, `isMarkup()`: `boolean` |

### Button

`org.atriasoft.ewol.widget.Button`, final, extends `Box`

| | |
|---|---|
| Build | `new Button()`, `Button.create()`, `Button.create(String)`, `Button.create(String, Runnable)`, `Button.danger(String)`, `Button.danger(String, Runnable)`, `Button.icon(String)`, `Button.icon(String, Runnable)`, `Button.primary(String)`, `Button.primary(String, Runnable)` |
| Value | `isChecked()`: `boolean` |
| Events | `onClick(Runnable)` (`Button.CLICK`), `onHoverEnter(Runnable)` (`Button.HOVER_ENTER`), `onHoverLeave(Runnable)` (`Button.HOVER_LEAVE`), `onPress(Runnable)` (`Button.PRESS`), `onRelease(Runnable)` (`Button.RELEASE`) |
| Properties | `checked(boolean)`, `text(String)`, `variant(ButtonVariant)` |
| Reads | `getText()`: `String`, `isChecked()`: `boolean`, `isPressed()`: `boolean` |
| Actions | `cancelPress()` |

### TextField

`org.atriasoft.ewol.widget.TextField`, extends `AbstractBox`

| | |
|---|---|
| Build | `new TextField()`, `TextField.create()` |
| Value | `getText()`: `String` |
| Events | `onChange(Consumer<String>)` (`TextField.CHANGE`), `onSubmit(Consumer<String>)` (`TextField.SUBMIT`) |
| Properties | `invalid(boolean)`, `maxLength(int)`, `password(boolean)`, `placeholder(String)`, `regex(String)`, `revealable(boolean)`, `revealed(boolean)`, `submitPassesToDialog(boolean)`, `text(String)` |
| Reads | `getDisplayedText()`: `String`, `getMaxLength()`: `int`, `getPlaceholder()`: `String`, `getRegex()`: `String`, `getText()`: `String`, `isInvalid()`: `boolean`, `isPassword()`: `boolean`, `isRevealable()`: `boolean`, `isRevealed()`: `boolean`, `isSubmitPassesToDialog()`: `boolean` |
| Actions | `consumeEnter()`, `copySelectionToClipBoard(ClipboardList)`, `removeSelected()`, `select(int, int)`, `selectAll()` |

### TextArea

`org.atriasoft.ewol.widget.TextArea`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new TextArea()`, `TextArea.create()` |
| Value | `getText()`: `String` |
| Events | `onChange(Consumer<String>)` (`TextArea.CHANGE`), `onSubmit(Consumer<String>)` (`TextArea.SUBMIT`) |
| Properties | `insertsTabs(boolean)`, `invalid(boolean)`, `maxLength(int)`, `placeholder(String)`, `readOnly(boolean)`, `rows(int)`, `text(String)`, `wrap(boolean)` |
| Reads | `getCaretPosition()`: `int`, `getMaxLength()`: `int`, `getPlaceholder()`: `String`, `getRows()`: `int`, `getSelectedText()`: `String`, `getSelectionEnd()`: `int`, `getSelectionStart()`: `int`, `getText()`: `String`, `isInsertsTabs()`: `boolean`, `isInvalid()`: `boolean`, `isReadOnly()`: `boolean`, `isWrap()`: `boolean` |
| Actions | `select(int, int)`, `selectAll()` |

### NumberField

`org.atriasoft.ewol.widget.NumberField`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new NumberField()`, `NumberField.create()` |
| Value | `getValue()`: `double` |
| Events | `onChange(Consumer<Double>)` (`NumberField.CHANGE`) |
| Properties | `decimals(int)`, `increment(double)`, `invalid(boolean)`, `max(double)`, `min(double)`, `range(double, double)`, `setSpinMode(SpinPosition)`, `value(double)` |
| Reads | `getDecimals()`: `int`, `getIncrement()`: `double`, `getMax()`: `double`, `getMin()`: `double`, `getSpinMode()`: `SpinPosition`, `getText()`: `String`, `getValue()`: `double`, `isEntryFocused()`: `boolean`, `isInvalid()`: `boolean` |
| Actions | `commit()`, `step(int)`: `boolean` |

### CheckBox

`org.atriasoft.ewol.widget.CheckBox`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new CheckBox()`, `new CheckBox(String)`, `CheckBox.create(String)` |
| Value | `isChecked()`: `boolean` |
| Events | `onChange(Consumer<Boolean>)` (`CheckBox.CHANGE`) |
| Properties | `checked(boolean)`, `invalid(boolean)`, `text(String)` |
| Reads | `getText()`: `String`, `isChecked()`: `boolean`, `isInvalid()`: `boolean` |
| Actions | `toggle()` |

### Switch

`org.atriasoft.ewol.widget.Switch`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new Switch()`, `new Switch(String)`, `Switch.create()`, `Switch.create(String)` |
| Value | `isChecked()`: `boolean` |
| Events | `onChange(Consumer<Boolean>)` (`Switch.CHANGE`) |
| Properties | `checked(boolean)`, `invalid(boolean)`, `text(String)` |
| Reads | `getText()`: `String`, `isChecked()`: `boolean`, `isInvalid()`: `boolean` |
| Actions | `toggle()` |

### RadioButton

`org.atriasoft.ewol.widget.RadioButton`, final, extends `SingleContainer`

| | |
|---|---|
| Build | `new RadioButton(Widget)`, `new RadioButton(String)`, `new RadioButton()`, `RadioButton.create()`, `RadioButton.create(String)`, `RadioButton.create(Widget)` |
| Value | `isChecked()`: `boolean` |
| Events | `onChange(Consumer<Boolean>)` (`RadioButton.CHANGE`) |
| Properties | `checked(boolean)`, `text(String)` |
| Reads | `getIndicator()`: `RadioMark`, `getText()`: `String`, `isChecked()`: `boolean` |

### RadioGroup

`org.atriasoft.ewol.widget.RadioGroup`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new RadioGroup()`, `new RadioGroup(LinearLayout.DisplayMode)`, `RadioGroup.horizontal()`, `RadioGroup.vertical()` |
| Value | `getValue()`: `T` |
| Events | `onChange(Consumer<? super T>)` (`RadioGroup.CHANGE`), `onIndexChange(IntConsumer)` (`RadioGroup.INDEX_CHANGE`) |
| Properties | `add(T)`, `add(T, String)`, `add(T, Widget)`, `gap(float)`, `invalid(boolean)`, `padding(float)`, `selectedIndex(int)`, `value(T)` |
| Reads | `getGap()`: `float`, `getPadding()`: `float`, `getRadioButtons()`: `List<RadioButton>`, `getSelectedIndex()`: `int`, `getSelectedRadio()`: `RadioButton`, `getValue()`: `T`, `getValues()`: `List<T>`, `isInvalid()`: `boolean` |
| Actions | `clear()`, `remove(T)`: `boolean` |

### Slider

`org.atriasoft.ewol.widget.Slider`, extends `Widget`

| | |
|---|---|
| Build | `new Slider()`, `Slider.create()` |
| Value | `getValue()`: `double` |
| Events | `onChange(Consumer<Double>)` (`Slider.CHANGE`) |
| Properties | `cursorBorderColor(Color)`, `cursorColor(Color)`, `fillColor(Color)`, `marker(double)`, `markerColor(Color)`, `markerRadius(float)`, `markers(List<Double>)`, `markers(double...)`, `max(double)`, `min(double)`, `range(double, double)`, `step(double)`, `trackColor(Color)`, `value(double)` |
| Reads | `getCursorBorderColor()`: `Color`, `getCursorColor()`: `Color`, `getFillColor()`: `Color`, `getMarkerColor()`: `Color`, `getMarkerRadius()`: `float`, `getMarkers()`: `List<Double>`, `getMax()`: `double`, `getMin()`: `double`, `getStep()`: `double`, `getTrackColor()`: `Color`, `getValue()`: `double` |
| Actions | `addMarker(double)`, `clearMarkers()` |

### KeyField

`org.atriasoft.ewol.widget.KeyField`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new KeyField()`, `KeyField.create()` |
| Value | `getValue()`: `KeyChord` |
| Events | `onChange(Consumer<KeyChord>)` (`KeyField.CHANGE`) |
| Properties | `allowModifiers(boolean)`, `allowMouse(boolean)`, `clearable(boolean)`, `emptyText(String)`, `prompt(String)`, `validator(Function<KeyChord, String>)`, `value(KeyChord)`, `value(String)` |
| Reads | `getEmptyText()`: `String`, `getPrompt()`: `String`, `getValue()`: `KeyChord`, `isAllowModifiers()`: `boolean`, `isAllowMouse()`: `boolean`, `isCapturing()`: `boolean`, `isClearable()`: `boolean` |
| Actions | `cancelCapture()`, `startCapture()` |

### ProgressBar

`org.atriasoft.ewol.widget.ProgressBar`, extends `Widget`

| | |
|---|---|
| Build | `new ProgressBar()`, `ProgressBar.create()` |
| Value | `getProgress()`: `float` |
| Properties | `borderColor(Color)`, `fillColor(Color)`, `indeterminate(boolean)`, `label(ProgressLabel)`, `label(ProgressLabel, DoubleFunction<String>)`, `progress(float)`, `range(float, float)`, `setLabelFormat(DoubleFunction<String>)`, `setMax(float)`, `setMin(float)`, `setProgressSize(ProgressSize)`, `size(ProgressSize)`, `trackColor(Color)` |
| Reads | `getBorderColor()`: `Color`, `getFillColor()`: `Color`, `getFraction()`: `float`, `getLabel()`: `ProgressLabel`, `getLabelText()`: `String`, `getMax()`: `float`, `getMin()`: `float`, `getProgress()`: `float`, `getProgressSize()`: `ProgressSize`, `getStripePosition()`: `float`, `getTrackColor()`: `Color`, `isAnimating()`: `boolean`, `isIndeterminate()`: `boolean` |

### ProgressCircle

`org.atriasoft.ewol.widget.ProgressCircle`, final, extends `Widget`

| | |
|---|---|
| Build | `new ProgressCircle()`, `ProgressCircle.create()` |
| Value | `getProgress()`: `float` |
| Properties | `indeterminate(boolean)`, `progress(float)`, `range(float, float)`, `setLabelFormat(DoubleFunction<String>)`, `setProgressSize(ProgressSize)`, `showValue(DoubleFunction<String>)`, `showValue(boolean)`, `size(ProgressSize)` |
| Reads | `getAngle()`: `float`, `getFraction()`: `float`, `getLabelText()`: `String`, `getMax()`: `float`, `getMin()`: `float`, `getProgress()`: `float`, `getProgressSize()`: `ProgressSize`, `getSweep()`: `float`, `isAnimating()`: `boolean`, `isIndeterminate()`: `boolean`, `isShowValue()`: `boolean` |

### Spinner

`org.atriasoft.ewol.widget.Spinner`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new Spinner()`, `new Spinner(String)`, `Spinner.create()`, `Spinner.create(String)` |
| Value | `getText()`: `String` |
| Properties | `text(String)` |
| Reads | `getAngle()`: `float`, `getText()`: `String`, `isTurning()`: `boolean` |

### AngleSlider

`org.atriasoft.ewol.widget.AngleSlider`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new AngleSlider()`, `AngleSlider.create()` |
| Value | `getValue()`: `double` |
| Events | `onChange(Consumer<Double>)` (`AngleSlider.CHANGE`), `onChangeEnd(Consumer<Double>)` (`AngleSlider.CHANGE_END`) |
| Properties | `direction(AngleDirection)`, `range(double, double)`, `showValue(boolean)`, `startAngle(double)`, `step(double)`, `value(double)`, `valueFormat(DoubleFunction<String>)` |
| Reads | `getDirection()`: `AngleDirection`, `getMax()`: `double`, `getMin()`: `double`, `getStartAngle()`: `double`, `getStep()`: `double`, `getValue()`: `double`, `getValueText()`: `String`, `isDragging()`: `boolean`, `isShowValue()`: `boolean`, `isWrapping()`: `boolean` |
| Actions | `compassAngleOf(double)`: `double`, `valueAt(double, double)`: `double` |

### RadialMenu

`org.atriasoft.ewol.widget.RadialMenu`, final, extends `Popup`

| | |
|---|---|
| Build | `new RadialMenu()`, `RadialMenu.create()`, `RadialMenu.create(RadialItem...)` |
| Events | `onCancel(Runnable)` (`RadialMenu.CANCEL`), `onHover(Consumer<RadialItem>)` (`RadialMenu.HOVER`), `onSelect(Consumer<RadialItem>)` (`RadialMenu.SELECT`) |
| Properties | `highlight(int)`, `items(RadialItem...)`, `open(Window, Vector2f)`, `open(Window, float, float)`, `releaseKey(char)`, `selectOnRelease(boolean)`, `setHighlightedIndex(int)`, `setItems(List<RadialItem>)` |
| Reads | `getCurrentItems()`: `List<RadialItem>`, `getCurrentParent()`: `RadialItem`, `getEdgeMarginPx()`: `float`, `getHighlightedIndex()`: `int`, `getHighlightedItem()`: `RadialItem`, `getInnerRadiusPx()`: `float`, `getItems()`: `List<RadialItem>`, `getLevel()`: `int`, `getOuterRadiusPx()`: `float`, `getReleaseKey()`: `char`, `getRingCenter()`: `Vector2f`, `isSelectOnRelease()`: `boolean` |
| Actions | `aim(double, double)`, `back()`, `confirm()`, `pointAt(Vector2f)`, `release()` |

### Timer

`org.atriasoft.ewol.widget.Timer`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `Timer.countdown(Duration)`, `Timer.stopwatch()` |
| Value | `getText()`: `String` |
| Events | `onEnd(Runnable)` (`Timer.END`), `onTick(Consumer<Duration>)` (`Timer.TICK`) |
| Properties | `buttons(boolean)`, `clock(LongSupplier)`, `duration(Duration)`, `format(TimerFormat)` |
| Reads | `getDuration()`: `Duration`, `getElapsed()`: `Duration`, `getFormat()`: `TimerFormat`, `getRemaining()`: `Duration`, `getState()`: `TimerState`, `getText()`: `String`, `isButtons()`: `boolean`, `isCountdown()`: `boolean`, `isRunning()`: `boolean` |
| Actions | `pause()`, `reset()`, `resume()`, `start()`, `tick()` |

### RelativeTimeLabel

`org.atriasoft.ewol.widget.RelativeTimeLabel`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new RelativeTimeLabel(Instant)` |
| Value | `getText()`: `String` |
| Properties | `clock(Clock)`, `setInstant(Instant)` |
| Reads | `getInstant()`: `Instant`, `getText()`: `String` |
| Actions | `refresh()` |

### Badge

`org.atriasoft.ewol.widget.Badge`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new Badge()`, `new Badge(String)`, `Badge.create()`, `Badge.create(String)`, `Badge.danger(String)`, `Badge.primary(String)`, `Badge.success(String)`, `Badge.warning(String)` |
| Value | `getText()`: `String` |
| Properties | `count(int)`, `hideAtZero(boolean)`, `max(int)`, `text(String)`, `variant(BadgeVariant)` |
| Reads | `getCount()`: `int`, `getMax()`: `int`, `getText()`: `String`, `isHideAtZero()`: `boolean` |

### Chip

`org.atriasoft.ewol.widget.Chip`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new Chip()`, `new Chip(String)`, `Chip.create()`, `Chip.create(String)` |
| Value | `isChecked()`: `boolean` |
| Events | `onChange(Consumer<Boolean>)` (`Chip.CHANGE`), `onRemove(Runnable)` (`Chip.REMOVE`) |
| Properties | `checked(boolean)`, `closeTooltip(String)`, `icon(String)`, `removable(boolean)`, `selectable(boolean)`, `text(String)` |
| Reads | `getCloseTooltip()`: `String`, `getIcon()`: `String`, `getText()`: `String`, `isChecked()`: `boolean`, `isRemovable()`: `boolean`, `isSelectable()`: `boolean` |
| Actions | `toggle()` |

### CodeBlock

`org.atriasoft.ewol.widget.code.CodeBlock`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new CodeBlock()`, `new CodeBlock(String, String)`, `CodeBlock.create()`, `CodeBlock.of(String, String)` |
| Value | `getText()`: `String` |
| Events | `onCopy(Consumer<String>)` (`CodeBlock.COPY`) |
| Properties | `copyButton(boolean)`, `highlight(int...)`, `highlightRange(int, int)`, `language(CodeLanguage)`, `language(String)`, `lineNumbers(boolean)`, `maxLines(int)`, `tabWidth(int)`, `text(String)`, `title(String)`, `wrap(boolean)` |
| Reads | `getCopyButton()`: `boolean`, `getHighlight()`: `List<Integer>`, `getLanguage()`: `String`, `getLineCount()`: `int`, `getLineNumbers()`: `boolean`, `getMaxLines()`: `int`, `getSelectedText()`: `String`, `getTabWidth()`: `int`, `getText()`: `String`, `getTitle()`: `String`, `getWrap()`: `boolean` |
| Actions | `addHighlight(int...)`, `addHighlightRange(int, int)`, `clearHighlight()`, `copyAll()`, `copySelection()`, `scrollToLine(int)`, `select(int, int)`, `selectAll()` |

### Rating

`org.atriasoft.ewol.widget.Rating`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new Rating()`, `Rating.create()` |
| Value | `getValue()`: `double` |
| Events | `onChange(Consumer<Double>)` (`Rating.CHANGE`) |
| Properties | `clearable(boolean)`, `half(boolean)`, `max(int)`, `readOnly(boolean)`, `value(double)` |
| Reads | `getDisplayedValue()`: `double`, `getHoverValue()`: `double`, `getMax()`: `int`, `getValue()`: `double`, `isClearable()`: `boolean`, `isHalf()`: `boolean`, `isReadOnly()`: `boolean` |

### Avatar

`org.atriasoft.ewol.widget.Avatar`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new Avatar()`, `Avatar.of(String)`, `Avatar.of(String, Uri)`, `Avatar.of(Uri)` |
| Properties | `colorByName(boolean)`, `image(Uri)`, `initials(String)`, `name(String)`, `status(AvatarStatus)`, `variant(AvatarSize)` |
| Reads | `getColorIndex()`: `int`, `getImage()`: `Uri`, `getInitials()`: `String`, `getName()`: `String`, `getStatus()`: `AvatarStatus`, `getVariant()`: `AvatarSize`, `isColorByName()`: `boolean` |

### AvatarGroup

`org.atriasoft.ewol.widget.AvatarGroup`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new AvatarGroup()`, `AvatarGroup.of(Avatar...)` |
| Properties | `add(Avatar)`, `max(int)`, `variant(AvatarSize)` |
| Reads | `getAvatars()`: `List<Avatar>`, `getHiddenCount()`: `int`, `getMax()`: `int`, `getMoreAvatar()`: `Avatar`, `getVariant()`: `AvatarSize` |

### ButtonGroup

`org.atriasoft.ewol.widget.ButtonGroup`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new ButtonGroup()`, `ButtonGroup.multiple(Button...)`, `ButtonGroup.multiple(String...)`, `ButtonGroup.of(Button...)`, `ButtonGroup.single(Button...)`, `ButtonGroup.single(String...)` |
| Events | `onChange(Consumer<Integer>)` (`ButtonGroup.CHANGE`) |
| Properties | `add(Button)`, `add(String)`, `mode(ButtonGroupMode)`, `select(int)`, `setSelected(int, boolean)`, `setSelectedIndex(int)` |
| Reads | `getButtons()`: `List<Button>`, `getMode()`: `ButtonGroupMode`, `getSelectedIndex()`: `int`, `getSelectedIndices()`: `List<Integer>` |
| Actions | `getButton(int)`: `Button` |

### InputGroup

`org.atriasoft.ewol.widget.InputGroup`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new InputGroup()`, `InputGroup.of(Widget...)` |
| Properties | `add(Widget)`, `prefix(String)`, `suffix(String)` |
| Reads | `getParts()`: `List<Widget>`, `isFocusInside()`: `boolean` |

### PinInput

`org.atriasoft.ewol.widget.PinInput`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new PinInput()`, `new PinInput(int)`, `PinInput.create()`, `PinInput.create(int)` |
| Value | `getValue()`: `String` |
| Events | `onChange(Consumer<String>)` (`PinInput.CHANGE`), `onComplete(Consumer<String>)` (`PinInput.COMPLETE`) |
| Properties | `alphanumeric(boolean)`, `invalid(boolean)`, `length(int)`, `secret(boolean)`, `setCurrentIndex(int)`, `value(String)` |
| Reads | `getCurrentIndex()`: `int`, `getLength()`: `int`, `getValue()`: `String`, `isAlphanumeric()`: `boolean`, `isComplete()`: `boolean`, `isInvalid()`: `boolean`, `isSecret()`: `boolean` |
| Actions | `clear()`, `getCellText(int)`: `String` |

### Calendar

`org.atriasoft.ewol.widget.Calendar`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new Calendar()`, `Calendar.create()`, `Calendar.create(LocalDate)` |
| Events | `onChange(Consumer<LocalDate>)` (`Calendar.CHANGE`), `onRangeChange(Consumer<DateRange>)` (`Calendar.RANGE_CHANGE`) |
| Properties | `date(LocalDate)`, `firstDayOfWeek(DayOfWeek)`, `forbidden(Predicate<LocalDate>)`, `forbiddenDates(Collection<LocalDate>)`, `maxDate(LocalDate)`, `minDate(LocalDate)`, `month(YearMonth)`, `range(DateRange)`, `rangeMode(RangeMode)`, `today(LocalDate)`, `todayButton(boolean)`, `weekNumbers(boolean)` |
| Reads | `getCursorDate()`: `LocalDate`, `getDate()`: `LocalDate`, `getFirstDayOfWeek()`: `DayOfWeek`, `getFirstYear()`: `int`, `getForbiddenDates()`: `Set<LocalDate>`, `getLastYear()`: `int`, `getMaxDate()`: `LocalDate`, `getMinDate()`: `LocalDate`, `getRange()`: `DateRange`, `getRangeEnd()`: `LocalDate`, `getRangeMode()`: `RangeMode`, `getRangeStart()`: `LocalDate`, `getShownMonth()`: `YearMonth`, `getToday()`: `LocalDate`, `isTodayButton()`: `boolean`, `isWeekNumbers()`: `boolean` |
| Actions | `clear()`, `getDayWidget(LocalDate)`: `Widget`, `getMonthWidget(int)`: `Widget`, `getYearWidget(int)`: `Widget`, `isAllowed(LocalDate)`: `boolean`, `showMonth(YearMonth)` |

### DateField

`org.atriasoft.ewol.widget.DateField`, abstract, extends `AbstractBox`

| | |
|---|---|
| Properties | `clearable(boolean)`, `date(LocalDate)`, `firstDayOfWeek(DayOfWeek)`, `forbidden(Predicate<LocalDate>)`, `forbiddenDates(Collection<LocalDate>)`, `invalid(boolean)`, `maxDate(LocalDate)`, `minDate(LocalDate)`, `today(LocalDate)`, `weekNumbers(boolean)` |
| Reads | `getDate()`: `LocalDate`, `getMaxDate()`: `LocalDate`, `getMinDate()`: `LocalDate`, `getToday()`: `LocalDate`, `isClearable()`: `boolean`, `isInvalid()`: `boolean`, `isOpen()`: `boolean` |
| Actions | `close()`, `isAllowed(LocalDate)`: `boolean`, `open()` |

### DatePicker

`org.atriasoft.ewol.widget.DatePicker`, final, extends `DateField`

| | |
|---|---|
| Build | `new DatePicker()`, `DatePicker.create()`, `DatePicker.create(LocalDate)` |
| Events | `onChange(Consumer<LocalDate>)` (`DatePicker.CHANGE`) |

### DateInput

`org.atriasoft.ewol.widget.DateInput`, final, extends `DateField`

| | |
|---|---|
| Build | `new DateInput()`, `DateInput.create()`, `DateInput.create(LocalDate)` |
| Events | `onChange(Consumer<LocalDate>)` (`DateInput.CHANGE`) |
| Reads | `getActiveSegment()`: `int`, `getPattern()`: `String`, `getSeparator()`: `String` |
| Actions | `getSegmentText(int)`: `String`, `getSegmentWidget(int)`: `Widget`, `getShownText(int)`: `String` |

### Skeleton

`org.atriasoft.ewol.widget.Skeleton`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `Skeleton.block(float, float)`, `Skeleton.circle(float)`, `Skeleton.lines(int)` |
| Reads | `getLineCount()`: `int`, `getPhase()`: `float`, `isShimmering()`: `boolean` |

### SkeletonLoader

`org.atriasoft.ewol.widget.SkeletonLoader`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new SkeletonLoader(Widget)`, `SkeletonLoader.of(Widget)` |
| Properties | `loading()`, `ready(Widget)`, `setReady(boolean)` |
| Reads | `getContent()`: `Widget`, `getPlaceholder()`: `Widget`, `isReady()`: `boolean` |

### Chart

`org.atriasoft.ewol.widget.chart.Chart`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new Chart()`, `Chart.create()`, `Chart.create(ChartModel)` |
| Events | `onPointAt(Consumer<Integer>)` (`Chart.POINT_AT`), `onSelect(Consumer<Integer>)` (`Chart.SELECT`), `onSeriesToggle(Consumer<ChartSeries>)` (`Chart.SERIES_TOGGLE`) |
| Properties | `area(boolean)`, `emptyText(String)`, `legend(LegendPosition)`, `model(ChartModel)`, `point(int)`, `showPoints(boolean)`, `smooth(boolean)`, `stacked(boolean)`, `type(ChartType)`, `xFormat(DoubleFunction<String>)`, `xRange(Double, Double)`, `xTicks(int)`, `xTitle(String)`, `yFormat(DoubleFunction<String>)`, `yRange(Double, Double)`, `yTicks(int)`, `yTitle(String)` |
| Reads | `getCrosshairValues()`: `List<String>`, `getEmptyText()`: `String`, `getLegend()`: `LegendPosition`, `getModel()`: `ChartModel`, `getPoint()`: `int`, `getPointCount()`: `int`, `getType()`: `ChartType`, `getXAxis()`: `ChartScale.Ticks`, `getXTitle()`: `String`, `getYAxis()`: `ChartScale.Ticks`, `getYTitle()`: `String`, `isArea()`: `boolean`, `isGrowing()`: `boolean`, `isShowPoints()`: `boolean`, `isSmooth()`: `boolean`, `isStacked()`: `boolean` |
| Actions | `getLegendItemPosition(int)`: `Vector2f`, `getPointPosition(int)`: `Vector2f` |

### ImageCropper

`org.atriasoft.ewol.widget.media.ImageCropper`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new ImageCropper()`, `ImageCropper.create()`, `ImageCropper.create(BufferedImage)` |
| Events | `onCropChange(Consumer<Rectangle>)` (`ImageCropper.CROP_CHANGE`) |
| Properties | `aspectRatio(double)`, `frame(Rectangle)`, `image(BufferedImage)`, `minCropSize(int)`, `setCrop(Rectangle)`, `setCrop(int, int, int, int)`, `viewZoom(double)` |
| Reads | `getAspectRatio()`: `double`, `getCrop()`: `Rectangle`, `getImage()`: `BufferedImage`, `getMinCropSize()`: `int`, `getViewZoom()`: `double` |
| Actions | `crop()`: `BufferedImage`, `flipHorizontal()`, `flipVertical()`, `resetView()`, `rotateLeft()`, `rotateRight()`, `zoomIn()`, `zoomOut()` |

### SignaturePad

`org.atriasoft.ewol.widget.media.SignaturePad`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new SignaturePad()`, `SignaturePad.create()` |
| Events | `onClear(Runnable)` (`SignaturePad.CLEAR`), `onStrokeEnd(Consumer<SignatureStroke>)` (`SignaturePad.STROKE_END`), `onUndo(Consumer<SignatureStroke>)` (`SignaturePad.UNDO`) |
| Properties | `baseline(boolean)`, `hint(String)`, `penColor(Color)`, `penWidth(float)`, `setStrokes(List<SignatureStroke>)`, `smoothing(boolean)`, `variableWidth(boolean)` |
| Reads | `getHint()`: `String`, `getPenColor()`: `Color`, `getPenWidth()`: `float`, `getStrokes()`: `List<SignatureStroke>`, `isBaseline()`: `boolean`, `isEmpty()`: `boolean`, `isSmoothing()`: `boolean`, `isVariableWidth()`: `boolean` |
| Actions | `clear()`, `toImage(float)`: `BufferedImage`, `toInkImage(float, float)`: `BufferedImage`, `undo()`: `boolean` |

### ColorPicker

`org.atriasoft.ewol.widget.ColorPicker`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new ColorPicker()`, `ColorPicker.create()`, `ColorPicker.create(Color)` |
| Value | `getValue()`: `Color` |
| Events | `onChange(Consumer<Color>)` (`ColorPicker.CHANGE`) |
| Properties | `eyedropper(boolean)`, `value(Color)` |
| Reads | `getValue()`: `Color`, `isEyedropper()`: `boolean` |

### Select

`org.atriasoft.ewol.widget.Select`, extends `AbstractBox`

| | |
|---|---|
| Build | `new Select()`, `Select.create()`, `Select.create(List<? extends T>)`, `Select.create(T...)` |
| Value | `getValue()`: `T` |
| Events | `onChange(BiConsumer<Integer, ? super T>)` (`Select.CHANGE`), `onChange(Consumer<? super T>)` (`Select.CHANGE`), `onIndexChange(IntConsumer)` (`Select.INDEX_CHANGE`) |
| Properties | `add(T)`, `invalid(boolean)`, `itemText(Function<? super T, String>)`, `items(List<? extends T>)`, `items(T...)`, `placeholder(String)`, `selectedIndex(int)`, `value(T)` |
| Reads | `getItemCount()`: `int`, `getItemText()`: `Function<? super T, String>`, `getItems()`: `List<T>`, `getPlaceholder()`: `String`, `getSelectedIndex()`: `int`, `getValue()`: `T`, `isInvalid()`: `boolean`, `isPopupOpen()`: `boolean` |
| Actions | `clear()`, `getItem(int)`: `T`, `remove(T)`: `boolean`, `removeAt(int)` |

### MultiSelect

`org.atriasoft.ewol.widget.MultiSelect`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new MultiSelect()`, `MultiSelect.create()` |
| Events | `onChange(Consumer<? super List<T>>)` (`MultiSelect.CHANGE`) |
| Properties | `chosen(List<? extends T>)`, `invalid(boolean)`, `maxChosen(int)`, `maxLines(int)`, `option(MultiSelect.Option<T>)`, `option(T, String)`, `options(List<MultiSelect.Option<T>>)`, `placeholder(String)`, `searchable(boolean)` |
| Reads | `getChipCursor()`: `int`, `getChipLines()`: `int`, `getChosen()`: `List<T>`, `getMaxChosen()`: `int`, `getMaxLines()`: `int`, `getMoreText()`: `String`, `getOptions()`: `List<MultiSelect.Option<T>>`, `getPlaceholder()`: `String`, `getSearchText()`: `String`, `getShownChipCount()`: `int`, `isInvalid()`: `boolean`, `isPopupOpen()`: `boolean`, `isSearchable()`: `boolean` |
| Actions | `addOption(MultiSelect.Option<T>)`, `clearOptions()`, `closeList()`, `isChosen(T)`: `boolean` |

### Form

`org.atriasoft.ewol.widget.Form`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new Form()`, `Form.create()` |
| Events | `onModifiedChange(Consumer<Boolean>)` (`Form.MODIFIED_CHANGE`), `onSubmit(Consumer<Map<Widget, Object>>)` (`Form.SUBMIT`) |
| Properties | `columnWidth(int, float)`, `error(Widget, String)`, `gap(float)`, `gap(float, float)`, `load(Map<Widget, Object>)`, `padding(float)`, `recheck(Widget)`, `required(Widget)`, `resetButton(Button)`, `row(String, Widget)`, `row(Widget)`, `setRequired(Widget, boolean)`, `submitButton(Button)`, `validate(CheckBox, Function<Boolean, String>)`, `validate(NumberField, Function<Double, String>)`, `validate(RadioGroup<T>, Function<T, String>)`, `validate(Select<T>, Function<T, String>)`, `validate(Switch, Function<Boolean, String>)`, `validate(TextArea, Function<String, String>)`, `validate(TextField, Function<String, String>)` |
| Reads | `getRowCount()`: `int`, `getValues()`: `Map<Widget, Object>`, `isModified()`: `boolean`, `isValid()`: `boolean` |
| Actions | `check()`: `boolean`, `getField(int)`: `Widget`, `getLabelText(int)`: `String`, `isRequired(Widget)`: `boolean`, `reset()`, `save()`, `submit()`: `boolean`, `summary()`: `Widget` |

### ListView

`org.atriasoft.ewol.widget.ListView`, final, extends `ScrollableWidget`

| | |
|---|---|
| Build | `new ListView()`, `ListView.create()`, `ListView.create(List<? extends T>)`, `ListView.create(T...)` |
| Value | `getSelectedItem()`: `T` |
| Events | `onActivate(Consumer<? super T>)` (`ListView.ACTIVATE`), `onMove(Consumer<ListView.Move>)` (`ListView.MOVE`), `onSelect(Consumer<? super T>)` (`ListView.SELECT`) |
| Properties | `add(T)`, `dragKind(String)`, `itemText(Function<? super T, String>)`, `items(List<? extends T>)`, `items(T...)`, `placeholder(String)`, `reorderable(boolean)`, `selectedIndex(int)`, `selectedItem(T)` |
| Reads | `getDragKind()`: `String`, `getItemCount()`: `int`, `getItemText()`: `Function<? super T, String>`, `getItems()`: `List<T>`, `getPlaceholder()`: `String`, `getSelectedIndex()`: `int`, `getSelectedItem()`: `T`, `isReorderable()`: `boolean` |
| Actions | `clear()`, `getItem(int)`: `T`, `remove(T)`: `boolean`, `removeAt(int)` |

### TreeView

`org.atriasoft.ewol.widget.TreeView`, final, extends `ScrollableWidget`

| | |
|---|---|
| Build | `new TreeView()`, `TreeView.create()`, `TreeView.create(TreeNode<T>)` |
| Value | `getSelectedNode()`: `TreeNode<T>` |
| Events | `onActivate(Consumer<TreeNode<T>>)` (`TreeView.ACTIVATE`), `onCollapse(Consumer<TreeNode<T>>)` (`TreeView.COLLAPSE`), `onColumnAction(Consumer<TreeColumnAction<T>>)` (`TreeView.COLUMN_ACTION`), `onExpand(Consumer<TreeNode<T>>)` (`TreeView.EXPAND`), `onHeaderClick(Consumer<Integer>)` (`TreeView.HEADER_CLICK`), `onMove(Consumer<TreeView.Move>)` (`TreeView.MOVE`), `onSelect(Consumer<TreeNode<T>>)` (`TreeView.SELECT`) |
| Properties | `column(String, float, TreeCellRenderer)`, `column(TreeColumn)`, `emptyText(String)`, `flat(boolean)`, `hoverRows(boolean)`, `multiSelect(boolean)`, `reorderable(boolean)`, `rootNode(TreeNode<T>)`, `setSelectedNode(TreeNode<T>)`, `setSelectedNodes(Collection<? extends TreeNode<T>>)`, `showHeaders(boolean)`, `showRoot(boolean)`, `stripedRows(boolean)` |
| Reads | `getColumns()`: `List<TreeColumn>`, `getEmptyText()`: `String`, `getRootNode()`: `TreeNode<T>`, `getSelectedNode()`: `TreeNode<T>`, `getSelectedNodes()`: `List<TreeNode<T>>`, `isFlat()`: `boolean`, `isHoverRows()`: `boolean`, `isMultiSelect()`: `boolean`, `isReorderable()`: `boolean`, `isSelectionFromKeyboard()`: `boolean`, `isShowHeaders()`: `boolean`, `isShowRoot()`: `boolean`, `isStripedRows()`: `boolean` |
| Actions | `addColumn(TreeColumn)`, `clearColumns()`, `collapseAll()`, `expandAll()`, `fitColumn(int)`, `getColumnWidth(int)`: `float`, `isNodeShown(TreeNode<T>)`: `boolean`, `scrollToNode(TreeNode<T>)`, `scrollToNode(TreeNode<T>, TreeNode<T>)` |

### Table

`org.atriasoft.ewol.widget.Table`, final, extends `CompoundWidget`

| | |
|---|---|
| Build | `new Table()`, `Table.create()` |
| Events | `onActivate(Consumer<R>)` (`Table.ACTIVATE`), `onSelectionChange(Consumer<List<R>>)` (`Table.SELECTION_CHANGE`), `onSortChange(Consumer<Table.SortChange>)` (`Table.SORT_CHANGE`) |
| Properties | `column(TableColumn<R>)`, `emptyText(String)`, `hover(boolean)`, `multiSelect(boolean)`, `rows(List<? extends R>)`, `selectedRows(Collection<? extends R>)`, `sort(int, SortDirection)`, `zebra(boolean)` |
| Reads | `getColumnCount()`: `int`, `getEmptyText()`: `String`, `getRowCount()`: `int`, `getRows()`: `List<R>`, `getSelectedRow()`: `R`, `getSelectedRows()`: `List<R>`, `getSortColumn()`: `int`, `getSortDirection()`: `SortDirection`, `getSortedRows()`: `List<R>`, `isMultiSelect()`: `boolean` |
| Actions | `addColumn(TableColumn<R>)`, `addRow(R)`, `clearSelection()`, `fitColumn(int)`, `focusRows()`, `getColumnWidth(int)`: `float`, `removeRow(R)`: `boolean`, `scrollToRow(R)` |

### Toolbar

`org.atriasoft.ewol.widget.Toolbar`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new Toolbar()`, `Toolbar.create()`, `Toolbar.horizontal()`, `Toolbar.vertical()` |
| Properties | `button(String, String, String, Runnable)`, `button(String, String, String, String, Runnable)`, `separator()`, `setItemDisabled(String, boolean)`, `setItemVisible(String, boolean)`, `setToggled(String, boolean)`, `setVertical(boolean)`, `spacer()`, `standing(boolean)`, `toggle(String, String, String, String, boolean, Consumer<Boolean>)`, `widget(String, Widget)`, `widget(Widget)` |
| Reads | `getItemCount()`: `int`, `getOverflowCount()`: `int`, `isVertical()`: `boolean` |
| Actions | `getItemWidget(String)`: `Widget`, `isItemVisible(String)`: `boolean`, `isToggled(String)`: `boolean` |

### StatusBar

`org.atriasoft.ewol.widget.StatusBar`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new StatusBar()`, `StatusBar.create()` |
| Properties | `fixedSection(String, String, float)`, `flexSection(String, String)`, `grip(boolean)`, `rightSection(String, String)`, `section(String, String)`, `setText(String, String)`, `setWidget(String, Widget)`, `spinner(String, String)` |
| Reads | `getSectionCount()`: `int`, `isGrip()`: `boolean` |
| Actions | `getText(String)`: `String`, `getWidget(String)`: `Widget` |

### Icon

`org.atriasoft.ewol.widget.Icon`, extends `Widget`

| | |
|---|---|
| Build | `new Icon()`, `Icon.create(String)`, `Icon.create(Uri)` |
| Events | `onClick(Runnable)` (`Icon.CLICK`) |
| Properties | `icon(String)`, `iconSize(float)`, `secondaryTint(Color)`, `source(Uri)`, `tint(Color)` |
| Reads | `getIcon()`: `String`, `getIconSize()`: `float`, `getSecondaryTint()`: `Color`, `getSource()`: `Uri`, `getTint()`: `Color` |

### Image

`org.atriasoft.ewol.widget.Image`, extends `Widget`

| | |
|---|---|
| Build | `new Image()`, `Image.create()`, `Image.create(Uri)` |
| Events | `onClick(Runnable)` (`Image.CLICK`) |
| Properties | `border(float)`, `imageSize(float, float)`, `keepAspectRatio(boolean)`, `setCropEnd(Vector2f)`, `setCropStart(Vector2f)`, `setImageSize(Vector2f)`, `setSource(BufferedImage)`, `setUseThemeColor(boolean)`, `smooth(boolean)`, `source(Uri)` |
| Reads | `getBorder()`: `float`, `getCropEnd()`: `Vector2f`, `getCropStart()`: `Vector2f`, `getImageSize()`: `Vector2f`, `getSource()`: `Uri`, `isKeepAspectRatio()`: `boolean`, `isSmooth()`: `boolean`, `isUseThemeColor()`: `boolean` |

### SvgLabel

`org.atriasoft.ewol.widget.SvgLabel`, extends `Widget`

| | |
|---|---|
| Build | `new SvgLabel()`, `new SvgLabel(String)`, `SvgLabel.create()`, `SvgLabel.create(String)` |
| Value | `getText()`: `String` |
| Events | `onClick(Runnable)` (`SvgLabel.CLICK`) |
| Properties | `fontSize(float)`, `setAutoTranslate(boolean)`, `text(String)` |
| Reads | `getFontSize()`: `float`, `getText()`: `String`, `isAutoTranslate()`: `boolean` |

### Popup

`org.atriasoft.ewol.widget.Popup`, extends `Box`

| | |
|---|---|
| Build | `new Popup()`, `Popup.create()` |
| Events | `onClose(Consumer<CloseResult>)` (`Popup.CLOSE`) |
| Properties | `cancelAction(Runnable)`, `closeOnOutsideClick(boolean)`, `placement(Alignment)`, `setWindowMargin(Insets)`, `size(float, float)`, `sizePercent(float, float)`, `windowMargin(float)`, `windowMargin(float, float)`, `windowMargin(float, float, float, float)` |
| Reads | `getPlacement()`: `Alignment`, `getWindowMargin()`: `Insets`, `isCloseOnOutsideClick()`: `boolean`, `isShowing()`: `boolean` |
| Actions | `cancel()`, `close()`, `close(CloseResult)`, `show()`: `Popup`, `show(Window)`: `Popup` |

### Dialog

`org.atriasoft.ewol.widget.Dialog`, extends `Popup`

| | |
|---|---|
| Build | `new Dialog()`, `Dialog.alert(String, String)`, `Dialog.confirm(String, String)`, `Dialog.create()`, `Dialog.prompt(String, String)` |
| Events | `onCancel(Runnable)`, `onConfirm(Runnable)` |
| Properties | `addFooter(Widget)`, `button(String)`, `button(String, Runnable)`, `cancelButton()`, `cancelButton(String)`, `confirmButton(String)`, `confirmButton(String, ButtonVariant)`, `primaryButton(String)`, `primaryButton(String, Runnable)`, `skin(DialogSkin)`, `title(String)` |
| Reads | `getFooterWidgets()`: `List<Widget>`, `getPrimaryButton()`: `Button`, `getSkin()`: `DialogSkin`, `getTitle()`: `String` |
| Actions | `pressPrimaryButton()`: `boolean` |

### PromptDialog

`org.atriasoft.ewol.widget.PromptDialog`, final, extends `Dialog`

| | |
|---|---|
| Value | `getText()`: `String` |
| Events | `onConfirm(Consumer<String>)` (`PromptDialog.CONFIRM`) |
| Properties | `placeholder(String)`, `text(String)`, `validator(Function<String, String>)` |
| Reads | `getField()`: `TextField`, `getText()`: `String` |

### ColorPickerDialog

`org.atriasoft.ewol.widget.meta.ColorPickerDialog`, final, extends `Dialog`

| | |
|---|---|
| Build | `new ColorPickerDialog(Color)`, `new ColorPickerDialog()`, `ColorPickerDialog.create()`, `ColorPickerDialog.create(Color)` |
| Value | `getValue()`: `Color` |
| Events | `onChange(Consumer<Color>)` (`ColorPickerDialog.CHANGE`), `onConfirm(Consumer<Color>)` (`ColorPickerDialog.CONFIRM`) |
| Properties | `cancelLabel(String)`, `confirmLabel(String)`, `eyedropper(boolean)`, `setOriginalColor(Color)`, `value(Color)` |
| Reads | `getCancelLabel()`: `String`, `getConfirmLabel()`: `String`, `getCurrentColor()`: `Color`, `getOriginalColor()`: `Color`, `getValue()`: `Color`, `isEyedropper()`: `boolean`, `isEyedropperShown()`: `boolean`, `isPicking()`: `boolean` |
| Actions | `pick(Color)`, `select()` |

### FileChooser

`org.atriasoft.ewol.widget.meta.FileChooser`, final, extends `Dialog`

| | |
|---|---|
| Build | `new FileChooser()`, `FileChooser.create()`, `FileChooser.open()`, `FileChooser.openFolder()`, `FileChooser.save()` |
| Events | `onConfirm(Consumer<Path>)` (`FileChooser.CONFIRM`), `onConfirmAll(Consumer<List<Path>>)` |
| Properties | `bookmark(String, Path)`, `cancelLabel(String)`, `confirmLabel(String)`, `directoryOnly(boolean)`, `file(String)`, `filter(FileTypeFilter)`, `filter(String, String...)`, `filterExtension(String)`, `folderTree(boolean)`, `mode(FileChooser.Mode)`, `multiSelect(boolean)`, `path(Path)`, `path(String)`, `showHidden(boolean)`, `showPreview(boolean)` |
| Reads | `getCancelLabel()`: `String`, `getConfirmLabel()`: `String`, `getFile()`: `String`, `getFilterExtension()`: `String`, `getFullPath()`: `String`, `getMode()`: `FileChooser.Mode`, `getPath()`: `String`, `isDirectoryOnly()`: `boolean`, `isFolderTree()`: `boolean`, `isShowHidden()`: `boolean`, `isShowPreview()`: `boolean` |
| Actions | `goBack()`, `goForward()`, `goUp()`, `validate()` |

### Menu

`org.atriasoft.ewol.widget.menu.Menu`, final, extends `Widget`

| | |
|---|---|
| Build | `new Menu()`, `Menu.create()` |
| Events | `onClose(Consumer<CloseResult>)` (`Menu.CLOSE`) |
| Properties | `anchorAt(Vector2f)`, `anchorBelow(Widget)`, `disabledItem(String)`, `disabledItem(String, String)`, `item(MenuItem)`, `item(String, Runnable)`, `item(String, String, Runnable)`, `item(String, String, String, Runnable)`, `separator()`, `shortcutItem(String, String, Runnable)` |
| Reads | `getFrameOrigin()`: `Vector2f`, `getFrameSize()`: `Vector2f`, `getHighlightedItem()`: `MenuItem`, `getItems()`: `List<MenuItem>`, `isShowing()`: `boolean` |
| Actions | `close()`, `close(CloseResult)`, `isInsideFrame(Vector2f)`: `boolean`, `show()`: `Menu`, `show(Window)`: `Menu` |

### MenuBar

`org.atriasoft.ewol.widget.menu.MenuBar`, final, extends `LinearLayout`

| | |
|---|---|
| Build | `new MenuBar()`, `MenuBar.create()` |
| Properties | `menu(String, Supplier<Menu>)` |

### MenuItem

`org.atriasoft.ewol.widget.menu.MenuItem`, final, extends `Widget`

| | |
|---|---|
| Build | `new MenuItem()`, `MenuItem.create(String)` |
| Value | `getText()`: `String` |
| Events | `onClick(Runnable)` (`MenuItem.CLICK`) |
| Properties | `icon(String)`, `setHovered(boolean)`, `setReserveIconSpace(boolean)`, `shortcut(String)`, `text(String)` |
| Reads | `getText()`: `String` |
| Actions | `hasIcon()`: `boolean` |

### MenuSeparator

`org.atriasoft.ewol.widget.menu.MenuSeparator`, final, extends `Widget`

| | |
|---|---|
| Build | `new MenuSeparator()`, `MenuSeparator.create()` |

### Popover

`org.atriasoft.ewol.widget.meta.Popover`, final, extends `Widget`

| | |
|---|---|
| Build | `new Popover()`, `Popover.create()`, `Popover.showAt(Vector2f, Vector2f, Widget, PopoverPosition)`, `Popover.showAt(Vector2f, Widget)` |
| Events | `onClose(Consumer<CloseResult>)` (`Popover.CLOSE`) |
| Properties | `anchor(Vector2f)`, `anchor(Vector2f, Vector2f)`, `arrowSize(float)`, `borderColor(Color)`, `borderRadius(BorderRadius)`, `borderWidth(Insets)`, `closeOnAnchorClick(boolean)`, `closeOnHoverLeave(boolean)`, `closeOnOutsideClick(boolean)`, `color(Color)`, `content(Widget)`, `managed(boolean)`, `padding(Insets)`, `position(PopoverPosition)` |
| Reads | `getContent()`: `Widget`, `isClosedByKey()`: `boolean`, `isManaged()`: `boolean`, `isShowing()`: `boolean` |
| Actions | `clearContent()`, `close()`, `close(CloseResult)`, `closesOnAnchorPress(Vector2f)`: `boolean`, `show()`: `Popover`, `show(Window)`: `Popover` |

### PopoverTrigger

`org.atriasoft.ewol.widget.meta.PopoverTrigger`, final, extends `SingleContainer`

| | |
|---|---|
| Build | `new PopoverTrigger()`, `new PopoverTrigger(Widget)`, `PopoverTrigger.create()`, `PopoverTrigger.create(Widget)` |
| Properties | `followMouse(boolean)`, `hoverDelay(float)`, `popoverBorderColor(Color)`, `popoverColor(Color)`, `popoverContent(Supplier<Widget>)`, `position(PopoverPosition)`, `setHoverDelaySeconds(float)`, `setPreferredPosition(PopoverPosition)` |
| Reads | `getHoverDelaySeconds()`: `float`, `getPreferredPosition()`: `PopoverPosition` |

### Toast

`org.atriasoft.ewol.widget.notification.Toast`, final

| | |
|---|---|
| Build | `new Toast(ToastType, String, String, ToastConfig)`, `Toast.create(ToastType, String, String)`, `Toast.error(String, String)`, `Toast.info(String, String)`, `Toast.warning(String, String)` |
| Events | `onClose(Consumer<CloseResult>)` |
| Properties | `overridePosition(Alignment)`, `overrideTimeout(float)`, `overrideWidth(float)` |
| Reads | `getDescription()`: `String`, `getOverridePosition()`: `Alignment`, `getOverrideTimeout()`: `Float`, `getOverrideWidth()`: `Float`, `getTitle()`: `String`, `getType()`: `ToastType`, `isShowing()`: `boolean` |
| Actions | `close()`, `close(CloseResult)`, `show()`: `Toast`, `show(Window)`: `Toast` |

### FileUpload

`org.atriasoft.ewol.widget.FileUpload`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new FileUpload()`, `FileUpload.create()` |
| Events | `onFileRemoved(Consumer<Path>)` (`FileUpload.FILE_REMOVED`), `onFilesAdded(Consumer<List<Path>>)` (`FileUpload.FILES_ADDED`), `onRejected(Consumer<List<FileUpload.Rejection>>)` (`FileUpload.REJECTED`) |
| Properties | `accept(String...)`, `files(Collection<Path>)`, `maxFiles(int)`, `maxSize(long)`, `multiple(boolean)`, `setAccept(List<String>)`, `setProgress(Path, float)` |
| Reads | `getAccept()`: `List<String>`, `getFiles()`: `List<Path>`, `getMaxFiles()`: `int`, `getMaxSize()`: `long`, `getRejections()`: `List<FileUpload.Rejection>`, `isMultiple()`: `boolean` |
| Actions | `browse()`, `clear()`, `getProgress(Path)`: `float`, `removeFile(Path)`: `boolean` |

### FloatingPanel

`org.atriasoft.ewol.widget.FloatingPanel`, final, extends `AbstractBox`

| | |
|---|---|
| Build | `new FloatingPanel()`, `FloatingPanel.create()`, `FloatingPanel.create(String)` |
| Events | `onClose(Runnable)` (`FloatingPanel.CLOSE`), `onMaximise(Consumer<Boolean>)` (`FloatingPanel.MAXIMISE`), `onMinimise(Consumer<Boolean>)` (`FloatingPanel.MINIMISE`), `onMove(Consumer<FloatingPanel.Bounds>)` (`FloatingPanel.MOVE`), `onResize(Consumer<FloatingPanel.Bounds>)` (`FloatingPanel.RESIZE`) |
| Properties | `bounds(float, float, float, float)`, `closable(boolean)`, `content(Widget)`, `maximisable(boolean)`, `maximised(boolean)`, `minimisable(boolean)`, `minimised(boolean)`, `resizable(boolean)`, `setBounds(FloatingPanel.Bounds)`, `title(String)` |
| Reads | `getBounds()`: `FloatingPanel.Bounds`, `getContent()`: `Widget`, `getTitle()`: `String`, `isClosable()`: `boolean`, `isFront()`: `boolean`, `isMaximisable()`: `boolean`, `isMaximised()`: `boolean`, `isMinimisable()`: `boolean`, `isMinimised()`: `boolean`, `isResizable()`: `boolean`, `isShowing()`: `boolean` |
| Actions | `close()`, `show()`, `show(Window)`, `toFront()` |

## Icons of the theme

`Icon.create(name)`, `Button.icon(name, action)`, `Menu.item(text, icon, ...)`, `Section.icon(name)`:

`account`, `add`, `alert`, `alert-circle`, `arrow-back`, `arrow-drop-down`, `arrow-drop-up`, `arrow-forward`, `arrow-upward`, `bookmark`, `calendar`, `cancel`, `check`, `chevron-double-down`, `chevron-double-left`, `chevron-double-right`, `chevron-double-up`, `chevron-down`, `chevron-left`, `chevron-right`, `chevron-up`, `close`, `cloud`, `colorize`, `computer`, `delete`, `desktop`, `documents`, `download`, `drive`, `edit`, `eye`, `eye-off`, `file`, `file-archive`, `file-audio`, `file-code`, `file-document`, `file-image`, `file-open`, `file-text`, `file-video`, `folder`, `folder-new`, `folder-open`, `history`, `home`, `information`, `lock`, `menu`, `minus`, `music`, `open-in-app`, `pencil`, `pictures`, `plus`, `save`, `search`, `search-off`, `settings`, `upload`, `videos`, `view-sidebar`, `volume`, `window-maximize`, `window-restore`
