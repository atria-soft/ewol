package test.atriasoft.ewol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Ratchet on the deprecated facade (gale/doc/RENDER_API.md section 4, lot R2.8; gale/doc/RENDER_R4_EWOL.md sections 0 and 1.1, lot
 * R4.2a): the uses of {@code OpenGL.} and of {@code GlInterop.} in the code of the module (comments, strings and import lines left
 * out; a method reference {@code OpenGL::x} counts like a call) can only go down, so that new code goes to the render API. A count
 * above its ceiling fails (draw through {@code RenderDevice}); a count below it fails too, until the ceiling is lowered to it. A
 * static import of a member of either class (or of all of them) fails outright: it would hide the uses from the count.
 * <p>
 * A third counter counts what the first two do not see, the hidden legacy uses: the imports of {@code org.atriasoft.gale.backend3d},
 * the mentions of the facade's resources ({@code ResourceProgram}, {@code ResourceVirtualArrayObject}, {@code ResourceColored3DObject},
 * {@code VertexArray}), and the by-name API of {@code ResourceProgram} ({@code uniformMatrix}, {@code uniformFloat}, {@code uniformInt},
 * {@code uniformVector}, {@code uniformColor}, {@code setTexture*}, {@code getUniform}, {@code checkIdValidity}, {@code use},
 * {@code unUse}), with the patterns of ege's, dementia's, loader3d's and eMapRender's ratchets. Their goal is 0 with the end of lot
 * R4.2 (ewol draws its windows through the render API), as the other two.
 * <p>
 * A fourth counter counts the draw calls on the resources of gale that the three others do not see, because they go through a field
 * of a resource and name nothing of the facade: {@code bindForRendering}, {@code unBindForRendering}, {@code renderArrays} and
 * {@code getRendererId} (the OpenGL name of a texture). A compositing may thus move its draw to the render API only by taking them out.
 * Its ceiling is the exact count: a call added or removed fails the test until the ceiling is told.
 */
class FacadeRatchetTest {
	private static final String SOURCE_FOLDER = "src/main";
	/**
	 * Uses of {@code OpenGL.} allowed: 60 at lot R4.2d (103 after the review of R4.2c, 101 at R4.2c, 109 at R4.2b, 132 measured at R4.2a,
	 * gale/doc/RENDER_R4_EWOL.md section 1.2). The shapes ({@code CompositingDrawing}, R4.2c) and the images ({@code CompositingImage},
	 * {@code CompositingSVG}, {@code CompositingIcons}, {@code CompositingTextured}, R4.2d: 43 uses) draw through the render API. The
	 * viewport, the matrices and the clear of the window left {@code Window}, {@code Widget}, {@code OverlayMotion},
	 * {@code ScrollableWidget}, {@code Popover} and {@code WidgetInspector} for {@code UiFrame}, which keeps 8 calls of the bridge to the
	 * facade (6, and the 2 reads of the matrices that warn about a widget that sets them) until lot R4.2f; what remains is the flags and
	 * the blend of {@code Window} and {@code CompositingText}. Debt to remove by lot R4.2 (e and f): each sub-lot lowers it with its code.
	 */
	private static final int OPENGL_CEILING = 60;
	/** Uses of {@code GlInterop.} allowed: none (ewol never names it); it stays at 0. */
	private static final int GL_INTEROP_CEILING = 0;
	/**
	 * Hidden legacy uses allowed (see the class comment): 69 at lot R4.2d (128 at R4.2c, 138 at R4.2b, 141 measured at R4.2a): the imports of {@code gale.backend3d}, the mentions of {@code ResourceProgram}, {@code ResourceVirtualArrayObject}, {@code VertexArray}
	 * and {@code ResourceColored3DObject}, and the by-name calls on the two programs left ({@code text}, {@code textEffect}: {@code color3}
	 * and {@code textured3D} are gone with the shapes and the images). The 69 are in six files: {@code CompositingText} (51),
	 * {@code TextBase} (11), {@code Compositing} (3: {@code applyOpacity}, which names a {@code ResourceProgram} and calls it by name), {@code UiFrame}
	 * (2, the imports of the bridge), {@code BackdropRenderer} (1) and {@code Window} (1, their imports of {@code gale.backend3d}).
	 */
	private static final int HIDDEN_CEILING = 69;
	/**
	 * Draw calls on the resources of gale allowed (see the class comment): 12 at lot R4.2d (30 at R4.2c, 33 measured at R4.2a,
	 * gale/doc/RENDER_R4_EWOL.md section 1.2, and still 33 at R4.2b), in the two compositings left ({@code CompositingText} and
	 * {@code TextBase}): {@code bindForRendering}, {@code unBindForRendering}, {@code renderArrays} and {@code getRendererId}. The exact
	 * count, not a margin: it goes down with the sub-lots that move a compositing to the render API.
	 */
	private static final int DRAW_CALL_CEILING = 12;

