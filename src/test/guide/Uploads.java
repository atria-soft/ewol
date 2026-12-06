package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FileUpload;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

public final class Uploads {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Nothing chosen yet").id("status");
		// images and PDF files, 5 MB each, three at most: the others are listed with their reason
		final FileUpload upload = FileUpload.create().accept("image/*", ".pdf").maxSize(5L * 1024 * 1024).maxFiles(3)
				// the user's actions only, never a setter: the files kept, the file removed, the files refused
				.onFilesAdded(files -> status.setText(files.size() + " file(s) added"))
				.onFileRemoved(file -> status.setText(file.getFileName() + " removed"))
				.onRejected(refused -> status.setText(refused.size() + " file(s) refused: " + refused.get(0).reason()));
		return Window.create("Upload").size(640, 420).content(Column.of(upload, status).gap(12).padding(16));
	}
}
