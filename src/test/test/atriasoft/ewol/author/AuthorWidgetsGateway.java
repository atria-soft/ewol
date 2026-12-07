package test.atriasoft.ewol.author;

import org.atriasoft.ewol.widget.Widget;

/**
 * The widgets of {@link AuthorWidgets} (package-private there), given to the code of another package: the picture of the
 * widgets of an author in the reference images of the interface ({@code test.atriasoft.ewol.reference}).
 */
public final class AuthorWidgetsGateway {
	private AuthorWidgetsGateway() {}

	/**
	 * @return the row of the author widgets: a widget that draws, a container with its child, a replaced system drawing
	 */
	public static Widget row() {
		return AuthorWidgets.row();
	}
}
