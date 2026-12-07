package sample.atriasoft.ewol.gallery;

import java.util.List;

import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.code.CodeBlock;
import org.atriasoft.ewol.widget.code.CodeLanguages;

/** The gallery entries about source code. */
public final class GalleryCode {
	private GalleryCode() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.CODE;
		final Class<?> source = GalleryCode.class;
		return List.of(
				new GalleryEntry("codeblock", family, source, GalleryCode::codeBlock),
				new GalleryEntry("codelanguages", family, source, GalleryCode::codeLanguages));
	}

	static Widget codeBlock() {
		// gallery:begin codeblock
		final String text = """
				public final class Counter {
					private int total = 0x10;

					@Override
					public String toString() {
						return "total=" + this.total; // the sum
					}
				}
				""";
		final Label copied = Label.muted("Use the copy button");
		final CodeBlock code = CodeBlock.of(text, "java").title("Counter.java").highlight(5).maxLines(10)
				.onCopy(copy -> copied.setText(copy.length() + " characters copied"));
		final CheckBox wrap = CheckBox.create("Wrap long lines").onChange(on -> code.setWrap(on));
		return Column.of(wrap, code, copied).gap(8);
		// gallery:end
	}

	static Widget codeLanguages() {
		// gallery:begin codelanguages
		CodeLanguages.register("""
				{ "name": "recipe", "label": "Recipe", "keywords": "mix bake serve stir", "types": "flour water salt",
				  "lineComments": ["--"], "strings": ["\\""] }
				""");
		return CodeBlock.of("""
				-- bread, the slow way
				mix flour water salt
				stir 12 minutes
				bake "at 220 degrees"
				serve
				""", "recipe").title("bread.recipe").maxLines(6);
		// gallery:end
	}
}
