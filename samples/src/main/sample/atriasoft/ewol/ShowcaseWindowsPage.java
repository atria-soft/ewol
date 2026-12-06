package sample.atriasoft.ewol;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.FileUpload;
import org.atriasoft.ewol.widget.FloatingPanel;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;

/**
 * Uploads and floating panels: an upload zone with filters and limits (the files dropped from the file manager or
 * chosen with Browse), and two small tool windows above the page that the user drags, resizes, minimises and maximises.
 */
final class ShowcaseWindowsPage extends ShowcasePage {
	/** The panels of the page: taken off when the page is built again, so that none is shown twice. */
	private final List<FloatingPanel> panels = new ArrayList<>();

	@Override
	void onLeave() {
		// the demo panels float above every page: they go with this one
		for (final FloatingPanel panel : this.panels) {
			panel.close();
		}
		this.panels.clear();
	}

	@Override
	String titleKey() {
		return "showcase.page.windows";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("windows", 8);
	}

	@Override
	void fill(final List<Widget> sections) {
		// an upload zone: images and PDF files, 2 MB each, four at most; what is refused is listed with its reason
		final Label uploadStatus = Label.muted(tr("showcase.windows.none"));
		final FileUpload upload = FileUpload.create().accept("image/*", ".pdf").maxSize(2L * 1024 * 1024).maxFiles(4)
				.onFilesAdded(files -> uploadStatus.setText(tr("showcase.windows.added", files.size())))
				.onFileRemoved(file -> uploadStatus.setText(tr("showcase.windows.removed", file.getFileName())))
				.onRejected(refused -> uploadStatus.setText(tr("showcase.windows.refused", refused.size())));
		// the application drives the progress: here a button moves every bar a quarter further
		final float[] done = { 0.0f };
		final Button progress = Button.create(tr("showcase.windows.progress"), () -> {
			done[0] = done[0] >= 1.0f ? 0.25f : done[0] + 0.25f;
			for (final Path file : upload.getFiles()) {
				upload.setProgress(file, done[0]);
			}
		});
		final Button clear = Button.create(tr("showcase.windows.clear"), () -> {
			upload.clear();
			uploadStatus.setText(tr("showcase.windows.none"));
		});
		sections.add(section(tr("showcase.windows.upload"), upload, buttons(progress, clear), uploadStatus));

		// two floating panels above the page: the first has every button, the second keeps a fixed place
		for (final FloatingPanel old : this.panels) {
			old.close();
		}
		this.panels.clear();
		final Label panelStatus = Label.muted(tr("showcase.windows.none"));
		final FloatingPanel notes = FloatingPanel.create(tr("showcase.windows.notes"))
				.content(TextArea.create().placeholder(tr("showcase.windows.notes.hint")))
				.bounds(560, 260, 320, 220)
				.onMove(bounds -> panelStatus.setText(tr("showcase.windows.moved", Math.round(bounds.x()), Math.round(bounds.y()))))
				.onResize(bounds -> panelStatus.setText(tr("showcase.windows.resized", Math.round(bounds.width()), Math.round(bounds.height()))))
				.onMinimise(minimised -> panelStatus.setText(tr(minimised ? "showcase.windows.minimised" : "showcase.windows.restored")))
				.onMaximise(maximised -> panelStatus.setText(tr(maximised ? "showcase.windows.maximised" : "showcase.windows.restored")))
				.onClose(() -> panelStatus.setText(tr("showcase.windows.closed")));
		final FloatingPanel tools = FloatingPanel.create(tr("showcase.windows.tools"))
				.content(stack(Label.create(tr("showcase.windows.tools.text")),
						Button.create(tr("showcase.windows.tools.button"), () -> info(tr("showcase.windows.tools"), tr("showcase.windows.tools.done")))))
				.bounds(600, 420, 260, 0).maximisable(false).resizable(false)
				.onClose(() -> panelStatus.setText(tr("showcase.windows.closed")));
		this.panels.add(notes);
		this.panels.add(tools);
		final Button show = Button.create(tr("showcase.windows.show"), () -> {
			final Window window = windows();
			for (final FloatingPanel panel : this.panels) {
				panel.show(window);
			}
		});
		final Button hide = Button.create(tr("showcase.windows.hide"), () -> {
			for (final FloatingPanel panel : this.panels) {
				panel.close();
			}
			panelStatus.setText(tr("showcase.windows.none"));
		});
		sections.add(section(tr("showcase.windows.panels"), buttons(show, hide), panelStatus));
	}
}
