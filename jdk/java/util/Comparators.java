package java.util;

/** Comparators whose class names are part of the format of serialization. */
class Comparators {
  enum NaturalOrderComparator implements Comparator<Comparable<Object>> {
    INSTANCE;
    public int compare(Comparable<Object> c1, Comparable<Object> c2) { return c1.compareTo(c2); }
    public Comparator<Comparable<Object>> reversed() { return Collections.reverseOrder(); }
  }
}
