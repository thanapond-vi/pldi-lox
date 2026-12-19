package lox;

/**
 * A token: its type, the source text it came from, its value (for numbers and strings) and its
 * line. Provided.
 *
 * <p>toString is overridden to print the book's format, which the scanning tests expect:
 * {@code NUMBER 123 123.0}, {@code IDENTIFIER andy null}, {@code EOF  null}.
 */
record Token(TokenType type, String lexeme, Object literal, int line) {
  @Override
  public String toString() {
    return type + " " + lexeme + " " + literal;
  }
}
