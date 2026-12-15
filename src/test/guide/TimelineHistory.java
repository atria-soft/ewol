package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Timeline;
import org.atriasoft.ewol.widget.TimelineItem;
import org.atriasoft.ewol.widget.TimelineSide;
import org.atriasoft.ewol.widget.TimelineTone;
import org.atriasoft.ewol.widget.Window;

public final class TimelineHistory {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Choose an event").id("status");
		// a history: a dot per event on one line, the label (a date) on the other side, a tone and an icon as wanted
		final Timeline history = Timeline.create()
				.item("09:00", "Order received", "Paid by card")
				.item(TimelineItem.create("Packed").label("10:30").tone(TimelineTone.SUCCESS).icon("check"))
				.item(TimelineItem.create("Delayed").label("14:15").description("Waiting for the carrier")
						.tone(TimelineTone.WARNING))
				.contentSide(TimelineSide.ALTERNATE)
				.pending("Delivery")                               // one more event to come: a hollow dot, a dashed line
				.id("history")
				.onActivate(index -> status.setText("Event " + (index + 1)));   // makes the items clickable, one tab stop
		history.setItemTone(2, TimelineTone.DANGER);                 // a tone changes from the code
		// the same events side by side, in columns of 180 logical pixels; a long one goes in a ScrollView
		final Timeline years = Timeline.create().horizontal(true)
				.item("2024", "Founded").item("2025", "First release").item("2026", "Open source");
		return Window.create("Timeline").size(560, 520)
				.content(Column.of(history, ScrollView.create().content(years), status).gap(14).padding(14));
	}
}
