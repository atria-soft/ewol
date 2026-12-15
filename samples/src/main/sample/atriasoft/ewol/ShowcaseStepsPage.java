package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.widget.Accordion;
import org.atriasoft.ewol.widget.Breadcrumb;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Pagination;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.StepState;
import org.atriasoft.ewol.widget.Stepper;
import org.atriasoft.ewol.widget.Timeline;
import org.atriasoft.ewol.widget.TimelineItem;
import org.atriasoft.ewol.widget.TimelineSide;
import org.atriasoft.ewol.widget.TimelineTone;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.PopoverPosition;
import org.atriasoft.ewol.widget.tour.Tour;
import org.atriasoft.ewol.widget.tour.TourStep;

/**
 * Steps and places: an accordion (one section open, or several), a breadcrumb that folds its middle items into a menu
 * when it is short of room, a pagination (ellipses, compact, page sizes), a wizard driven by a stepper, timelines, and a
 * tour of the page.
 */
final class ShowcaseStepsPage extends ShowcasePage {
	private static final float CRUMB_MAX = 640.0f;
	private static final float CRUMB_MIN = 140.0f;

	@Override
	void fill(final List<Widget> sections) {
		sections.add(accordionSection());
		sections.add(breadcrumbSection());
		sections.add(paginationSection());
		sections.add(wizardSection());
		sections.add(timelineSection());
		sections.add(tourSection());
	}

	private static Widget tourSection() {
		final Label told = Label.muted(tr("showcase.steps.events.none"));
		final Button start = Button.create(tr("showcase.steps.tour.start")).variant(ButtonVariant.PRIMARY).id("showcaseTourStart");
		// steps by id (the widgets of the sections above, looked up when each step shows), centred, and by widget
		final Tour tour = Tour.create()
				.step(TourStep.centered().title(tr("showcase.steps.tour.welcome")).text(tr("showcase.steps.tour.welcome.text")))
				.step(TourStep.at("showcaseFaq").title(tr("showcase.steps.tour.faq")).text(tr("showcase.steps.tour.faq.text")))
				.step(TourStep.at("showcaseCrumb").title(tr("showcase.steps.tour.crumb")).text(tr("showcase.steps.tour.crumb.text")))
				.step(TourStep.at("showcaseWizard").title(tr("showcase.steps.tour.wizard")).text(tr("showcase.steps.tour.wizard.text")))
				.step(TourStep.at(start).title(tr("showcase.steps.tour.again")).text(tr("showcase.steps.tour.again.text"))
						.position(PopoverPosition.TOP).nextText(tr("showcase.steps.tour.done")))
				.onStepChange(index -> told.setText(tr("showcase.steps.events.tourStep", index + 1)))
				.onFinish(() -> told.setText(tr("showcase.steps.events.tourFinish")))
				.onSkip(index -> told.setText(tr("showcase.steps.events.tourSkip", index + 1)));
		start.onClick(() -> tour.start());
		return section(tr("showcase.steps.tour"), start, told);
	}

	private static Widget accordionSection() {
		final Label told = Label.muted(tr("showcase.steps.events.none"));
		final Accordion faq = Accordion.create()
				.section(tr("showcase.steps.faq.shipping"), Label.create(tr("showcase.steps.faq.shipping.text")))
				.section(tr("showcase.steps.faq.returns"), "history", Label.create(tr("showcase.steps.faq.returns.text")))
				.section(tr("showcase.steps.faq.warranty"), stack(Label.create(tr("showcase.steps.faq.warranty.text")),
						CheckBox.create(tr("showcase.steps.faq.remind"))))
				.section(tr("showcase.steps.faq.gift"), Label.create(tr("showcase.steps.faq.gift.text")))
				.onToggle((index, open) -> told.setText(tr(open ? "showcase.steps.events.opened" : "showcase.steps.events.closed", index + 1)));
		faq.setSectionDisabled(3, true);
		faq.setOpen(0, true);
		faq.minWidth(460);
		faq.id("showcaseFaq");
		final CheckBox several = CheckBox.create(tr("showcase.steps.multiple"));
		several.onChange(faq::setMultiple);
		final CheckBox keepOne = CheckBox.create(tr("showcase.steps.keepone"));
		keepOne.onChange(keep -> faq.setAllowAllClosed(!keep));
		return section(tr("showcase.steps.accordion"), faq, row(several, keepOne), told);
	}

	private static Widget breadcrumbSection() {
		final Label told = Label.muted(tr("showcase.steps.events.none"));
		final Breadcrumb path = Breadcrumb.create().onSelect(index -> told.setText(tr("showcase.steps.events.crumb", index + 1)));
		path.setItems(List.of(Breadcrumb.Item.of(tr("showcase.steps.crumb.home"), "home"),
				Breadcrumb.Item.of(tr("showcase.steps.crumb.projects")), Breadcrumb.Item.of(tr("showcase.steps.crumb.atria")),
				Breadcrumb.Item.of(tr("showcase.steps.crumb.ewol")), Breadcrumb.Item.of(tr("showcase.steps.crumb.widgets")),
				Breadcrumb.Item.of(tr("showcase.steps.crumb.breadcrumb"))));
		path.maxWidth(CRUMB_MAX);
		path.id("showcaseCrumb");
		final Slider width = Slider.create().range(CRUMB_MIN, CRUMB_MAX).value(CRUMB_MAX);
		width.onChange(value -> path.setMaxWidth(value.floatValue()));
		width.minWidth(220);
		return section(tr("showcase.steps.breadcrumb"), path, field(tr("showcase.steps.crumb.width"), width), told);
	}

