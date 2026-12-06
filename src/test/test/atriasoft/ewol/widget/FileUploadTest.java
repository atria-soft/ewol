/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.FileUpload;
import org.atriasoft.ewol.widget.FileUpload.Reason;
import org.atriasoft.ewol.widget.FileUpload.Rejection;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.theme.StyleState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A {@link FileUpload} takes files dropped from the file manager or chosen with the Browse button, keeps those that
 * pass its filters and limits, lists the others with a reason, and says what the user did (a setter says nothing).
 */
class FileUploadTest {
	@TempDir
	Path folder;

	private final List<String> seen = new ArrayList<>();
	private final List<Rejection> rejections = new ArrayList<>();
	private HeadlessUi ui;
	private FileUpload upload;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	private Path file(final String name, final int size) throws IOException {
		final Path path = this.folder.resolve(name);
		Files.write(path, new byte[size]);
		return path;
	}

	private void show(final FileUpload widget) {
		this.upload = widget;
		this.upload.onFilesAdded(list -> this.seen.add("added " + list.size()));
		this.upload.onFileRemoved(path -> this.seen.add("removed " + path.getFileName()));
		this.upload.onRejected(list -> {
			this.rejections.addAll(list);
			this.seen.add("rejected " + list.size());
		});
		this.ui = HeadlessUi.show(Window.create("upload").content(this.upload).size(600, 400));
	}

	private Widget zone() {
		final Widget zone = (Widget) this.upload.findById(FileUpload.ZONE_ID);
		assertNotNull(zone);
		return zone;
	}

	private Vector2f center(final Widget widget) {
		return new Vector2f(widget.getOrigin().x() + widget.getSize().x() * 0.5f, widget.getOrigin().y() + widget.getSize().y() * 0.5f);
	}

	private List<Button> removeButtons() {
		return this.ui.findAll(Button.class, b -> "FileUpload.remove".equals(b.getStyleName()));
	}

	private List<Reason> reasons() {
		final List<Reason> out = new ArrayList<>();
		for (final Rejection rejection : this.upload.getRejections()) {
			out.add(rejection.reason());
		}
		return out;
	}

	@Test
	void droppedFilesAreKept() throws IOException {
		show(FileUpload.create());
		final Path a = file("a.txt", 10);
		final Path b = file("b.png", 20);
		assertTrue(this.ui.dropFiles(center(zone()), List.of(a, b)));
		assertEquals(List.of(a, b), this.upload.getFiles());
		assertEquals(List.of("added 2"), this.seen);
		assertEquals(2, removeButtons().size());
		assertTrue(this.upload.getRejections().isEmpty());
	}

	@Test
	void theTypeFilterAcceptsExtensionsAndMimePatterns() throws IOException {
		show(FileUpload.create().accept(".png", "application/pdf", "audio/*"));
		final Path png = file("a.PNG", 5);
		final Path pdf = file("b.pdf", 5);
		final Path wav = file("c.wav", 5);
		final Path txt = file("d.txt", 5);
		final Path jpg = file("e.jpg", 5);
		this.ui.dropFiles(center(zone()), List.of(png, pdf, wav, txt, jpg));
		assertEquals(List.of(png, pdf, wav), this.upload.getFiles());
		assertEquals(List.of(Reason.TYPE, Reason.TYPE), reasons());
		assertEquals(List.of(txt, jpg), this.upload.getRejections().stream().map(Rejection::path).toList());
		assertEquals(List.of("added 3", "rejected 2"), this.seen);
		for (final Rejection rejection : this.rejections) {
			assertFalse(rejection.message().isBlank());
			assertTrue(rejection.message().contains(rejection.path().getFileName().toString()), rejection.message());
		}
	}

