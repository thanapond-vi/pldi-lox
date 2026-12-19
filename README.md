# PLDI Lox starter

Your Lox interpreter for the PLDI course, written in modern Java (21+) following
*Crafting Interpreters* (CI), chapters 4–10. You fill this repository in over three
checkpoints:

| Checkpoint | You build | CI chapters | Due (tag pushed before that week's session) |
|---|---|---|---|
| CP1 | Scanner, syntax trees, AST printer, expression parser | 4–6 | Week 4 |
| CP2 | Evaluating expressions, statements and state, control flow | 7–9 | Week 7 |
| CP3 | Functions and closures | 10 | Week 8 |

## Setup

1. Install **JDK 21 or newer** and check with `java -version`.
2. Create your own **private** copy of this repository (on GitHub: *Use this template* →
   *Private*), and add the instructor as a collaborator.
3. Clone it and build:

   ```bash
   ./gradlew build          # macOS / Linux
   .\gradlew build          # Windows (PowerShell or cmd)
   ```

   The first run downloads Gradle itself, so it needs internet. Nothing else is downloaded.
   On macOS or Linux, if you get "permission denied", run `chmod +x gradlew` once.
4. Run the CP1 tests and post a screenshot of the `Score:` line in the course Team's Help
   channel:

   ```bash
   ./gradlew loxTest -Psuite=cp1
   ```

   Every test fails at first, with `TODO(CP1)` in the message. That is the expected start.
5. Turn off AI assistants and AI autocomplete in your IDE while you work on the checkpoints.

Any IDE with Gradle support works: IntelliJ IDEA, VS Code with the Java extensions, Eclipse.

## Commands

| Command | What it does |
|---|---|
| `./gradlew build` | Compile everything |
| `./gradlew loxTest -Psuite=cp1` | Run a checkpoint's tests: `cp1`, `cp2` or `cp3` |
| `./gradlew loxTest -Psuite=cp2 -Pfilter=while` | Only the tests whose path contains `while` |
| `./gradlew run --args="hello.lox"` | Run a Lox file; `./gradlew run -q` with no args opens the REPL |
| `./gradlew run --args="--stage=scan hello.lox"` | Print the tokens of a file (also `parse`, `evaluate`) |
| `./gradlew installDist` | Standalone launcher in `build/install/lox/bin/lox` |

The checkpoint suites grow: `cp2` also runs every `cp1` test, and `cp3` runs `cp1` and `cp2`
too. A change that breaks an earlier chapter costs you marks at the next checkpoint.

## What's here

```
src/main/java/lox/
  Lox.java          provided: entry point, --stage flag, error reporting, exit codes
  Token.java        provided: the Token record (its toString is the format the tests expect)
  TokenType.java    provided: all token types
  RuntimeError.java provided: used from CP2 on
  Scanner.java      TODO(CP1)
  Expr.java         TODO(CP1): starts with one record, Literal
  AstPrinter.java   TODO(CP1)
  Parser.java       TODO(CP1)
lox-tests/
  book/             the book's own tests (MIT licence, see book/LICENSE)
  course/cp1..cp3   extra course tests
  course/live/      empty: used during live modifications
  runner/           the test runner (a Java port of the book's test.dart)
```

You may change the provided files if a later chapter needs it, but keep the output formats.

## Rules for every checkpoint

- **Course style, not the book's Visitor.** Syntax trees are a `sealed interface` with one
  `record` per kind of node, written by hand: no Visitor pattern and no `GenerateAst` script.
  Every operation over a tree (printing, evaluating) is a pattern-matching `switch`. See the
  handout *Modern Java for Interpreters*.
- **Output formats must match the book exactly**, because the tests compare text:
  - compile errors: `[line N] Error at 'x': message`, `[line N] Error at end: message`, or
    `[line N] Error: message` from the scanner, all on stderr, then **exit code 65**;
  - runtime errors: the message, then `[line N]` on the next line, on stderr, then
    **exit code 70**;
  - values print like the book: `3`, not `3.0`; `nil`; `true`.
- **Commit often**, and submit by tagging: `git tag cp1` then `git push origin cp1`. The tests
  are run on the tagged commit. To fix a tag before the deadline:
  `git tag -f cp1` then `git push -f origin cp1`.
- **No AI for writing checkpoint code** (asking AI to explain concepts is fine). At each
  checkpoint you change your own interpreter live, in a 20-minute 1:1 on Teams, explaining as
  you go. If you wrote it yourself, that part is quick.

## CP1: scanner and expression parser (CI ch. 4–6)

1. **Scanner** (ch. 4): the full Lox token set, including keywords, strings, numbers,
   comments and line counting. Report errors with `Lox.error(line, message)`:
   `Unexpected character.` and `Unterminated string.`
2. **Syntax trees** (ch. 5): in `Expr.java`, add `Binary`, `Grouping` and `Unary` records
   next to `Literal`.
3. **AST printer** (ch. 5): one `switch` over `Expr`, printing the book's format, e.g.
   `(* (- 123.0) (group 45.67))`.
4. **Parser** (ch. 6): the expression grammar (equality → comparison → term → factor →
   unary → primary) in `parseExpression()`, reporting errors with
   `Lox.error(token, message)` and returning `null` after an error.

`--stage=scan` prints your tokens and `--stage=parse` prints your tree, so you can test each
part by hand. Chapter challenges are optional and not graded.

**Design note (required, not graded):** add a paragraph under *My design notes* below on one
place where your code is structured differently from the book's jlox, and why.

## CP2: evaluation, statements and control flow (CI ch. 7–9)

1. **Interpreter** (ch. 7): evaluate expressions with a `switch`. Throw `RuntimeError` for
   type errors and report it with `Lox.runtimeError`. Then replace the first `TODO(CP2)` in
   `Lox.java` so `--stage=evaluate` prints an expression's value.
2. **Statements and state** (ch. 8): `sealed interface Stmt` with records; `print`,
   expression statements, `var`, assignment, blocks with nested environments; a whole-program
   `parse()` with `synchronize()` error recovery. Replace the second `TODO(CP2)` in `Lox.java`
   to run whole programs. Keep `parseExpression()`: the parse and evaluate stages still use it.
3. **Control flow** (ch. 9): `if`/`else`, `while`, `for` (turned into `while`), and `and`/`or`
   with short-circuiting.

**Design note:** one semantic choice Lox makes in ch. 7–9 (only `nil` and `false` are falsey;
`+` on strings; uninitialized variables are `nil`; `for` as sugar; type errors only at run
time), and whether you would keep it, and why.

## CP3: functions and closures (CI ch. 10)

`Expr.Call`, `Stmt.Function`, `Stmt.Return`; a `LoxCallable` interface with the native
`clock()`; `return` by unwinding with an exception; closures that capture the environment
where the function was declared.

Formats: functions print as `<fn name>`, natives as `<native fn>`. Errors:
`Expected N arguments but got M.` and `Can only call functions and classes.`

The course stops before chapter 11 (the resolver): you read it in week 8 but don't implement
it. Your interpreter will therefore get one closure example wrong; that's expected, and you'll
look at why in week 8.

**Design note:** what do closures cost? For example, why does a returned function keep its
variables alive, and what does that mean for memory?

## My design notes

*(Write your CP1, CP2 and CP3 design notes here.)*
