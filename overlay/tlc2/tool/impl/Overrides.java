package tlc2.tool.impl;

import java.util.*;
import tlc2.module.*;

/** Which classes TLC has to look at for operators that are written in Java. It goes through all methods of all classes that an index class names, and most of them are for modules that the specification does not have. */
final class Overrides {
  private Overrides() { }
  /** The classes that this index class gives, in its order, without those that nobody needs with these modules. Null if it has to say it itself. */
  static Class<?>[] of(Class<?> index, Set<String> modules) {
    if (index == TLCBuiltInOverrides.class) { List<Class<?>> l = new ArrayList<>(); for (Class<?> c : new TLCBuiltInOverrides().get()) { String[] m = modules(c); boolean needed = m == null; if (m != null) for (String s : m) needed |= modules.contains(s); if (needed) l.add(c); } return l.toArray(new Class<?>[0]); }
    // In Java there is no such class, and TLC asks as always.
    try { return (Class<?>[]) Class.forName("java.lang.Overrides").getMethod("of", Class.class, Set.class).invoke(null, index, modules); } catch (ReflectiveOperationException e) { return null; }
  }
  /** The modules that TLC's own classes have operators for; null for one that nobody knows here. None of their annotations asks for a warning about a module that is not there. tests/user/Indexes.java compares that with the annotations. */
  static String[] modules(Class<?> c) {
    return c == TLCGetSet.class || c == TLCEval.class ? new String[] {"TLC"} : c == TLCExt.class ? new String[] {"TLCExt"} : c == Json.class ? new String[] {"Json", "IOUtils"} : c == _TLCTrace.class ? new String[] {"_TLCTrace"} : c == _JsonTrace.class ? new String[] {"_JsonTrace"} : c == _Possible.class ? new String[] {"_Possible"} : null;
  }
}
