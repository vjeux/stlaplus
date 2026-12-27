package stla.spec;

/**
 * Code that other code calls: something that uses itself, with sets as bits and not as numbers of values. It has a frame of its own in the array of registers, behind that of the caller. There the first word says how
 * deep it is, and later whether it has come to its end; the second one where the caller goes on; then come the words of its arguments, and those of its result.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: arguments and results are the words of a form, and a counter says how deep it goes.
 */
final class Function {
  /** So many calls inside of each other. What goes deeper is up to TLC: there it can end with a `StackOverflowError`, and code that goes on would hide that. blood-tla has 2,000 here, and no such error. */
  static final int DEEP = 200;
  static final int HEAD = 2;
  final String name; final int args, results; /** Null as long as it is being written. */ Code code;
  Function(String name, int args, int results) { this.name = name; this.args = args; this.results = results; }
  /** Registers that the code gets, with those for the result, which only `Code.RETURN` writes. */
  int inputs() { return HEAD + args + results; }
}
