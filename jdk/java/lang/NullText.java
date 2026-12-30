package java.lang;

/** Java's text for a null: what the instruction wanted to do, and where the value came from. */
final class NullText {
  private static final int DEEPEST = 5;
  private static final String[] ARRAYS = {"int", "long", "float", "double", "object", "byte/boolean", "char", "short"};
  private final NullFlow f;
  private final int attributes;
  private final boolean isStatic;
  private final String desc;

  /** Of a method: its values, where the attributes of its code are in the class file, and its type. */
  NullText(NullFlow f, int attributes, boolean isStatic, String desc) { this.f = f; this.attributes = attributes; this.isStatic = isStatic; this.desc = desc; }

  /** The text for an instruction that met a null, or null if it does not look for one or is never reached. */
  String at(int pc) {
    if (f.from[pc] == null) return null;
    int op = f.u1(pc), above = 0;
    StringBuilder s = new StringBuilder("Cannot ");
    if (op >= 46 && op <= 53) { s.append("load from ").append(ARRAYS[op - 46]).append(" array"); above = 1; }
    else if (op >= 79 && op <= 86) { s.append("store to ").append(ARRAYS[op - 79]).append(" array"); above = op == 80 || op == 82 ? 3 : 2; }
    else if (op == 190) s.append("read the array length");
    else if (op == 191) s.append("throw exception");
    else if (op == 194) s.append("enter synchronized block");
    else if (op == 195) s.append("exit synchronized block");
    else if (op == 180 || op == 181) {
      String[] m = f.member(pc);
      s.append(op == 180 ? "read" : "assign").append(" field \"").append(m[1]).append('"');
      if (op == 181) above = NullFlow.size(m[2].charAt(0));
    } else if (op == 182 || op == 183 || op == 185) {
      String[] m = f.member(pc);
      method(s.append("invoke \""), m);
      s.append('"');
      above = NullFlow.sizes(m[2]);
    } else return null;
    int source = f.source(pc, above), end = s.length();
    if (source < 0) return s.toString();
    int by = f.u1(source);
    s.append(" because ").append(by >= 182 && by <= 185 ? "the return value of \"" : "\"");
    if (!value(s, source, pc, DEEPEST)) { s.setLength(end); return s.toString(); }
    return s.append("\" is null").toString();
  }

  private static String name(String c) { return c.equals("java/lang/Object") || c.equals("java.lang.Object") ? "Object" : c.equals("java/lang/String") || c.equals("java.lang.String") ? "String" : c.replace('/', '.'); }
  /** The class of a method, its name, and the types of its parameters. */
  private static void method(StringBuilder s, String[] m) {
    s.append(name(m[0])).append('.').append(m[1]).append('(');
    String d = m[2];
    for (int i = 1; d.charAt(i) != ')'; i++) {
      if (i > 1) s.append(", ");
      int dims = 0;
      while (d.charAt(i) == '[') { i++; dims++; }
      if (d.charAt(i) == 'L') { int e = d.indexOf(';', i); s.append(d.startsWith("java/lang/Object", i + 1) || d.startsWith("java/lang/String", i + 1) ? d.substring(i + 11, e) : name(d.substring(i + 1, e))); i = e; } else s.append(primitive(d.charAt(i)));
      while (dims-- > 0) s.append("[]");
    }
    s.append(')');
  }
  private static String primitive(char c) {
    switch (c) {
      case 'I': return "int";
      case 'J': return "long";
      case 'Z': return "boolean";
      case 'C': return "char";
      case 'B': return "byte";
      case 'S': return "short";
      case 'F': return "float";
      default: return "double";
    }
  }

  /** Describes what an instruction put on the stack for another one, its `user`, so many steps back at most. False if there is nothing to say. */
  private boolean value(StringBuilder s, int pc, int user, int deep) {
    if (deep <= 0 || pc < 0) return false;
    int op = f.u1(pc);
    if (op == 1) s.append("null");
    else if (op >= 2 && op <= 8) s.append(op - 3);
    else if (op == 16) s.append((int) f.code[pc + 1]);
    else if (op == 17) s.append(f.s2(pc + 1));
    else if (op == 196 && (f.u1(pc + 1) == 21 || f.u1(pc + 1) == 25)) variable(s, pc, user, f.u2(pc + 2));
    else if (op == 21 || op == 25) variable(s, pc, user, f.u1(pc + 1));
    else if (op >= 26 && op <= 29 || op >= 42 && op <= 45) variable(s, pc, user, (op - 26) % 4);
    else if (op == 46 || op == 50) {
      if (!value(s, f.source(pc, 1), pc, deep - 1)) s.append("<array>");
      s.append('[');
      if (!value(s, f.source(pc, 0), pc, deep)) s.append("...");
      s.append(']');
    } else if (op == 178) { String[] m = f.member(pc); s.append(name(m[0])).append('.').append(m[1]); }
    else if (op == 180) { if (value(s, f.source(pc, 0), pc, deep - 1)) s.append('.'); s.append(f.member(pc)[1]); }
    else if (op >= 182 && op <= 185) method(s, f.member(pc));
    else return false;
    return true;
  }

  /** The name of a local variable if the class file has it, or else its number. */
  private void variable(StringBuilder s, int pc, int user, int slot) {
    int p = attributes;
    for (int n = p == 0 ? 0 : f.f2(p); n > 0; n--) {
      p += 2;
      if (f.utf(f.f2(p)).equals("LocalVariableTable"))
        for (int i = f.f2(p + 6), q = p + 8; i > 0; i--, q += 10) if (f.f2(q + 8) == slot && pc >= f.f2(q) && pc < f.f2(q) + f.f2(q + 2)) { s.append(f.utf(f.f2(q + 4))); return; }
      p += 4 + (f.f2(p + 2) << 16 | f.f2(p + 4));
    }
    boolean given = slot < 64 && (f.written[user] >> slot & 1) == 0;
    if (given && !isStatic && slot == 0) { s.append("this"); return; }
    int k = 0, place = isStatic ? 0 : 1;
    for (int i = 1; given && desc.charAt(i) != ')'; i++) {
      int size = NullFlow.size(desc.charAt(i));
      while (desc.charAt(i) == '[') i++;
      if (desc.charAt(i) == 'L') i = desc.indexOf(';', i);
      k++;
      if (slot >= place && slot < place + size) { s.append("<parameter").append(k).append('>'); return; }
      place += size;
    }
    s.append("<local").append(slot).append('>');
  }
}