	@Test
	void anImageWildcardMatchesEveryImage() throws IOException {
		show(FileUpload.create().accept("image/*"));
		final Path png = file("a.png", 5);
		final Path svg = file("b.svg", 5);
		final Path txt = file("c.txt", 5);
		this.ui.dropFiles(center(zone()), List.of(png, svg, txt));
		assertEquals(List.of(png, svg), this.upload.getFiles());
		assertEquals(List.of(Reason.TYPE), reasons());
	}

	@Test
	void aFileTooBigIsRefusedWithItsReason() throws IOException {
		show(FileUpload.create().maxSize(100));
		final Path small = file("small.bin", 100);
		final Path big = file("big.bin", 101);
		this.ui.dropFiles(center(zone()), List.of(small, big));
		assertEquals(List.of(small), this.upload.getFiles());
		assertEquals(List.of(Reason.SIZE), reasons());
	}

	@Test
	void theCountIsLimited() throws IOException {
		show(FileUpload.create().maxFiles(2));
		final Path a = file("a", 1);
		final Path b = file("b", 1);
		final Path c = file("c", 1);
		final Path d = file("d", 1);
		this.ui.dropFiles(center(zone()), List.of(a, b, c));
		assertEquals(List.of(a, b), this.upload.getFiles());
		assertEquals(List.of(Reason.COUNT), reasons());
		this.ui.dropFiles(center(zone()), List.of(d));
		assertEquals(List.of(a, b), this.upload.getFiles(), "the room is taken");
		assertEquals(List.of(Reason.COUNT), reasons(), "the last refusals replace the previous ones");
	}

	@Test
	void aFileAlreadyThereIsNotAddedTwice() throws IOException {
		show(FileUpload.create());
		final Path a = file("a", 1);
		this.ui.dropFiles(center(zone()), List.of(a));
		this.ui.dropFiles(center(zone()), List.of(a));
		assertEquals(List.of(a), this.upload.getFiles());
		assertEquals(List.of("added 1"), this.seen);
	}

	@Test
	void aFolderOrAMissingFileIsRefused() throws IOException {
		show(FileUpload.create());
		this.ui.dropFiles(center(zone()), List.of(this.folder, this.folder.resolve("nothing.txt")));
		assertTrue(this.upload.getFiles().isEmpty());
		assertEquals(List.of(Reason.TYPE, Reason.TYPE), reasons());
	}

	@Test
	void aSingleUploadKeepsTheLastFile() throws IOException {
		show(FileUpload.create().multiple(false));
		final Path a = file("a", 1);
		final Path b = file("b", 1);
		final Path c = file("c", 1);
		this.ui.dropFiles(center(zone()), List.of(a, b));
		assertEquals(List.of(a), this.upload.getFiles());
		assertEquals(List.of(Reason.COUNT), reasons());
		this.seen.clear();
		this.ui.dropFiles(center(zone()), List.of(c));
		assertEquals(List.of(c), this.upload.getFiles());
		assertEquals(List.of("removed a", "added 1"), this.seen);
	}

	@Test
	void theRemoveButtonRemovesTheFileAndSaysSo() throws IOException {
		show(FileUpload.create());
		final Path a = file("a", 1);
		final Path b = file("b", 1);
		this.ui.dropFiles(center(zone()), List.of(a, b));
		this.seen.clear();
		this.ui.click(removeButtons().get(0));
		assertEquals(List.of(b), this.upload.getFiles());
		assertEquals(List.of("removed a"), this.seen);
		assertEquals(1, removeButtons().size());
	}

	@Test
	void theSettersAndClearSayNothing() throws IOException {
		show(FileUpload.create());
		final Path a = file("a", 1);
		final Path b = file("b", 1);
		this.upload.setFiles(List.of(a, b));
		this.ui.frame();
		assertEquals(List.of(a, b), this.upload.getFiles());
		assertEquals(2, removeButtons().size());
		assertTrue(this.upload.removeFile(a));
		this.upload.setProgress(b, 0.5f);
		this.upload.setMaxFiles(3);
		this.upload.setMaxSize(5);
		this.upload.setAccept(List.of(".txt"));
		this.upload.setMultiple(true);
		this.upload.clear();
		this.ui.frame();
		assertTrue(this.upload.getFiles().isEmpty());
		assertTrue(this.seen.isEmpty(), this.seen.toString());
	}

