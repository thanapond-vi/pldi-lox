package runner;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Runs Lox test files against your interpreter and checks its output.
 *
 * <p>A Java port of the test runner from Crafting Interpreters (tool/bin/test.dart, MIT licence),
 * with the same expectation comments:
 *
 * <pre>
 *   // expect: OUTPUT                  a line printed to stdout
 *   // Error at 'x': MESSAGE           a compile error on this line   (exit code 65)
 *   // [line N] Error ...              a compile error on line N      (exit code 65)
 *   // expect runtime error: MESSAGE   a runtime error on this line   (exit code 70)
 *   // stage: scan|parse|evaluate      run the interpreter with --stage=...
 * </pre>
 *
 * Usage: TestRunner SUITE [FILTER]. The interpreter's classpath comes from -Dlox.classpath.
 */
public final class TestRunner {
  private static final Pattern EXPECTED_OUTPUT = Pattern.compile("// expect: ?(.*)");
  private static final Pattern EXPECTED_ERROR = Pattern.compile("// (Error.*)");
  private static final Pattern ERROR_LINE = Pattern.compile("// \\[((java|c) )?line (\\d+)\\] (Error.*)");
  private static final Pattern EXPECTED_RUNTIME_ERROR = Pattern.compile("// expect runtime error: (.+)");
  private static final Pattern SYNTAX_ERROR = Pattern.compile("\\[.*line (\\d+)\\] (Error.+)");
  private static final Pattern STACK_TRACE = Pattern.compile("\\[line (\\d+)\\]");
  private static final Pattern NON_TEST = Pattern.compile("// nontest");
  private static final Pattern STAGE = Pattern.compile("// stage: ?(scan|parse|evaluate)");

  private static final long TIMEOUT_SECONDS = 10;

  private TestRunner() {}

  // ---------------------------------------------------------------------------
  // Suites. Paths are relative to lox-tests/. More specific paths override
  // more general ones, exactly as in the book's runner.

  record Suite(String name, Map<String, String> tests, Map<String, String> stages) {}

  private static Map<String, String> map(Object... pairs) {
    Map<String, String> m = new LinkedHashMap<>();
    for (int i = 0; i < pairs.length; i += 2) m.put((String) pairs[i], (String) pairs[i + 1]);
    return m;
  }

  private static final Map<String, String> EARLY_CHAPTERS =
      map("book/scanning", "skip", "book/expressions", "skip");

  private static final Map<String, String> JAVA_NAN_EQUALITY =
      map("book/number/nan_equality.lox", "skip");

  private static final Map<String, String> NO_JAVA_LIMITS = map(
      "book/limit/loop_too_large.lox", "skip",
      "book/limit/no_reuse_constants.lox", "skip",
      "book/limit/too_many_constants.lox", "skip",
      "book/limit/too_many_locals.lox", "skip",
      "book/limit/too_many_upvalues.lox", "skip",
      "book/limit/stack_overflow.lox", "skip");

  private static final Map<String, String> NO_JAVA_CLASSES = map(
      "book/assignment/to_this.lox", "skip",
      "book/call/object.lox", "skip",
      "book/class", "skip",
      "book/closure/close_over_method_parameter.lox", "skip",
      "book/constructor", "skip",
      "book/field", "skip",
      "book/inheritance", "skip",
      "book/method", "skip",
      "book/number/decimal_point_at_eof.lox", "skip",
      "book/number/trailing_dot.lox", "skip",
      "book/operator/equals_class.lox", "skip",
      "book/operator/equals_method.lox", "skip",
      "book/operator/not_class.lox", "skip",
      "book/regression/394.lox", "skip",
      "book/super", "skip",
      "book/this", "skip",
      "book/return/in_method.lox", "skip",
      "book/variable/local_from_method.lox", "skip");

  private static final Map<String, String> NO_JAVA_FUNCTIONS = map(
      "book/call", "skip",
      "book/closure", "skip",
      "book/for/closure_in_body.lox", "skip",
      "book/for/return_closure.lox", "skip",
      "book/for/return_inside.lox", "skip",
      "book/for/syntax.lox", "skip",
      "book/function", "skip",
      "book/operator/not.lox", "skip",
      "book/regression/40.lox", "skip",
      "book/return", "skip",
      "book/unexpected_character.lox", "skip",
      "book/while/closure_in_body.lox", "skip",
      "book/while/return_closure.lox", "skip",
      "book/while/return_inside.lox", "skip");

