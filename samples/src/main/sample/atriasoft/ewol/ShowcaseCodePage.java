package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.code.CodeBlock;
import org.atriasoft.ewol.widget.code.CodeLanguages;

/**
 * Source code in a {@link CodeBlock}: samples in several languages, a highlighted step, the gutter and the wrap
 * toggles, and a language of the application described in JSON.
 */
final class ShowcaseCodePage extends ShowcasePage {
	private static final String JAVA = """
			package demo;

			import java.util.List;

			/** A tiny stack of numbers. */
			public final class Counter {
				private final List<Integer> values;
				private int total = 0x10;

				public Counter(final List<Integer> values) {
					this.values = values; // keep the list
				}

				@Override
				public String toString() {
					/* the sum
					   of all of them */
					return "total=" + (this.total + 2.5f);
				}
			}
			""";
	private static final String JSON = """
			{
				"name": "ewol",
				"version": 1.5e2,
				"tags": ["ui", "java", "low-poly"],
				"stable": true,
				"parent": null
			}
			""";
	private static final String PYTHON = """
			import math

			@cache
			def circle(radius: float) -> float:
			    \"\"\"The area of a circle,
			    given its radius.\"\"\"
			    return math.pi * radius ** 2  # pi r squared

			print(circle(0x2))
			""";
	private static final String SHELL = """
			#!/bin/sh
			# build and run
			for module in etk gale ewol; do
				mvn -q install -DskipTests -f "$module/pom.xml" || exit 1
			done
			echo "done: $?"
			""";
	private static final String XML = """
			<!-- a window -->
			<window title="Code" width="560">
				<label id="hello">Hello &amp; welcome</label>
			</window>
			""";
	private static final String RECIPE_LANGUAGE = """
			{ "name": "recipe", "label": "Recipe", "keywords": "mix bake serve stir", "types": "flour water salt",
			  "lineComments": ["--"], "strings": ["\\""] }
			""";
	private static final String RECIPE = """
			-- bread, the slow way
			mix flour water salt
			stir 12 minutes
			bake "at 220 degrees"
			serve
			""";

	@Override
	String titleKey() {
		return "showcase.page.code";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("code", 4);
	}

	@Override
	void fill(final List<Widget> sections) {
		CodeLanguages.register(RECIPE_LANGUAGE);
		final CodeBlock java = CodeBlock.of(JAVA, "java").title("Counter.java").highlight(11, 12).maxLines(22);
		final CheckBox gutter = CheckBox.create(tr("showcase.code.gutter")).checked(true)
				.onChange(on -> java.setLineNumbers(on));
		final CheckBox wrap = CheckBox.create(tr("showcase.code.wrap")).onChange(on -> java.setWrap(on));
		final Label copied = Label.muted(tr("showcase.code.nocopy"));
		java.onCopy(text -> copied.setText(tr("showcase.code.copied", text.length())));
		sections.add(section(tr("showcase.code.java"), row(gutter, wrap), java, copied));
		sections.add(section(tr("showcase.code.others"),
				CodeBlock.of(JSON, "json").title("ewol.json").maxLines(8),
				CodeBlock.of(PYTHON, "python").lineNumbers(false).maxLines(10),
				CodeBlock.of(SHELL, "shell").title("build.sh").maxLines(8),
				CodeBlock.of(XML, "xml").maxLines(6)));
		sections.add(section(tr("showcase.code.custom"),
				Label.muted(tr("showcase.code.custom.note")),
				CodeBlock.of(RECIPE, "recipe").title("bread.recipe").maxLines(6)));
	}
}
