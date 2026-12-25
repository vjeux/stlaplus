public class BadInit { static { if (true) throw new RuntimeException("no"); } public static void main(String[] a) { } }
