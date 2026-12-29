import java.util.*;
/** Lang: the language, the country and the encodings that Java finds, and what it writes for letters outside of ASCII. */
public class Lang { public static void main(String[] a) throws Exception {
  for (String k : new String[] {"user.language", "user.country", "user.script", "user.variant", "user.language.display", "user.country.display", "user.language.format", "user.country.format", "native.encoding", "sun.jnu.encoding", "stdout.encoding", "stderr.encoding", "file.encoding"}) System.out.println(k + " " + System.getProperty(k));
  System.out.println(Locale.getDefault() + " " + Locale.getDefault(Locale.Category.DISPLAY) + " " + Locale.getDefault(Locale.Category.FORMAT) + " " + String.format("%,d %.2f", 1234567, 1.5)); System.out.println("letters \u00e9 \u20ac \u4e2d \u0416 \u00df \ud83d\ude00 end"); System.err.println("letters \u00e9 \u20ac \u4e2d \u0416 \u00df \ud83d\ude00 end"); } }
