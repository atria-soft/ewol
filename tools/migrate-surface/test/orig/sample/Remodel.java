package sample;

import java.util.List;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.CheckMark;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.RadioMark;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.SelectPopup;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorField;
import org.atriasoft.ewol.widget.meta.filechooser.FilePreview;

/** The shapes of the last corrections: addRectangle, the compound widgets, the final classes, panel(null), replace(a, null). */
public class Remodel {
	public static void rectangles(final CompositingGC gc, final Vector2f position, final Vector2f stop, final Vector2f size, final Insets insets, final BorderRadius radius) {
		gc.addRectangle(position, stop, insets, radius);
		gc.addRectangle(position, position.add(size), insets, radius);
		gc.addRectangle(position, stop.less(position), insets, radius);
		gc.addRectangle(position, size);
		gc.addRectangle(position, size, new Vector2f(1, 1));
	}

	public static void panels(final Column column, final Label first, final Label second) {
		final Box empty = Box.panel(null);
		final Box full = Box.panel(first);
		column.subWidgetReplace(first, null);
		column.subWidgetReplace(first, second);
		column.subWidgetReplace(first, null);
	}

	public static void parts(final Select<String> select, final TextField text, final ColorField color, final CheckMark check, final RadioMark mark, final FilePreview preview,
			final Section section, final RadioGroup<String> group, final CheckBox box, final NumberField number, final Column column, final Label label) {
		select.setSubWidget(label);
		text.child(label);
		color.getSubWidget();
		check.setSubWidget(label);
		mark.child(label);
		preview.setSubWidget(label);
		section.getSubWidget();
		group.add(label);
		group.add("a");
		group.add("a", "A");
		group.add("a", label);
		group.remove("a");
		group.clear();
		final Widget part = select.getChildWidgets().get(0);
		for (final Widget child : number.getChildWidgets()) {
			child.markToRedraw();
		}
		final List<Widget> kept = box.getChildWidgets();
		final int count = column.getChildWidgets().size();
		final Widget row = column.getChildWidgets().get(0);
	}

	public static class MyNumber extends NumberField {
	}

	public static class MyList extends ListView<String> {
	}

	public static class MyTree extends TreeView<String> {
	}

	public static class MyPicker extends ColorPicker {
	}

	public static class MyPopup extends SelectPopup {
	}

	public static class MyBox extends Box {
	}

	public static Object anonymous() {
		return new ColorPicker() {
		};
	}
}
