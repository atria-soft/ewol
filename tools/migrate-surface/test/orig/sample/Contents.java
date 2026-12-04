package sample;

import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.PromptDialog;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.FileChooser;

/** The content of the single-child containers (null is not accepted any more) and the compound widgets (no children API). */
public class Contents {
	public static void single(final Box box, final ScrollView scroll, final Window window, final Popup popup, final Dialog dialog, final Widget maybe, final Label label) {
		box.setSubWidget(null);
		box.child(null);
		scroll.content(null);
		window.setSubWidget(null);
		window.content(null);
		popup.content(null);
		dialog.setContent(null);
		box.subWidgetUnLink();
		final Box chained = box.child(null);
		final Window shown = window.content(null);
		box.setSubWidget(maybe);
		box.child(box.getSubWidget());
		box.setSubWidget(new Label("x"));
		box.setSubWidget(label);
		popup.content(maybe);
		dialog.setContent(maybe);
	}

	public static void compound(final Select<String> select, final CheckBox check, final ColorPicker picker, final Form form, final Section section, final NumberField number,
			final RadioGroup<String> group, final PromptDialog prompt, final ColorPickerDialog colors, final FileChooser files, final Label label) {
		select.setSubWidget(label);
		select.child(label);
		select.getSubWidget();
		check.setSubWidget(label);
		check.child(label);
		picker.setSubWidget(label);
		form.setSubWidget(label);
		form.child(label);
		final Widget body = form.getSubWidget();
		section.setSubWidget(label);
		section.child(label);
		section.add(label);
		number.subWidgetAdd(label);
		number.add(label);
		number.subWidgetRemoveAll();
		number.getSubWidgets();
		group.subWidgetAdd(label);
		group.subWidgetRemove(label);
		group.subWidgetRemoveAll();
		group.add("a", "A");
		group.remove("a");
		group.clear();
		prompt.content(label);
		prompt.setContent(label);
		colors.content(label);
		files.setContent(label);
	}

	/** The same calls without a receiver, in a subclass of a compound widget. */
	public static class MySelect extends Select<String> {
		public void fill(final Label label) {
			setSubWidget(label);
			this.child(label);
		}
	}
}
