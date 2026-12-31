package stla;

import com.sun.tools.javac.code.*;
import com.sun.tools.javac.code.Symbol.*;
import com.sun.tools.javac.code.Symbol;
import com.sun.tools.javac.tree.*;
import com.sun.tools.javac.tree.JCTree.*;
import java.util.*;

/**
 * The whole program: classes, methods and fields by name. Types are written as JVM descriptors
 * ("I", "Ljava.lang.String;", "[I"), so classes of different javac runs can be compared.
 */
final class Model {
  // What a method uses. Emission of all methods is repeated until these stop growing.
  // SPIN: it reads something that another thread may change, so a loop around it may wait for that.
  // LAST: the collector can run, but only on the way to an exception, and what is needed there is kept by the function that does it.
  static final int VM = 1, TH = 2, IO = 4, THR = 8, GC = 16, SPIN = 32, LAST = 64;

  static final class Cls {
    String flat, name; // Java binary name; Blood name
    int id, last; // class number, and the last number below it in the class tree
    Cls sup;
    final List<Cls> ifs = new ArrayList<>();
    final List<Cls> subs = new ArrayList<>(); // direct subclasses and implementors
    boolean iface, abs, fin, missing, isEnum, library, declared;
    long flags;
    JCClassDecl decl;
    Front.Unit unit;
    final List<Fld> fields = new ArrayList<>();
    final Map<String, Meth> meths = new LinkedHashMap<>();
    final Map<String, Fld> fieldByName = new HashMap<>();
    int words; // size of an instance
    Meth clinit; // null: nothing to run
    Cls starter; // the class whose initializer runs when this one is first used: itself, a superclass, or null
    int initFlag; // address of the word that says whether the class was initialized
    boolean eager; // initialized at startup
    boolean initUsed; // some code asks whether it was initialized
    int refsMissing;
    Boolean reached; // see Build.reached
    Lambda lambda;
    final Set<String> used = new HashSet<>(); // names of functions in Blood
    @Override public String toString() { return flat; }
    boolean isSubOf(Cls o) {
      if (this == o) return true;
      if (sup != null && sup.isSubOf(o)) return true;
      for (Cls i : ifs) if (i.isSubOf(o)) return true;
      return false;
    }
  }

  static final class Meth {
    Cls cls;
    String jname, desc, ret;
    List<String> params;
    long flags;
    JCMethodDecl decl;
    String name; // Blood name of the body
    int fx; // what the body uses
    boolean nat, ctor, isStatic, absent;
    boolean framed; // it could call itself without any frame between
    /** `@Apart`: it stays a function of its own, with a frame. So those between two of them, which only pass something on, need none, and can stand in whoever calls them. */
    boolean apart() { return marked("Apart"); }
    /** `@Jump`: it stays a function of its own, and only decides who does the work. The calls in it are the last thing that it does. If all of them have a frame, it needs none. */
    boolean jump() { return marked("Jump"); }
    /** `@Here`: it stands in whoever calls it, however long it is. For a short way that is taken nearly always, in front of a call for the rest. */
    boolean here() { return marked("Here"); }
    private boolean marked(String s) { return decl != null && decl.mods.annotations.stream().anyMatch(a -> a.annotationType.type.tsym.getSimpleName().contentEquals(s)); }
    boolean never; // it always ends with an exception
    boolean loose; // what it returns need not be reachable from its arguments
    final Set<Meth> callees = new HashSet<>();
    final Set<Meth> bare = new HashSet<>(); // those that it calls while it has no frame
    // Set when calls have to choose by class.
    Dispatch dispatch;
    boolean dispatchDone;
    String body; // last emitted text
    final Set<String> nulls = new HashSet<>(); // Java's texts for all places where it looks for a null
    final Set<Symbol> slotted = new HashSet<>(); // locals that have to survive a collection
    final Map<JCTree, Set<Object>> old = new IdentityHashMap<>(); // for each loop, what is so of the locals when a round begins: see Emit.old
    final Map<Symbol, Object> loosened = new HashMap<>(); // the marks that it uses for them
    final Map<Object, Meth> parts = new IdentityHashMap<>(); // functions made of parts that end with an exception, by the tree
    int facts() { int n = slotted.size() + polls.size() + (loose ? 1 : 0); for (Set<Object> s : old.values()) n += s.size(); for (Meth p : parts.values()) n += p.facts() + Integer.bitCount(p.fx); return n; }
    final Set<JCTree> polls = Collections.newSetFromMap(new IdentityHashMap<>()); // loops that have to let a collection happen
    @Override public String toString() { return cls == null ? "?" : cls.flat + "." + jname + desc; }
    /** javac marks default methods as abstract too. */
    boolean isAbstract() { return (flags & Flags.ABSTRACT) != 0 && (flags & Flags.DEFAULT) == 0; }
  }

  /** A virtual call: the bodies it can reach and the classes that lead to each. */
  static final class Dispatch {
    Meth decl;
    String name;
    final Map<Meth, List<Cls>> targets = new LinkedHashMap<>();
    int fx;
    boolean open; // classes that the user brings can override the method
    boolean outside; // they cannot, but their objects can be asked for it
  }

  static final class Fld {
    Cls cls;
    String jname, name, ty;
    boolean isStatic, fin, vol, neverReassigned = true;
    Object constant;
    int off; // word in the object, or address of a static field
    Object image; // value of a static field in the static image
    JCVariableDecl decl;
  }