	/** An import statement: the names it brings in are not uses, only the code that follows is. */
	private static final Pattern IMPORT = Pattern.compile("\\bimport\\s[^;]*;");
	/** An import of a type of the facade's package, nested types and static imports included. */
	private static final Pattern BACKEND3D_IMPORT = Pattern.compile("\\bimport\\s+(?:static\\s+)?org\\.atriasoft\\.gale\\.backend3d\\.[^;]*;");
	/** A program, in a file that uses one. */
	private static final Pattern PROGRAM = Pattern.compile("(?<![\\w$])ResourceProgram(?![\\w$])");
	/**
	 * The resources of the facade a file names: the program, the vertex arrays (the resource of the vertex array object, and the
	 * facade's own {@code VertexArray}) and the debug drawer.
	 */
	private static final Pattern FACADE_RESOURCES = Pattern
			.compile("(?<![\\w$])(?:ResourceProgram|ResourceVirtualArrayObject|VertexArray|ResourceColored3DObject)(?![\\w$])");
	/**
	 * The by-name API of {@code ResourceProgram}: uniform writers, texture binders and lookups (not {@code uniform(name)} of the
	 * render API), and the bare {@code use()} and {@code unUse()} that bind the program.
	 */
	private static final String BY_NAME = "(?:uniform(?:Matrix|Float|Int|Vector|Color)\\w*|setTexture\\w*|getUniform|checkIdValidity|use|unUse)";
	private static final Pattern BY_NAME_UNIFORMS = Pattern.compile("\\." + BY_NAME + "\\s*\\(");
	/**
	 * The same, called on a program reached through an accessor or a field named after it ({@code x.getProgram().uniformFloat(...)},
	 * {@code x.program().use()}, {@code x.program.uniformInt(...)}), in a file that never names {@code ResourceProgram}: the limit of a
	 * count that does not resolve types.
	 */
	private static final Pattern BY_NAME_UNIFORMS_OF_ACCESSOR = Pattern
			.compile("\\.\\w*[Pp]rogram\\w*\\s*(?:\\(\\s*\\)\\s*)?\\." + BY_NAME + "\\s*\\(");

	/** A draw call on a resource of gale: a bind, an unbind, the draw of a vertex array, the OpenGL name of a texture. */
	private static final Pattern DRAW_CALL = Pattern.compile("(?<![\\w$])(?:bindForRendering|unBindForRendering|renderArrays|getRendererId)\\s*\\(");

	/** A static import of anything of the facade or of GlInterop, nested types included, or of all of it. */
	private static final Pattern STATIC_IMPORT = Pattern
			.compile("\\bimport\\s+static\\s[^;]*(?<![\\w$])(?:OpenGL|GlInterop)(?![\\w$])[^;]*;");

