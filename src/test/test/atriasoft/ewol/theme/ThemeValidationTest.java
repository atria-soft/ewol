package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeKeys;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.internal.JsonHelper;
import org.junit.jupiter.api.BeforeAll;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * A theme names its problems: an unknown key with the nearest known one, a value that does not fit its key and how to
 * write it; the stock themes and packs have none.
 */
class ThemeValidationTest {
	/** The packs of the Showcase, from the root of ewol (where the tests run). */
	private static final Path SHOWCASE_THEMES = Path.of("samples/src/resources/test-ewol/data/theme");

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static Theme parse(final String json) throws Exception {
		return Theme.fromJson(JsonHelper.parse(json));
	}

	private static String only(final List<String> problems) {
		assertEquals(1, problems.size(), problems.toString());
		return problems.get(0);
	}

	@Test
	void theStockThemesAreClean() {
		assertEquals(List.of(), Theme.builtin(Theme.LIGHT).validate());
		assertEquals(List.of(), Theme.builtin(Theme.DARK).validate());
	}

	@Test
	void everyKeyWithItsExampleIsClean() throws Exception {
		// one style setting every key of the reference to (the first of) its example: none may be refused
		final ObjectMapper mapper = new ObjectMapper();
		final List<String> entries = new ArrayList<>();
		for (final ThemeKeys.Key key : ThemeKeys.all()) {
			final JsonNode examples = mapper.readTree("[" + key.example() + "]");
			entries.add(mapper.writeValueAsString(key.name()) + ": " + mapper.writeValueAsString(examples.get(0)));
		}
		final Theme theme = parse("{ \"name\": \"every\", \"extends\": \"light\", \"styles\": { \"Button\": { "
				+ String.join(", ", entries) + " } } }");
		// the examples name files no theme holds (frame.png, sounds/click.wav): only their values are checked here
		final List<String> problems = theme.validate().stream()
				.filter(problem -> !problem.contains("does not exist") && !problem.contains("is not found")).toList();
		assertEquals(List.of(), problems);
	}

	@Test
	void theSameMistakeOfTwoStylesIsToldForEach() throws Exception {
		final Theme theme = parse("""
				{ "name": "x", "extends": "light", "styles": {
					"Button": { "border-radus": 6 }, "Panel": { "border-radus": 6, "background": 12 },
					"TextField": { "background": 12 } } }""");
		assertEquals(4, theme.validate().size(), theme.validate().toString());
	}

	@Test
	void theMedievalPackIsClean() {
		final Path pack = SHOWCASE_THEMES.resolve("medieval");
		assertEquals(List.of(), ThemeManager.validate(pack));
	}

	@Test
	void anUnknownKeyNamesTheNearestOne() throws Exception {
		final Theme theme = parse("""
				{ "name": "medieval", "extends": "light", "styles": { "Button": { "border-radus": 6 } } }""");
		assertEquals("Theme 'medieval', Button 'border-radus': unknown key, did you mean 'border-radius'?",
				only(theme.validate()));
	}

	@Test
	void anUnknownKeyFarFromAnyNamesTheReference() throws Exception {
		final Theme theme = parse("""
				{ "name": "x", "extends": "light", "styles": { "Button": { "wobble": 6 } } }""");
		assertTrue(only(theme.validate()).contains("THEME_KEYS.md"));
	}

	@Test
	void aKeyAnApplicationDeclaresIsKnown() throws Exception {
		ThemeKeys.declare("MyWidget", "glow-strength", ThemeKeys.Type.NUMBER);
		final Theme theme = parse("""
				{ "name": "x", "extends": "light", "styles": { "MyWidget": { "glow-strength": 2 } } }""");
		assertEquals(List.of(), theme.validate());
	}

	@Test
	void aDurationWithoutUnitIsMilliseconds() throws Exception {
		// a bare number is milliseconds (Transition.parseTime): not a problem
		final Theme theme = parse("""
				{ "name": "x", "extends": "light", "styles": { "Button": { "transition": "background 120" } } }""");
		assertEquals(List.of(), theme.validate());
	}

	@Test
	void aDurationWithAnotherUnitNamesTheFix() throws Exception {
		final Theme theme = parse("""
				{ "name": "x", "extends": "light", "styles": { "Button": { "transition": "120sec" } } }""");
		assertEquals("Theme 'x', Button 'transition': '120sec' is not a duration, write '120s'",
				only(theme.validate()));
	}

	@Test
	void aWrongValueNamesTheFix() throws Exception {
		final Theme theme = parse("""
				{ "name": "x", "extends": "light", "styles": { "Button": { "border-width": "2px" } } }""");
		final String problem = only(theme.validate());
		assertTrue(problem.startsWith("Theme 'x', Button 'border-width': "), problem);
		assertTrue(problem.contains("write 2"), problem);
	}

	@Test
	void aColorThatIsNotOneNamesTheFix() throws Exception {
		final Theme theme = parse("""
				{ "name": "x", "extends": "light", "styles": { "Button": { "background": 12 } } }""");
		// the states made from the background (mix(@base, ...)) can not be made either: one problem each
		final String first = theme.validate().get(0);
		assertTrue(first.startsWith("Theme 'x', Button 'background': '12' is not a color"), first);
		assertTrue(first.contains("#RRGGBB"), first);
	}

	@Test
	void aFunctionNamesTheArgumentThatFailed() throws Exception {
		// @base in a style that has no value for the key
		final String base = only(parse("""
				{ "name": "x", "extends": "light", "styles": { "Fresh": { "glow-color": "mix(@base, #FF0000, 0.5)" } } }""")
				.validate());
		assertTrue(base.contains("glow-color': mix: '@base' has no value here (the style 'Fresh' has no base value for "
				+ "'glow-color': give it one in its default state or use a palette color)"), base);
		// a ratio that is not a number
		final String ratio = only(parse("""
				{ "name": "x", "extends": "light", "styles": { "Fresh": { "glow-color": "mix(#FF0000, #0000FF, high)" } } }""")
				.validate());
		assertTrue(ratio.contains("mix: the ratio 'high' is not a number"), ratio);
		// an argument that is not a color
		final String color = only(parse("""
				{ "name": "x", "extends": "light", "styles": { "Fresh": { "glow-color": "alpha(sky, 0.5)" } } }""")
				.validate());
		assertTrue(color.contains("alpha: 'sky' is not a color"), color);
		// the wrong number of arguments
		final String count = only(parse("""
				{ "name": "x", "extends": "light", "styles": { "Fresh": { "glow-color": "mix(#FF0000, 0.5)" } } }""")
				.validate());
		assertTrue(count.contains("mix: mix(a, b, ratio) takes 3 arguments, got 2"), count);
	}

	@Test
	void aWordOutOfItsListNamesTheNearest() throws Exception {
		final Theme theme = parse("""
				{ "name": "x", "extends": "light", "styles": { "Button": { "text-transform": "uppercas" } } }""");
		assertEquals("Theme 'x', Button 'text-transform': uppercase, lowercase or none, got 'uppercas', "
				+ "did you mean 'uppercase'?", only(theme.validate()));
	}

	@Test
	void anUnknownSectionNamesTheNearest() throws Exception {
		final Theme theme = parse("""
				{ "name": "x", "extends": "light", "palete": { } }""");
		assertEquals("Theme 'x': unknown section 'palete', did you mean 'palette'?", only(theme.validate()));
	}

	@Test
	void aBrokenPackIsOneProblem() {
		final List<String> problems = ThemeManager.validate(Path.of("no/such/pack"));
		assertEquals(1, problems.size());
	}
}
