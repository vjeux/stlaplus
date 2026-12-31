package tlc2.value.impl;

/** Whether there can be values that TLC can't compare with some of the others, see `Filled.end`. It stands in a class of its own, which has nothing to do when it begins: the evaluator asks that all the time, and else it had to ask first whether `Filled` has begun. */
final class Mixed { private Mixed() { } static volatile boolean apart; }
