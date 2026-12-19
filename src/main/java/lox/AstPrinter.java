package lox;

/**
 * Prints an expression in the book's Lisp-like format, e.g. {@code (* (- 123.0) (group 45.67))}.
 * Use one pattern-matching switch over Expr.
 */
final class AstPrinter {
  private AstPrinter() {}

  static String print(Expr expr) {
    // TODO(CP1): a switch over expr with one case per record.
    throw new UnsupportedOperationException("TODO(CP1): AstPrinter.print");
  }
}