	/**
	 * The code of a Java source: its comments, strings, text blocks and characters each become a space.
	 * @param source the source
	 * @return the code alone
	 */
	static String code(final String source) {
		final StringBuilder out = new StringBuilder(source.length());
		final int length = source.length();
		int i = 0;
		while (i < length) {
			final char c = source.charAt(i);
			if (source.startsWith("//", i)) {
				while (i < length && source.charAt(i) != '\n') {
					i++;
				}
				out.append(' ');
			} else if (source.startsWith("/*", i)) {
				final int end = source.indexOf("*/", i + 2);
				i = end < 0 ? length : end + 2;
				out.append(' ');
			} else if (source.startsWith("\"\"\"", i)) {
				final int end = source.indexOf("\"\"\"", i + 3);
				i = end < 0 ? length : end + 3;
				out.append(' ');
			} else if (c == '"' || c == '\'') {
				i++;
				while (i < length && source.charAt(i) != c && source.charAt(i) != '\n') {
					if (source.charAt(i) == '\\') {
						i++;
					}
					i++;
				}
				i++;
				out.append(' ');
			} else {
				out.append(c);
				i++;
			}
		}
		return out.toString();
	}

	/** A use of a class of the facade: a member ({@code OpenGL.x}) or a method reference ({@code OpenGL::x}). */
	private static Pattern use(final String name) {
		return Pattern.compile("(?<![\\w$])" + name + "(?:\\.|::)");
	}

	private static int count(final Pattern pattern, final String code) {
		final Matcher matcher = pattern.matcher(code);
		int count = 0;
		while (matcher.find()) {
			count++;
		}
		return count;
	}

	private static void check(final String name, final int ceiling, final Map<String, Integer> perFile, final List<String> errors) {
		final int count = perFile.values().stream().mapToInt(Integer::intValue).sum();
		if (count > ceiling) {
			final List<String> files = perFile.entrySet().stream().sorted(Map.Entry.<String, Integer> comparingByValue(Comparator.reverseOrder()))
					.limit(15).map(entry -> entry.getValue() + " " + entry.getKey()).toList();
			errors.add(count + " uses of " + name + " in " + FacadeRatchetTest.SOURCE_FOLDER + ", " + ceiling + " allowed: new code draws through the"
					+ " render API (org.atriasoft.gale.render.RenderDevice, gale/doc/RENDER_API.md). Most uses: " + files);
		} else if (count < ceiling) {
			errors.add(count + " uses of " + name + " left, below the ceiling " + ceiling + ": lower it to " + count + " in " + FacadeRatchetTest.class.getSimpleName());
		}
	}

	/**
	 * The hidden legacy uses of a source: the imports of the facade's package (in the code with its imports), the mentions of the
	 * facade's resources and the by-name calls (in the body, imports left out).
	 */
	static int hidden(final String code, final String body) {
		int hidden = FacadeRatchetTest.count(FacadeRatchetTest.BACKEND3D_IMPORT, code) + FacadeRatchetTest.count(FacadeRatchetTest.FACADE_RESOURCES, body);
		// the same pattern as loader3d's: any by-name call in a file that names a ResourceProgram, only those on a program accessor elsewhere
		if (FacadeRatchetTest.PROGRAM.matcher(body).find()) {
			hidden += FacadeRatchetTest.count(FacadeRatchetTest.BY_NAME_UNIFORMS, body);
		} else {
			hidden += FacadeRatchetTest.count(FacadeRatchetTest.BY_NAME_UNIFORMS_OF_ACCESSOR, body);
		}
		return hidden;
	}

