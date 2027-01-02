package tlc2.tool.impl;

import tlc2.util.Context;
import tlc2.value.impl.Value;

/** What somebody asks `Answers` for and that isn't a definition: a loop (`Reads`), or a part of one (`Parts.Part`). */
abstract class Work extends Known {
  /** Works it out. */
  abstract Value work(Tool t, Context c, Moment m);
}
