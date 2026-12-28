import java.io.StringReader;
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
 * directories, and then one for each 1000 random texts, which are read as the text of a specification. SANY's messages show only a few of these. Run it with TLC's classes and with those of `overlay/`, and
 * compare the two outputs:
 *
 *   java -cp CLASSES:tla2tools.jar Tokens.java SEED COUNT DIR...
 */
public class Tokens {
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
      for (int n = 1 + r.nextInt(14); n > 0; n--) b.append(r.nextInt(12) == 0 ? "" + (char) r.nextInt(r.nextInt(3) == 0 ? 0x3000 : 128) : PIECES[r.nextInt(PIECES.length)]);
      sum = sum * 1000003 + read(b.toString(), 2, all);
      if (i % 1000 == 0 || i == count) System.out.println("random " + i + " " + Long.toHexString(sum));
    }
    System.out.println(all[0] + " tokens, " + all[1] + " texts with an error");
  }

  static long read(String text, int state, long[] all) {
    TLAplusParserTokenManager m = new TLAplusParserTokenManager(new SimpleCharStream(new StringReader(text), 1, 1), state);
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
      return h * 1000003 + (e.getClass().getName() + e.getMessage()).hashCode();
    }
  }
}
