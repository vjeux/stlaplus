package java.text;

public abstract class Format implements java.io.Serializable, Cloneable {
  protected Format() {}
  public final String format(Object obj) { return text(obj); }
  abstract String text(Object o);
  public Object parseObject(String s, ParsePosition p) { throw new UnsupportedOperationException(); }
  public Object parseObject(String source) throws ParseException { ParsePosition p = new ParsePosition(0); Object o = parseObject(source, p); if (p.index == 0) throw new ParseException("Format.parseObject(String) failed", p.errorIndex); return o; }
  public Object clone() { try { return super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); } }
}
