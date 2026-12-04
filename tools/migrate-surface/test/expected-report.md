# Public surface migration report (lot 7)

- roots: test
- options: dry-run=false, bridge=false
- files scanned: 12 (excluded: 0), files changed: 10
- javac errors while attributing (type resolution may be degraded around them): 0
- edit conflicts dropped: 0
- REWRITTEN sites: 122; UNDECIDED sites (code left as it is): 95; NOTE sites: 34

## Counts per rule

| rule | count |
|---|---|
| chain.getWidgetManager().focusGet()->getFocusedWidget() | 1 |
| clear.child(null)->clearContent() | 1 |
| clear.content(null)->clearContent() | 3 |
| clear.setContent(null)->clearContent() | 1 |
| clear.setSubWidget(null)->clearContent() | 2 |
| declaration.autoDestroy->onDispose | 1 |
| declaration.calculateMinMaxSize->measure, public->protected | 4 |
| declaration.calculateMinMaxSizeChild->measure | 1 |
| declaration.getChildAlign public->protected | 1 |
| declaration.getWidgetAtPos public->protected | 1 |
| declaration.onChangeSize->onLayout, public->protected | 5 |
| declaration.onEventInput public->protected | 1 |
| declaration.setOffset public->protected | 1 |
| declaration.setOrigin public->protected | 1 |
| declaration.setSize public->protected | 1 |
| declaration.subWidgetRemoveAll->clear | 1 |
| declaration.systemDraw public->protected | 1 |
| declaration.updateDisplayLabel->updateDisplay | 1 |
| field.!propertyHide->isVisible() | 2 |
| field.destroy->isDisposed() | 1 |
| field.name->getId() | 3 |
| field.parent.get()->getParentObject() | 1 |
| field.propertyCanFocus->isFocusable() | 1 |
| field.propertyCanFocus=->setFocusable | 1 |
| field.propertyColor=->setBackground | 2 |
| field.propertyHide->!isVisible() | 2 |
| field.propertyHide=literal->setVisible | 2 |
| field.propertyStretch=->setStretch | 2 |
| field.propertyTabStop=->setTabStop | 1 |
| field.subWidget->getChildren() | 4 |
| gone.calculateSize | 1 |
| note.content(maybe null) | 8 |
| note.getChildren(part) | 2 |
| note.newname.add | 1 |
| note.newname.clear | 1 |
| note.newname.measure | 1 |
| note.placement | 4 |
| note.public(interface).setSize | 1 |
| note.public->protected.getChildAlign | 1 |
| note.public->protected.getWidgetAtPos | 1 |
| note.public->protected.measure | 4 |
| note.public->protected.onEventInput | 1 |
| note.public->protected.onLayout | 5 |
| note.public->protected.setOffset | 1 |
| note.public->protected.setOrigin | 1 |
| note.public->protected.setSize | 1 |
| note.public->protected.systemDraw | 1 |
| panel(null)->panel() | 1 |
| placement.setOrigin+setSize+onChangeSize->placeChild | 4 |
| rename.autoDestroy->onDispose | 1 |
| rename.calculateMinMaxSize->measure | 5 |
| rename.calculateMinMaxSizeChild->measure | 1 |
| rename.child->content | 2 |
| rename.destroy->dispose | 1 |
| rename.getCalculateMinSize->getMeasuredMinSize | 1 |
| rename.getChildWidgets->getChildren | 5 |
| rename.getFirstWidget->getFirst | 1 |
| rename.getId->getUid | 1 |
| rename.getName->getId | 1 |
| rename.getSubWidget->getContent | 2 |
| rename.getSubWidgets->getChildren | 2 |
| rename.getWindows->getWindow | 2 |
| rename.isDestroyed->isDisposed | 1 |
| rename.keepFocus->requestFocus | 1 |
| rename.markToRedraw->requestRedraw | 3 |
| rename.markToRedraw->requestRedraw (reference) | 1 |
| rename.needRedraw->consumeRedraw | 1 |
| rename.onChangeSize->onLayout | 3 |
| rename.requestUpdateSize->requestLayout | 4 |
| rename.setFirstWidget->setFirst | 1 |
| rename.setMouseLimit->setMaxClickCount | 1 |
| rename.setSecondWidget->setSecond | 1 |
| rename.setSubWidget->setContent | 5 |
| rename.subWidgetAdd->add | 2 |
| rename.subWidgetAdd->add (reference, result unused) | 1 |
| rename.subWidgetRemove->remove | 3 |
| rename.subWidgetRemoveAll->clear | 6 |
| rename.subWidgetReplace->replace | 1 |
| rename.updateDisplayLabel->updateDisplay | 1 |
| replace(a, null)->remove(a) | 2 |
| template.keepFocusFromKeyboard->requestFocus(FocusCause.KEYBOARD) | 1 |
| template.subWidgetAddStart->insert(0, w) | 1 |
| template.subWidgetRemove->clearContent() | 1 |
| template.subWidgetUnLink->clearContent() | 1 |
| undecided.addRectangle(size) | 2 |
| undecided.captured.calculateMinMaxSize->measure | 1 |
| undecided.captured.getSubWidget->getContent | 5 |
| undecided.captured.setSubWidget->setContent | 1 |
| undecided.captured.subWidgetAdd->add | 1 |
| undecided.captured.subWidgetRemoveAll->clear | 1 |
| undecided.child(null)(result used) | 1 |
| undecided.compound.CheckBox.child | 1 |
| undecided.compound.CheckBox.setSubWidget | 1 |
| undecided.compound.CheckMark.setSubWidget | 1 |
| undecided.compound.ColorField.getSubWidget | 1 |
| undecided.compound.ColorPicker.setSubWidget | 1 |
| undecided.compound.ColorPickerDialog.content | 1 |
| undecided.compound.FileChooser.setContent | 1 |
| undecided.compound.FilePreview.setSubWidget | 1 |
| undecided.compound.Form.child | 1 |
| undecided.compound.Form.getSubWidget | 1 |
| undecided.compound.Form.setSubWidget | 1 |
| undecided.compound.NumberField.add | 1 |
| undecided.compound.NumberField.getSubWidgets | 1 |
| undecided.compound.NumberField.subWidgetAdd | 1 |
| undecided.compound.NumberField.subWidgetRemoveAll | 1 |
| undecided.compound.PromptDialog.content | 1 |
| undecided.compound.PromptDialog.setContent | 1 |
| undecided.compound.RadioGroup.add | 1 |
| undecided.compound.RadioGroup.subWidgetAdd | 1 |
| undecided.compound.RadioGroup.subWidgetRemove | 1 |
| undecided.compound.RadioGroup.subWidgetRemoveAll | 1 |
| undecided.compound.RadioMark.child | 1 |
| undecided.compound.Section.child | 1 |
| undecided.compound.Section.getSubWidget | 1 |
| undecided.compound.Section.setSubWidget | 1 |
| undecided.compound.Select.child | 2 |
| undecided.compound.Select.getSubWidget | 1 |
| undecided.compound.Select.setSubWidget | 3 |
| undecided.compound.TextField.child | 1 |
| undecided.content(null)(result used) | 1 |
| undecided.field.destroy(write) | 1 |
| undecided.field.name(write) | 1 |
| undecided.field.needRegenerateDisplay(write) | 1 |
| undecided.field.parent(read) | 1 |
| undecided.field.parent(write) | 1 |
| undecided.field.propertyColor(read) | 1 |
| undecided.field.propertyDisabled(read) | 1 |
| undecided.field.propertyGrow(write) | 1 |
| undecided.field.propertyHide(write) | 1 |
| undecided.field.propertyMinWidth(write) | 1 |
| undecided.field.propertyStretch(read) | 1 |
| undecided.field.propertyStretch(write) | 1 |
| undecided.field.propertyWidth(write) | 1 |
| undecided.field.subWidget(change) | 1 |
| undecided.field.subWidget(read) | 1 |
| undecided.field.zoom(read) | 1 |
| undecided.final.ColorPicker | 2 |
| undecided.final.ListView | 1 |
| undecided.final.NumberField | 1 |
| undecided.final.SelectPopup | 1 |
| undecided.final.TreeView | 1 |
| undecided.innerClass.subWidgetRemove->remove | 1 |
| undecided.internal.calculateMinMaxSize | 2 |
| undecided.internal.getWidgetAtPos | 1 |
| undecided.internal.onChangeSize | 6 |
| undecided.internal.setOrigin | 6 |
| undecided.internal.setSize | 7 |
| undecided.self.subWidgetAdd->add | 1 |
| undecided.self.subWidgetRemove->remove | 1 |
| undecided.self.subWidgetRemoveAll->clear | 1 |
| undecided.subWidgetAdd(result used) | 1 |

