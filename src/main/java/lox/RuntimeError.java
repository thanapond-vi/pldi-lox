package lox;

/** An error while running a Lox program, reported with the line of the token that caused it. Provided. */
class RuntimeError extends RuntimeException {
  final Token token;

  RuntimeError(Token token, String message) {
    super(message);
    this.token = token;
  }
}
