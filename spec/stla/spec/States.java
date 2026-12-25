package stla.spec;

import java.io.IOException;

/**
 * What {@link Live} has to know about the states of a search: they are numbers from 0 on, in the order in which TLC finds them, and they are done in this order. Whoever has the states also works
 * out what the tests say about them, see `Live.add`.
 */
interface States {
  /** How many there are. */
  int count();
  /** TLC's fingerprint of each of them. */
  long[] fingerprints();
  /** Takes some words of memory off what the search may use; false if there are not so many. */
  boolean take(long words);
  /** Hands everything over to TLC. Nobody works on a state at the same time. */
  void leave() throws IOException;
  /** TLC's worker, for the size that its set of next states begins with. */
  tlc2.tool.Worker host();
}
