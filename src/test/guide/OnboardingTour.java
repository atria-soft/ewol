package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.tour.Tour;
import org.atriasoft.ewol.widget.tour.TourStep;

public final class OnboardingTour {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Not started").id("status");
		final TextField search = TextField.create().placeholder("Search").id("search");
		final Button save = Button.create("Save").id("save");
		// steps point at a widget, at an id (looked up when the step shows) or at nothing (centred in the window)
		final Tour tour = Tour.create()
				.step(TourStep.centered().title("Welcome").text("A short visit of this window."))
				.step(TourStep.at(search).title("Search").text("Type here to find anything."))
				.step(TourStep.at("save").title("Save").text("Your work is kept here.").nextText("Done"))
				.onStepChange(index -> status.setText("Step " + (index + 1)))   // only when the user moves, not from the code
				.onSkip(index -> status.setText("Left at step " + (index + 1)))
				.onFinish(() -> status.setText("Finished"));
		final Button start = Button.create("Start the tour", () -> tour.start()).id("start");
		return Window.create("Tour").size(560, 320)
				.content(Column.of(Row.of(search, Spacer.flex(), save), Spacer.flex(), status, start).gap(14).padding(14));
	}
}
