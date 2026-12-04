# Events migration report

- roots: test
- options: dry-run=false
- files scanned: 3 (excluded: 0), files changed: 2
- javac errors while attributing (type resolution may be degraded around them): 0
- edit conflicts dropped: 0
- REWRITTEN sites: 132; UNDECIDED sites (code left as it is): 37; NOTE sites (to check by hand): 37

## Counts per rule

| rule | count |
|---|---|
| import.added | 1 |
| label.escape | 1 |
| label.markup | 6 |
| menuitem.enabled->disabled | 5 |
| menuitem.isItemEnabled->isDisabled | 3 |
| numberfield.getValueAsDouble | 1 |
| numberfield.getter-round | 3 |
| numberfield.scale | 12 |
| rename.onActivate->onCheckedChange | 3 |
| rename.onCancel->cancelAction | 1 |
| rename.onColorChanged->onChange | 3 |
| rename.onDeactivate->onCheckedChange | 1 |
| rename.onDoubleValueChange->onChange | 1 |
| rename.onDown->onPress | 1 |
| rename.onEnter->onSubmit | 1 |
| rename.onModify->onChange | 1 |
| rename.onPressed->onClick | 1 |
| rename.onSelect->onClick | 1 |
| rename.onSelectionChanged(bi)->onChange | 1 |
| rename.onSelectionChanged(bi)->onIndexChange | 5 |
| rename.onSelectionChanged->onIndexChange | 4 |
| rename.onSplitChange->onChange | 2 |
| rename.onUp->onRelease | 1 |
| rename.onValueChange->onChange | 12 |
| signal.Button.signalClick->onClick | 13 |
| signal.Button.signalDown->onPress | 1 |
| signal.Button.signalEnter->onHoverEnter | 1 |
| signal.Button.signalLeave->onHoverLeave | 1 |
| signal.Button.signalUp->onRelease | 1 |
| signal.CheckBox.signalValue->onChange | 2 |
| signal.ColorPicker.signalColorChanged->onChange | 1 |
| signal.FileChooser.signalCancel->onCancel | 2 |
| signal.FileChooser.signalValidate->onValidate | 5 |
| signal.FileChooser.signalValidatePaths->onValidateAll | 1 |
| signal.Label.signalPressed->onClick | 1 |
| signal.NumberField.signalValue->onChange | 1 |
| signal.NumberField.signalValueDouble->onChange | 1 |
| signal.RadioGroup.signalSelectionChanged->onIndexChange | 1 |
| signal.Section.signalActivate->onCheckedChange | 2 |
| signal.Section.signalDeactivate->onCheckedChange | 1 |
| signal.Select.signalSelectionChanged->onIndexChange | 5 |
| signal.SelectPopup.signalClosed->onClose | 1 |
| signal.SelectPopup.signalSelectionChanged->onChoose | 1 |
| signal.Slider.signalValue->onChange | 5 |
| signal.SplitPane.signalSplitChanged->onChange | 1 |
| signal.TextField.signalEnter->onSubmit | 1 |
| signal.TextField.signalModify->onChange | 1 |
| signal.emit->emit(CONSTANT) | 3 |
| signal.theme->onChange | 1 |
| slider.getter-cast | 8 |

## UNDECIDED: most common reasons

| count | reason |
|---|---|
| 3 | CheckBox text holds markup, which has no markup path (...) |
| 3 | Slider markers are List<Double> now |
| 2 | Button text holds markup, which has no markup path (...) |
| 2 | NumberField decimals is not a literal: the long arguments were scaled by 10^decimals, the double API takes the number shown |
| 2 | onSelectionChanged(...) has no equivalent (...) |
| 2 | the Connection of connect is kept (...) |
| 1 | CheckBox.signalClick removed: CheckBox / CheckMark / RadioMark / RadioButton emit only CHANGE (...), the user toggles only) |
| 1 | CheckBox.signalDown removed: CheckBox / CheckMark / RadioMark / RadioButton emit only CHANGE (...), the user toggles only) |
| 1 | NumberField with decimals(...): the argument 'count' was scaled by 10^2 (...), the double API takes the number shown |
| 1 | NumberField.getValue(...) is a double now (...) and feeds a float with decimals(...) |
| 1 | NumberField.getValue(...) is a double now (...) and feeds a long (...) |
| 1 | NumberField.getValue(...) is a double now (...) and feeds a long with decimals(...) |
| 1 | ProgressBar.signalValue removed: ProgressBar emits nothing (...) |
| 1 | RadioButton text holds markup, which has no markup path (...) |
| 1 | TextField.signalClick removed: TextField has no click event any more (...) |
| 1 | ThemeManager.signalThemeChanged.connectAutoRemoveObject with a listener that does not take the owner |
| 1 | Widget.keepConnection is removed (...) |
| 1 | Widget.shortCutAdd is removed |
| 1 | Widget.shortCutClean is removed |
| 1 | Widget.signalShortcut removed: use the public Widget.shortcut(...) |
| 1 | connectWeak on the ewol signal Button.signalClick has no equivalent (...) |
| 1 | disconnect on the ewol signal Button.signalClick: there is no Connection any more |
| 1 | emit on the ewol signal Button.signalClick: the esignal fields are gone and emit is protected (...) |
| 1 | emit on the ewol signal Slider.signalValue: the esignal fields are gone and emit is protected (...) |
| 1 | ewol signal field Button.signalClick used as a value (...)) |
| 1 | new Label(...) with a class body |
| 1 | several decimals(...) values on the same NumberField |
| 1 | the listener is neither a lambda nor a method reference (...) |
| 1 | the listener uses its self parameter and the owner is not 'this' or a simple name (...) |

## NOTE: most common

