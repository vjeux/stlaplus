package java.lang;

/** For records in classes that the user brings. */
public abstract class Record {
  protected Record() {}
  @Override public abstract boolean equals(Object o);
  @Override public abstract int hashCode();
  @Override public abstract String toString();
}
