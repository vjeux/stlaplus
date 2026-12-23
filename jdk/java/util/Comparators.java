package java.util;

/** Comparators whose class names are part of the format of serialization. */
class Comparators {
  enum NaturalOrderComparator implements Comparator<Comparable<Object>> {
    INSTANCE;
    public int compare(Comparable<Object> a, Comparable<Object> b) { return a.compareTo(b); }
    public Comparator<Comparable<Object>> reversed() { return Collections.reverseOrder(); }
  }
}
