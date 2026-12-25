package java.util;

/** What a stream has in place of the collections of `List.of`, `Set.of` and `Map.of`. */
final class CollSer implements java.io.Serializable {
  static final int LIST = 1, SET = 2, MAP = 3, LIST_NULLS = 4;
  private final int tag;
  private transient Object[] array;
  CollSer(int tag, Object... a) { this.tag = tag; array = a; }
  private void writeObject(java.io.ObjectOutputStream oos) throws java.io.IOException { oos.defaultWriteObject(); oos.writeInt(array.length); for (Object x : array) oos.writeObject(x); }
  private void readObject(java.io.ObjectInputStream ois) throws java.io.IOException, ClassNotFoundException { ois.defaultReadObject(); array = new Object[ois.readInt()]; for (int k = 0; k < array.length; k++) array[k] = ois.readObject(); }
  private Object readResolve() throws java.io.ObjectStreamException {
    switch (tag & 0xff) {
      case LIST: return List.of(array);
      case LIST_NULLS: return Collections.unmodifiableList(Arrays.asList(array));
      case SET: return Collections.fixedSet(array);
      case MAP: return Collections.fixed(array);
      default: throw new java.io.InvalidObjectException(String.format("invalid flags 0x%x", tag));
    }
  }
}