  private static final Map<String, String> NO_JAVA_RESOLUTION = map(
      "book/closure/assign_to_shadowed_later.lox", "skip",
      "book/function/local_mutual_recursion.lox", "skip",
      "book/variable/collide_with_parameter.lox", "skip",
      "book/variable/duplicate_local.lox", "skip",
      "book/variable/duplicate_parameter.lox", "skip",
      "book/variable/early_bound.lox", "skip",
      "book/return/at_top_level.lox", "skip",
      "book/variable/use_local_in_initializer.lox", "skip");

  private static Map<String, String> union(List<Map<String, String>> parts) {
    Map<String, String> m = new LinkedHashMap<>();
    for (Map<String, String> p : parts) m.putAll(p);
    return m;
  }

  /** Book stage for the early-chapter tests, which only scan, parse or evaluate one expression. */
  private static final Map<String, String> BOOK_STAGES = map(
      "book/scanning", "scan",
      "book/expressions/parse.lox", "parse",
      "book/expressions/evaluate.lox", "evaluate");

  private static Map<String, Suite> suites() {
    Map<String, Suite> suites = new LinkedHashMap<>();

    Map<String, String> cp1 = map(
        "book", "skip",
        "book/scanning", "pass",
        "book/expressions/parse.lox", "pass",
        "course", "skip",
        "course/cp1", "pass");
    suites.put("cp1", new Suite("cp1", cp1, BOOK_STAGES));

    // Chapters 7-9: the book's chap09_control suite + evaluate.lox + course tests + CP1 again.
    Map<String, String> cp2 = union(List.of(
        map("book", "pass"), EARLY_CHAPTERS, JAVA_NAN_EQUALITY, NO_JAVA_LIMITS,
        NO_JAVA_FUNCTIONS, NO_JAVA_RESOLUTION, NO_JAVA_CLASSES,
        map("book/scanning", "pass",
            "book/expressions/parse.lox", "pass",
            "book/expressions/evaluate.lox", "pass",
            "course", "skip",
            "course/cp1", "pass",
            "course/cp2", "pass")));
    suites.put("cp2", new Suite("cp2", cp2, BOOK_STAGES));

    // Chapter 10, no resolver: the book's chap10_functions suite + course tests + CP1-CP2 again.
    Map<String, String> cp3 = union(List.of(
        map("book", "pass"), EARLY_CHAPTERS, JAVA_NAN_EQUALITY, NO_JAVA_LIMITS,
        NO_JAVA_RESOLUTION, NO_JAVA_CLASSES,
        map("book/scanning", "pass",
            "book/expressions/parse.lox", "pass",
            "book/expressions/evaluate.lox", "pass",
            "course", "skip",
            "course/cp1", "pass",
            "course/cp2", "pass",
            "course/cp3", "pass")));
    suites.put("cp3", new Suite("cp3", cp3, BOOK_STAGES));

    // Whatever test packs the instructor has copied into course/live/.
    suites.put("live", new Suite("live", map("book", "skip", "course", "skip", "course/live", "pass"),
        BOOK_STAGES));
    return suites;
  }

  // ---------------------------------------------------------------------------

  record Expected(int line, String output) {}

  static final class Test {
    final Path file;
    final String path; // relative, with forward slashes
    final Suite suite;
    String stage;
    final List<Expected> expectedOutput = new ArrayList<>();
    final Set<String> expectedErrors = new HashSet<>();
    String expectedRuntimeError;
    int runtimeErrorLine;
    int expectedExitCode = 0;
    int expectations = 0;
    final List<String> failures = new ArrayList<>();

    Test(Path file, String path, Suite suite) {
      this.file = file;
      this.path = path;
      this.suite = suite;
    }

