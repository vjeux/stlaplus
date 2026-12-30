package stla.spec;

/** In which order the words of a state stand in its row where not all of them are compared: those in front are. See {@link Pack}. */
class Front {
  /** The words in their order. The first `still` of them are compared as they are, and those behind them up to `upto` as the smallest ones that permutations make of them, see {@link Images}. All others only stand there. */
  final int[] order; int still, upto;
  /** Words with the same number here have the same room in the row; and how many bits each of them needs at least. */
  final int[] room, least;
  Front(int words) { order = new int[words]; least = new int[words]; room = new int[words]; for (int i = 0; i < words; i++) room[i] = i; }
  /** The same once more. */ Front(Front of) { order = of.order; still = of.still; upto = of.upto; room = of.room; least = of.least; }
  static int words(Shape[] l) { int n = 0; for (Shape s : l) n += s.words(); return n; }

  /** With a view that only leaves out some variables, the words of the others stand in front. `in`: whether a variable is in it. */
  static Front of(Shape[] shapes, boolean[] in) {
    Front f = new Front(words(shapes)); int m = 0;
    for (int k = 0; k < 2; k++) { int at = 0; for (int i = 0; i < shapes.length; i++) { for (int j = 0; j < shapes[i].words(); j++) if (in[i] == (k == 0)) f.order[m++] = at + j; at += shapes[i].words(); } if (k == 0) f.still = f.upto = m; }
    return f;
  }
}
