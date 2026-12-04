# New pieces migration report (lot 6)

- roots: test
- options: dry-run=false
- files scanned: 4 (excluded: 0), files changed: 3
- javac errors while attributing (type resolution may be degraded around them): 0
- edit conflicts dropped: 0
- REWRITTEN sites: 39; UNDECIDED sites (code left as it is): 8; NOTE sites (to check by hand): 4

## Counts per rule

| rule | count |
|---|---|
| factory.RadioGroup.horizontal()->RadioGroup.<String>horizontal() | 1 |
| factory.RadioGroup.vertical()->RadioGroup.<String>vertical() | 1 |
| factory.Select.create()->Select.<String>create() | 2 |
| new.Select->Select<String> | 1 |
| note.Select.addItem(non-literal) | 2 |
| note.Select.items(non-literal) | 1 |
| note.Select.setItems(non-literal) | 1 |
| rename.addItem->add | 4 |
| rename.addRadio(String)->add(String) | 3 |
| rename.clearItems->clear | 1 |
| rename.getSelected->getSelectedRadio | 1 |
| rename.getSelectedValue->getValue | 2 |
| rename.item->add | 3 |
| rename.removeItem->removeAt | 1 |
| rename.selectedValue->value | 1 |
| rename.setSelectedValue->setValue | 2 |
| rename.setSelectedValue->setValue (reference) | 1 |
| rename.setWindows->show | 1 |
| swap.Ewol.run(application, args)->run(args, application) | 1 |
| type.RadioGroup->RadioGroup<?> | 1 |
| type.RadioGroup->RadioGroup<String> | 4 |
| type.Select->Select<String> | 8 |
| undecided.Ewol.run(application, args) | 1 |
| undecided.RadioGroup.CHANGE | 1 |
| undecided.Select.CHANGE | 1 |
| undecided.addRadio(RadioButton) | 1 |
| undecided.addRadioWidget | 1 |
| undecided.override.addItem | 1 |
| undecided.periodicCall | 1 |
| undecided.setWindows(null) | 1 |

## UNDECIDED sites

| site | old code | reason | suggestion |
|---|---|---|---|
| test/t/CitySelect.java:12 | `@Override` | Select.addItem is gone: this method overrides nothing now | add(T) (fluent) |
| test/t/Screens.java:41 | `this.mode.addRadio(new RadioButton("Slow"));` | a radio is made by the group, with a value | add(value, content): the content of the RadioButton, and the value the group gives back (getValue, onChange) |
| test/t/Screens.java:42 | `this.mode.addRadioWidget(content);` | a radio is made by the group, with a value | add(value, widget): the value the group gives back (getValue, onChange; the old CHANGE gave null for it) |
| test/t/Screens.java:53 | `this.quality.subscribe(Select.CHANGE, (final String text) -> System.out.println(text));` | Select.CHANGE carries an Object now (a static constant has no T) | onChange(Consumer<? super T>) gives the value typed; subscribe(Select.CHANGE, (Object value) -> ...) keeps a Subscription |
| test/t/Screens.java:54 | `this.mode.subscribe(RadioGroup.CHANGE, (final String text) -> System.out.println(text));` | RadioGroup.CHANGE carries an Object now (a static constant has no T) | onChange(Consumer<? super T>) gives the value typed; subscribe(RadioGroup.CHANGE, (Object value) -> ...) keeps a Subscription |
| test/t/Screens.java:61 | `Ewol.getContext().setWindows(null);` | show(null) throws: an application shows a window | show the next window (show(window)) instead of none |
| test/t/Starter.java:14 | `return Ewol.run(new EwolApplication() {` | Ewol.run takes the arguments first now | Ewol.run(args, application): swap the two arguments by hand |
| test/t/Ticker.java:13 | `this.handle = EwolObject.getObjectManager().periodicCall.connect(this, Ticker::tick);` | the frame tick of the ObjectManager is gone: widget.every(Duration.ofMillis(100), action) if the action refreshes this widget (the widget holds the timer, it runs only while the widget is in the displayed window and stops with destroy(): nothing to unsubscribe), Ewol.every(Duration.ofMillis(100), action) + unsubscribe() for a timer of the application (the Subscription it returns, kept where the Connection was, unsubscribed where it was closed: the timer holds its action, so what the action captures, until then). Both run on the UI thread, with the old period (Duration.ZERO: every frame) | this.every(Duration.ofMillis(100), this::markToRedraw) (a widget), or Ewol.every(Duration.ofMillis(100), action) |

