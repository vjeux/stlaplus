package java.util;

public class Vector<E> extends AbstractList<E> implements List<E>, RandomAccess, Cloneable, java.io.Serializable {
  protected Object[] elementData;
  protected int elementCount;
  protected int capacityIncrement;

  public Vector() { this(10); }
  public Vector(int cap) { this(cap, 0); }
  public Vector(int cap, int inc) { if (cap < 0) throw new IllegalArgumentException("Illegal Capacity: " + cap); elementData = new Object[cap]; capacityIncrement = inc; }
  public Vector(Collection<? extends E> c) { elementData = Arrays.copyOf(c.toArray(), c.size(), Object[].class); elementCount = elementData.length; }

  private void room(int need) {
    int k = elementData.length;
    if (need > k) elementData = Arrays.copyOf(elementData, Math.max(need, k + (capacityIncrement > 0 ? capacityIncrement : k)));
  }
  private void check(int i) { if (i >= elementCount) throw new ArrayIndexOutOfBoundsException(i + " >= " + elementCount); }
  public synchronized void copyInto(Object[] o) { System.arraycopy(elementData, 0, o, 0, elementCount); }
  public synchronized void trimToSize() { modCount++; elementData = Arrays.copyOf(elementData, elementCount); }
  public synchronized void ensureCapacity(int n) { modCount++; room(n); }
  public synchronized void setSize(int n) { modCount++; room(n); for (int i = n; i < elementCount; i++) elementData[i] = null; elementCount = n; }
  public synchronized int capacity() { return elementData.length; }
  public synchronized int size() { return elementCount; }
  public synchronized boolean isEmpty() { return elementCount == 0; }
  public Enumeration<E> elements() {
    return new Enumeration<E>() {
      int i;
      public boolean hasMoreElements() { return i < elementCount; }
      public E nextElement() { synchronized (Vector.this) { if (i < elementCount) return at(i++); } throw new NoSuchElementException("Vector Enumeration"); }
    };
  }
  @SuppressWarnings("unchecked") private E at(int i) { return (E) elementData[i]; }
  public boolean contains(Object o) { return indexOf(o, 0) >= 0; }
  public int indexOf(Object o) { return indexOf(o, 0); }
  public synchronized int indexOf(Object o, int from) {
    for (int i = from; i < elementCount; i++) if (o == null ? elementData[i] == null : o.equals(elementData[i])) return i;
    return -1;
  }
  public synchronized int lastIndexOf(Object o) {
    for (int i = elementCount - 1; i >= 0; i--) if (o == null ? elementData[i] == null : o.equals(elementData[i])) return i;
    return -1;
  }
  public synchronized E elementAt(int i) { check(i); return at(i); }
  public synchronized E firstElement() { if (elementCount == 0) throw new NoSuchElementException(); return at(0); }
  public synchronized E lastElement() { if (elementCount == 0) throw new NoSuchElementException(); return at(elementCount - 1); }
  public synchronized void setElementAt(E e, int i) { check(i); elementData[i] = e; }
  public synchronized void removeElementAt(int i) {
    check(i);
    if (i < 0) throw new ArrayIndexOutOfBoundsException(i);
    modCount++;
    System.arraycopy(elementData, i + 1, elementData, i, elementCount - i - 1);
    elementData[--elementCount] = null;
  }
  public synchronized void insertElementAt(E e, int i) {
    if (i > elementCount) throw new ArrayIndexOutOfBoundsException(i + " > " + elementCount);
    modCount++;
    room(elementCount + 1);
    System.arraycopy(elementData, i, elementData, i + 1, elementCount - i);
    elementData[i] = e;
    elementCount++;
  }
  public synchronized void addElement(E e) { modCount++; room(elementCount + 1); elementData[elementCount++] = e; }
  public synchronized boolean removeElement(Object o) { modCount++; int i = indexOf(o); if (i < 0) return false; removeElementAt(i); return true; }
  public synchronized void removeAllElements() { modCount++; for (int i = 0; i < elementCount; i++) elementData[i] = null; elementCount = 0; }
  public synchronized Object clone() { Vector<E> v = new Vector<>(elementCount, capacityIncrement); System.arraycopy(elementData, 0, v.elementData, 0, elementCount); v.elementCount = elementCount; return v; }
  public synchronized Object[] toArray() { return Arrays.copyOf(elementData, elementCount, Object[].class); }
  public synchronized E get(int i) { if (i >= elementCount) throw new ArrayIndexOutOfBoundsException(i); return at(i); }
  public synchronized E set(int i, E e) { if (i >= elementCount) throw new ArrayIndexOutOfBoundsException(i); E old = at(i); elementData[i] = e; return old; }
  public synchronized boolean add(E e) { addElement(e); return true; }
  public boolean remove(Object o) { return removeElement(o); }
  public void add(int i, E e) { insertElementAt(e, i); }
  public synchronized E remove(int i) { E old = get(i); removeElementAt(i); return old; }
  public void clear() { removeAllElements(); }
  public synchronized boolean addAll(Collection<? extends E> c) {
    Object[] v = c.toArray();
    modCount++;
    room(elementCount + v.length);
    System.arraycopy(v, 0, elementData, elementCount, v.length);
    elementCount += v.length;
    return v.length > 0;
  }
  protected synchronized void removeRange(int x, int y) {
    modCount++;
    System.arraycopy(elementData, y, elementData, x, elementCount - y);
    for (int k = elementCount - (y - x); k < elementCount; k++) elementData[k] = null;
    elementCount -= y - x;
  }
  public synchronized boolean equals(Object o) { return super.equals(o); }
  public synchronized int hashCode() { return super.hashCode(); }
  public synchronized String toString() { return super.toString(); }
  private void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = o.putFields(); synchronized (this) { f.put("capacityIncrement", capacityIncrement); f.put("elementCount", elementCount); f.put("elementData", elementData.clone()); } o.writeFields(); }
  private void readObject(java.io.ObjectInputStream i) throws java.io.IOException, ClassNotFoundException {
    // As in Java, the increment is lost.
    java.io.ObjectInputStream.GetField f = i.readFields();
    int n = f.get("elementCount", 0);
    Object[] a = (Object[]) f.get("elementData", (Object) null);
    if (n < 0 || a == null || n > a.length) throw new java.io.StreamCorruptedException("Inconsistent vector internals");
    elementCount = n;
    elementData = a.clone();
  }
}