    /** Returns "run", "skip" or "nontest". */
    String parse() throws IOException {
      String state = null;
      String subpath = "";
      String stageFromSuite = null;
      for (String part : path.split("/")) {
        subpath = subpath.isEmpty() ? part : subpath + "/" + part;
        if (suite.tests().containsKey(subpath)) state = suite.tests().get(subpath);
        if (suite.stages().containsKey(subpath)) stageFromSuite = suite.stages().get(subpath);
      }
      if (state == null) throw new IllegalStateException("Unknown test state for '" + path + "'.");
      if (state.equals("skip")) return "skip";
      stage = stageFromSuite;

      List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
      for (int lineNum = 1; lineNum <= lines.size(); lineNum++) {
        String line = lines.get(lineNum - 1);
        if (NON_TEST.matcher(line).find()) return "nontest";

        Matcher m = STAGE.matcher(line);
        if (m.find()) {
          stage = m.group(1);
          continue;
        }
        m = EXPECTED_OUTPUT.matcher(line);
        if (m.find()) {
          expectedOutput.add(new Expected(lineNum, m.group(1)));
          expectations++;
          continue;
        }
        m = EXPECTED_ERROR.matcher(line);
        if (m.find()) {
          expectedErrors.add("[" + lineNum + "] " + m.group(1));
          expectedExitCode = 65;
          expectations++;
          continue;
        }
        m = ERROR_LINE.matcher(line);
        if (m.find()) {
          String language = m.group(2);
          if (language == null || language.equals("java")) {
            expectedErrors.add("[" + m.group(3) + "] " + m.group(4));
            expectedExitCode = 65;
            expectations++;
          }
          continue;
        }
        m = EXPECTED_RUNTIME_ERROR.matcher(line);
        if (m.find()) {
          runtimeErrorLine = lineNum;
          expectedRuntimeError = m.group(1);
          expectedExitCode = 70;
          expectations++;
        }
      }
      if (!expectedErrors.isEmpty() && expectedRuntimeError != null) {
        failures.add("TEST ERROR: cannot expect both compile and runtime errors.");
      }
      return "run";
    }

    void run(List<String> command) {
      if (!failures.isEmpty()) return;
      List<String> cmd = new ArrayList<>(command);
      if (stage != null) cmd.add("--stage=" + stage);
      cmd.add(file.toString());

      List<String> out;
      List<String> err;
      int exitCode;
      try {
        Path errFile = Files.createTempFile("loxtest", ".err");
        Path outFile = Files.createTempFile("loxtest", ".out");
        try {
          ProcessBuilder builder = new ProcessBuilder(cmd)
              .redirectOutput(outFile.toFile())
              .redirectError(errFile.toFile())
              .redirectInput(ProcessBuilder.Redirect.from(nullFile()));
          // Some IDEs and machines set these; the JVM would announce them on stderr.
          builder.environment().remove("JAVA_TOOL_OPTIONS");
          builder.environment().remove("_JAVA_OPTIONS");
          builder.environment().remove("JDK_JAVA_OPTIONS");
          Process p = builder.start();
          if (!p.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            p.destroyForcibly();
            failures.add("Timed out after " + TIMEOUT_SECONDS + " s (infinite loop?).");
            return;
          }
          exitCode = p.exitValue();
          out = readLines(outFile);
          err = readLines(errFile);
          err.removeIf(line -> line.startsWith("Picked up ") && line.contains("OPTIONS"));
        } finally {
          Files.deleteIfExists(errFile);
          Files.deleteIfExists(outFile);
        }
      } catch (IOException | InterruptedException e) {
        failures.add("Could not run the interpreter: " + e);
        return;
      }

      if (expectedRuntimeError != null) validateRuntimeError(err);
      else validateCompileErrors(err);
      validateExitCode(exitCode, err);
      validateOutput(out);
    }

    private static java.io.File nullFile() {
      return new java.io.File(System.getProperty("os.name").startsWith("Windows") ? "NUL" : "/dev/null");
    }

    private static List<String> readLines(Path p) throws IOException {
      String text = Files.readString(p, StandardCharsets.UTF_8);
      List<String> lines = new ArrayList<>(List.of(text.split("\r?\n", -1)));
      if (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) lines.remove(lines.size() - 1);
      return lines;
    }

    private void validateRuntimeError(List<String> errorLines) {
      if (errorLines.size() < 2) {
        failures.add("Expected runtime error '" + expectedRuntimeError + "' and got none.");
        return;
      }
      if (!errorLines.get(0).equals(expectedRuntimeError)) {
        failures.add("Expected runtime error '" + expectedRuntimeError + "' and got:");
        failures.add(errorLines.get(0));
      }
      Matcher match = null;
      for (String line : errorLines.subList(1, errorLines.size())) {
        Matcher m = STACK_TRACE.matcher(line);
        if (m.find()) {
          match = m;
          break;
        }
      }
      if (match == null) {
        failures.add("Expected stack trace and got:");
        failures.addAll(errorLines.subList(1, errorLines.size()));
      } else {
        int stackLine = Integer.parseInt(match.group(1));
        if (stackLine != runtimeErrorLine) {
          failures.add("Expected runtime error on line " + runtimeErrorLine
              + " but was on line " + stackLine + ".");
        }
      }
    }

