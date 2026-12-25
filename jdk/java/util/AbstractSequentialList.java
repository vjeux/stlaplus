package java.util;

public abstract class AbstractSequentialList<E> extends AbstractList<E> {
  protected AbstractSequentialList() {}
  public E get(int i) { try { return listIterator(i).next(); } catch (NoSuchElementException e) { throw new IndexOutOfBoundsException("Index: " + i); } }
  public E set(int i, E element) { try { ListIterator<E> l = listIterator(i); E old = l.next(); l.set(element); return old; } catch (NoSuchElementException e) { throw new IndexOutOfBoundsException("Index: " + i); } }
  public void add(int i, E element) { try { listIterator(i).add(element); } catch (NoSuchElementException e) { throw new IndexOutOfBoundsException("Index: " + i); } }
  public E remove(int i) { try { ListIterator<E> l = listIterator(i); E old = l.next(); l.remove(); return old; } catch (NoSuchElementException e) { throw new IndexOutOfBoundsException("Index: " + i); } }
  public boolean addAll(int index, Collection<? extends E> c) {
    try {
      boolean r = false;
      ListIterator<E> l = listIterator(index);
      for (E e : c) { l.add(e); r = true; }
      return r;
    } catch (NoSuchElementException e) { throw new IndexOutOfBoundsException("Index: " + index); }
  }
  public Iterator<E> iterator() { return listIterator(); }
  public abstract ListIterator<E> listIterator(int i);
}
