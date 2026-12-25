package java.lang;

public class ArrayIndexOutOfBoundsException extends IndexOutOfBoundsException {
  public ArrayIndexOutOfBoundsException() {}
  public ArrayIndexOutOfBoundsException(String s) { super(s); }
  public ArrayIndexOutOfBoundsException(int i) { super("Array index out of range: " + i); }
}
