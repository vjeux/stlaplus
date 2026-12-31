import java.io.ByteArrayInputStream;
import java.io.Reader;
import java.io.StringReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import tla2sany.parser.SimpleCharStream;
import tla2sany.parser.TLAplusParserTokenManager;
import tla2sany.parser.Token;

/**
 * Prints numbers made from all tokens that SANY's lexer finds: kind, image, place, and the comments before it, up to the end or to the first error, with its text. First one line for each module below some
 * directories, then one for each 1000 random texts, which are read as the text of a specification, some of them with the text in front of the first module, some for all texts of three characters, and one for each 100 long ones. SANY's messages show only a few of these. Run it with TLC's classes and with those of `overlay/`, and
 * compare the two outputs:
 *
 *   java -cp CLASSES:tla2tools.jar Tokens.java SEED COUNT DIR...
 */
public class Tokens {
  /** The lexer in `overlay/` knows words by numbers. These have the same ones: two short strings, two long words, and a word that is the beginning of another one. And strings whose first part is one, too. */
  static final String[] ALIKE = {"\"a\u0161\"", "\"ba\"", "AaAaAaAaAa", "BBBBBBBBBB", "AaAaBBBBAa", "a_long_worda", "a_long_wordaZhkn8A", "\"\\\"\"", "\"\\\" \"", "\"a\\\\\"", "\"a\\\"b\"", "\"\\q\"", "[]ASSUME", "[]PROVE", "[]A", "<=>"};
  static final String[] PIECES = {"x", "ab", "W", "S", "WF", "SF", "WF_", "SF_", "_", "__", "0", "1", "42", "3a", "1_", ".", "..", "...", ".\\/", "./\\", "\\/", "/\\", "\\", "\\b01", "\\o17", "\\hfF", "\\in", "\\notin", "\\E", "\\EE", "\\A", "\\X",
    "<", ">", "<1>", "<1>a", "<*>", "<+>b.", "<1>2.", "<<", ">>", ">>_", "<-", "->", "|->", "-+->", "-", "--", "----", "=", "==", "====", "=>", "=<", "=|", "@", "@@", ":", "::", ":=", "::=", ":>", "!", "!!", "#", "##", "$", "%", "&", "'", "\"", "\"a\"", "\"\\\"\"",
    "(", ")", "(+)", "(-)", "(\\X)", "(*", "*)", "\\*", "(*.", "[", "]", "[]", "]_", "{", "}", "|", "||", "|-", "|=", "^", "^+", "^*", "^#", "~", "~>", "*", "+", "++", ",", "?", "??", "/", "//", "/=", "MODULE", "---- MODULE", "EXTENDS", "LET", "IN", "INSTANCE", "LOCAL", "ASSUME",
    "THEOREM", "PROOF", "QED", "BY", "LAMBDA", "RECURSIVE", "UNCHANGED", "ENABLED", "DOMAIN", "SUBSET", "UNION", "IF", "THEN", "CHOOSE", "EXCEPT", "STATE", "TEMPORAL", " ", " ", " ", "\n", "\r\n", "\r", "\t", "\u00e9", "\u2200", "\ud835\udc00", "\0", "\u007f", "`", ";"};