| count | reason |
|---|---|
| 4 | raw TreeView: it is TreeView<T> now (...) |
| 3 | NumberField.CHANGE carries a Double: the number shown (...), not the scaled long of onValueChange |
| 3 | NumberField.setValue does not emit any more (...), and this class listens to NumberField (...) |
| 3 | Select.setSelectedIndex does not emit any more (...), and this class listens to Select (...) |
| 3 | Slider.setValue does not emit any more (...), and this class listens to Slider (...) |
| 3 | a Label subclass gives a computed text: it is plain text now |
| 2 | CheckBox.setChecked does not emit any more (...), and this class listens to CheckBox (...) |
| 2 | NumberField.getValue(...) was the long scaled by 10^decimals, it is the number shown now (...) |
| 1 | CheckBox.checked does not emit any more (...), and this class listens to CheckBox (...) |
| 1 | CheckBox.toggle does not emit any more (...), and this class listens to CheckBox (...) |
| 1 | ColorPicker.setValue does not emit any more (...), and this class listens to ColorPicker (...) |
| 1 | Icon.setSecondaryTint(...) throws now |
| 1 | Label.escape is TextBase.escapeMarkup now, and Label.setText is plain text: an escaped text given to setText / create would show its entities |
| 1 | Label.setText(...) throws now |
| 1 | NumberField.CHANGE carries a Double: the number shown (...), not the scaled long of the old signalValue |
| 1 | Section.setChecked does not emit any more (...), and this class listens to Section (...) |
| 1 | Select.addItem does not emit any more (...), and this class listens to Select (...) |
| 1 | Select.setItems does not emit any more (...), and this class listens to Select (...) |
| 1 | Select.setSelectedValue does not emit any more (...), and this class listens to Select (...) |
| 1 | Slider.value does not emit any more (...), and this class listens to Slider (...) |
| 1 | SplitPane.setSplitPosition does not emit any more (...), and this class listens to SplitPane (...) |
| 1 | markup text passed to helper(...): Label.setText shows it as plain text now |

## UNDECIDED sites

