package stla.spec;

/**
 * Whoever has the states of a search instead of TLC, as {@link Live} sees it. They are numbers from 0 on, in the order in which TLC finds them, and they are done in this order. For each state, whoever has
 * them calls `Live.begin`, `saw` for each next state that is inside of the constraints, as TLC finds it, then `add`, `tell` for what the tests say, and `added`. If one of these can't be done, everything goes
 * to TLC, and TLC does this part of the state itself.
 */
interface States {
  /** TLC goes on alone from here on: it gets all states, and `Live.back` their fingerprints. Nobody works on a state at the same time. */
  void leave() throws java.io.IOException;
  /** The number of a state that TLC has made, or -1 if it is not known. With a view or symmetry, that of the first one that is alike. */
  int number(tlc2.tool.TLCState s);
  /** Where the search stands between two states; null if nobody can go back there. */
  long[] here();
  /** Goes back there, and then somebody calls `leave`. False if what came after it can be noticed; then nothing has changed. */
  boolean back(long[] here);
}
