package lox;

/**
 * Expression syntax trees (CI ch. 5): one record per kind of node, written by hand. No Visitor
 * and no GenerateAst script.
 */
sealed interface Expr {
  record Literal(Object value) implements Expr {}

  // TODO(CP1): add Binary, Grouping and Unary, as records that implement Expr.
}