| site | old code | reason | suggestion |
|---|---|---|---|
| test/t/Events1.java:80 | `button.signalClick.connectAuto(this.field, (final Button self) -> self.label("x"))` | the listener uses its self parameter and the owner is not 'this' or a simple name (this.field) | replace the uses of 'self' by hand |
| test/t/Events1.java:154 | `shortCutAdd("ctrl+s", "save")` | Widget.shortCutAdd is removed | use the public Widget.shortcut(String keys, Runnable action) (fluent, throws for bad keys or a null action) |
| test/t/Events1.java:155 | `shortCutClean()` | Widget.shortCutClean is removed | use the public Widget.shortcut(String keys, Runnable action) (fluent, throws for bad keys or a null action) |
| test/t/Events1.java:156 | `keepConnection(c)` | Widget.keepConnection is removed (the listeners of onXxx live as long as the widget) | drop it; widget.subscribe(Cls.EVENT, listener) returns a Subscription (unsubscribe()) when the listener must go away |
| test/t/Events1.java:179 | `button.signalClick.connect(this, (final Events1 self) -> self.amount = 1.0f)` | the Connection of connect is kept (variable, field, return value) | use widget.subscribe(Button.CLICK, listener): it returns a Subscription with unsubscribe() |
| test/t/Events1.java:180 | `button.signalDown.connect(this, (final Events1 self) -> self.amount = 1.0f)` | the Connection of connect is kept (variable, field, return value) | use widget.subscribe(Button.PRESS, listener): it returns a Subscription with unsubscribe() |
| test/t/Events1.java:181 | `button.signalClick.emit()` | emit on the ewol signal Button.signalClick: the esignal fields are gone and emit is protected (only the user's input emits, setters never do) | in a test, TestEvents.emit(widget, Button.CLICK) or UserInput.click(widget); in the application, call the listener's work directly |
| test/t/Events1.java:182 | `button.signalClick.disconnect(this.kept)` | disconnect on the ewol signal Button.signalClick: there is no Connection any more | keep the Subscription returned by widget.subscribe(Button.CLICK, listener) and call unsubscribe() |
| test/t/Events1.java:183 | `button.signalClick.connectWeak(() -> this.amount = 1.0f)` | connectWeak on the ewol signal Button.signalClick has no equivalent (the listeners of onXxx are strong and live as long as the widget) | widget.onClick(listener), or widget.subscribe(Button.CLICK, listener) for a Subscription |
| test/t/Events1.java:184 | `slider.signalValue.emit(1.0f)` | emit on the ewol signal Slider.signalValue: the esignal fields are gone and emit is protected (only the user's input emits, setters never do) | in a test, TestEvents.emit(widget, Slider.CHANGE, value) or UserInput.click(widget); in the application, call the listener's work directly |
| test/t/Events1.java:185 | `slider.signalValue.connectAutoRemoveObject(this, keptListener)` | the listener is neither a lambda nor a method reference (keptListener) | adapt it by hand: its value type changes |
| test/t/Events1.java:186 | `button.signalClick` | ewol signal field Button.signalClick used as a value (the esignal fields are gone: onClick(listener)) | port by hand |
| test/t/Events1.java:188 | `check.signalClick.connectAutoRemoveObject(this, () -> this.amount = 1.0f)` | CheckBox.signalClick removed: CheckBox / CheckMark / RadioMark / RadioButton emit only CHANGE (onChange(Consumer<Boolean>), the user toggles only) | port by hand |
| test/t/Events1.java:189 | `check.signalDown.connectAutoRemoveObject(this, () -> this.amount = 1.0f)` | CheckBox.signalDown removed: CheckBox / CheckMark / RadioMark / RadioButton emit only CHANGE (onChange(Consumer<Boolean>), the user toggles only) | port by hand |
| test/t/Events1.java:191 | `progress.signalValue.connectAutoRemoveObject(this, (final Float v) -> this.amount = v)` | ProgressBar.signalValue removed: ProgressBar emits nothing (it only shows a value) | port by hand |
| test/t/Events1.java:193 | `text.signalClick.connectAutoRemoveObject(this, () -> this.amount = 1.0f)` | TextField.signalClick removed: TextField has no click event any more (onFocus / onChange / onSubmit) | port by hand |
| test/t/Events1.java:194 | `text.signalShortcut.connectAuto(this, (final Events1 self, final String message) -> self.amount = 1.0f)` | Widget.signalShortcut removed: use the public Widget.shortcut(String keys, Runnable action) | port by hand |
| test/t/Events1.java:195 | `ThemeManager.signalThemeChanged.connectAutoRemoveObject(this, (final org.atriasoft.ewol.theme.Theme theme) -> this.amount = 1.0f)` | ThemeManager.signalThemeChanged.connectAutoRemoveObject with a listener that does not take the owner | ThemeManager.onChange(owner, (owner, theme) -> ...) |
| test/t/Events2.java:104 | `pick().onSelectionChanged((final Integer index, final String value) -> this.amount = index + value.length())` | onSelectionChanged(BiConsumer<Integer, String>) has no equivalent (the listener uses both and the receiver is not a simple name) | onChange(Consumer<String>) gives the item, onIndexChange(IntConsumer) the index; read the other with getSelectedIndex() / getSelectedValue() |
| test/t/Events2.java:105 | `sel.onSelectionChanged(this::pickedBoth)` | onSelectionChanged(BiConsumer<Integer, String>) has no equivalent (the listener is not a two-parameter lambda) | onChange(Consumer<String>) gives the item, onIndexChange(IntConsumer) the index; read the other with getSelectedIndex() / getSelectedValue() |
| test/t/Events2.java:145 | `NumberField.create().decimals(2).value(count)` | NumberField with decimals(2): the argument 'count' was scaled by 10^2 (old long API), the double API takes the number shown | divide it by 10^2 by hand |
| test/t/Events2.java:146 | `NumberField.create().range(0, 100).value(30)` | NumberField decimals is not a literal: the long arguments were scaled by 10^decimals, the double API takes the number shown | divide the arguments by Math.pow(10, decimals) by hand |
| test/t/Events2.java:146 | `NumberField.create().range(0, 100)` | NumberField decimals is not a literal: the long arguments were scaled by 10^decimals, the double API takes the number shown | divide the arguments by Math.pow(10, decimals) by hand |
| test/t/Events2.java:150 | `g.value(10)` | several decimals(...) values on the same NumberField | divide the arguments by 10^decimals by hand |
| test/t/Events2.java:156 | `a.getValue()` | NumberField.getValue() is a double now (the number shown) and feeds a long with decimals(2) | use the double, or round it by hand knowing the old value was scaled by 10^decimals |
| test/t/Events2.java:159 | `unknownField().getValue()` | NumberField.getValue() is a double now (the number shown) and feeds a long (decimals unknown) | use the double, or round it by hand knowing the old value was scaled by 10^decimals |
| test/t/Events2.java:160 | `a.getValue()` | NumberField.getValue() is a double now (the number shown) and feeds a float with decimals(2) | use the double, or round it by hand knowing the old value was scaled by 10^decimals |
| test/t/Events2.java:180 | `s.markers(List.of(0.1f, 0.5f))` | Slider markers are List<Double> now | convert the List<Float> to List<Double> (or use markers(double...)) |
| test/t/Events2.java:182 | `s.setMarkers(new java.util.ArrayList<Float>())` | Slider markers are List<Double> now | convert the List<Float> to List<Double> (or use markers(double...)) |
| test/t/Events2.java:183 | `s.getMarkers()` | Slider markers are List<Double> now | convert the List<Float> to List<Double> (or use markers(double...)) |
| test/t/Events2.java:205 | `new Label("<center>x</center>") { @Override public void onRegenerateDisplay() { super.onRegenerateDisplay(); } }` | new Label(markup) with a class body | call setMarkup in the constructor by hand |
| test/t/Events2.java:211 | `Button.create("<b>no</b>")` | Button text holds markup, which has no markup path (plain text now) | use a plain text, or build the widget with a Label as content |
| test/t/Events2.java:212 | `button.label("<u>no</u>")` | Button text holds markup, which has no markup path (plain text now) | use a plain text, or build the widget with a Label as content |
| test/t/Events2.java:213 | `CheckBox.create("<i>no</i>")` | CheckBox text holds markup, which has no markup path (plain text now) | use a plain text, or build the widget with a Label as content |
| test/t/Events2.java:214 | `new CheckBox("<b>no</b>")` | CheckBox text holds markup, which has no markup path (plain text now) | use a plain text, or build the widget with a Label as content |
| test/t/Events2.java:215 | `box2.setText("<b>no</b>")` | CheckBox text holds markup, which has no markup path (plain text now) | use a plain text, or build the widget with a Label as content |
| test/t/Events2.java:216 | `new RadioButton("<b>no</b>")` | RadioButton text holds markup, which has no markup path (plain text now) | use a plain text, or build the widget with a Label as content |

## NOTE sites

| site | old code | note | suggestion |
|---|---|---|---|
| test/t/Events1.java:117 | `number.signalValue.connectAutoRemoveObject(this, (final Long v) -> this.amount = v)` | NumberField.CHANGE carries a Double: the number shown (decimals applied), not the scaled long of the old signalValue | check what the listener does with the value |
| test/t/Events2.java:34 | `TreeView` | raw TreeView: it is TreeView<T> now (a raw type breaks the typed lambda listeners) | declare TreeView<T> (T = the payload of the nodes), TreeView.<T>create() or new TreeView<>() |
| test/t/Events2.java:80 | `n.onValueChange(v -> this.amount = v)` | NumberField.CHANGE carries a Double: the number shown (decimals applied), not the scaled long of onValueChange | check what the listener does with the value |
| test/t/Events2.java:82 | `n.onValueChange((final Long v) -> this.count = v)` | NumberField.CHANGE carries a Double: the number shown (decimals applied), not the scaled long of onValueChange | check what the listener does with the value |
| test/t/Events2.java:131 | `Label.escape("a<b")` | Label.escape is TextBase.escapeMarkup now, and Label.setText is plain text: an escaped text given to setText / create would show its entities | drop the escape when the text goes to setText / create, keep it for setMarkup or a markup built by hand |
| test/t/Events2.java:148 | `this.field.setValue(1500)` | NumberField.setValue does not emit any more (setters never emit), and this class listens to NumberField (line 244) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:157 | `a.getValue()` | NumberField.getValue() was the long scaled by 10^decimals, it is the number shown now (this field has decimals) | check the arithmetic around it (a division or a multiplication by 10^decimals goes away) |
| test/t/Events2.java:158 | `a.getValue()` | NumberField.getValue() was the long scaled by 10^decimals, it is the number shown now (this field has decimals) | check the arithmetic around it (a division or a multiplication by 10^decimals goes away) |
| test/t/Events2.java:218 | `icon.setSecondaryTint(null)` | Icon.setSecondaryTint(null) throws now | use Color.NONE for no tint |
| test/t/Events2.java:219 | `a.setText(null)` | Label.setText(null) throws now | give a value (setText: an empty text) |
| test/t/Events2.java:226 | `local.setValue(2.0f)` | Slider.setValue does not emit any more (setters never emit), and this class listens to Slider (line 225) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:227 | `this.slider.setValue(3.0f)` | Slider.setValue does not emit any more (setters never emit), and this class listens to Slider (line 228) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:229 | `this.slider.setValue(4.0f)` | Slider.setValue does not emit any more (setters never emit), and this class listens to Slider (line 228) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:230 | `this.slider.value(5.0f)` | Slider.value does not emit any more (setters never emit), and this class listens to Slider (line 228) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:231 | `this.select.setSelectedIndex(1)` | Select.setSelectedIndex does not emit any more (setters never emit), and this class listens to Select (line 103) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:232 | `this.select.setItems(List.of("x"))` | Select.setItems does not emit any more (setters never emit), and this class listens to Select (line 103) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:234 | `this.select.setSelectedIndex(2)` | Select.setSelectedIndex does not emit any more (setters never emit), and this class listens to Select (line 103) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:235 | `this.select.setSelectedValue("x")` | Select.setSelectedValue does not emit any more (setters never emit), and this class listens to Select (line 103) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:236 | `this.select.addItem("y")` | Select.addItem does not emit any more (setters never emit), and this class listens to Select (line 103) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:237 | `sel.setSelectedIndex(0)` | Select.setSelectedIndex does not emit any more (setters never emit), and this class listens to Select (line 104) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:238 | `this.check.setChecked(true)` | CheckBox.setChecked does not emit any more (setters never emit), and this class listens to CheckBox (line 240) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:239 | `this.check.toggle()` | CheckBox.toggle does not emit any more (setters never emit), and this class listens to CheckBox (line 240) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:241 | `this.check.setChecked(false)` | CheckBox.setChecked does not emit any more (setters never emit), and this class listens to CheckBox (line 240) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:242 | `this.check.checked(true)` | CheckBox.checked does not emit any more (setters never emit), and this class listens to CheckBox (line 240) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:243 | `this.field.setValue(1)` | NumberField.setValue does not emit any more (setters never emit), and this class listens to NumberField (line 244) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:244 | `this.field.onValueChange(v -> this.amount = v)` | NumberField.CHANGE carries a Double: the number shown (decimals applied), not the scaled long of onValueChange | check what the listener does with the value |
| test/t/Events2.java:245 | `this.field.setValue(2)` | NumberField.setValue does not emit any more (setters never emit), and this class listens to NumberField (line 244) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:248 | `split.setSplitPosition(0.5f)` | SplitPane.setSplitPosition does not emit any more (setters never emit), and this class listens to SplitPane (line 247) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:251 | `picker.setValue(Color.RED)` | ColorPicker.setValue does not emit any more (setters never emit), and this class listens to ColorPicker (line 250) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:254 | `section.setChecked(true)` | Section.setChecked does not emit any more (setters never emit), and this class listens to Section (line 253) | if the app relied on the echo, do the listener's work after the setter |
| test/t/Events2.java:262 | `TreeView` | raw TreeView: it is TreeView<T> now (a raw type breaks the typed lambda listeners) | declare TreeView<T> (T = the payload of the nodes), TreeView.<T>create() or new TreeView<>() |
| test/t/Events2.java:264 | `TreeView` | raw TreeView: it is TreeView<T> now (a raw type breaks the typed lambda listeners) | declare TreeView<T> (T = the payload of the nodes), TreeView.<T>create() or new TreeView<>() |
| test/t/Events2.java:265 | `TreeView` | raw TreeView: it is TreeView<T> now (a raw type breaks the typed lambda listeners) | declare TreeView<T> (T = the payload of the nodes), TreeView.<T>create() or new TreeView<>() |
| test/t/Events3.java:16 | `helper("<b>x</b>")` | markup text passed to helper(...): Label.setText shows it as plain text now | use markup(...) / setMarkup(...) where it reaches a Label |
| test/t/Events3.java:25 | `super(compute())` | a Label subclass gives a computed text: it is plain text now | setMarkup(...) if it is markup |
| test/t/Events3.java:29 | `setText(compute())` | a Label subclass gives a computed text: it is plain text now | setMarkup(...) if it is markup |
| test/t/Events3.java:30 | `this.text(compute())` | a Label subclass gives a computed text: it is plain text now | setMarkup(...) if it is markup |

## REWRITTEN sites

| site | rule | old code | new code |
|---|---|---|---|
| test/t/Events1.java:69 | signal.Button.signalClick->onClick | `signalClick.connectAuto(this, Events1::onClicked)` | `onClick(() -> Events1.onClicked(this))` |
| test/t/Events1.java:70 | signal.Button.signalClick->onClick | `signalClick.connectAuto(this, Events1::instanceClicked)` | `onClick(this::instanceClicked)` |
| test/t/Events1.java:71 | signal.Button.signalClick->onClick | `signalClick.connectAutoRemoveObject(this, this::instanceClicked)` | `onClick(this::instanceClicked)` |
| test/t/Events1.java:72 | signal.Button.signalClick->onClick | `signalClick.connect(this::instanceClicked)` | `onClick(this::instanceClicked)` |
| test/t/Events1.java:74 | signal.Button.signalClick->onClick | `signalClick.connectAuto(this, (final Events1 self) -> { self.amount = 3.0f; self.instanceClicked(); })` | `onClick(() -> { this.amount = 3.0f; this.instanceClicked(); })` |
| test/t/Events1.java:78 | signal.Button.signalClick->onClick | `signalClick.connectAuto(this, (final Events1 self) -> self.instanceClicked())` | `onClick(() -> this.instanceClicked())` |
| test/t/Events1.java:79 | signal.Button.signalClick->onClick | `signalClick.connectAuto(other, (final Events1 self) -> self.instanceClicked())` | `onClick(() -> other.instanceClicked())` |
| test/t/Events1.java:81 | signal.Button.signalClick->onClick | `signalClick.connectAutoRemoveObject(this, () -> this.amount = 4.0f)` | `onClick(() -> this.amount = 4.0f)` |
| test/t/Events1.java:82 | signal.Button.signalClick->onClick | `signalClick.connect(() -> this.amount = 5.0f)` | `onClick(() -> this.amount = 5.0f)` |
| test/t/Events1.java:83 | signal.Button.signalDown->onPress | `signalDown.connectAuto(this, (final Events1 self) -> self.amount = 6.0f)` | `onPress(() -> this.amount = 6.0f)` |
| test/t/Events1.java:84 | signal.Button.signalUp->onRelease | `signalUp.connectAuto(this, Events1::onClicked)` | `onRelease(() -> Events1.onClicked(this))` |
| test/t/Events1.java:85 | signal.Button.signalEnter->onHoverEnter | `signalEnter.connectAutoRemoveObject(this, () -> this.amount = 7.0f)` | `onHoverEnter(() -> this.amount = 7.0f)` |
| test/t/Events1.java:86 | signal.Button.signalLeave->onHoverLeave | `signalLeave.connectAutoRemoveObject(this, () -> this.amount = 8.0f)` | `onHoverLeave(() -> this.amount = 8.0f)` |
| test/t/Events1.java:88 | signal.Button.signalClick->onClick | `signalClick.connectAuto(this.field, (final Button self) -> this.amount = 9.0f)` | `onClick(() -> this.amount = 9.0f)` |
| test/t/Events1.java:90 | signal.Button.signalClick->onClick | `signalClick.connectAuto(this, Events1::onClicked)` | `onClick(() -> Events1.onClicked(this))` |
| test/t/Events1.java:92 | signal.Button.signalClick->onClick | `signalClick.connect(this, (final Events1 self) -> self.amount = 10.0f)` | `onClick(() -> this.amount = 10.0f)` |
| test/t/Events1.java:97 | signal.Slider.signalValue->onChange | `signalValue.connectAuto(this, Events1::onAmount)` | `onChange(value -> Events1.onAmount(this, value.floatValue()))` |
| test/t/Events1.java:98 | signal.Slider.signalValue->onChange | `signalValue.connectAuto(this, Events1::instanceAmount)` | `onChange(value -> this.instanceAmount(value.floatValue()))` |
| test/t/Events1.java:99 | signal.Slider.signalValue->onChange | `signalValue.connectAutoRemoveObject(this, (final Float v) -> { this.amount = v; })` | `onChange((final Double v) -> { this.amount = v.floatValue(); })` |
| test/t/Events1.java:102 | signal.Slider.signalValue->onChange | `signalValue.connectAutoRemoveObject(this, v -> this.amount = v)` | `onChange(v -> this.amount = v.floatValue())` |
| test/t/Events1.java:103 | signal.Slider.signalValue->onChange | `signalValue.connect(this::instanceAmount)` | `onChange(value -> this.instanceAmount(value.floatValue()))` |
| test/t/Events1.java:105 | signal.Select.signalSelectionChanged->onIndexChange | `signalSelectionChanged.connectAuto(this, Events1::onIndex)` | `onIndexChange(index -> Events1.onIndex(this, index))` |
| test/t/Events1.java:106 | signal.Select.signalSelectionChanged->onIndexChange | `signalSelectionChanged.connectAutoRemoveObject(this, (final Integer index) -> this.amount = index)` | `onIndexChange((final int index) -> this.amount = index)` |
| test/t/Events1.java:107 | signal.Select.signalSelectionChanged->onIndexChange | `signalSelectionChanged.connectAutoRemoveObject(this, index -> this.amount = index)` | `onIndexChange(index -> this.amount = index)` |
| test/t/Events1.java:108 | signal.Select.signalSelectionChanged->onIndexChange | `signalSelectionChanged.connectAuto(this, (final Events1 self, final Integer index) -> self.amount = index)` | `onIndexChange((final int index) -> this.amount = index)` |
| test/t/Events1.java:109 | signal.Select.signalSelectionChanged->onIndexChange | `signalSelectionChanged.connectAutoRemoveObject(this, (final Integer index) -> { if (index != null && index >= 0) { this.amount = index; } })` | `onIndexChange((final int index) -> { if (index >= 0) { this.amount = index; } })` |
| test/t/Events1.java:115 | signal.RadioGroup.signalSelectionChanged->onIndexChange | `signalSelectionChanged.connectAuto(this, Events1::onIndex)` | `onIndexChange(index -> Events1.onIndex(this, index))` |
| test/t/Events1.java:117 | signal.NumberField.signalValue->onChange | `signalValue.connectAutoRemoveObject(this, (final Long v) -> this.amount = v)` | `onChange((final Double v) -> this.amount = v.floatValue())` |
| test/t/Events1.java:118 | signal.NumberField.signalValueDouble->onChange | `signalValueDouble.connectAutoRemoveObject(this, (final Double v) -> this.amount = v.floatValue())` | `onChange((final Double v) -> this.amount = v.floatValue())` |
| test/t/Events1.java:120 | signal.FileChooser.signalValidate->onValidate | `signalValidate.connectAuto(this, Events1::onPath)` | `onValidate(path -> Events1.onPath(this, path.toString()))` |
| test/t/Events1.java:121 | signal.FileChooser.signalValidate->onValidate | `signalValidate.connectAuto(this, Events1::instanceText)` | `onValidate(path -> this.instanceText(path.toString()))` |
| test/t/Events1.java:122 | signal.FileChooser.signalValidate->onValidate | `signalValidate.connectAutoRemoveObject(this, (final String filePath) -> this.amount = filePath.length())` | `onValidate((final Path chosenPath) -> { final String filePath = chosenPath.toString(); this.amount = filePath.length(); })` |
| test/t/Events1.java:123 | signal.FileChooser.signalValidate->onValidate | `signalValidate.connectAutoRemoveObject(this, (final String ignored) -> this.amount = 1.0f)` | `onValidate((final Path ignored) -> this.amount = 1.0f)` |
| test/t/Events1.java:124 | signal.FileChooser.signalValidatePaths->onValidateAll | `signalValidatePaths.connectAutoRemoveObject(this, (final java.util.List<Path> paths) -> this.amount = paths.size())` | `onValidateAll((final java.util.List<Path> paths) -> this.amount = paths.size())` |
| test/t/Events1.java:125 | signal.FileChooser.signalCancel->onCancel | `signalCancel.connectAuto(this, Events1::onClicked)` | `onCancel(() -> Events1.onClicked(this))` |
| test/t/Events1.java:127 | signal.CheckBox.signalValue->onChange | `signalValue.connectAuto(this, Events1::onChecked)` | `onChange(checked -> Events1.onChecked(this, checked))` |
| test/t/Events1.java:128 | signal.CheckBox.signalValue->onChange | `signalValue.connectAutoRemoveObject(this, (final Boolean on) -> this.amount = on ? 1.0f : 0.0f)` | `onChange((final Boolean on) -> this.amount = on ? 1.0f : 0.0f)` |
| test/t/Events1.java:130 | signal.TextField.signalModify->onChange | `signalModify.connectAutoRemoveObject(this, (final String s) -> this.amount = s.length())` | `onChange((final String s) -> this.amount = s.length())` |
| test/t/Events1.java:131 | signal.TextField.signalEnter->onSubmit | `signalEnter.connectAuto(this, (final Events1 self, final String typed) -> self.instanceText(typed))` | `onSubmit((final String typed) -> this.instanceText(typed))` |
| test/t/Events1.java:133 | signal.ColorPicker.signalColorChanged->onChange | `signalColorChanged.connectAutoRemoveObject(this, (final Color c) -> this.amount = c.r())` | `onChange((final Color c) -> this.amount = c.r())` |
| test/t/Events1.java:135 | signal.SplitPane.signalSplitChanged->onChange | `signalSplitChanged.connectAutoRemoveObject(this, (final Float f) -> this.amount = f)` | `onChange((final Float f) -> this.amount = f)` |
| test/t/Events1.java:137 | signal.SelectPopup.signalSelectionChanged->onChoose | `signalSelectionChanged.connectAutoRemoveObject(this, (final Integer i) -> this.amount = i)` | `onChoose((final int i) -> this.amount = i)` |
| test/t/Events1.java:138 | signal.SelectPopup.signalClosed->onClose | `signalClosed.connectAutoRemoveObject(this, () -> this.amount = 0.0f)` | `onClose(() -> this.amount = 0.0f)` |
| test/t/Events1.java:140 | signal.Label.signalPressed->onClick | `signalPressed.connectAuto(this, Events1::onClicked)` | `onClick(() -> Events1.onClicked(this))` |
| test/t/Events1.java:142 | signal.Section.signalActivate->onCheckedChange | `signalActivate.connectAutoRemoveObject(this, () -> this.amount = 1.0f)` | `onCheckedChange(checked -> { if (checked) { this.amount = 1.0f; } })` |
| test/t/Events1.java:143 | signal.Section.signalDeactivate->onCheckedChange | `signalDeactivate.connectAutoRemoveObject(this, () -> { this.amount = 0.0f; instanceClicked(); })` | `onCheckedChange(checked -> { if (checked) { return; } this.amount = 0.0f; instanceClicked(); })` |
| test/t/Events1.java:147 | signal.Section.signalActivate->onCheckedChange | `signalActivate.connectAuto(this, Events1::onClicked)` | `onCheckedChange(checked -> { if (checked) { Events1.onClicked(this); } })` |
| test/t/Events1.java:148 | signal.theme->onChange | `signalThemeChanged.connectAuto` | `onChange` |
| test/t/Events1.java:157 | signal.emit->emit(CONSTANT) | `signalEnter.emit("a")` | `emit(SUBMIT, "a")` |
| test/t/Events1.java:158 | signal.emit->emit(CONSTANT) | `this.signalEnter.emit(String.valueOf(1))` | `emit(SUBMIT, String.valueOf(1))` |
| test/t/Events1.java:165 | signal.emit->emit(CONSTANT) | `this.signalClick.emit()` | `emit(CLICK)` |
| test/t/Events1.java:171 | signal.Button.signalClick->onClick | `signalClick.connectAutoRemoveObject(this, () -> { final FileChooser nested = FileChooser.create(); nested.signalValidate.connectAutoRemov...` | `onClick(() -> { final FileChooser nested = FileChooser.create(); nested.onValidate((final Path chosenPath) -> { final String p = chosenPath.toString(); this....` |
| test/t/Events1.java:173 | signal.FileChooser.signalValidate->onValidate | `signalValidate.connectAutoRemoveObject(this, (final String p) -> this.amount = p.length())` | `onValidate((final Path chosenPath) -> { final String p = chosenPath.toString(); this.amount = p.length(); })` |
| test/t/Events1.java:174 | signal.FileChooser.signalCancel->onCancel | `signalCancel.connectAutoRemoveObject(this, () -> this.amount = 0.0f)` | `onCancel(() -> this.amount = 0.0f)` |
| test/t/Events2.java:59 | rename.onDown->onPress | `onDown` | `onPress` |
| test/t/Events2.java:60 | rename.onUp->onRelease | `onUp` | `onRelease` |
| test/t/Events2.java:62 | rename.onPressed->onClick | `onPressed` | `onClick` |
| test/t/Events2.java:64 | rename.onModify->onChange | `onModify` | `onChange` |
| test/t/Events2.java:65 | rename.onEnter->onSubmit | `onEnter` | `onSubmit` |
| test/t/Events2.java:67 | rename.onValueChange->onChange | `onValueChange` | `onChange` |
| test/t/Events2.java:69 | rename.onValueChange->onChange | `onValueChange` | `onChange` |
| test/t/Events2.java:71 | rename.onValueChange->onChange | `onValueChange(v -> this.amount = v)` | `onChange(v -> this.amount = v.floatValue())` |
| test/t/Events2.java:72 | rename.onValueChange->onChange | `onValueChange((final Float v) -> this.changed(v))` | `onChange((final Double v) -> this.changed(v.floatValue()))` |
| test/t/Events2.java:73 | rename.onValueChange->onChange | `onValueChange((final Float v) -> { final float local = v; this.amount = v + local; this.name = String.format("%.2f", v); })` | `onChange((final Double v) -> { final float local = v.floatValue(); this.amount = v + local; this.name = String.format("%.2f", v); })` |
| test/t/Events2.java:78 | rename.onValueChange->onChange | `onValueChange(this::changed)` | `onChange(value -> this.changed(value.floatValue()))` |
| test/t/Events2.java:80 | rename.onValueChange->onChange | `onValueChange(v -> this.amount = v)` | `onChange(v -> this.amount = v.floatValue())` |
| test/t/Events2.java:81 | rename.onDoubleValueChange->onChange | `onDoubleValueChange` | `onChange` |
| test/t/Events2.java:82 | rename.onValueChange->onChange | `onValueChange((final Long v) -> this.count = v)` | `onChange((final Double v) -> this.count = Math.round(v))` |
| test/t/Events2.java:84 | rename.onColorChanged->onChange | `onColorChanged` | `onChange` |
| test/t/Events2.java:86 | rename.onColorChanged->onChange | `onColorChanged` | `onChange` |
| test/t/Events2.java:88 | rename.onSelectionChanged->onIndexChange | `onSelectionChanged((final Integer index) -> this.amount = index)` | `onIndexChange((final int index) -> this.amount = index)` |
| test/t/Events2.java:89 | rename.onSelectionChanged->onIndexChange | `onSelectionChanged(this::picked)` | `onIndexChange(this::picked)` |
| test/t/Events2.java:90 | rename.onSelectionChanged(bi)->onIndexChange | `onSelectionChanged((final Integer index, final String value) -> this.amount = index + value.length())` | `onIndexChange((final int index) -> { final String value = sel.getSelectedValue(); this.amount = index + value.length(); })` |
| test/t/Events2.java:91 | rename.onSelectionChanged(bi)->onIndexChange | `onSelectionChanged((index, value) -> this.amount = index)` | `onIndexChange(index -> this.amount = index)` |
| test/t/Events2.java:92 | rename.onSelectionChanged(bi)->onChange | `onSelectionChanged((final Integer index, final String value) -> this.name = value)` | `onChange((final String value) -> this.name = value)` |
| test/t/Events2.java:93 | rename.onSelectionChanged(bi)->onIndexChange | `onSelectionChanged((final Integer index, final String value) -> { if (index != null && index >= 0) { this.name = value; } })` | `onIndexChange((final int index) -> { final String value = sel.getSelectedValue(); if (index >= 0) { this.name = value; } })` |
| test/t/Events2.java:98 | rename.onSelectionChanged(bi)->onIndexChange | `onSelectionChanged((final Integer index, final String value) -> { if (value.isEmpty() && index == null) { this.amount = 0.0f; } })` | `onIndexChange((final int index) -> { final String value = sel.getSelectedValue(); if (value.isEmpty() && false) { this.amount = 0.0f; } })` |
| test/t/Events2.java:103 | rename.onSelectionChanged(bi)->onIndexChange | `onSelectionChanged((final Integer index, final String value) -> this.amount = index + value.length())` | `onIndexChange((final int index) -> { final String value = this.select.getSelectedValue(); this.amount = index + value.length(); })` |
| test/t/Events2.java:107 | rename.onSelectionChanged->onIndexChange | `onSelectionChanged(index -> this.amount = index)` | `onIndexChange(index -> this.amount = index)` |
| test/t/Events2.java:109 | rename.onSplitChange->onChange | `onSplitChange` | `onChange` |
| test/t/Events2.java:111 | rename.onCancel->cancelAction | `onCancel` | `cancelAction` |
| test/t/Events2.java:115 | rename.onActivate->onCheckedChange | `onActivate(() -> this.amount = 1.0f)` | `onCheckedChange(checked -> { if (checked) { this.amount = 1.0f; } })` |
| test/t/Events2.java:116 | rename.onDeactivate->onCheckedChange | `onDeactivate(() -> { this.amount = 0.0f; })` | `onCheckedChange(checked -> { if (checked) { return; } this.amount = 0.0f; })` |
| test/t/Events2.java:119 | rename.onActivate->onCheckedChange | `onActivate(this::open)` | `onCheckedChange(checked -> { if (checked) { this.open(); } })` |
| test/t/Events2.java:121 | rename.onSelect->onClick | `onSelect` | `onClick` |
| test/t/Events2.java:122 | menuitem.enabled->disabled | `enabled(true)` | `disabled(false)` |
| test/t/Events2.java:123 | menuitem.enabled->disabled | `enabled(false)` | `disabled(true)` |
| test/t/Events2.java:124 | menuitem.enabled->disabled | `enabled(this.open)` | `disabled(!this.open)` |
| test/t/Events2.java:125 | menuitem.enabled->disabled | `enabled(!this.open)` | `disabled(this.open)` |
| test/t/Events2.java:126 | menuitem.enabled->disabled | `enabled(this.amount > 1.0f)` | `disabled(!(this.amount > 1.0f))` |
| test/t/Events2.java:127 | menuitem.isItemEnabled->isDisabled | `item.isItemEnabled()` | `!item.isDisabled()` |
| test/t/Events2.java:128 | menuitem.isItemEnabled->isDisabled | `!item.isItemEnabled()` | `item.isDisabled()` |
| test/t/Events2.java:129 | menuitem.isItemEnabled->isDisabled | `item.isItemEnabled()` | `!item.isDisabled()` |
| test/t/Events2.java:130 | numberfield.getValueAsDouble | `getValueAsDouble` | `getValue` |
| test/t/Events2.java:131 | label.escape | `Label.escape` | `TextBase.escapeMarkup` |
| test/t/Events2.java:139 | numberfield.scale | `5` | `0.05` |
| test/t/Events2.java:139 | numberfield.scale | `150` | `1.5` |
| test/t/Events2.java:139 | numberfield.scale | `0` | `0.0` |
| test/t/Events2.java:139 | numberfield.scale | `10000` | `100.0` |
| test/t/Events2.java:140 | numberfield.scale | `500` | `50.0` |
| test/t/Events2.java:140 | numberfield.scale | `-50` | `-5.0` |
| test/t/Events2.java:141 | numberfield.scale | `25` | `2.5` |
| test/t/Events2.java:142 | numberfield.scale | `0` | `0.0` |
| test/t/Events2.java:142 | numberfield.scale | `100` | `10.0` |
| test/t/Events2.java:148 | numberfield.scale | `1500` | `1.5` |
| test/t/Events2.java:152 | numberfield.getter-round | `d.getValue()` | `Math.round(d.getValue())` |
| test/t/Events2.java:154 | numberfield.getter-round | `c.getValue()` | `Math.round(c.getValue())` |
| test/t/Events2.java:161 | numberfield.getter-round | `c.getMax()` | `Math.round(c.getMax())` |
| test/t/Events2.java:173 | slider.getter-cast | `s.getValue()` | `(float) s.getValue()` |
| test/t/Events2.java:174 | slider.getter-cast | `s.getMax()` | `(float) s.getMax()` |
| test/t/Events2.java:176 | slider.getter-cast | `s.getValue().intValue()` | `(int) s.getValue()` |
| test/t/Events2.java:177 | slider.getter-cast | `s.getStep().floatValue()` | `(float) s.getStep()` |
| test/t/Events2.java:178 | slider.getter-cast | `this.slider.getValue()` | `(float) this.slider.getValue()` |
| test/t/Events2.java:179 | slider.getter-cast | `s.getValue().doubleValue()` | `s.getValue()` |
| test/t/Events2.java:184 | slider.getter-cast | `s.getValue()` | `(float) s.getValue()` |
| test/t/Events2.java:185 | slider.getter-cast | `s.getValue()` | `(float) s.getValue()` |
| test/t/Events2.java:193 | label.markup | `new Label("<b>bold</b>")` | `new Label("").markup("<b>bold</b>")` |
| test/t/Events2.java:195 | label.markup | `Label.create("one<br/>two")` | `Label.create("").markup("one<br/>two")` |
| test/t/Events2.java:197 | label.markup | `setText` | `setMarkup` |
| test/t/Events2.java:200 | label.markup | `text` | `markup` |
| test/t/Events2.java:201 | label.markup | `new Label("<b>" + name + "</b>")` | `new Label("").markup("<b>" + name + "</b>")` |
| test/t/Events2.java:203 | label.markup | `new Label("Tom &amp; Jerry")` | `new Label("").markup("Tom &amp; Jerry")` |
| test/t/Events2.java:225 | rename.onValueChange->onChange | `onValueChange(v -> this.amount = v)` | `onChange(v -> this.amount = v.floatValue())` |
| test/t/Events2.java:228 | rename.onValueChange->onChange | `onValueChange(v -> this.amount = v)` | `onChange(v -> this.amount = v.floatValue())` |
| test/t/Events2.java:233 | rename.onSelectionChanged->onIndexChange | `onSelectionChanged(i -> this.amount = i)` | `onIndexChange(i -> this.amount = i)` |
| test/t/Events2.java:240 | rename.onValueChange->onChange | `onValueChange` | `onChange` |
| test/t/Events2.java:243 | numberfield.scale | `1` | `0.001` |
| test/t/Events2.java:244 | rename.onValueChange->onChange | `onValueChange(v -> this.amount = v)` | `onChange(v -> this.amount = v.floatValue())` |
| test/t/Events2.java:245 | numberfield.scale | `2` | `0.002` |
| test/t/Events2.java:247 | rename.onSplitChange->onChange | `onSplitChange` | `onChange` |
| test/t/Events2.java:250 | rename.onColorChanged->onChange | `onColorChanged` | `onChange` |
| test/t/Events2.java:253 | rename.onActivate->onCheckedChange | `onActivate(() -> this.amount = 1.0f)` | `onCheckedChange(checked -> { if (checked) { this.amount = 1.0f; } })` |
