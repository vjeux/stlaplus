package java.util;

public final class StringJoiner {
  private final String sep, before, after;
  private StringBuilder b;
  private String empty;
  public StringJoiner(CharSequence delimiter) { this(delimiter, "", ""); }
  public StringJoiner(CharSequence delimiter, CharSequence prefix, CharSequence suffix) { this.sep = delimiter.toString(); this.before = prefix.toString(); this.after = suffix.toString(); }
  public StringJoiner setEmptyValue(CharSequence emptyValue) { empty = emptyValue.toString(); return this; }
  public StringJoiner add(CharSequence newElement) { if (b == null) b = new StringBuilder(); else b.append(sep); b.append(String.valueOf(newElement)); return this; }
  public StringJoiner merge(StringJoiner other) { if (other == null) throw new NullPointerException(); if (other.b != null) add(other.b.toString()); return this; }
  public int length() { return toString().length(); }
  public String toString() { return b == null ? empty != null ? empty : before + after : before + b + after; }
}
