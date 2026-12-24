package java.util;

public final class StringJoiner {
  private final String sep, before, after;
  private StringBuilder b;
  private String empty;
  public StringJoiner(CharSequence sep) { this(sep, "", ""); }
  public StringJoiner(CharSequence sep, CharSequence before, CharSequence after) { this.sep = sep.toString(); this.before = before.toString(); this.after = after.toString(); }
  public StringJoiner setEmptyValue(CharSequence s) { empty = s.toString(); return this; }
  public StringJoiner add(CharSequence s) { if (b == null) b = new StringBuilder(); else b.append(sep); b.append(String.valueOf(s)); return this; }
  public StringJoiner merge(StringJoiner o) { if (o == null) throw new NullPointerException(); if (o.b != null) add(o.b.toString()); return this; }
  public int length() { return toString().length(); }
  public String toString() { return b == null ? empty != null ? empty : before + after : before + b + after; }
}