  public static void main(String[] args) throws Exception {
    Random r = new Random(Long.parseLong(args[0]));
    int count = Integer.parseInt(args[1]);
    long[] all = {0, 0, 0};
    for (int i = 2; i < args.length; i++) {
      List<Path> files;
      try (var l = Files.walk(Path.of(args[i]))) { files = l.filter(p -> p.toString().endsWith(".tla")).sorted().toList(); }
      for (Path f : files) System.out.println(f.getFileName() + " " + Long.toHexString(read(new String(Files.readAllBytes(f), StandardCharsets.UTF_8), 0, all)));
    }
    System.out.println(all[0] + " tokens, " + all[1] + " texts with an error");
    all = new long[3];
    long sum = 7;
    for (int i = 1; i <= count; i++) {
      StringBuilder b = new StringBuilder();
      for (int n = 1 + r.nextInt(14); n > 0; n--) b.append(r.nextInt(12) == 0 ? "" + (char) r.nextInt(r.nextInt(3) == 0 ? 0x3000 : 128) : r.nextInt(8) == 0 ? ALIKE[r.nextInt(ALIKE.length)] : PIECES[r.nextInt(PIECES.length)]);
      sum = sum * 1000003 + read(b.toString(), r.nextInt(6) == 0 ? r.nextInt(2) : 2, all);
      if (i % 1000 == 0 || i == count) System.out.println("random " + i + " " + Long.toHexString(sum));
    }
    System.out.println(all[0] + " tokens, " + all[1] + " texts with an error");
    // All texts of three characters, and of five from those that decide most, each one twice in a row: the lexer keeps words.
    all = new long[3];
    sum = 7;
    String odd = "\u00e9\u2208\u221e\u2227";
    for (int a = 0; a < 128 + odd.length(); a++) {
      for (int b = 0; b < 128 + odd.length(); b++) for (int c = 0; c < 128 + odd.length(); c++) {
        String t = "" + (a < 128 ? (char) a : odd.charAt(a - 128)) + (b < 128 ? (char) b : odd.charAt(b - 128)) + (c < 128 ? (char) c : odd.charAt(c - 128));
        sum = (sum * 1000003 + read(t, 2, all)) * 1000003 + read(t + "\n" + t + " ", 2, all);
      }
      System.out.println("three " + a + " " + Long.toHexString(sum));
    }
    String few = "aWF_1\\/*(.)<>-=|:[]\"\n ";
    for (int k = 0, n = few.length(); k < n * n * n * n * n; k++) {
      String t = "" + few.charAt(k % n) + few.charAt(k / n % n) + few.charAt(k / n / n % n) + few.charAt(k / n / n / n % n) + few.charAt(k / n / n / n / n);
      sum = (sum * 1000003 + read(t, 2, all)) * 1000003 + read(t + "\r\n" + t + "a", 2, all);
      if (k % (n * n * n * n) == 0) System.out.println("five " + k / n / n / n / n + " " + Long.toHexString(sum));
    }
    System.out.println("all short ones " + Long.toHexString(sum));
    System.out.println(all[0] + " tokens, " + all[1] + " texts with an error");
    // Long texts with long comments and strings, which come in parts of any length, as characters or as bytes, some of these broken.
    all = new long[3];
    sum = 7;
    int texts = count / 100;
    // A text that ends inside of a comment in a comment leaves this one above zero, and then the next texts are mostly comment.
    Field open = TLAplusParserTokenManager.class.getDeclaredField("bracketCount");
    open.setAccessible(true);
    for (int i = 1; i <= texts; i++) {
      StringBuilder b = new StringBuilder();
      for (int n = r.nextInt(30000); b.length() < n; ) {
        int what = r.nextInt(300), len = r.nextInt(r.nextInt(3) == 0 ? 9000 : 300);
        if (what > 2) { b.append(r.nextInt(40000) == 0 ? "" + (char) r.nextInt(0x3000) : r.nextInt(100) == 0 ? ALIKE[r.nextInt(ALIKE.length)] + ' ' : LONG[r.nextInt(LONG.length)]); continue; }
        b.append(what == 0 ? "(*" : what == 1 ? "\"" : "\\*");
        while (len-- > 0) b.append(what != 1 && r.nextInt(50) == 0 ? "\r\n\t".charAt(r.nextInt(what == 2 ? 1 : 3)) : (char) ('a' + r.nextInt(26)));
        b.append(what == 0 ? "*)" : what == 1 ? "\"" : "\n");
      }
      if (r.nextInt(8) == 0) b.setLength(b.length() / 4096 * 4096);
      SimpleCharStream in;
      if (r.nextBoolean()) in = new SimpleCharStream(new Parts(b.toString(), r), 1, 1);
      else {
        byte[] bytes = b.toString().getBytes(StandardCharsets.UTF_8);
        if (r.nextBoolean() && bytes.length > 0) for (int n = r.nextInt(4); n > 0; n--) bytes[r.nextInt(bytes.length)] = (byte) r.nextInt(256);
        in = new SimpleCharStream(new ByteArrayInputStream(bytes), "UTF-8", 1, 1);
      }
      open.setInt(null, 0);
      sum = sum * 1000003 + read(in, 2, all);
      if (i % 100 == 0 || i == texts) System.out.println("long " + i + " " + Long.toHexString(sum));
    }
    System.out.println(all[0] + " tokens, " + all[1] + " texts with an error");
  }

  /** Pieces of which nearly every row is a text without an error. */
  static final String[] LONG = {"x", "ab", "WF_x", "SF", "_a", "0", "42", "3a", "1_", " ", " ", " ", "  ", "\n", "\n", "\r\n", "\r", "\t", "<<", ">>", "{", "}", "[", "]", ",", "|->", "\"a\"", "\"\\\"\"", "/\\", "\\/", "\\in", "==", "=", "+", "-", "----", "====", "'", "TRUE",
    "IF", "THEN", "<1>2.", ".", "..", "(", ")", "\\* c\n", "(* c (* d *) *)", "(**)", "\u2208", "\u2264", "\"\u00e9\""};

  /** Gives as many characters at once as it likes. */
  static final class Parts extends Reader {
    final String s; final Random r; int at;
    Parts(String s, Random r) { this.s = s; this.r = new Random(r.nextLong()); }
    public int read(char[] c, int off, int len) { if (at == s.length()) return -1; int n = Math.min(Math.min(len, s.length() - at), 1 + r.nextInt(r.nextBoolean() ? 9 : 5000)); s.getChars(at, at + n, c, off); at += n; return n; }
    public void close() { }
  }

  static long read(String text, int state, long[] all) { return read(new SimpleCharStream(new StringReader(text), 1, 1), state, all); }

  /** After an error also the places that the characters give, the parser asks for these then. */
  static long read(SimpleCharStream in, int state, long[] all) {
    TLAplusParserTokenManager m = new TLAplusParserTokenManager(in, state);
    try { return read(m, in, all); } finally { if (DONE != null) try { DONE.invoke(m); } catch (ReflectiveOperationException e) { throw new Error(e); } }
  }

  /** The lexer in `overlay/` hands what it has learned to the next one, if somebody says that it is done. */
  static final Method DONE = done();
  static Method done() { try { Method d = TLAplusParserTokenManager.class.getDeclaredMethod("done"); d.setAccessible(true); return d; } catch (NoSuchMethodException e) { return null; } }

  static long read(TLAplusParserTokenManager m, SimpleCharStream in, long[] all) {
    long h = 3;
    try {
      while (true) {
        Token t = m.getNextToken();
        all[0]++;
        for (Token s = t; s != null; s = s.specialToken) h = (((((h * 1000003 + s.kind) * 31 + String.valueOf(s.image).hashCode()) * 31 + s.beginLine) * 31 + s.beginColumn) * 31 + s.endLine) * 31 + s.endColumn;
        if (t.kind == 0) return h;
      }
    } catch (Error e) {
      all[1]++;
      return (((h * 1000003 + (e.getClass().getName() + e.getMessage()).hashCode()) * 31 + in.getBeginLine()) * 31 + in.getEndLine()) * 31 + in.getBeginColumn() * 7 + in.getEndColumn();
    }
  }
}