	@Test
	void theUsesOfTheFacadeOnlyGoDown() throws IOException {
		final Path root = Paths.get(FacadeRatchetTest.SOURCE_FOLDER);
		assertTrue(Files.isDirectory(root), "source folder not found: " + root.toAbsolutePath());
		final Pattern openGl = FacadeRatchetTest.use("OpenGL");
		final Pattern glInterop = FacadeRatchetTest.use("GlInterop");
		final List<String> staticImports = new ArrayList<>();
		final Map<String, Integer> openGlUses = new TreeMap<>();
		final Map<String, Integer> glInteropUses = new TreeMap<>();
		final Map<String, Integer> hiddenUses = new TreeMap<>();
		final Map<String, Integer> drawCalls = new TreeMap<>();
		int files = 0;
		try (Stream<Path> walk = Files.walk(root)) {
			for (final Path file : walk.filter(path -> path.toString().endsWith(".java")).toList()) {
				final String relative = root.relativize(file).toString().replace('\\', '/');
				files++;
				final String code = FacadeRatchetTest.code(Files.readString(file, StandardCharsets.UTF_8));
				if (FacadeRatchetTest.STATIC_IMPORT.matcher(code).find()) {
					staticImports.add(relative);
				}
				final String body = FacadeRatchetTest.IMPORT.matcher(code).replaceAll(" ");
				openGlUses.merge(relative, FacadeRatchetTest.count(openGl, body), Integer::sum);
				glInteropUses.merge(relative, FacadeRatchetTest.count(glInterop, body), Integer::sum);
				hiddenUses.merge(relative, FacadeRatchetTest.hidden(code, body), Integer::sum);
				drawCalls.merge(relative, FacadeRatchetTest.count(FacadeRatchetTest.DRAW_CALL, body), Integer::sum);
			}
		}
		assertTrue(files > 280, "the scan must see the whole module, saw " + files + " files");
		openGlUses.values().removeIf(count -> count == 0);
		glInteropUses.values().removeIf(count -> count == 0);
		hiddenUses.values().removeIf(count -> count == 0);
		drawCalls.values().removeIf(count -> count == 0);
		final List<String> errors = new ArrayList<>();
		if (!staticImports.isEmpty()) {
			errors.add("static import of OpenGL or GlInterop (it hides the uses from the count; write OpenGL.x): " + staticImports);
		}
		FacadeRatchetTest.check("OpenGL.", FacadeRatchetTest.OPENGL_CEILING, openGlUses, errors);
		FacadeRatchetTest.check("GlInterop.", FacadeRatchetTest.GL_INTEROP_CEILING, glInteropUses, errors);
		FacadeRatchetTest.check("hidden legacy (backend3d imports, facade resources, by-name program calls)", FacadeRatchetTest.HIDDEN_CEILING,
				hiddenUses, errors);
		FacadeRatchetTest.check("draw calls on the resources of gale (bindForRendering, unBindForRendering, renderArrays, getRendererId)",
				FacadeRatchetTest.DRAW_CALL_CEILING, drawCalls, errors);
		assertTrue(errors.isEmpty(), String.join("\n", errors));
	}

	@Test
	void commentsAndStringsAreNotCounted() {
		final String source = "// OpenGL.clear\n/* OpenGL.flush */ String a = \"OpenGL.x\"; char b = '\\''; OpenGL.lock(); MyOpenGL.y();"
				+ " a.OpenGL.z(); String c = \"\"\"\nOpenGL.w\n\"\"\";";
		assertEquals(2, FacadeRatchetTest.count(FacadeRatchetTest.use("OpenGL"), FacadeRatchetTest.code(source)), "OpenGL.lock and a.OpenGL.z only");
	}

	@Test
	void methodReferencesCountAndImportsDoNot() {
		final String source = "import org.atriasoft.gale.backend3d.OpenGL;\nimport org.atriasoft.gale.backend3d.OpenGL.Flag;\n"
				+ "class A { void f() { run(OpenGL::lock); OpenGL.lock(); Supplier<Object> s = GlInterop::capacityFor; } }";
		final String body = FacadeRatchetTest.IMPORT.matcher(FacadeRatchetTest.code(source)).replaceAll(" ");
		assertEquals(2, FacadeRatchetTest.count(FacadeRatchetTest.use("OpenGL"), body), "OpenGL::lock and OpenGL.lock, not the imports");
		assertEquals(1, FacadeRatchetTest.count(FacadeRatchetTest.use("GlInterop"), body), "GlInterop::capacityFor");
	}

	@Test
	void aStaticImportOfTheFacadeIsFound() {
		for (final String statement : List.of("import static org.atriasoft.gale.backend3d.OpenGL.*;", "import static org.atriasoft.gale.backend3d.OpenGL.clear;",
				"import static org.atriasoft.gale.backend3d.OpenGL.Flag.flag_blend;", "import static org.atriasoft.gale.render.gl.GlInterop.glName;",
				"import  static  org.atriasoft.gale.render.gl.GlInterop.*;")) {
			assertTrue(FacadeRatchetTest.STATIC_IMPORT.matcher(FacadeRatchetTest.code(statement)).find(), statement);
		}
		for (final String statement : List.of("import org.atriasoft.gale.backend3d.OpenGL;", "import static org.atriasoft.etk.Color.BLACK;",
				"import static org.atriasoft.gale.backend3d.MyOpenGL.x;")) {
			assertFalse(FacadeRatchetTest.STATIC_IMPORT.matcher(FacadeRatchetTest.code(statement)).find(), statement);
		}
	}