	private static Widget paginationSection() {
		final Label told = Label.muted(tr("showcase.steps.events.none"));
		final Pagination full = Pagination.create().pageCount(20).page(5).showFirstLast(true)
				.pageSizes(List.of(10, 25, 50))
				.onPageChange(page -> told.setText(tr("showcase.steps.events.page", page)))
				.onPageSize(size -> told.setText(tr("showcase.steps.events.size", size)));
		final Pagination compact = Pagination.create().pageCount(20).page(3).compact(true)
				.onPageChange(page -> told.setText(tr("showcase.steps.events.page", page)));
		final Pagination wide = Pagination.create().pageCount(40).page(20).siblingCount(2)
				.onPageChange(page -> told.setText(tr("showcase.steps.events.page", page)));
		return section(tr("showcase.steps.pagination"), full, compact, wide, told);
	}

	private static Widget wizardSection() {
		final Label told = Label.muted(tr("showcase.steps.events.none"));
		final Stepper wizard = Stepper.create()
				.step(tr("showcase.steps.wizard.account"), tr("showcase.steps.wizard.account.text"))
				.step(tr("showcase.steps.wizard.address"), tr("showcase.steps.wizard.address.text"))
				.step(tr("showcase.steps.wizard.payment"), tr("showcase.steps.wizard.payment.text"))
				.step(tr("showcase.steps.wizard.done"), null, "check")
				.onStepSelect(index -> told.setText(tr("showcase.steps.events.step", index + 1)));
		wizard.id("showcaseWizard");
		final Button back = Button.create(tr("showcase.steps.back"), wizard::previous);
		final Button next = Button.create(tr("showcase.steps.next"), wizard::next);
		final CheckBox linear = CheckBox.create(tr("showcase.steps.linear"));
		linear.onChange(wizard::setLinear);
		final CheckBox failed = CheckBox.create(tr("showcase.steps.failed"));
		failed.onChange(error -> wizard.setStepState(2, error ? StepState.ERROR : null));
		final Stepper vertical = Stepper.create().vertical(true)
				.step(tr("showcase.steps.order.cart"), tr("showcase.steps.order.cart.text"))
				.step(tr("showcase.steps.order.ship"), tr("showcase.steps.order.ship.text"))
				.step(tr("showcase.steps.order.arrive"));
		vertical.setCurrent(1);
		return section(tr("showcase.steps.wizard"), wizard, buttons(back, next), row(linear, failed), told,
				Label.heading(tr("showcase.steps.vertical")), vertical);
	}

	private static Widget timelineSection() {
		final Label told = Label.muted(tr("showcase.steps.events.none"));
		final Timeline history = Timeline.create().contentSide(TimelineSide.ALTERNATE)
				.item(tr("showcase.steps.history.t1"), tr("showcase.steps.history.order"), tr("showcase.steps.history.order.text"))
				.item(TimelineItem.create(tr("showcase.steps.history.packed")).label(tr("showcase.steps.history.t2"))
						.tone(TimelineTone.SUCCESS).icon("check"))
				.item(TimelineItem.create(tr("showcase.steps.history.delayed")).label(tr("showcase.steps.history.t3"))
						.description(tr("showcase.steps.history.delayed.text")).tone(TimelineTone.WARNING))
				.pending(tr("showcase.steps.history.delivery"));
		final CheckBox reversed = CheckBox.create(tr("showcase.steps.history.reverse"));
		reversed.onChange(history::setReverse);
		final CheckBox waiting = CheckBox.create(tr("showcase.steps.history.pending")).checked(true);
		waiting.onChange(on -> history.setPending(on ? tr("showcase.steps.history.delivery") : null));
		final Timeline years = Timeline.create().horizontal(true)
				.item(tr("showcase.steps.years.y1"), tr("showcase.steps.years.start"), tr("showcase.steps.years.start.text"))
				.item(tr("showcase.steps.years.y2"), tr("showcase.steps.years.grow"), tr("showcase.steps.years.grow.text"))
				.item(tr("showcase.steps.years.y3"), tr("showcase.steps.years.ship"), tr("showcase.steps.years.ship.text"))
				.item(tr("showcase.steps.years.y4"), tr("showcase.steps.years.stable"), tr("showcase.steps.years.stable.text"));
		final Timeline clickable = Timeline.create().contentSide(TimelineSide.AFTER)
				.item(tr("showcase.steps.history.t1"), tr("showcase.steps.history.order"))
				.item(tr("showcase.steps.history.t2"), tr("showcase.steps.history.packed"))
				.item(tr("showcase.steps.history.t3"), tr("showcase.steps.history.delayed"))
				.onActivate(index -> told.setText(tr("showcase.steps.events.event", index + 1)));
		return section(tr("showcase.steps.timeline"), history, row(reversed, waiting),
				Label.heading(tr("showcase.steps.horizontal")), ScrollView.create().content(years),
				Label.heading(tr("showcase.steps.activatable")), clickable, told);
	}
}