    private void validateCompileErrors(List<String> errorLines) {
      Set<String> found = new HashSet<>();
      int unexpected = 0;
      for (String line : errorLines) {
        Matcher m = SYNTAX_ERROR.matcher(line);
        if (m.find()) {
          String error = "[" + m.group(1) + "] " + m.group(2);
          if (expectedErrors.contains(error)) {
            found.add(error);
          } else {
            if (unexpected < 10) {
              failures.add("Unexpected error:");
              failures.add(line);
            }
            unexpected++;
          }
        } else if (!line.isEmpty()) {
          if (unexpected < 10) {
            failures.add("Unexpected output on stderr:");
            failures.add(line);
          }
          unexpected++;
        }
      }
      if (unexpected > 10) failures.add("(truncated " + (unexpected - 10) + " more...)");
      for (String error : expectedErrors) {
        if (!found.contains(error)) failures.add("Missing expected error: " + error);
      }
    }

    private void validateExitCode(int exitCode, List<String> errorLines) {
      if (exitCode == expectedExitCode) return;
      failures.add("Expected return code " + expectedExitCode + " and got " + exitCode + ". Stderr:");
      failures.addAll(errorLines.subList(0, Math.min(10, errorLines.size())));
    }

    private void validateOutput(List<String> outputLines) {
      int index = 0;
      for (; index < outputLines.size(); index++) {
        String line = outputLines.get(index);
        if (index >= expectedOutput.size()) {
          failures.add("Got output '" + line + "' when none was expected.");
          continue;
        }
        Expected expected = expectedOutput.get(index);
        if (!expected.output().equals(line)) {
          failures.add("Expected output '" + expected.output() + "' on line " + expected.line()
              + " and got '" + line + "'.");
        }
      }
      while (index < expectedOutput.size()) {
        Expected expected = expectedOutput.get(index);
        failures.add("Missing expected output '" + expected.output() + "' on line "
            + expected.line() + ".");
        index++;
      }
    }
  }

  // ---------------------------------------------------------------------------

  public static void main(String[] args) throws Exception {
    Map<String, Suite> suites = suites();
    String suiteName = args.length > 0 ? args[0] : "cp1";
    String filter = args.length > 1 ? args[1] : "";
    Suite suite = suites.get(suiteName);
    if (suite == null) {
      System.out.println("Unknown suite '" + suiteName + "'. Suites: " + String.join(", ", suites.keySet()));
      System.exit(64);
    }

    String classpath = System.getProperty("lox.classpath");
    if (classpath == null) {
      System.out.println("Run this through Gradle: ./gradlew loxTest -Psuite=" + suiteName);
      System.exit(64);
    }
    String java = ProcessHandle.current().info().command().orElse("java");
    List<String> command = List.of(java,
        "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8",
        "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Xshare:auto",
        "-cp", classpath, "lox.Lox");

    Path root = Paths.get("lox-tests");
    List<Test> tests = new ArrayList<>();
    int skipped = 0;
    try (Stream<Path> files = Files.walk(root)) {
      for (Path file : files.filter(p -> p.toString().endsWith(".lox"))
          .sorted(Comparator.comparing(Path::toString)).toList()) {
        String rel = root.relativize(file).toString().replace('\\', '/');
        if (!filter.isEmpty() && !rel.contains(filter)) continue;
        Test test = new Test(file, rel, suite);
        String state;
        try {
          state = test.parse();
        } catch (IllegalStateException e) {
          continue; // a file outside this suite's map (e.g. a stray .lox elsewhere)
        }
        if (state.equals("run")) tests.add(test);
        else if (state.equals("skip")) skipped++;
      }
    }

    if (tests.isEmpty()) {
      System.out.println("No tests to run in suite '" + suiteName + "'"
          + (filter.isEmpty() ? "" : " matching '" + filter + "'") + ".");
      System.out.println("Score: 0/0");
      return;
    }

    int threads = Math.max(1, Runtime.getRuntime().availableProcessors());
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    List<Future<?>> futures = new ArrayList<>();
    for (Test t : tests) futures.add(pool.submit(() -> t.run(command)));
    for (Future<?> f : futures) f.get();
    pool.shutdown();

    int passed = 0;
    for (Test t : tests) {
      if (t.failures.isEmpty()) {
        passed++;
      } else {
        System.out.println("FAIL " + t.path);
        for (String f : t.failures) System.out.println("     " + f);
        System.out.println();
      }
    }
    System.out.println("Suite " + suiteName + ": " + passed + " passed, " + (tests.size() - passed)
        + " failed" + (skipped > 0 ? " (" + skipped + " book tests not in this checkpoint)" : "") + ".");
    System.out.println("Score: " + passed + "/" + tests.size());
  }
}