	@Test
	void theHiddenLegacyUsesAreFound() {
		final String source = "import org.atriasoft.gale.backend3d.OpenGL;\nimport org.atriasoft.gale.backend3d.OpenGL.RenderMode;\n"
				+ "import static org.atriasoft.gale.backend3d.OpenGL.Flag.flag_blend;\nimport org.atriasoft.gale.resource.ResourceColored3DObject;\n"
				+ "class A { void f(ResourceProgram p, ResourceColored3DObject o, ResourceVirtualArrayObject v, VertexArray a) { p.uniformMatrix(1, m);"
				+ " p.uniformFloat(2, 1f); p.uniformInt(3, 1);"
				+ " p.uniformVector(4, v); p.uniformColor(5, c); p.uniformColorRGB(6, c); p.setTexture(7, 1, 0); p.setTexture0(8, 1);"
				+ " p.setTexture1(9, 1); p.setTexture2DCompareNone(); p.getUniform(\"a\"); p.checkIdValidity(1); p.uniformFloat (10, 1f);"
				+ " p.use(); p.unUse (); p.used(1); p.uniform(\"name\"); // p.uniformInt(9, 1)\n } }";
		final String code = FacadeRatchetTest.code(source);
		final String body = FacadeRatchetTest.IMPORT.matcher(code).replaceAll(" ");
		assertEquals(3, FacadeRatchetTest.count(FacadeRatchetTest.BACKEND3D_IMPORT, code), "the three imports of the facade's package, static included");
		assertEquals(15, FacadeRatchetTest.count(FacadeRatchetTest.BY_NAME_UNIFORMS, body),
				"the by-name writers, setTexture1 and setTexture2D*, getUniform, checkIdValidity, use and unUse, a space before the parenthesis; not uniform(name), not used()");
		assertEquals(4, FacadeRatchetTest.count(FacadeRatchetTest.FACADE_RESOURCES, body),
				"the program, the debug drawer, the vertex array object and the vertex array as parameters, not the import");
		assertEquals(22, FacadeRatchetTest.hidden(code, body));
	}

	@Test
	void theDrawCallsOnTheResourcesAreFound() {
		final String source = "class A { void f() { vbo.bindForRendering(); texture.bindForRendering (0); vbo.renderArrays(RenderMode.TRIANGLE);"
				+ " font.getRendererId(); vbo.unBindForRendering(); a.getRendererIdOf(1); // vbo.renderArrays(x)\n"
				+ " String s = \"renderArrays(\"; } }";
		final String code = FacadeRatchetTest.code(source);
		assertEquals(5, FacadeRatchetTest.count(FacadeRatchetTest.DRAW_CALL, FacadeRatchetTest.IMPORT.matcher(code).replaceAll(" ")),
				"the four names, with a space before the parenthesis; not a longer name, a comment or a string");
	}

	@Test
	void theByNameCallsOfAFileWithoutAProgramAreThoseOfAProgramAccessor() {
		final String source = "class A { void f(Material m, Component c) { m.setTexture0(1, 2); m.setTexture(3); c.getUniform(\"a\"); m.use();"
				+ " c.getProgram().uniformFloat(4, 1f); c.getRenderProgram ( ).setTexture1(5, 1); c.program().use(); c.lit().program.uniformInt(1, 2);"
				+ " c.programs().unUse(); c.programs.use(); } }";
		final String code = FacadeRatchetTest.code(source);
		final String body = FacadeRatchetTest.IMPORT.matcher(code).replaceAll(" ");
		assertEquals(6, FacadeRatchetTest.hidden(code, body),
				"the six calls on an accessor or a field named after a program, get or not; the material's setTexture and use are not a program's");
	}
}