## NOTE sites

| site | old code | note | suggestion |
|---|---|---|---|
| test/t/CitySelect.java:14 | `super.addItem(item.trim());` | a null item (or, for setItems, a null list) was ignored here and the item skipped; it throws an IllegalArgumentException now (an item is never null: null is the value of no selection), so check that this argument cannot be null | a non-null argument: filter the nulls out first (list.stream().filter(Objects::nonNull).toList()) |
| test/t/Screens.java:66 | `this.quality.addItem(maybeNull);` | a null item (or, for setItems, a null list) was ignored here and the item skipped; it throws an IllegalArgumentException now (an item is never null: null is the value of no selection), so check that this argument cannot be null | a non-null argument: filter the nulls out first (list.stream().filter(Objects::nonNull).toList()) |
| test/t/Screens.java:67 | `this.quality.setItems(list);` | a null item (or, for setItems, a null list) was ignored here and the item skipped; it throws an IllegalArgumentException now (an item is never null: null is the value of no selection), so check that this argument cannot be null | a non-null argument: filter the nulls out first (list.stream().filter(Objects::nonNull).toList()) |
| test/t/Screens.java:68 | `this.quality.items("a", maybeNull);` | a null item (or, for setItems, a null list) was ignored here and the item skipped; it throws an IllegalArgumentException now (an item is never null: null is the value of no selection), so check that this argument cannot be null | a non-null argument: filter the nulls out first (list.stream().filter(Objects::nonNull).toList()) |

## REWRITTEN sites