## UNDECIDED sites

| site | old code | reason | suggestion |
|---|---|---|---|
| test/sample/Captures.java:14 | `subWidgetAdd(widget);` | inside add(...), subWidgetAdd renamed would call add itself | super.add(...) for the inherited one, or the field of the container |
| test/sample/Captures.java:18 | `this.subWidgetRemoveAll();` | inside clear(...), subWidgetRemoveAll renamed would call clear itself | super.clear(...) for the inherited one, or the field of the container |
| test/sample/Captures.java:22 | `this.subWidgetAdd(widget);` | Shelf already has a method add(...), which is not subWidgetAdd: renamed, the call would reach that one | rename your add(...) first, or call super.add(...) if the ewol method is meant |
| test/sample/Captures.java:23 | `other.subWidgetRemoveAll();` | Shelf already has a method clear(...), which is not subWidgetRemoveAll: renamed, the call would reach that one | rename your clear(...) first, or call super.clear(...) if the ewol method is meant |
| test/sample/Captures.java:42 | `subWidgetRemove(widget);` | an inner class around the call has its own remove(...) (anonymous): Java binds an unqualified remove(...) to the innermost class that has a method of that name, so the renamed call would reach it, not the container | qualify the call: Outer.this.remove(...), with the class of the container for Outer |
| test/sample/Captures.java:48 | `subWidgetRemove(widget);` | inside remove(...), subWidgetRemove renamed would call remove itself | super.remove(...) for the inherited one, or the field of the container |
| test/sample/Captures.java:82 | `calculateMinMaxSize();` | Metered already has a method measure(...), which is not calculateMinMaxSize: renamed, the call would reach that one | rename your measure(...) first, or call super.measure(...) if the ewol method is meant |
| test/sample/Contents.java:32 | `final Box chained = box.child(null);` | child(null) returned the container, clearContent() returns nothing | split the chain: container.clearContent(); then the rest of the chain on the container |
| test/sample/Contents.java:33 | `final Window shown = window.content(null);` | content(null) returned the container, clearContent() returns nothing | split the chain: container.clearContent(); then the rest of the chain on the container |
| test/sample/Contents.java:44 | `select.setSubWidget(label);` | a Select is a compound widget: its parts are its own, it has no content or children API any more (setSubWidget) | items(...) / itemText(...); an author of a select uses the protected setDisplay(...) |
| test/sample/Contents.java:45 | `select.child(label);` | a Select is a compound widget: its parts are its own, it has no content or children API any more (child) | items(...) / itemText(...); an author of a select uses the protected setDisplay(...) |
| test/sample/Contents.java:46 | `select.getSubWidget();` | a Select is a compound widget: its parts are its own, it has no content or children API any more (getSubWidget) | items(...) / itemText(...); an author of a select uses the protected setDisplay(...) |
| test/sample/Contents.java:47 | `check.setSubWidget(label);` | a CheckBox is a compound widget: its parts are its own, it has no content or children API any more (setSubWidget) | text(...) |
| test/sample/Contents.java:48 | `check.child(label);` | a CheckBox is a compound widget: its parts are its own, it has no content or children API any more (child) | text(...) |
| test/sample/Contents.java:49 | `picker.setSubWidget(label);` | a ColorPicker is a compound widget: its parts are its own, it has no content or children API any more (setSubWidget) | value(color) |
| test/sample/Contents.java:50 | `form.setSubWidget(label);` | a Form is a compound widget: its parts are its own, it has no content or children API any more (setSubWidget) | row(...) |
| test/sample/Contents.java:51 | `form.child(label);` | a Form is a compound widget: its parts are its own, it has no content or children API any more (child) | row(...) |
| test/sample/Contents.java:52 | `final Widget body = form.getSubWidget();` | a Form is a compound widget: its parts are its own, it has no content or children API any more (getSubWidget) | row(...) |
| test/sample/Contents.java:53 | `section.setSubWidget(label);` | a Section has no content call any more (it has no content API) (setSubWidget) | add(widgets...) fills the body |
| test/sample/Contents.java:54 | `section.child(label);` | a Section has no content call any more (it has no content API) (child) | add(widgets...) fills the body |
| test/sample/Contents.java:56 | `number.subWidgetAdd(label);` | a NumberField is a compound widget: its parts are its own, it has no content or children API any more (subWidgetAdd) | the value, the range and the step of the field; its layout is not yours |
| test/sample/Contents.java:57 | `number.add(label);` | a NumberField is a compound widget: its parts are its own, it has no content or children API any more (add) | the value, the range and the step of the field; its layout is not yours |
| test/sample/Contents.java:58 | `number.subWidgetRemoveAll();` | a NumberField is a compound widget: its parts are its own, it has no content or children API any more (subWidgetRemoveAll) | the value, the range and the step of the field; its layout is not yours |
| test/sample/Contents.java:59 | `number.getSubWidgets();` | a NumberField is a compound widget: its parts are its own, it has no content or children API any more (getSubWidgets) | the value, the range and the step of the field; its layout is not yours |
| test/sample/Contents.java:60 | `group.subWidgetAdd(label);` | a RadioGroup builds its buttons itself: no layout children API any more (no add(Widget...), insert, remove(Widget), replace, setChildren) (subWidgetAdd) | add(value, text) / add(value, widget), remove(value), clear() |
| test/sample/Contents.java:61 | `group.subWidgetRemove(label);` | a RadioGroup builds its buttons itself: no layout children API any more (no add(Widget...), insert, remove(Widget), replace, setChildren) (subWidgetRemove) | add(value, text) / add(value, widget), remove(value), clear() |
| test/sample/Contents.java:62 | `group.subWidgetRemoveAll();` | a RadioGroup builds its buttons itself: no layout children API any more (no add(Widget...), insert, remove(Widget), replace, setChildren) (subWidgetRemoveAll) | add(value, text) / add(value, widget), remove(value), clear() |
| test/sample/Contents.java:66 | `prompt.content(label);` | a PromptDialog throws on setContent / content now: its body is its own (content) | its own API (message, buttons, default text) |
| test/sample/Contents.java:67 | `prompt.setContent(label);` | a PromptDialog throws on setContent / content now: its body is its own (setContent) | its own API (message, buttons, default text) |
| test/sample/Contents.java:68 | `colors.content(label);` | a ColorPickerDialog throws on setContent / content now: its body is its own (content) | its own API (value, onChange...) |
| test/sample/Contents.java:69 | `files.setContent(label);` | a FileChooser throws on setContent / content now: its body is its own (setContent) | its own API (mode, filters, directory...) |
| test/sample/Contents.java:75 | `setSubWidget(label);` | a Select is a compound widget: its parts are its own, it has no content or children API any more (setSubWidget) | items(...) / itemText(...); an author of a select uses the protected setDisplay(...) |
| test/sample/Contents.java:76 | `this.child(label);` | a Select is a compound widget: its parts are its own, it has no content or children API any more (child) | items(...) / itemText(...); an author of a select uses the protected setDisplay(...) |
| test/sample/CustomGauge.java:42 | `calculateSize();` | calculateSize is gone | remove the call: it did nothing (measure() and onLayout() do the work) |
| test/sample/Fields.java:21 | `this.propertyStretch = other.propertyStretch;` | propertyStretch of Widget is private now: use its getter / setter | its getter |
| test/sample/Fields.java:25 | `this.propertyHide = other.propertyHide;` | propertyHide of Widget is private now: use its getter / setter | setVisible(!value) |
| test/sample/Fields.java:31 | `final boolean value = (this.propertyStretch = true);` | propertyStretch of Widget is private now: use its getter / setter | setStretch(value) (its value is used here) |
| test/sample/Fields.java:35 | `final boolean off = this.propertyDisabled;` | propertyDisabled of Widget is private now: use its getter / setter | its getter |
| test/sample/Fields.java:36 | `this.propertyWidth = 3;` | propertyWidth of Widget is private now: use its getter / setter | its setter |
| test/sample/Fields.java:37 | `this.propertyGrow += 1;` | propertyGrow of Widget is private now: use its getter / setter | its setter |
| test/sample/Fields.java:38 | `this.propertyMinWidth++;` | propertyMinWidth of Widget is private now: use its getter / setter | its setter |
| test/sample/Fields.java:39 | `this.needRegenerateDisplay = true;` | needRegenerateDisplay of Widget is private now: use its getter / setter | its setter |
| test/sample/Fields.java:40 | `final float zoomed = other.zoom;` | zoom of Widget is private now: use its getter / setter | its getter |
| test/sample/Fields.java:51 | `final boolean orphan = this.parent == null;` | parent of EwolObject is private now: use its getter / setter | getParentObject() returns the EwolObject itself, not a WeakReference (no get() after it) |
| test/sample/Fields.java:52 | `this.name = "x";` | name of EwolObject is private now: use its getter / setter | its setter |
| test/sample/Fields.java:53 | `this.destroy = true;` | destroy of EwolObject is private now: use its getter / setter | its setter |
| test/sample/Fields.java:54 | `this.parent = null;` | parent of EwolObject is private now: use its getter / setter | its setter |
| test/sample/Fields.java:100 | `final Color old = this.propertyColor;` | propertyColor of Box is private now: use its getter / setter | getBackground() resolves the theme, it is not the same value: keep the color in a field of yours |
| test/sample/Fields.java:116 | `return this.subWidget;` | subWidget of Window is private now: use its getter / setter | its getter |
| test/sample/Hooks.java:87 | `return other.getWidgetAtPos(pos);` | getWidgetAtPos() is protected now (the surface of a widget author) | in a container, hitChild(child, pos) (protected static helper of Widget); the window of the context finds the widget under the pointer for the events |
| test/sample/Notice.java:10 | `return getSubWidget();` | Dialog already has a method getContent(...), which is not getSubWidget: renamed, the call would reach that one (a Dialog's getContent() is its content, not its frame) | the call meant: getChildren().get(0) for the frame of a dialog or a popup, else getContent |
| test/sample/Notice.java:14 | `return other.getSubWidget();` | Dialog already has a method getContent(...), which is not getSubWidget: renamed, the call would reach that one (a Dialog's getContent() is its content, not its frame) | the call meant: getChildren().get(0) for the frame of a dialog or a popup, else getContent |
| test/sample/Notice.java:21 | `return getSubWidget();` | Dialog already has a method getContent(...), which is not getSubWidget: renamed, the call would reach that one (a Dialog's getContent() is its content, not its frame) | the call meant: getChildren().get(0) for the frame of a dialog or a popup, else getContent |
| test/sample/Notice.java:27 | `final Widget inside = getSubWidget();` | Dialog already has a method getContent(...), which is not getSubWidget: renamed, the call would reach that one (a Dialog's getContent() is its content, not its frame) | the call meant: getChildren().get(0) for the frame of a dialog or a popup, else getContent |
| test/sample/Notice.java:28 | `final Widget again = Notice.this.getSubWidget();` | Dialog already has a method getContent(...), which is not getSubWidget: renamed, the call would reach that one (a Dialog's getContent() is its content, not its frame) | the call meant: getChildren().get(0) for the frame of a dialog or a popup, else getContent |
| test/sample/Notice.java:29 | `setSubWidget(new Label("x"));` | Dialog already has a method setContent(...), which is not setSubWidget: renamed, the call would reach that one (a Dialog's getContent() is its content, not its frame) | the call meant: getChildren().get(0) for the frame of a dialog or a popup, else setContent |
| test/sample/Placer.java:34 | `pieces.get(2).setOrigin(this.origin);` | setOrigin() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:35 | `pieces.get(2).setSize(this.size);` | setSize() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:36 | `pieces.get(2).onChangeSize();` | onChangeSize() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:37 | `first.setOrigin(next());` | setOrigin() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:38 | `first.setSize(this.size);` | setSize() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:39 | `first.onChangeSize();` | onChangeSize() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:40 | `second.setSize(second.getSize());` | setSize() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:41 | `second.setOrigin(this.origin);` | setOrigin() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:42 | `second.onChangeSize();` | onChangeSize() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:43 | `this.head.setOrigin(this.origin);` | setOrigin() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:45 | `this.head.setSize(this.size);` | setSize() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:46 | `this.head.onChangeSize();` | onChangeSize() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:48 | `first.setOrigin(this.origin);` | setOrigin() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:49 | `first.setSize(this.size);` | setSize() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:51 | `first.onChangeSize();` | onChangeSize() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:53 | `second.setSize(this.size);` | setSize() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:54 | `second.calculateMinMaxSize();` | calculateMinMaxSize() is protected now (the surface of a widget author) | in a container, measureChild(child) (protected static helper of Widget); elsewhere child.requestLayout() (the next frame measures and lays out the window) |
| test/sample/Placer.java:61 | `child.setOrigin(origin);` | setOrigin() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:62 | `child.setSize(size);` | setSize() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Placer.java:63 | `child.onChangeSize();` | onChangeSize() is protected now (the surface of a widget author) | in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout() |
| test/sample/Remodel.java:31 | `gc.addRectangle(position, stop, insets, radius);` | addRectangle(position, size, insets, radius): the 2nd argument is a size now, it was the opposite corner | pass stop.less(position) |
| test/sample/Remodel.java:32 | `gc.addRectangle(position, position.add(size), insets, radius);` | addRectangle(position, size, insets, radius): the 2nd argument is a size now, it was the opposite corner | pass stop.less(position) |
| test/sample/Remodel.java:48 | `select.setSubWidget(label);` | a Select is a compound widget: its parts are its own, it has no content or children API any more (setSubWidget) | items(...) / itemText(...); an author of a select uses the protected setDisplay(...) |
| test/sample/Remodel.java:49 | `text.child(label);` | a TextField is a compound widget: its parts are its own, it has no content or children API any more (child) | text(...) |
| test/sample/Remodel.java:50 | `color.getSubWidget();` | a ColorField is a compound widget: its parts are its own, it has no content or children API any more (getSubWidget) | its own API (text(...), the value) |
| test/sample/Remodel.java:51 | `check.setSubWidget(label);` | a CheckMark is a compound widget: its parts are its own, it has no content or children API any more (setSubWidget) | checked(...) |
| test/sample/Remodel.java:52 | `mark.child(label);` | a RadioMark is a compound widget: its parts are its own, it has no content or children API any more (child) | checked(...) |
| test/sample/Remodel.java:53 | `preview.setSubWidget(label);` | a FilePreview is a compound widget: its parts are its own, it has no content or children API any more (setSubWidget) | its own API (the file to preview) |
| test/sample/Remodel.java:54 | `section.getSubWidget();` | a Section has no content call any more (it has no content API) (getSubWidget) | add(widgets...) fills the body |
| test/sample/Remodel.java:55 | `group.add(label);` | a RadioGroup builds its buttons itself: no layout children API any more (no add(Widget...), insert, remove(Widget), replace, setChildren) (add) | add(value, text) / add(value, widget), remove(value), clear() |
| test/sample/Remodel.java:70 | `public static class MyNumber extends NumberField {` | NumberField is final: it cannot be extended (or subclassed anonymously) | compose it: hold one in a widget of yours instead of extending it |
| test/sample/Remodel.java:73 | `public static class MyList extends ListView<String> {` | ListView is final: it cannot be extended (or subclassed anonymously) | compose it: hold one in a widget of yours instead of extending it |
| test/sample/Remodel.java:76 | `public static class MyTree extends TreeView<String> {` | TreeView is final: it cannot be extended (or subclassed anonymously) | compose it: hold one in a widget of yours instead of extending it |
| test/sample/Remodel.java:79 | `public static class MyPicker extends ColorPicker {` | ColorPicker is final: it cannot be extended (or subclassed anonymously) | compose it: hold one in a widget of yours instead of extending it |
| test/sample/Remodel.java:82 | `public static class MyPopup extends SelectPopup {` | SelectPopup is final: it cannot be extended (or subclassed anonymously) | compose it: hold one in a widget of yours instead of extending it |
| test/sample/Remodel.java:89 | `return new ColorPicker() {` | ColorPicker is final: it cannot be extended (or subclassed anonymously) | compose it: hold one in a widget of yours instead of extending it |
| test/sample/Screen.java:18 | `final int index = panel.subWidgetAdd(new Label("x"));` | subWidgetAdd returned a value, add returns the container | add(w) returns the container, not an index: getChildren().indexOf(w) after the add |
| test/sample/TwoPanes.java:13 | `piece.calculateMinMaxSize();` | calculateMinMaxSize() is protected now (the surface of a widget author) | in a container, measureChild(child) (protected static helper of Widget); elsewhere child.requestLayout() (the next frame measures and lays out the window) |
| test/sample/TwoPanes.java:29 | `this.subWidget.clear();` | the list of the children is read-only from outside: getChildren() | add(w) / insert(i, w) / remove(w) / clear() / setChildren(list) of the container |

## NOTE sites

| site | code | note | suggestion |
|---|---|---|---|
| test/sample/Captures.java:13 | `public void add(final Widget widget) {` | add(...) is also the new name of subWidgetAdd(...) of MultiContainer: once migrated, this method overrides the ewol one | rename this method, or keep it if it is meant as the override |
| test/sample/Captures.java:17 | `public void clear() {` | clear(...) is also the new name of subWidgetRemoveAll(...) of MultiContainer: once migrated, this method overrides the ewol one | rename this method, or keep it if it is meant as the override |
| test/sample/Captures.java:78 | `public void measure() {` | measure(...) is also the new name of calculateMinMaxSize(...) of Widget: once migrated, this method overrides the ewol one | rename this method, or keep it if it is meant as the override |
| test/sample/Captures.java:90 | `public void calculateMinMaxSize () {` | measure() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/Captures.java:96 | `public void /* onChangeSize( */ onChangeSize () {` | onLayout() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/Contents.java:34 | `box.setSubWidget(maybe);` | setSubWidget(maybe): the content throws on null now | clearContent() to empty the container |
| test/sample/Contents.java:35 | `box.child(box.getSubWidget());` | child(box.getSubWidget()): the content throws on null now | clearContent() to empty the container |
| test/sample/Contents.java:37 | `box.setSubWidget(label);` | setSubWidget(label): the content throws on null now | clearContent() to empty the container |
| test/sample/Contents.java:38 | `popup.content(maybe);` | content(maybe): the content throws on null now | clearContent() to empty the container |
| test/sample/Contents.java:39 | `dialog.setContent(maybe);` | setContent(maybe): the content throws on null now | clearContent() to empty the container |
| test/sample/CustomGauge.java:17 | `public void calculateMinMaxSize() {` | measure() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/CustomGauge.java:23 | `public void onChangeSize() {` | onLayout() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/Hooks.java:12 | `public void calculateMinMaxSize() {` | measure() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/Hooks.java:17 | `public void onChangeSize() {` | onLayout() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/Hooks.java:22 | `public void setSize(final Vector2f size) {` | setSize() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/Hooks.java:27 | `public void setOrigin(final Vector2f origin) {` | setOrigin() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/Hooks.java:32 | `public void systemDraw(final DrawProperty displayProp) {` | systemDraw() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/Hooks.java:37 | `public Alignment getChildAlign() {` | getChildAlign() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/Hooks.java:42 | `public boolean onEventInput(final EventInput event) {` | onEventInput() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/Hooks.java:66 | `public void setSize(final Vector2f size) {` | setSize() is protected in ewol now, but this method implements an interface method: it stays public | a caller of the widget through that interface still compiles; a caller on the widget itself is flagged by javac |
| test/sample/Hooks.java:74 | `public void setOffset(final Vector2f offset) {` | setOffset() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/Hooks.java:82 | `public Widget getWidgetAtPos(final Vector2f pos) {` | getWidgetAtPos() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/Placer.java:18 | `public void onChangeSize() {` | onLayout() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/Placer.java:34 | `pieces.get(2).setOrigin(this.origin);` | pieces.get(2).setOrigin / setSize / onChangeSize in a row: the receiver or an argument is not simple (a call, a side effect, the receiver itself read), so it is not rewritten | placeChild(pieces.get(2), origin, size); (protected static helper of Widget: origin, size, then its layout) |
| test/sample/Placer.java:37 | `first.setOrigin(next());` | first.setOrigin / setSize / onChangeSize in a row: the receiver or an argument is not simple (a call, a side effect, the receiver itself read), so it is not rewritten | placeChild(first, origin, size); (protected static helper of Widget: origin, size, then its layout) |
| test/sample/Placer.java:40 | `second.setSize(second.getSize());` | second.setOrigin / setSize / onChangeSize in a row: the receiver or an argument is not simple (a call, a side effect, the receiver itself read), so it is not rewritten | placeChild(second, origin, size); (protected static helper of Widget: origin, size, then its layout) |
| test/sample/Placer.java:43 | `this.head.setOrigin(this.origin);` | this.head.setOrigin / setSize / onChangeSize in a row: comments between the statements, so it is not rewritten | placeChild(this.head, origin, size); (protected static helper of Widget: origin, size, then its layout) |
| test/sample/Remodel.java:61 | `final Widget part = select.getChildWidgets().get(0);` | getChildWidgets() of a compound widget gives nothing now (its part is its own, and the application cannot reach it) | the result is empty: what was looked for in it is what the application gave the widget (Section.add, Select.items, RadioGroup.add...) |
| test/sample/Remodel.java:62 | `for (final Widget child : number.getChildWidgets()) {` | getChildWidgets() of a compound widget gives nothing now (its part is its own, and the application cannot reach it) | the result is empty: what was looked for in it is what the application gave the widget (Section.add, Select.items, RadioGroup.add...) |
| test/sample/Screen.java:22 | `box.setSubWidget(label);` | setSubWidget(label): the content throws on null now | clearContent() to empty the container |
| test/sample/Screen.java:23 | `box.child(label);` | child(label): the content throws on null now | clearContent() to empty the container |
| test/sample/Screen.java:40 | `window.setSubWidget(split);` | setSubWidget(split): the content throws on null now | clearContent() to empty the container |
| test/sample/TwoPanes.java:10 | `public void calculateMinMaxSize() {` | measure() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |
| test/sample/TwoPanes.java:19 | `public void onChangeSize() {` | onLayout() is protected in ewol now: this public override goes back to protected | a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead |

## REWRITTEN sites

| site | rule | old code | new code |
|---|---|---|---|
| test/sample/Captures.java:24 | rename.subWidgetRemoveAll->clear | `column.subWidgetRemoveAll();` | `column.clear();` |
| test/sample/Captures.java:57 | rename.subWidgetRemove->remove | `subWidgetRemove(widget);` | `remove(widget);` |
| test/sample/Captures.java:66 | declaration.subWidgetRemoveAll->clear | `public void subWidgetRemoveAll() {` | `public void clear() {` |
| test/sample/Captures.java:67 | rename.subWidgetRemoveAll->clear | `super.subWidgetRemoveAll();` | `super.clear();` |
| test/sample/Captures.java:71 | rename.subWidgetRemoveAll->clear | `subWidgetRemoveAll();` | `clear();` |
| test/sample/Captures.java:72 | rename.subWidgetRemoveAll->clear | `this.subWidgetRemoveAll ();` | `this.clear ();` |
| test/sample/Captures.java:83 | rename.calculateMinMaxSize->measure | `super.calculateMinMaxSize();` | `super.measure();` |
| test/sample/Captures.java:90 | declaration.calculateMinMaxSize->measure, public->protected | `public void calculateMinMaxSize () {` | `protected void measure () {` |
| test/sample/Captures.java:91 | rename.calculateMinMaxSize->measure | `super.calculateMinMaxSize ();` | `super.measure ();` |
| test/sample/Captures.java:96 | declaration.onChangeSize->onLayout, public->protected | `public void /* onChangeSize( */ onChangeSize () {` | `protected void /* onChangeSize( */ onLayout () {` |
| test/sample/Captures.java:97 | rename.onChangeSize->onLayout | `super.onChangeSize();` | `super.onLayout();` |
| test/sample/Contents.java:24 | clear.setSubWidget(null)->clearContent() | `box.setSubWidget(null);` | `box.clearContent();` |
| test/sample/Contents.java:25 | clear.child(null)->clearContent() | `box.child(null);` | `box.clearContent();` |
| test/sample/Contents.java:26 | clear.content(null)->clearContent() | `scroll.content(null);` | `scroll.clearContent();` |
| test/sample/Contents.java:27 | clear.setSubWidget(null)->clearContent() | `window.setSubWidget(null);` | `window.clearContent();` |
| test/sample/Contents.java:28 | clear.content(null)->clearContent() | `window.content(null);` | `window.clearContent();` |
| test/sample/Contents.java:29 | clear.content(null)->clearContent() | `popup.content(null);` | `popup.clearContent();` |
| test/sample/Contents.java:30 | clear.setContent(null)->clearContent() | `dialog.setContent(null);` | `dialog.clearContent();` |
| test/sample/Contents.java:31 | template.subWidgetUnLink->clearContent() | `box.subWidgetUnLink();` | `box.clearContent();` |
| test/sample/Contents.java:34 | rename.setSubWidget->setContent | `box.setSubWidget(maybe);` | `box.setContent(maybe);` |
| test/sample/Contents.java:35 | rename.child->content | `box.child(box.getSubWidget());` | `box.content(box.getSubWidget());` |
| test/sample/Contents.java:35 | rename.getSubWidget->getContent | `box.child(box.getSubWidget());` | `box.child(box.getContent());` |
| test/sample/Contents.java:36 | rename.setSubWidget->setContent | `box.setSubWidget(new Label("x"));` | `box.setContent(new Label("x"));` |
| test/sample/Contents.java:37 | rename.setSubWidget->setContent | `box.setSubWidget(label);` | `box.setContent(label);` |
| test/sample/CustomGauge.java:12 | rename.markToRedraw->requestRedraw | `markToRedraw();` | `requestRedraw();` |
| test/sample/CustomGauge.java:13 | rename.requestUpdateSize->requestLayout | `requestUpdateSize();` | `requestLayout();` |
| test/sample/CustomGauge.java:17 | declaration.calculateMinMaxSize->measure, public->protected | `public void calculateMinMaxSize() {` | `protected void measure() {` |
| test/sample/CustomGauge.java:18 | rename.calculateMinMaxSize->measure | `super.calculateMinMaxSize();` | `super.measure();` |
| test/sample/CustomGauge.java:23 | declaration.onChangeSize->onLayout, public->protected | `public void onChangeSize() {` | `protected void onLayout() {` |
| test/sample/CustomGauge.java:24 | rename.onChangeSize->onLayout | `super.onChangeSize();` | `super.onLayout();` |
| test/sample/CustomGauge.java:29 | rename.needRedraw->consumeRedraw | `if (!needRedraw()) {` | `if (!consumeRedraw()) {` |
| test/sample/CustomGauge.java:35 | declaration.autoDestroy->onDispose | `protected void autoDestroy() {` | `protected void onDispose() {` |
| test/sample/CustomGauge.java:36 | rename.autoDestroy->onDispose | `super.autoDestroy();` | `super.onDispose();` |
| test/sample/CustomGauge.java:40 | rename.keepFocus->requestFocus | `keepFocus();` | `requestFocus();` |
| test/sample/CustomGauge.java:41 | template.keepFocusFromKeyboard->requestFocus(FocusCause.KEYBOARD) | `keepFocusFromKeyboard();` | `requestFocus(FocusCause.KEYBOARD);` |
| test/sample/Fields.java:19 | field.propertyCanFocus=->setFocusable | `this.propertyCanFocus = true;` | `this.setFocusable(true);` |
| test/sample/Fields.java:20 | field.propertyTabStop=->setTabStop | `propertyTabStop = false;` | `setTabStop(false);` |
| test/sample/Fields.java:21 | field.propertyStretch=->setStretch | `this.propertyStretch = other.propertyStretch;` | `this.setStretch(other.propertyStretch);` |
| test/sample/Fields.java:22 | field.propertyStretch=->setStretch | `other.propertyStretch = true;` | `other.setStretch(true);` |
| test/sample/Fields.java:23 | field.propertyHide=literal->setVisible | `this.propertyHide = true;` | `this.setVisible(false);` |
| test/sample/Fields.java:24 | field.propertyHide=literal->setVisible | `propertyHide = false;` | `setVisible(true);` |
| test/sample/Fields.java:25 | field.propertyHide->!isVisible() | `this.propertyHide = other.propertyHide;` | `this.propertyHide = !other.isVisible();` |
| test/sample/Fields.java:26 | field.propertyHide->!isVisible() | `final boolean hidden = this.propertyHide;` | `final boolean hidden = !this.isVisible();` |
| test/sample/Fields.java:27 | field.!propertyHide->isVisible() | `final boolean shown = !this.propertyHide;` | `final boolean shown = this.isVisible();` |
| test/sample/Fields.java:28 | field.propertyCanFocus->isFocusable() | `if (propertyCanFocus && !other.propertyHide) {` | `if (isFocusable() && !other.propertyHide) {` |
| test/sample/Fields.java:28 | field.!propertyHide->isVisible() | `if (propertyCanFocus && !other.propertyHide) {` | `if (propertyCanFocus && other.isVisible()) {` |
| test/sample/Fields.java:29 | rename.markToRedraw->requestRedraw | `markToRedraw();` | `requestRedraw();` |
| test/sample/Fields.java:48 | field.destroy->isDisposed() | `final boolean gone = this.destroy;` | `final boolean gone = this.isDisposed();` |
| test/sample/Fields.java:49 | field.name->getId() | `final String id = this.name;` | `final String id = this.getId();` |
| test/sample/Fields.java:50 | field.parent.get()->getParentObject() | `final EwolObject up = this.parent.get();` | `final EwolObject up = this.getParentObject();` |
| test/sample/Fields.java:55 | field.name->getId() | `final String shared = other.name;` | `final String shared = other.getId();` |
| test/sample/Fields.java:72 | rename.getId->getUid | `return this.name + this.parent + this.destroy + super.getId();` | `return this.name + this.parent + this.destroy + super.getUid();` |
| test/sample/Fields.java:76 | field.name->getId() | `return super.name;` | `return super.getId();` |
| test/sample/Fields.java:92 | rename.getName->getId | `final String n = author.getName();` | `final String n = author.getId();` |
| test/sample/Fields.java:99 | field.propertyColor=->setBackground | `this.propertyColor = color;` | `this.setBackground(color);` |
| test/sample/Fields.java:101 | field.propertyColor=->setBackground | `this.propertyColor = old;` | `this.setBackground(old);` |
| test/sample/Hooks.java:12 | declaration.calculateMinMaxSize->measure, public->protected | `public void calculateMinMaxSize() {` | `protected void measure() {` |
| test/sample/Hooks.java:13 | rename.calculateMinMaxSize->measure | `super.calculateMinMaxSize();` | `super.measure();` |
| test/sample/Hooks.java:17 | declaration.onChangeSize->onLayout, public->protected | `public void onChangeSize() {` | `protected void onLayout() {` |
| test/sample/Hooks.java:18 | rename.onChangeSize->onLayout | `super.onChangeSize();` | `super.onLayout();` |
| test/sample/Hooks.java:22 | declaration.setSize public->protected | `public void setSize(final Vector2f size) {` | `protected void setSize(final Vector2f size) {` |
| test/sample/Hooks.java:27 | declaration.setOrigin public->protected | `public void setOrigin(final Vector2f origin) {` | `protected void setOrigin(final Vector2f origin) {` |
| test/sample/Hooks.java:32 | declaration.systemDraw public->protected | `public void systemDraw(final DrawProperty displayProp) {` | `protected void systemDraw(final DrawProperty displayProp) {` |
| test/sample/Hooks.java:37 | declaration.getChildAlign public->protected | `public Alignment getChildAlign() {` | `protected Alignment getChildAlign() {` |
| test/sample/Hooks.java:42 | declaration.onEventInput public->protected | `public boolean onEventInput(final EventInput event) {` | `protected boolean onEventInput(final EventInput event) {` |
| test/sample/Hooks.java:74 | declaration.setOffset public->protected | `public void setOffset(final Vector2f offset) {` | `protected void setOffset(final Vector2f offset) {` |
| test/sample/Hooks.java:82 | declaration.getWidgetAtPos public->protected | `public Widget getWidgetAtPos(final Vector2f pos) {` | `protected Widget getWidgetAtPos(final Vector2f pos) {` |
| test/sample/Placer.java:18 | declaration.onChangeSize->onLayout, public->protected | `public void onChangeSize() {` | `protected void onLayout() {` |
| test/sample/Placer.java:19 | rename.getSubWidgets->getChildren | `final List<Widget> pieces = this.getSubWidgets();` | `final List<Widget> pieces = this.getChildren();` |
| test/sample/Placer.java:23 | placement.setOrigin+setSize+onChangeSize->placeChild | `first.setOrigin(this.origin);` | `placeChild(first, this.origin, this.size);` |
| test/sample/Placer.java:26 | placement.setOrigin+setSize+onChangeSize->placeChild | `second.setSize(new Vector2f(this.size.x() / 2, this.size.y()));` | `placeChild(second, this.origin, new Vector2f(this.size.x() / 2, this.size.y()));` |
| test/sample/Placer.java:30 | placement.setOrigin+setSize+onChangeSize->placeChild | `this.head.setOrigin(this.origin);` | `placeChild(this.head, this.origin, new Vector2f(this.size.x() / this.getChildren().size(), this.size.y()));` |
| test/sample/Placer.java:31 | field.subWidget->getChildren() | `this.head.setSize(new Vector2f(this.size.x() / this.subWidget.size(), this.size.y()));` | `this.head.setSize(new Vector2f(this.size.x() / this.getChildren().size(), this.size.y()));` |
| test/sample/Placer.java:50 | rename.requestUpdateSize->requestLayout | `requestUpdateSize();` | `requestLayout();` |
| test/sample/Remodel.java:39 | panel(null)->panel() | `final Box empty = Box.panel(null);` | `final Box empty = Box.panel();` |
| test/sample/Remodel.java:41 | replace(a, null)->remove(a) | `column.subWidgetReplace(first, null);` | `column.remove(first);` |
| test/sample/Remodel.java:42 | rename.subWidgetReplace->replace | `column.subWidgetReplace(first, second);` | `column.replace(first, second);` |
| test/sample/Remodel.java:43 | replace(a, null)->remove(a) | `column.subWidgetReplace(first, null);` | `column.remove(first);` |
| test/sample/Remodel.java:61 | rename.getChildWidgets->getChildren | `final Widget part = select.getChildWidgets().get(0);` | `final Widget part = select.getChildren().get(0);` |
| test/sample/Remodel.java:62 | rename.getChildWidgets->getChildren | `for (final Widget child : number.getChildWidgets()) {` | `for (final Widget child : number.getChildren()) {` |
| test/sample/Remodel.java:63 | rename.markToRedraw->requestRedraw | `child.markToRedraw();` | `child.requestRedraw();` |
| test/sample/Remodel.java:65 | rename.getChildWidgets->getChildren | `final List<Widget> kept = box.getChildWidgets();` | `final List<Widget> kept = box.getChildren();` |
| test/sample/Remodel.java:66 | rename.getChildWidgets->getChildren | `final int count = column.getChildWidgets().size();` | `final int count = column.getChildren().size();` |
| test/sample/Remodel.java:67 | rename.getChildWidgets->getChildren | `final Widget row = column.getChildWidgets().get(0);` | `final Widget row = column.getChildren().get(0);` |
| test/sample/Screen.java:17 | rename.subWidgetAdd->add | `panel.subWidgetAdd(label);` | `panel.add(label);` |
| test/sample/Screen.java:19 | template.subWidgetAddStart->insert(0, w) | `panel.subWidgetAddStart(new Label("first"));` | `panel.insert(0, new Label("first"));` |
| test/sample/Screen.java:20 | rename.subWidgetRemove->remove | `panel.subWidgetRemove(label);` | `panel.remove(label);` |
| test/sample/Screen.java:21 | rename.subWidgetRemoveAll->clear | `panel.subWidgetRemoveAll();` | `panel.clear();` |
| test/sample/Screen.java:22 | rename.setSubWidget->setContent | `box.setSubWidget(label);` | `box.setContent(label);` |
| test/sample/Screen.java:23 | rename.child->content | `box.child(label);` | `box.content(label);` |
| test/sample/Screen.java:24 | rename.getSubWidget->getContent | `final Widget inside = box.getSubWidget();` | `final Widget inside = box.getContent();` |
| test/sample/Screen.java:25 | template.subWidgetRemove->clearContent() | `box.subWidgetRemove();` | `box.clearContent();` |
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
| test/sample/TwoPanes.java:10 | declaration.calculateMinMaxSize->measure, public->protected | `public void calculateMinMaxSize() {` | `protected void measure() {` |
| test/sample/TwoPanes.java:11 | rename.calculateMinMaxSize->measure | `super.calculateMinMaxSize();` | `super.measure();` |
| test/sample/TwoPanes.java:12 | field.subWidget->getChildren() | `for (final Widget piece : this.subWidget) {` | `for (final Widget piece : this.getChildren()) {` |
| test/sample/TwoPanes.java:14 | rename.getCalculateMinSize->getMeasuredMinSize | `this.minSize = Vector2f.max(this.minSize, piece.getCalculateMinSize());` | `this.minSize = Vector2f.max(this.minSize, piece.getMeasuredMinSize());` |
| test/sample/TwoPanes.java:19 | declaration.onChangeSize->onLayout, public->protected | `public void onChangeSize() {` | `protected void onLayout() {` |
| test/sample/TwoPanes.java:20 | field.subWidget->getChildren() | `final int count = this.subWidget.size();` | `final int count = this.getChildren().size();` |
| test/sample/TwoPanes.java:21 | field.subWidget->getChildren() | `for (final Widget piece : this.subWidget) {` | `for (final Widget piece : this.getChildren()) {` |
| test/sample/TwoPanes.java:22 | placement.setOrigin+setSize+onChangeSize->placeChild | `piece.setOrigin(this.origin);` | `placeChild(piece, this.origin, new Vector2f(this.size.x() / count, this.size.y()));` |
