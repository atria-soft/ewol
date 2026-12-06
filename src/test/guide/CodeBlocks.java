package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.code.CodeBlock;
import org.atriasoft.ewol.widget.code.CodeLanguages;

public final class CodeBlocks {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// a language of the application: words, comments and strings, in JSON
		CodeLanguages.register("""
				{ "name": "recipe", "keywords": "mix bake serve", "lineComments": ["--"], "strings": ["\\""] }
				""");
		final Label status = Label.muted("Nothing copied yet").id("status");
		final CodeBlock java = CodeBlock.of("""
				public final class Hello {
					public static void main(final String[] args) {
						System.out.println("Hello"); // colored by the language
					}
				}
				""", "java")
				.id("java")
				.title("Hello.java")        // a bar with the language on its right
				.highlight(3)               // the line to look at (numbered from 1, as the gutter shows)
				.onCopy(text -> status.setText("Copied " + text.length() + " characters")); // the user only
		final CodeBlock recipe = CodeBlock.of("mix flour and water -- slowly\nbake\nserve \"hot\"", "recipe")
				.id("recipe")
				.lineNumbers(false)         // no gutter
				.wrap(true);                // the long lines wrap instead of scrolling sideways
		return Window.create("Code").size(560, 420).content(Column.of(
				java,
				recipe,
				status
		).gap(10).padding(12));
	}
}