	@Test
	void theProgressIsSetByTheApplication() throws IOException {
		show(FileUpload.create());
		final Path a = file("a", 1);
		this.upload.setFiles(List.of(a));
		assertTrue(this.upload.getProgress(a) < 0.0f, "no bar until the application sets one");
		this.upload.setProgress(a, 0.25f);
		this.ui.frame();
		assertEquals(0.25f, this.upload.getProgress(a), 0.001f);
		assertEquals(1, this.ui.findAll(ProgressBar.class).size());
		this.upload.setProgress(a, -1.0f);
		this.ui.frame();
		assertEquals(0, this.ui.findAll(ProgressBar.class).size());
	}

	@Test
	void aDragOverTheZoneShowsTheDropState() throws IOException {
		show(FileUpload.create());
		assertTrue(this.ui.externalDragOver(center(zone()), true));
		assertTrue((zone().getStyleState() & StyleState.DROP_OK) != 0);
		this.ui.endExternalDrag();
		assertFalse((zone().getStyleState() & StyleState.DROP_OK) != 0);
		assertFalse(this.ui.externalDragOver(center(zone()), false), "text is not a file");
		this.ui.endExternalDrag();
		assertTrue(this.seen.isEmpty());
	}

	@Test
	void aDisabledUploadTakesNothing() throws IOException {
		show(FileUpload.create());
		this.upload.setDisabled(true);
		this.ui.frame();
		assertFalse(this.ui.dropFiles(center(zone()), List.of(file("a", 1))));
		assertTrue(this.upload.getFiles().isEmpty());
		assertTrue(this.seen.isEmpty());
	}

	@Test
	void theZoneIsFocusableAndEnterOrSpaceBrowses() {
		show(FileUpload.create());
		final Widget zone = zone();
		assertTrue(zone.isFocusable());
		zone.requestFocus();
		this.ui.frame();
		assertEquals(zone, this.ui.getFocusedWidget());
		this.ui.press("enter");
		assertTrue(chooserOpen(), "Enter opens the chooser");
		closeChooser();
		zone.requestFocus();
		this.ui.frame();
		this.ui.press("space");
		assertTrue(chooserOpen(), "Space opens the chooser");
		closeChooser();
	}

	@Test
	void theBrowseButtonOpensTheChooser() {
		show(FileUpload.create());
		this.ui.click(this.ui.button("Browse"));
		assertTrue(chooserOpen());
		closeChooser();
	}

	@Test
	void aPressOnBrowseReachesTheButton() {
		show(FileUpload.create());
		final Button browse = this.ui.button("Browse");
		this.ui.pointerDown(center(browse));
		assertTrue((browse.getStyleState() & StyleState.PRESSED) != 0, "the zone does not take the press of the button");
		assertFalse(chooserOpen(), "nothing opens before the button is released");
		this.ui.pointerUp(center(browse));
		assertTrue(chooserOpen());
		closeChooser();
	}

	@Test
	void theFocusStaysOnARemoveButtonWhenAnotherFileGetsAProgress() throws IOException {
		show(FileUpload.create());
		final Path a = file("a", 1);
		final Path b = file("b", 1);
		this.ui.dropFiles(center(zone()), List.of(a, b));
		this.ui.frame();
		final Button second = removeButtons().get(1);
		second.requestFocus();
		this.ui.frame();
		assertEquals(second, this.ui.getFocusedWidget());
		this.upload.setProgress(a, 0.5f);
		this.ui.frame();
		assertEquals(second, this.ui.getFocusedWidget(), "a bar on the file A does not rebuild the rows");
		this.upload.setProgress(a, -1.0f);
		this.ui.frame();
		assertEquals(second, this.ui.getFocusedWidget(), "nor does taking it off");
		assertEquals(second, removeButtons().get(1));
	}

