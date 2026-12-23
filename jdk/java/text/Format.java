package java.text;

public abstract class Format implements java.io.Serializable, Cloneable {
  protected Format() {}
  public final String format(Object o) { return text(o); }
  abstract String text(Object o);
}
