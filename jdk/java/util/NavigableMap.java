package java.util;

public interface NavigableMap<K, V> extends SortedMap<K, V> {
  Map.Entry<K, V> lowerEntry(K k);
  K lowerKey(K k);
  Map.Entry<K, V> floorEntry(K k);
  K floorKey(K k);
  Map.Entry<K, V> ceilingEntry(K k);
  K ceilingKey(K k);
  Map.Entry<K, V> higherEntry(K k);
  K higherKey(K k);
  Map.Entry<K, V> firstEntry();
  Map.Entry<K, V> lastEntry();
  Map.Entry<K, V> pollFirstEntry();
  Map.Entry<K, V> pollLastEntry();
  NavigableMap<K, V> descendingMap();
  NavigableSet<K> navigableKeySet();
  NavigableSet<K> descendingKeySet();
  NavigableMap<K, V> subMap(K a, boolean ai, K b, boolean bi);
  NavigableMap<K, V> headMap(K b, boolean bi);
  NavigableMap<K, V> tailMap(K a, boolean ai);
}
