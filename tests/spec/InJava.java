/** InJava LIBRARY ARGUMENTS OF TLC: Java's TLC with the compiler and its machine code, see machine.c. The classes of `spec` and `overlay` come first. */
public class InJava { public static void main(String[] a) throws Throwable { System.load(a[0]); tlc2.TLC.main(java.util.Arrays.copyOfRange(a, 1, a.length)); } }
