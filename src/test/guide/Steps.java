package guide;

import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Accordion;
import org.atriasoft.ewol.widget.Breadcrumb;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Pagination;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Stepper;
import org.atriasoft.ewol.widget.Window;

public final class Steps {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Ready");
		// an accordion: a header per section, one open at a time (multiple(true) lets several stay open)
		final Accordion faq = Accordion.create()
				.section("Shipping", Label.create("Orders leave within two days."))
				.section("Returns", "history", Label.create("Send it back within 30 days."))
				.section("Warranty", Column.of(Label.create("Two years."), CheckBox.create("Remind me")))
				.onToggle((index, open) -> status.setText("Section " + index + (open ? " opened" : " closed")));
		faq.setOpen(0, true);   // from the code: no event
		// a breadcrumb: the last item is where the user is; in a narrow window the middle ones fold into a menu
		final Breadcrumb path = Breadcrumb.create().onSelect(index -> status.setText("Go to item " + index));
		path.setItems(List.of(Breadcrumb.Item.of("Home", "home"), Breadcrumb.Item.of("Shop"),
				Breadcrumb.Item.of("Garden"), Breadcrumb.Item.of("Tools"), Breadcrumb.Item.of("Shovels")));
		// a pagination: the pages with ellipses, the keys Left/Right/Home/End, an optional page size
		final Pagination pages = Pagination.create().pageCount(20).page(5).showFirstLast(true)
				.pageSizes(List.of(10, 25, 50))
				.onPageChange(page -> status.setText("Page " + page))
				.onPageSize(size -> status.setText(size + " per page"));
		// a stepper: a wizard; the buttons use next() and previous(), which never emit
		final Stepper wizard = Stepper.create()
				.step("Account", "Who you are", "account")
				.step("Address", "Where to send it")
				.step("Payment")
				.onStepSelect(index -> status.setText("Step " + (index + 1) + " chosen"));
		final Row buttons = Row.of(Button.create("Back", wizard::previous), Button.create("Next", wizard::next)).gap(8);
		return Window.create("Steps").size(640, 560)
				.content(Column.of(faq, path, pages, wizard, buttons, status).gap(12).padding(12));
	}
}
