# Public surface migration report (lot 7)

- roots: test
- options: dry-run=false, bridge=false
- files scanned: 4 (excluded: 0), files changed: 4
- javac errors while attributing (type resolution may be degraded around them): 0
- edit conflicts dropped: 0
- REWRITTEN sites: 48; UNDECIDED sites (code left as it is): 7

## Counts per rule

| rule | count |
|---|---|
| chain.getWidgetManager().focusGet()->getFocusedWidget() | 1 |
| declaration.autoDestroy->onDispose | 1 |
| declaration.calculateMinMaxSize->measure | 2 |
| declaration.calculateMinMaxSizeChild->measure | 1 |
| declaration.onChangeSize->onLayout | 2 |
| declaration.updateDisplayLabel->updateDisplay | 1 |
| field.subWidget->getChildren() | 3 |
| gone.calculateSize | 1 |
| rename.autoDestroy->onDispose | 1 |
| rename.calculateMinMaxSize->measure | 2 |
| rename.calculateMinMaxSizeChild->measure | 1 |
| rename.child->content | 1 |
| rename.destroy->dispose | 1 |
| rename.getCalculateMinSize->getMeasuredMinSize | 1 |
| rename.getFirstWidget->getFirst | 1 |
| rename.getSubWidget->getContent | 1 |
| rename.getSubWidgets->getChildren | 1 |
| rename.getWindows->getWindow | 2 |
| rename.isDestroyed->isDisposed | 1 |
| rename.keepFocus->requestFocus | 1 |
| rename.markToRedraw->requestRedraw | 1 |
| rename.markToRedraw->requestRedraw (reference) | 1 |
| rename.needRedraw->consumeRedraw | 1 |
| rename.onChangeSize->onLayout | 1 |
| rename.requestUpdateSize->requestLayout | 3 |
| rename.setFirstWidget->setFirst | 1 |
| rename.setMouseLimit->setMaxClickCount | 1 |
| rename.setSecondWidget->setSecond | 1 |
| rename.setSubWidget->setContent | 2 |
| rename.subWidgetAdd->add | 2 |
| rename.subWidgetAdd->add (reference, result unused) | 1 |
| rename.subWidgetRemove->remove | 2 |
| rename.subWidgetRemoveAll->clear | 2 |
| rename.updateDisplayLabel->updateDisplay | 1 |
| template.keepFocusFromKeyboard->requestFocus(FocusCause.KEYBOARD) | 1 |
| template.subWidgetAddStart->insert(0, w) | 1 |
| template.subWidgetRemove->setContent(null) | 1 |
| undecided.field.subWidget(change) | 1 |
| undecided.internal.calculateMinMaxSize | 1 |
| undecided.internal.onChangeSize | 1 |
| undecided.internal.setOrigin | 1 |
| undecided.internal.setSize | 1 |
| undecided.subWidgetAdd(result used) | 1 |

## UNDECIDED sites

| site | old code | reason | suggestion |
|---|---|---|---|
| test/sample/CustomGauge.java:42 | `calculateSize();` | calculateSize is gone | remove the call: it did nothing (measure() and onLayout() do the work) |
| test/sample/Screen.java:18 | `final int index = panel.subWidgetAdd(new Label("x"));` | subWidgetAdd returned a value, add returns the container | add(w) returns the container, not an index: getChildren().indexOf(w) after the add |
| test/sample/TwoPanes.java:13 | `piece.calculateMinMaxSize();` | calculateMinMaxSize() is protected now (the surface of a widget author) | in a container, the protected static helpers of Widget: measureChild(child), placeChild(child, origin, size) (origin, size, then its layout), drawChild(child, displayProp), regenerateChild(child); elsewhere child.requestLayout() (the next frame measures and lays out the window) |
| test/sample/TwoPanes.java:22 | `piece.setOrigin(this.origin);` | setOrigin() is protected now (the surface of a widget author) | in a container, the protected static helpers of Widget: measureChild(child), placeChild(child, origin, size) (origin, size, then its layout), drawChild(child, displayProp), regenerateChild(child); elsewhere child.requestLayout() (the next frame measures and lays out the window) |
| test/sample/TwoPanes.java:23 | `piece.setSize(new Vector2f(this.size.x() / count, this.size.y()));` | setSize() is protected now (the surface of a widget author) | in a container, the protected static helpers of Widget: measureChild(child), placeChild(child, origin, size) (origin, size, then its layout), drawChild(child, displayProp), regenerateChild(child); elsewhere child.requestLayout() (the next frame measures and lays out the window) |
| test/sample/TwoPanes.java:24 | `piece.onChangeSize();` | onChangeSize() is protected now (the surface of a widget author) | in a container, the protected static helpers of Widget: measureChild(child), placeChild(child, origin, size) (origin, size, then its layout), drawChild(child, displayProp), regenerateChild(child); elsewhere child.requestLayout() (the next frame measures and lays out the window) |
| test/sample/TwoPanes.java:29 | `this.subWidget.clear();` | the list of the children is read-only from outside: getChildren() | add(w) / insert(i, w) / remove(w) / clear() / setChildren(list) of the container |

