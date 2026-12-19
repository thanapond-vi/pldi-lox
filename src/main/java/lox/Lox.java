package lox;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * Entry point: {@code lox [--stage=scan|parse|evaluate] [file]}. Provided.
 *
 * <p>Stages: {@code scan} prints the tokens, {@code parse} parses one expression and prints its
 * syntax tree, {@code evaluate} evaluates one expression and prints its value, and the default
 * runs a whole program. The test runner chooses the stage for each test.
 *
 * <p>Exit codes follow the book: 65 after a compile (scan or parse) error, 70 after a runtime
 * error, 64 for bad command-line usage.
 */
public final class Lox {
  static boolean hadError = false;
  static boolean hadRuntimeError = false;

  enum Stage { SCAN, PARSE, EVALUATE, RUN }

  private Lox() {}

  public static void main(String[] args) throws IOException {
    Stage stage = Stage.RUN;
    String file = null;
    for (String arg : args) {
      if (arg.startsWith("--stage=")) {
        stage = switch (arg.substring("--stage=".length())) {
          case "scan" -> Stage.SCAN;
          case "parse" -> Stage.PARSE;
          case "evaluate" -> Stage.EVALUATE;
          case "run" -> Stage.RUN;
          default -> {
            usage();
            yield Stage.RUN;
          }
        };
      } else if (file == null) {
        file = arg;
      } else {
        usage();
      }
    }
    if (file != null) {
      runFile(file, stage);
    } else {
      runPrompt(stage);
    }
  }

  private static void usage() {
    System.out.println("Usage: lox [--stage=scan|parse|evaluate] [script]");
    System.exit(64);
  }

  private static void runFile(String path, Stage stage) throws IOException {
    String source = Files.readString(Paths.get(path), StandardCharsets.UTF_8);
    run(source, stage);
    if (hadError) System.exit(65);
    if (hadRuntimeError) System.exit(70);
  }

  private static void runPrompt(Stage stage) throws IOException {
    BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
    while (true) {
      System.out.print("> ");
      System.out.flush();
      String line = reader.readLine();
      if (line == null) break;
      run(line, stage);
      hadError = false;
      hadRuntimeError = false;
    }
  }

  private static void run(String source, Stage stage) {
    Scanner scanner = new Scanner(source);
    List<Token> tokens = scanner.scanTokens();

    if (stage == Stage.SCAN) {
      for (Token token : tokens) System.out.println(token);
      return;
    }

    Parser parser = new Parser(tokens);

    if (stage == Stage.PARSE) {
      Expr expression = parser.parseExpression();
      if (hadError) return;
      System.out.println(AstPrinter.print(expression));
      return;
    }

    if (stage == Stage.EVALUATE) {
      Expr expression = parser.parseExpression();
      if (hadError) return;
      // TODO(CP2): evaluate the expression with your Interpreter and print its value.
      throw new UnsupportedOperationException("TODO(CP2): --stage=evaluate");
    }

    // TODO(CP2): parse the whole program (parser.parse()) and, if there was no error, run it.
    throw new UnsupportedOperationException("TODO(CP2): running whole programs");
  }

  // ---- Error reporting (the formats the tests expect) -----------------------

  /** A scanner error: {@code [line N] Error: message}. */
  static void error(int line, String message) {
    report(line, "", message);
  }

  /** A parser error: {@code [line N] Error at 'x': message} or {@code ... Error at end: ...}. */
  static void error(Token token, String message) {
    if (token.type() == TokenType.EOF) {
      report(token.line(), " at end", message);
    } else {
      report(token.line(), " at '" + token.lexeme() + "'", message);
    }
  }

  private static void report(int line, String where, String message) {
    System.err.println("[line " + line + "] Error" + where + ": " + message);
    hadError = true;
  }

  /** A runtime error: the message, then {@code [line N]}. Exit code 70. */
  static void runtimeError(RuntimeError error) {
    System.err.println(error.getMessage() + "\n[line " + error.token.line() + "]");
    hadRuntimeError = true;
  }
}
