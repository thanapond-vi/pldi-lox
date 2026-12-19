package lox;

import java.util.List;

/** Recursive-descent parser (CI ch. 6; statements arrive in ch. 8). */
final class Parser {
  private final List<Token> tokens;
  private int current = 0;

  Parser(List<Token> tokens) {
    this.tokens = tokens;
  }

  /**
   * Parses a single expression with the grammar of CI ch. 6. Reports errors with
   * Lox.error(token, message) and returns null after an error.
   */
  Expr parseExpression() {
    // TODO(CP1): equality -> comparison -> term -> factor -> unary -> primary.
    throw new UnsupportedOperationException("TODO(CP1): Parser.parseExpression");
  }
}
