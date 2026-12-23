package org.eclipse.lsp4j.jsonrpc.json;

import com.google.gson.JsonObject;
import java.util.*;

/** Part of a message: a list of named values. */
public abstract class Data {
  /** Names and values by turns, inherited ones last. */
  protected abstract Object[] fields();
  public abstract void read(JsonObject o);

  protected static Object[] join(Object[] a, Object[] b) { Object[] r = Arrays.copyOf(a, a.length + b.length); System.arraycopy(b, 0, r, a.length, b.length); return r; }
  protected static IllegalArgumentException missing(String name) { return new IllegalArgumentException("Property must not be null: " + name); }

  @Override public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    return Arrays.deepEquals(fields(), ((Data) o).fields());
  }
  @Override public int hashCode() {
    int h = 1;
    Object[] f = fields();
    for (int i = 1; i < f.length; i += 2) h = 31 * h + (f[i] == null ? 0 : f[i] instanceof Object[] ? Arrays.deepHashCode((Object[]) f[i]) : f[i] instanceof int[] ? Arrays.hashCode((int[]) f[i]) : f[i].hashCode());
    return h;
  }
  @Override public String toString() { StringBuilder b = new StringBuilder(); print(b, this, ""); return b.toString(); }

  private static void print(StringBuilder b, Object o, String in) {
    if (o instanceof Data) {
      b.append(o.getClass().getSimpleName()).append(" [");
      Object[] f = ((Data) o).fields();
      for (int i = 0; i < f.length; i += 2) { b.append('\n').append(in).append("  ").append(f[i]).append(" = "); print(b, f[i + 1], in + "  "); }
      b.append('\n').append(in).append(']');
    } else if (o instanceof Object[]) {
      b.append('[');
      String sep = "";
      for (Object x : (Object[]) o) { b.append(sep); print(b, x, in); sep = ", "; }
      b.append(']');
    } else if (o instanceof int[]) b.append(Arrays.toString((int[]) o));
    else if (o instanceof String) b.append('"').append(o).append('"');
    else if (o instanceof org.eclipse.lsp4j.jsonrpc.messages.Either) b.append(o.toString().replace("\n", "\n" + in));
    else b.append(o);
  }
}
