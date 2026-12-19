package lox;

import java.util.List;

/** Turns source text into tokens (CI ch. 4). */
final class Scanner {
  private final String source;

  Scanner(String source) {
    this.source = source;
  }

  List<Token> scanTokens() {
    // TODO(CP1): scan the whole source and end with an EOF token. Report errors with
    // Lox.error(line, message), e.g. "Unexpected character." and "Unterminated string."
    throw new UnsupportedOperationException("TODO(CP1): Scanner.scanTokens");
  }
}