  /** The class made for one lambda or method reference. */
  static final class Lambda {
    JCMethodInvocation site;
    Cls owner;
    List<String> captured;
    List<String> samParams, instParams;
    String samRet, instRet;
    int refKind;
    Meth impl;
    Cls implOwner; // the class named in the method reference
  }

  final Map<String, Cls> classes = new LinkedHashMap<>();
  final Map<JCMethodInvocation, Cls> lambdas = new IdentityHashMap<>();
  final Map<String, Integer> missing = new TreeMap<>();
  final Map<String, String> missingAt = new HashMap<>();

  void miss(String what, String at) {
    synchronized (missing) { missing.merge(what, 1, Integer::sum); missingAt.putIfAbsent(what, at); }
  }

  /** Parts of methods that have no code because Java never gets there. */
  final Set<String> unreachable = Collections.synchronizedSet(new TreeSet<>());
  /** Parts that have no code for any other reason: always a mistake. */
  final Map<String, String> lost = Collections.synchronizedMap(new TreeMap<>());
  final java.util.concurrent.atomic.AtomicLong parts = new java.util.concurrent.atomic.AtomicLong();
  void lost(Meth m, String code, JCTree t, int n) { lost.put(m + "\t" + t.getClass().getSimpleName() + "\t" + t.toString().replace('\n', ' ') + "\t" + code, String.valueOf(n)); }

  // ---------------------------------------------------------------- descriptors

  static String desc(Front f, Type t0) {
    Type t = f.types.erasure(t0);
    switch (t.getTag()) {
      case INT: return "I";
      case LONG: return "J";
      case BOOLEAN: return "Z";
      case CHAR: return "C";
      case BYTE: return "B";
      case SHORT: return "S";
      case FLOAT: return "F";
      case DOUBLE: return "D";
      case VOID: return "V";
      case BOT: return "N";
      case ARRAY: return "[" + desc(f, ((Type.ArrayType) t).elemtype);
      case CLASS: return "L" + t.tsym.flatName() + ";";
      default: throw new IllegalStateException("type " + t + " " + t.getTag());
    }
  }

  static List<String> descs(Front f, List<Type> ts) {
    List<String> r = new ArrayList<>();
    for (Type t : ts) r.add(desc(f, t));
    return r;
  }

  static boolean isRef(String ty) { char c = ty.charAt(0); return c == 'L' || c == '[' || c == 'N'; }
  static boolean wide(String ty) { return ty.equals("J") || ty.equals("D"); }

  /** Name and erased signature: what the JVM uses to find a method. */
  static String key(String name, List<String> params, String ret) { return name + "(" + String.join("", params) + ")" + ret; }

  Cls cls(Front f, ClassSymbol s) {
    Cls c = classes.get(s.flatName().toString());
    return c != null ? c : absent(s.flatName().toString(), s.flags());
  }

  /** A class that the program names but nobody has provided. Using it ends in NoClassDefFoundError. */
  Cls absent(String flat, long flags) {
    synchronized (classes) {
      Cls c = classes.get(flat);
      if (c != null) return c;
      c = new Cls();
      c.flat = flat;
      c.missing = true;
      c.name = Build.simple(flat).replace("$", "_") + "_absent";
      for (Cls o : classes.values()) if (c.name.equals(o.name)) { c.name += "_" + classes.size(); break; }
      c.flags = flags;
      c.iface = (flags & Flags.INTERFACE) != 0;
      c.abs = (flags & Flags.ABSTRACT) != 0;
      if (!flat.equals("java.lang.Object")) c.sup = classes.get("java.lang.Object");
      classes.put(flat, c);
      miss("class " + flat, "");
      return c;
    }
  }

  Cls byDesc(String ty) { return classes.get(ty.substring(1, ty.length() - 1)); }

  /** The method a class runs for this name and signature, found the way the JVM does. */
  Meth resolve(Cls c, String key) {
    for (Cls k = c; k != null; k = k.sup) {
      Meth m = k.meths.get(key);
      if (m != null && !m.isStatic) return m.isAbstract() ? null : m;
    }
    // Default methods: the most specific interface wins.
    Meth best = null;
    Deque<Cls> todo = new ArrayDeque<>();
    Set<Cls> seen = new HashSet<>();
    for (Cls k = c; k != null; k = k.sup) todo.addAll(k.ifs);
    while (!todo.isEmpty()) {
      Cls i = todo.poll();
      if (!seen.add(i)) continue;
      todo.addAll(i.ifs);
      Meth m = i.meths.get(key);
      if (m != null && !m.isAbstract() && !m.isStatic && (best == null || i.isSubOf(best.cls))) best = m;
    }
    return best;
  }

  /** Looks a method up by its symbol's declaring class, then in the supertypes. */
  Meth find(Cls c, String key) {
    Meth m = c.meths.get(key);
    if (m != null) return m;
    if (c.sup != null) { m = find(c.sup, key); if (m != null) return m; }
    for (Cls i : c.ifs) { m = find(i, key); if (m != null) return m; }
    if (c.iface) { Cls o = classes.get("java.lang.Object"); return o == null ? null : o.meths.get(key); }
    return null;
  }

  void allSubs(Cls c, Set<Cls> out) {
    if (!out.add(c)) return;
    for (Cls s : c.subs) allSubs(s, out);
  }
}
