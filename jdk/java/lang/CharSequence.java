package java.lang;

import java.util.stream.IntStream;

public interface CharSequence {
  int length();
  char charAt(int i);
  default boolean isEmpty() { return length() == 0; }
  CharSequence subSequence(int a, int b);
  String toString();
  default IntStream chars() { return toString().chars(); }
  default IntStream codePoints() { return toString().codePoints(); }
}