## REWRITTEN sites

| site | rule | old code | new code |
|---|---|---|---|
| test/sample/CustomGauge.java:12 | rename.markToRedraw->requestRedraw | `markToRedraw();` | `requestRedraw();` |
| test/sample/CustomGauge.java:13 | rename.requestUpdateSize->requestLayout | `requestUpdateSize();` | `requestLayout();` |
| test/sample/CustomGauge.java:17 | declaration.calculateMinMaxSize->measure | `public void calculateMinMaxSize() {` | `public void measure() {` |
| test/sample/CustomGauge.java:18 | rename.calculateMinMaxSize->measure | `super.calculateMinMaxSize();` | `super.measure();` |
| test/sample/CustomGauge.java:23 | declaration.onChangeSize->onLayout | `public void onChangeSize() {` | `public void onLayout() {` |
| test/sample/CustomGauge.java:24 | rename.onChangeSize->onLayout | `super.onChangeSize();` | `super.onLayout();` |
| test/sample/CustomGauge.java:29 | rename.needRedraw->consumeRedraw | `if (!needRedraw()) {` | `if (!consumeRedraw()) {` |
| test/sample/CustomGauge.java:35 | declaration.autoDestroy->onDispose | `protected void autoDestroy() {` | `protected void onDispose() {` |
| test/sample/CustomGauge.java:36 | rename.autoDestroy->onDispose | `super.autoDestroy();` | `super.onDispose();` |
| test/sample/CustomGauge.java:40 | rename.keepFocus->requestFocus | `keepFocus();` | `requestFocus();` |
| test/sample/CustomGauge.java:41 | template.keepFocusFromKeyboard->requestFocus(FocusCause.KEYBOARD) | `keepFocusFromKeyboard();` | `requestFocus(FocusCause.KEYBOARD);` |
| test/sample/Screen.java:17 | rename.subWidgetAdd->add | `panel.subWidgetAdd(label);` | `panel.add(label);` |
| test/sample/Screen.java:19 | template.subWidgetAddStart->insert(0, w) | `panel.subWidgetAddStart(new Label("first"));` | `panel.insert(0, new Label("first"));` |
| test/sample/Screen.java:20 | rename.subWidgetRemove->remove | `panel.subWidgetRemove(label);` | `panel.remove(label);` |
| test/sample/Screen.java:21 | rename.subWidgetRemoveAll->clear | `panel.subWidgetRemoveAll();` | `panel.clear();` |
| test/sample/Screen.java:22 | rename.setSubWidget->setContent | `box.setSubWidget(label);` | `box.setContent(label);` |
| test/sample/Screen.java:23 | rename.child->content | `box.child(label);` | `box.content(label);` |
| test/sample/Screen.java:24 | rename.getSubWidget->getContent | `final Widget inside = box.getSubWidget();` | `final Widget inside = box.getContent();` |
| test/sample/Screen.java:25 | template.subWidgetRemove->setContent(null) | `box.subWidgetRemove();` | `box.setContent(null);` |
| test/sample/Screen.java:26 | rename.getSubWidgets->getChildren | `final List<Widget> children = panel.getSubWidgets();` | `final List<Widget> children = panel.getChildren();` |
| test/sample/Screen.java:27 | rename.getWindows->getWindow | `final Window window = label.getWindows();` | `final Window window = label.getWindow();` |
| test/sample/Screen.java:28 | rename.getWindows->getWindow | `final Window shown = Ewol.getContext().getWindows();` | `final Window shown = Ewol.getContext().getWindow();` |
| test/sample/Screen.java:29 | chain.getWidgetManager().focusGet()->getFocusedWidget() | `final Widget focused = Ewol.getContext().getWidgetManager().focusGet();` | `final Widget focused = Ewol.getContext().getFocusedWidget();` |
| test/sample/Screen.java:30 | rename.markToRedraw->requestRedraw (reference) | `children.forEach(Widget::markToRedraw);` | `children.forEach(Widget::requestRedraw);` |
| test/sample/Screen.java:31 | rename.isDestroyed->isDisposed | `if (!label.isDestroyed()) {` | `if (!label.isDisposed()) {` |
| test/sample/Screen.java:32 | rename.destroy->dispose | `label.destroy();` | `label.dispose();` |
| test/sample/Screen.java:34 | rename.setMouseLimit->setMaxClickCount | `label.setMouseLimit(2);` | `label.setMaxClickCount(2);` |
| test/sample/Screen.java:35 | rename.requestUpdateSize->requestLayout | `inside.requestUpdateSize();` | `inside.requestLayout();` |
| test/sample/Screen.java:40 | rename.setSubWidget->setContent | `window.setSubWidget(split);` | `window.setContent(split);` |
| test/sample/Screen.java:41 | rename.setFirstWidget->setFirst | `split.setFirstWidget(label);` | `split.setFirst(label);` |
| test/sample/Screen.java:42 | rename.setSecondWidget->setSecond | `split.setSecondWidget(grid);` | `split.setSecond(grid);` |
| test/sample/Screen.java:43 | rename.getFirstWidget->getFirst | `final Widget first = split.getFirstWidget();` | `final Widget first = split.getFirst();` |
| test/sample/Screen.java:44 | rename.subWidgetRemove->remove | `grid.subWidgetRemove(first);` | `grid.remove(first);` |
| test/sample/Screen.java:45 | rename.subWidgetRemoveAll->clear | `grid.subWidgetRemoveAll();` | `grid.clear();` |
| test/sample/Screen.java:46 | rename.requestUpdateSize->requestLayout | `Ewol.getContext().requestUpdateSize();` | `Ewol.getContext().requestLayout();` |
| test/sample/Screen.java:50 | rename.subWidgetAdd->add | `Ewol.runLater(() -> panel.subWidgetAdd(label));` | `Ewol.runLater(() -> panel.add(label));` |
| test/sample/Screen.java:51 | rename.subWidgetAdd->add (reference, result unused) | `List.of(label).forEach(panel::subWidgetAdd);` | `List.of(label).forEach(panel::add);` |
| test/sample/ShortSelect.java:10 | declaration.updateDisplayLabel->updateDisplay | `protected void updateDisplayLabel() {` | `protected void updateDisplay() {` |
| test/sample/ShortSelect.java:11 | rename.updateDisplayLabel->updateDisplay | `super.updateDisplayLabel();` | `super.updateDisplay();` |
| test/sample/ShortSelect.java:17 | declaration.calculateMinMaxSizeChild->measure | `protected void calculateMinMaxSizeChild(final Vector2f childMinSize) {` | `protected void measure(final Vector2f childMinSize) {` |
| test/sample/ShortSelect.java:18 | rename.calculateMinMaxSizeChild->measure | `super.calculateMinMaxSizeChild(childMinSize.max(new Vector2f(20, 0)));` | `super.measure(childMinSize.max(new Vector2f(20, 0)));` |
| test/sample/TwoPanes.java:10 | declaration.calculateMinMaxSize->measure | `public void calculateMinMaxSize() {` | `public void measure() {` |
| test/sample/TwoPanes.java:11 | rename.calculateMinMaxSize->measure | `super.calculateMinMaxSize();` | `super.measure();` |
| test/sample/TwoPanes.java:12 | field.subWidget->getChildren() | `for (final Widget piece : this.subWidget) {` | `for (final Widget piece : this.getChildren()) {` |
| test/sample/TwoPanes.java:14 | rename.getCalculateMinSize->getMeasuredMinSize | `this.minSize = Vector2f.max(this.minSize, piece.getCalculateMinSize());` | `this.minSize = Vector2f.max(this.minSize, piece.getMeasuredMinSize());` |
| test/sample/TwoPanes.java:19 | declaration.onChangeSize->onLayout | `public void onChangeSize() {` | `public void onLayout() {` |
| test/sample/TwoPanes.java:20 | field.subWidget->getChildren() | `final int count = this.subWidget.size();` | `final int count = this.getChildren().size();` |
| test/sample/TwoPanes.java:21 | field.subWidget->getChildren() | `for (final Widget piece : this.subWidget) {` | `for (final Widget piece : this.getChildren()) {` |