| site | rule | old code | new code |
|---|---|---|---|
| test/t/CitySelect.java:6 | type.Select->Select<String> | `public class CitySelect extends Select {` | `Select<String>` |
| test/t/CitySelect.java:9 | rename.setSelectedValue->setValue | `setSelectedValue("Paris");` | `setValue("Paris");` |
| test/t/CitySelect.java:14 | rename.addItem->add | `super.addItem(item.trim());` | `super.add(item.trim());` |
| test/t/CitySelect.java:18 | rename.getSelectedValue->getValue | `return getSelectedValue();` | `return getValue();` |
| test/t/Screens.java:16 | type.Select->Select<String> | `private final Select quality = Select.create();` | `Select<String>` |
| test/t/Screens.java:16 | factory.Select.create()->Select.<String>create() | `private final Select quality = Select.create();` | `Select.<String>create()` |
| test/t/Screens.java:17 | type.RadioGroup->RadioGroup<String> | `private final RadioGroup mode = RadioGroup.vertical();` | `RadioGroup<String>` |
| test/t/Screens.java:17 | factory.RadioGroup.vertical()->RadioGroup.<String>vertical() | `private final RadioGroup mode = RadioGroup.vertical();` | `RadioGroup.<String>vertical()` |
| test/t/Screens.java:18 | type.Select->Select<String> | `private org.atriasoft.ewol.widget.Select full = null;` | `org.atriasoft.ewol.widget.Select<String>` |
| test/t/Screens.java:19 | type.Select->Select<String> | `private final List<Select> all = new ArrayList<>();` | `Select<String>` |
| test/t/Screens.java:20 | rename.setSelectedValue->setValue (reference) | `private final Consumer<String> setter = this.quality::setSelectedValue;` | `private final Consumer<String> setter = this.quality::setValue;` |
| test/t/Screens.java:22 | type.Select->Select<String> | `public Select build() {` | `Select<String>` |
| test/t/Screens.java:23 | type.Select->Select<String> | `final Select select = new Select();` | `Select<String>` |
| test/t/Screens.java:23 | new.Select->Select<String> | `final Select select = new Select();` | `Select<String>` |
| test/t/Screens.java:24 | rename.addItem->add | `select.addItem("Low");` | `select.add("Low");` |
| test/t/Screens.java:25 | rename.selectedValue->value | `select.item("High").selectedValue("High");` | `select.item("High").value("High");` |
| test/t/Screens.java:25 | rename.item->add | `select.item("High").selectedValue("High");` | `select.add("High").selectedValue("High");` |
| test/t/Screens.java:26 | rename.removeItem->removeAt | `select.removeItem(0);` | `select.removeAt(0);` |
| test/t/Screens.java:27 | rename.clearItems->clear | `select.clearItems();` | `select.clear();` |
| test/t/Screens.java:28 | rename.getSelectedValue->getValue | `final String value = select.getSelectedValue();` | `final String value = select.getValue();` |
| test/t/Screens.java:29 | rename.setSelectedValue->setValue | `select.setSelectedValue(value);` | `select.setValue(value);` |
| test/t/Screens.java:31 | type.Select->Select<String> | `final Select named = Select.create("a", "b");` | `Select<String>` |
| test/t/Screens.java:32 | type.Select->Select<String> | `final Select chained = Select.create().item("x").item("y");` | `Select<String>` |
| test/t/Screens.java:32 | rename.item->add | `final Select chained = Select.create().item("x").item("y");` | `final Select chained = Select.create().add("x").add("y");` |
| test/t/Screens.java:32 | rename.item->add | `final Select chained = Select.create().item("x").item("y");` | `final Select chained = Select.create().add("x").add("y");` |
| test/t/Screens.java:32 | factory.Select.create()->Select.<String>create() | `final Select chained = Select.create().item("x").item("y");` | `Select.<String>create()` |
| test/t/Screens.java:40 | rename.addRadio(String)->add(String) | `this.mode.addRadio("Fast");` | `this.mode.add("Fast");` |
| test/t/Screens.java:43 | type.RadioGroup->RadioGroup<String> | `final RadioGroup row = RadioGroup.horizontal().addRadio("A").addRadio("B");` | `RadioGroup<String>` |
| test/t/Screens.java:43 | rename.addRadio(String)->add(String) | `final RadioGroup row = RadioGroup.horizontal().addRadio("A").addRadio("B");` | `final RadioGroup row = RadioGroup.horizontal().add("A").add("B");` |
| test/t/Screens.java:43 | rename.addRadio(String)->add(String) | `final RadioGroup row = RadioGroup.horizontal().addRadio("A").addRadio("B");` | `final RadioGroup row = RadioGroup.horizontal().add("A").add("B");` |
| test/t/Screens.java:43 | factory.RadioGroup.horizontal()->RadioGroup.<String>horizontal() | `final RadioGroup row = RadioGroup.horizontal().addRadio("A").addRadio("B");` | `RadioGroup.<String>horizontal()` |
| test/t/Screens.java:44 | type.RadioGroup->RadioGroup<?> | `if (content instanceof RadioGroup) {` | `RadioGroup<?>` |
| test/t/Screens.java:45 | type.RadioGroup->RadioGroup<String> | `final RadioGroup cast = (RadioGroup) content;` | `RadioGroup<String>` |
| test/t/Screens.java:45 | type.RadioGroup->RadioGroup<String> | `final RadioGroup cast = (RadioGroup) content;` | `RadioGroup<String>` |
| test/t/Screens.java:49 | rename.getSelected->getSelectedRadio | `return this.mode.getSelected();` | `return this.mode.getSelectedRadio();` |
| test/t/Screens.java:60 | rename.setWindows->show | `Ewol.getContext().setWindows(window);` | `Ewol.getContext().show(window);` |
| test/t/Screens.java:66 | rename.addItem->add | `this.quality.addItem(maybeNull);` | `this.quality.add(maybeNull);` |
| test/t/Screens.java:70 | rename.addItem->add | `this.quality.addItem("literal");` | `this.quality.add("literal");` |
| test/t/Starter.java:10 | swap.Ewol.run(application, args)->run(args, application) | `return Ewol.run(new Starter(), args);` | `Ewol.run(args, new Starter())` |
