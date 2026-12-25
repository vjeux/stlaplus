public class Init { static { System.out.println("initialized"); } public static void main(String[] a) { System.out.println("main " + System.getProperty("sun.java.command") + " " + a.length); } }