	@Test
	void removingAFileMovesTheFocusToTheNextRemoveButtonThenToTheZone() throws IOException {
		show(FileUpload.create());
		final Path a = file("a", 1);
		final Path b = file("b", 1);
		this.ui.dropFiles(center(zone()), List.of(a, b));
		this.ui.frame();
		final Button second = removeButtons().get(1);
		this.ui.click(removeButtons().get(0));
		this.ui.frame();
		assertEquals(second, this.ui.getFocusedWidget(), "the button of the next row takes the focus");
		this.ui.click(second);
		this.ui.frame();
		assertEquals(zone(), this.ui.getFocusedWidget(), "no row is left: the zone takes the focus");
	}

	@Test
	void theChooserHasNoFilterForATypeTheTableDoesNotKnow() {
		show(FileUpload.create().accept("application/x-unknown-type"));
		this.ui.click(this.ui.button("Browse"));
		assertTrue(chooserOpen());
		assertTrue(this.ui.findAll(Select.class, Widget::isVisible).isEmpty(), "a filter would hide files that are accepted");
		closeChooser();
		this.upload.setAccept(List.of("image/*", "*/*"));
		this.ui.click(this.ui.button("Browse"));
		assertTrue(this.ui.findAll(Select.class, Widget::isVisible).isEmpty(), "everything is accepted");
		closeChooser();
		this.upload.setAccept(List.of(".png"));
		this.ui.click(this.ui.button("Browse"));
		assertEquals(1, this.ui.findAll(Select.class, Widget::isVisible).size(), "a known type filters the chooser");
		closeChooser();
	}

	@Test
	void aLongNameDoesNotWidenTheWidget() throws IOException {
		show(FileUpload.create().maxSize(10));
		this.ui.frame();
		final float before = this.upload.getMeasuredMinSize().x();
		final String longName = "x".repeat(120);
		this.ui.dropFiles(center(zone()), List.of(file(longName + ".txt", 1), file(longName + ".bin", 100)));
		this.ui.frame();
		assertEquals(1, this.upload.getFiles().size());
		assertEquals(1, this.upload.getRejections().size());
		final float after = this.upload.getMeasuredMinSize().x();
		assertTrue(after <= Math.max(before, 600.0f), "min width " + before + " -> " + after);
		assertTrue(after < 120 * 5.0f, "the name is shortened: " + after);
	}

	@Test
	void aSingleUploadPickingTheKeptFileAgainChangesNothing() throws IOException {
		show(FileUpload.create().multiple(false));
		final Path a = file("a", 1);
		this.ui.dropFiles(center(zone()), List.of(a));
		this.upload.setProgress(a, 0.5f);
		this.seen.clear();
		this.ui.dropFiles(center(zone()), List.of(a));
		assertEquals(List.of(a), this.upload.getFiles());
		assertTrue(this.seen.isEmpty(), this.seen.toString());
		assertEquals(0.5f, this.upload.getProgress(a), 0.001f);
	}

	@Test
	void passingToSingleKeepsTheFirstFileAndSaysNothing() throws IOException {
		show(FileUpload.create());
		final Path a = file("a", 1);
		final Path b = file("b", 1);
		final Path c = file("c", 1);
		this.ui.dropFiles(center(zone()), List.of(a, b, c));
		this.seen.clear();
		this.upload.setMultiple(false);
		this.ui.frame();
		assertEquals(List.of(a), this.upload.getFiles());
		assertTrue(this.seen.isEmpty(), "a setter emits nothing: " + this.seen);
		assertEquals(1, removeButtons().size());
	}

	private boolean chooserOpen() {
		return this.ui.getWindow().getPopupCount() > 0;
	}

	private void closeChooser() {
		this.ui.getWindow().closeTopPopup();
		this.ui.frame();
	}
}
