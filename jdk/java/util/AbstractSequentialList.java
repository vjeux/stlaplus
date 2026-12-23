package java.util;

public abstract class AbstractSequentialList<E> extends AbstractList<E> {
  protected AbstractSequentialList() {}
  public E get(int i) { try { return listIterator(i).next(); } catch (NoSuchElementException e) { throw new IndexOutOfBoundsException("Index: " + i); } }
  public Iterator<E> iterator() { return listIterator(); }
  public abstract ListIterator<E> listIterator(int i);
}
