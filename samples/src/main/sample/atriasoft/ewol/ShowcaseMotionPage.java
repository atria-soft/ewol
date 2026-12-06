package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.PopoverPosition;

/**
 * The motion and the sounds of a theme: slow transitions between the states of buttons ({@code transition}), a glow
 * and a gradient that come in, a dialog and a popover that open with a fade and a scale ({@code open-animation}), and
 * the sounds named by the styles ({@code sound-*}), played by the small player of the Showcase
 * ({@link ShowcaseSoundPlayer}).
 */
final class ShowcaseMotionPage extends ShowcasePage {
	private static final String SLOW = "showcase.motion.slow";
	private static final String GLOW = "showcase.motion.glow";
	private static final String GRADIENT = "showcase.motion.gradient";
	private static final String DIALOG = "showcase.motion.dialog";
	private static final String POPOVER = "showcase.motion.popover";

	@Override
	String titleKey() {
		return "showcase.page.motion";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("motion", 5);
	}

	@Override
	void fill(final List<Widget> sections) {
		defineStyles();
		sections.add(section(tr("showcase.motion.states"),
				row(button(SLOW, tr("showcase.motion.slow.one")), button(SLOW, tr("showcase.motion.slow.two")),
						button(SLOW, tr("showcase.motion.slow.three")),
						Button.create(tr("showcase.motion.code"), () -> {}).transition("background 1s linear"))));
		sections.add(section(tr("showcase.motion.fills"),
				row(button(GLOW, tr("showcase.motion.glow.text")), button(GRADIENT, tr("showcase.motion.gradient.text")))));
		final Button popover = Button.create(tr("showcase.motion.popover.open"));
		popover.onClick(() -> Popover.create()
				.content(Label.create(tr("showcase.motion.popover.text")))
				.anchor(popover.getOrigin(), popover.getSize())
				.position(PopoverPosition.BOTTOM)
				.style(POPOVER)
				.show());
		sections.add(section(tr("showcase.motion.overlays"),
				row(Button.create(tr("showcase.motion.dialog.open"), () -> Dialog.create()
						.title(tr("showcase.motion.dialog.title"))
						.content(Label.create(tr("showcase.motion.dialog.text")))
						.cancelButton(tr("showcase.motion.dialog.close"))
						.style(DIALOG)
						.show()), popover,
						Button.create(tr("showcase.motion.toast.open"),
								() -> info(tr("showcase.motion.toast.title"), tr("showcase.motion.toast.text"))))));
	}

	private static Button button(final String style, final String text) {
		final Button button = Button.create(text, () -> {});
		button.setStyleName(style);
		return button;
	}

	/** The styles of the page: defined again on each build, the last definition wins. */
	private static void defineStyles() {
		// slow on purpose (500 ms): the eye follows the colors; each plays a sound on entering and on the click
		ThemeManager.defineStyle(SLOW, StyleDefinition.create()
				.extend("Button")
				.set("transition", "all 500ms ease-in-out")
				.set("sound-hover", "url(ui-hover.wav)")
				.set("sound-click", "url(ui-click.wav)")
				.set(StyleState.HOVER, "background", "@primary")
				.set(StyleState.HOVER, "border-color", "@primary")
				.set(StyleState.HOVER, "text-color", "@onPrimary")
				.set(StyleState.PRESSED, "background", "mix(@primary, @shade, 0.25)"));
		// a glow that comes in on hover and leaves slower; the margin holds it
		ThemeManager.defineStyle(GLOW, StyleDefinition.create()
				.extend("Button.primary")
				.set("margin", 14)
				.set("transition", "glow 700ms ease-out, background 300ms")
				.set("sound-click", "url(ui-click.wav)")
				.set(StyleState.HOVER, "glow-color", "alpha(@primary, 0.85)")
				.set(StyleState.HOVER, "glow-blur", 18)
				.set(StyleState.HOVER, "glow-spread", 3)
				.set(StyleState.HOVER, "transition", "glow 400ms ease-out, background 300ms"));
		// a gradient that shifts stop by stop
		ThemeManager.defineStyle(GRADIENT, StyleDefinition.create()
				.extend("Button.primary")
				.set("background", "linear-gradient(90deg, @primary, mix(@primary, @success, 0.5))")
				.set("border-color", "transparent")
				.set("transition", "background 800ms ease-in-out")
				.set("sound-click", "url(ui-click.wav)")
				.set(StyleState.HOVER, "background", "linear-gradient(180deg, @success, mix(@primary, @danger, 0.6))"));
		// a dialog that grows from small and fades in, slowly enough to see it
		ThemeManager.defineStyle(DIALOG, StyleDefinition.create()
				.extend("Dialog")
				.set("open-animation", "fade scale(0.8) 400ms ease-out")
				.set("close-animation", "fade scale(0.9) 250ms ease-in")
				.set("sound-open", "url(ui-open.wav)")
				.set("sound-close", "url(ui-close.wav)"));
		ThemeManager.defineStyle(POPOVER, StyleDefinition.create()
				.extend("Popover")
				.set("open-animation", "fade scale(0.7) 300ms ease-out")
				.set("close-animation", "fade 200ms")
				.set("sound-open", "url(ui-open.wav)")
				.set("sound-close", "url(ui-close.wav)"));
	}
}
