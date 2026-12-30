package tlc2.value.impl;

/**
 * Who has to know before a value changes in place: a function or a record that gets sorted, or a function that gets the list of its values. That is TLC's debugger, whose frames show the values as they were when TLC made each frame. A set that gets sorted needs none of this: in TLC, too, all share the
 * same one.
 */
public final class InPlace {
  /** Null: nobody. */ public static volatile Runnable before;
  static void now() { final Runnable r = before; if (r != null) r.run(); }
}
