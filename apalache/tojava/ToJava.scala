package tojava

import scala.collection.mutable
import scala.tools.nsc.{Global, Phase}
import scala.tools.nsc.plugins.{Plugin, PluginComponent}
import java.nio.file.{Files, Path, Paths}

/**
 * Writes the program that scalac has made of Scala sources as Java sources, one file for each class. It runs after `delambdafy`: types are erased, pattern matching is down to labels and jumps, traits are interfaces with their fields in the classes, and a lambda is the name of
 * a static method. What Java's language can't say is said in another way:
 *  - An expression with statements inside of it is taken apart, in the order in which Scala works it out.
 *  - A jump to a label further down leaves a labelled block, one to a label around it goes on with a loop.
 *  - A constructor that does something before it calls the one of its superclass is a method, `$new$NAME`, and the object is made by an empty constructor. That holds for all classes that only have Scala classes above them.
 *  - The body of a method of a trait is a static method, `NAME$`, as in scalac's own class files, because Java can only call a default method of a direct parent.
 */
class ToJava(val global: Global) extends Plugin {
  import global._
  import global.delambdafy.LambdaMetaFactoryCapable
  val name = "tojava"; val description = "writes Java sources"
  private var dir: Path = Paths.get("java-out"); private var list: Path = null
  override def init(options: List[String], error: String => Unit): Boolean = { for (o <- options) if (o.startsWith("out:")) dir = Paths.get(o.substring(4)) else if (o.startsWith("collect:")) list = Paths.get(o.substring(8)) else if (o.startsWith("names:")) clash ++= Files.readString(Paths.get(o.substring(6))).linesIterator else error("unknown option " + o); true }
  override val optionsHelp: Option[String] = Some("  -P:tojava:out:DIR    where the sources go")
  val components: List[PluginComponent] = List(Component)

  private object Component extends PluginComponent {
    val global: ToJava.this.global.type = ToJava.this.global
    val phaseName = "tojava"; val runsAfter = List("delambdafy"); override val runsBefore = List("jvm")
    def newPhase(prev: Phase): Phase = new StdPhase(prev) { override def run(): Unit = { scalaPrimitives.init(); super.run(); all.foreach(inject); if (list == null && made.nonEmpty) { Files.createDirectories(dir.resolve("tojava")); Files.writeString(dir.resolve("tojava/Factories.java"), "package tojava;\n\n/** What the classes with `@Inject` want in their constructors, and which of them there is only one of. */\n@SuppressWarnings({\"all\"})\npublic final class Factories {\n  private Factories() { }\n  public static Object make(Class<?> c, com.google.inject.Injector i) {\n" + made.sorted.map("    " + _ + "\n").mkString + "    return null;\n  }\n  public static boolean single(Class<?> c) { return " + (if (ones.isEmpty) "false" else ones.sorted.mkString("c == ", " || c == ", "")) + "; }\n}\n") }; if (list != null) Files.writeString(list, clash.mkString("", "\n", "\n")) }; def apply(unit: CompilationUnit): Unit = walk(unit.body, unit) }
    /** Classes that only stand in Scala's library so that the compiler knows them, and annotations whose names are words of Java. */
    private def builtin(s: Symbol) = !s.isModuleClass && (s == definitions.ArrayClass || definitions.ScalaValueClasses.contains(s) || s == definitions.AnyValClass || KEYWORDS(s.name.toString)) || s.name.toString.contains("LoggerMacro") || s.name.toString.contains("Macros") && !s.name.toString.startsWith("MacrosCommon")
    /** Whether a method only runs inside of the compiler: for a macro. */
    private val all = mutable.ListBuffer.empty[Symbol]; private val bound = mutable.HashSet.empty[Symbol]
    private val made = mutable.ListBuffer.empty[String]; private val ones = mutable.ListBuffer.empty[String]
    /** Guice makes objects by the annotations of their classes. */
    private def inject(c: Symbol): Unit = if (!c.isTrait && !c.isAbstract && !c.isModuleClass) {
      val one = c.annotations.exists(_.symbol.fullName.endsWith("inject.Singleton")); val l = c.info.decls.filter(_.isClassConstructor).toList; val k = l.find(_.annotations.exists(_.symbol.fullName.endsWith("inject.Inject"))).orElse(if (one || bound(c)) l.find(_.info.paramTypes.isEmpty) else None)
      for (x <- k) { val full = exitingPickler(x.info.paramTypes.map(_.dealias)); val n = clazz(c); if (one) ones += n + ".class"
        made += s"if (c == $n.class) return new $n()." + maker(c) + x.info.paramTypes.zip(full).map { case (t, f) => if (f.typeArgs.nonEmpty) "(" + tpe(t) + ") i.get(com.google.inject.TypeLiteral.class)" else "(" + tpe(t) + ") i.get(" + tpe(t) + ".class)" }.mkString("(", ", ", ");") }
    }
    def compiles(s: Symbol): Boolean = s.isMethod && (s.info.resultType :: s.info.paramTypes).exists { t => val n = tpe(t); n.startsWith("scala.reflect.macros.") || n.startsWith("scala.reflect.api.") }
    private def walk(t: Tree, unit: CompilationUnit): Unit = t match {
      case PackageDef(_, l) => l.foreach(walk(_, unit))
      case c: ClassDef => if (list != null) collect(c.symbol) else if (!builtin(c.symbol)) { all += c.symbol; c.foreach { case Apply(Select(_, n), List(Literal(k))) if n.toString == "to" && k.tag == ClazzTag => bound += k.typeValue.typeSymbol; case _ => }; new Clazz(c, unit).write() }
      case _ =>
    }
  }

  private val KEYWORDS = "abstract assert boolean break byte case catch char class const continue default do double else enum extends final finally float for goto if implements import instanceof int interface long native new package private protected public return short static strictfp super switch synchronized this throw throws transient try void volatile while true false null _".split(' ').toSet
  /** Where a package begins. A name of a variable or a field that is the same would hide it. */
  private val ROOTS = Set("scala", "java", "javax", "at", "org", "com", "tla2sany", "tlc2", "util", "pcal", "upickle", "ujson", "upack", "geny", "scalaz", "io", "tools", "p", "ch", "tla2tex", "zio", "jakarta")
  private def word(s: String): String = if (KEYWORDS(s)) s + "$" else s
  private def variable(s: String): String = if (KEYWORDS(s) || ROOTS(s)) s + "$" else s
  private def encoded(n: Name): String = n.dropLocal.encoded

  /** The name of a class in Java. The classes of Scala all stand alone, so the $ is a part of their name. */
  /** Classes of Java that the port has another one for. */
  private val instead = Map("java.lang.ScopedValue" -> "tojava.Scoped", "java.lang.ScopedValue.Carrier" -> "tojava.Scoped.Carrier")
  def clazz(s: Symbol): String = { val n = clazz1(s); instead.getOrElse(n, n) }
  private def clazz1(s0: Symbol): String = {
    val s = if (s0.isModule && !s0.isModuleClass) s0.moduleClass else s0
    if (s == definitions.NothingClass) "scala.runtime.Nothing$" else if (s == definitions.NullClass) "scala.runtime.Null$" else if (s == definitions.AnyClass || s == definitions.AnyRefClass || s == definitions.AnyValClass || s == definitions.ObjectClass) "Object" else if (s == definitions.StringClass) "String"
    else if (s.isJavaDefined) { val o = enteringFlatten(s.owner); if (o.isPackageClass || o == NoSymbol) pack(s) + encoded(s.name) else clazz(o) + "." + encoded(enteringFlatten(s.name)) }
    else s.javaClassName
  }
  private def pack(s: Symbol): String = { val o = s.enclosingPackageClass; if (o.isEffectiveRoot || o.isEmptyPackageClass) "" else o.fullName('.').split('.').map(word).mkString(".") + "." }
  /** A type after erasure. */
  def tpe(t0: Type): String = {
    val t = t0.dealiasWiden
    t match {
      case ConstantType(c) => tpe(c.tpe)
      case TypeRef(_, definitions.ArrayClass, List(e)) => tpe(e) + "[]"
      case TypeRef(_, s, _) => s match {
        case definitions.IntClass => "int"; case definitions.LongClass => "long"; case definitions.BooleanClass => "boolean"; case definitions.CharClass => "char"; case definitions.ByteClass => "byte"; case definitions.ShortClass => "short"; case definitions.DoubleClass => "double"; case definitions.FloatClass => "float"
        case definitions.UnitClass => "void"
        case _ if s.isRefinementClass => tpe(t.parents.head)
        case _ => clazz(s)
      }
      case ClassInfoType(_, _, s) => clazz(s)
      case RefinedType(p :: _, _) => tpe(p)
      case ThisType(s) => clazz(s); case SingleType(_, s) => clazz(s.moduleClass orElse s)
      case OverloadedType(_, l) => tpe(l.head.info)
      case MethodType(_, r) => tpe(r); case NullaryMethodType(r) => tpe(r); case ExistentialType(_, r) => tpe(r); case AnnotatedType(_, r) => tpe(r)
      case _ => "Object /* " + t + " " + t.getClass.getSimpleName + " */"
    }
  }
  /** Some trees that come from late phases have no type. */
  private implicit class Typ(t: Tree) { def ty: Type = if (t.tpe != null) t.tpe else t match { case Literal(c) => c.tpe; case Assign(_, _) | EmptyTree | ValDef(_, _, _, _) => definitions.UnitTpe; case Apply(f, _) if f.symbol != null => f.symbol.info.resultType; case This(_) => t.symbol.tpe; case _ if t.symbol != null && t.symbol != NoSymbol => t.symbol.info; case _ => definitions.ObjectTpe } }
  private def isUnit(t: Type) = t.typeSymbol == definitions.UnitClass
  private def isNothing(t: Type) = t.typeSymbol == definitions.NothingClass
  private def isPrim(t: Type) = definitions.isPrimitiveValueClass(t.typeSymbol)
  /** The type of a variable that has such a value: nobody has one for `Unit`. */
  private def held(t: Type): String = if (isUnit(t)) "scala.runtime.BoxedUnit" else tpe(t)

  /** Whether only Scala's classes stand above this one: then it is made by a method. */
  private def ours(c: Symbol): Boolean = c != NoSymbol && !c.isJavaDefined && c != definitions.ObjectClass && (c.superClass == definitions.ObjectClass || ours(c.superClass))
  private def maker(c: Symbol): String = "$new$" + clazz(c).split('.').last

  /**
   * For a JVM, two methods with the same name and the same parameters are two methods if they return different types. For Java, one of them is in the way of the other. Mostly it doesn't matter: one overrides the other with a type that is a part of its type, and javac makes the bridge between
   * them itself. In all other cases the type becomes a part of the name, everywhere. Which names that are has to be known for the whole program before anything is written, so a first run (`collect:FILE`) only looks for them.
   */
  private val clash = mutable.TreeSet.empty[String]
  private def key(s: Symbol): String = encoded(s.name) + s.info.paramTypes.map(tpe).mkString("(", ",", ")")
  private def ret(s: Symbol): Type = s.info.resultType
  private def collect(c: Symbol): Unit = {
    val mine = c.info.decls.toList.filter(s => s.isMethod && !s.isClassConstructor && !s.isStaticMember); val up = c.ancestors.flatMap(_.info.decls.toList.filter(s => s.isMethod && !s.isClassConstructor && !s.isPrivate && !s.isStaticMember)); val all = mine ::: up
    val by = all.groupBy(key)
    for (a <- mine if !a.isBridge; k = key(a); l = by(k) if l.length > 1; b <- l if b != a && !b.isBridge && tpe(ret(b)) != tpe(ret(a))) {
      val bridged = l.exists(g => g.isBridge && tpe(ret(g)) == tpe(ret(b)) && l.exists(x => x.owner == g.owner && !x.isBridge && tpe(ret(x)) == tpe(ret(a))))
      if (!bridged || isPrim(ret(a)) || isPrim(ret(b)) || !fits(ret(a), ret(b))) clash += k
    }
  }
  /** Whether there is only one of an object, for the whole program. One inside of a class or a method belongs to that. */
  private def single(s: Symbol): Boolean = { val o = s.originalOwner; o.isPackageClass || o.isModuleClass && single(o) }
  /** Whether Java takes a method that returns `a` for one that returns `b`. For Scala, the type of what never returns is a part of all others. */
  private def fits(a: Type, b: Type) = !isNothing(a) && a.typeSymbol != definitions.NullClass && a <:< b
  private def short(t: Type): String = tpe(t).stripPrefix("scala.").stripPrefix("collection.").replace("[]", "$array").replace('.', '_')
  private val named = mutable.HashMap.empty[Symbol, String]
  def method(s: Symbol): String = named.getOrElseUpdate(s, { val n = word(encoded(s.name)); if (s.isJavaDefined || s.isClassConstructor || !s.owner.isClass || !clash(key(s)) || overridesJava(s)) n else n + "$" + short(ret(s)) })
  private def same(x: Symbol, s: Symbol) = x != s && x.isMethod && encoded(x.name) == encoded(s.name) && key(x) == key(s) && tpe(ret(x)) == tpe(ret(s))
  private def overridesJava(s: Symbol): Boolean = s.owner.ancestors.exists(b => (b.isJavaDefined || b == definitions.ObjectClass) && b.info.decl(s.name).alternatives.exists(same(_, s))) || definitions.ObjectClass.info.member(s.name).alternatives.exists(same(_, s))

  // ---------------------------------------------------------------- a class

  private class Clazz(c: ClassDef, unit: CompilationUnit) {
    val sym = c.symbol; val out = new StringBuilder; val self = clazz(sym); val simple = self.split('.').last; val face = sym.isTrait; val module = sym.isModuleClass && single(sym)
    val made = ours(sym)
    def write(): Unit = {
      val p = self.lastIndexOf('.'); val pk = if (p < 0) "" else self.substring(0, p)
      try body(pk) catch { case e: Unsupported => reporter.error(c.pos, "tojava: " + e.getMessage + " in " + self); return }
      val f = dir.resolve(pk.replace('.', '/')).resolve(simple + ".java"); Files.createDirectories(f.getParent); Files.writeString(f, out.toString)
    }
    private def body(pk: String): Unit = {
      if (pk != "") out.append("package ").append(pk).append(";\n\n")
      out.append("// ").append(unit.source.file.name).append(":").append(if (c.pos.isDefined) c.pos.line else 0).append('\n')
      val ps = sym.info.parents; val sup = if (face) Nil else ps.headOption.filter(_.typeSymbol != definitions.ObjectClass).toList; val ifs = (if (face) ps.filter(_.typeSymbol != definitions.ObjectClass) else ps.drop(1)).filter(_.typeSymbol.isTraitOrInterface).map(tpe).distinct
      out.append("@SuppressWarnings({\"all\"})\npublic ").append(if (!face && sym.hasAbstractFlag) "abstract " else "").append(if (face) "interface " else "class ").append(simple)
      if (sup.nonEmpty) out.append(" extends ").append(tpe(sup.head)); if (ifs.nonEmpty) out.append(if (face) " extends " else " implements ").append(ifs.mkString(", ")); out.append(" {\n")
      val l = c.impl.body
      if (module) out.append("  public static ").append(simple).append(" MODULE$;\n")
      for (v <- l.collect { case v: ValDef => v }) { val s = v.symbol; out.append("  public ").append(if (s.isStaticMember || s.hasStaticFlag) "static " else "").append(if (s.hasAnnotation(definitions.VolatileAttr)) "volatile " else "").append(held(s.info)).append(' ').append(field(s)).append(if (v.rhs.isEmpty) "" else " = " + new Fn(this, s, false).constant(v.rhs)).append(";\n") }
      if (made && !face) out.append("  public ").append(simple).append("() { }\n")
      for (d <- l.collect { case d: DefDef => d }) if (d.symbol.isClassConstructor) (if (made) constructor(d) else real(d)) else if (d.symbol.name.toString == "<clinit>") clinit(d) else method1(d)
      if (face) both()
      if (module) out.append("  static { ").append(if (made) "" else "").append("MODULE$ = ").append(if (made) "new " + simple + "(); MODULE$." + maker(sym) + "();" else "new " + simple + "();").append(" }\n")
      if (!module && !face && sym.companionModule != NoSymbol && sym.companionModule.info.member(nme.main) != NoSymbol) forward(sym.companionModule)
      out.append(extra).append("}\n")
    }
    /** Two parents that don't know each other have a method with the same name and a body. Java wants to hear which one it is; for Scala it's the one that stands further behind. */
    private def both(): Unit = {
      val up = sym.ancestors.filter(b => b.isTrait && !b.isJavaDefined); val done = mutable.HashSet.empty[String] ++ sym.info.decls.filter(_.isMethod).map(s => method(s) + key(s))
      for (o <- up; s <- o.info.decls if s.isMethod && !s.isPrivate && !s.isStaticMember && !s.isBridge && s.name.toString != "$init$" && !objects(s)) { val k = method(s) + key(s)
        if (!done(k)) { done += k; val others = up.filter(x => x != o && !o.isNonBottomSubClass(x) && x.info.decl(s.name).alternatives.exists(y => y.isMethod && !y.isPrivate && !y.isBridge && key(y) == key(s) && method(y) == method(s)))
          if (others.nonEmpty) if (s.isDeferred) out.append("  ").append(tpe(ret(s))).append(' ').append(method(s)).append(s.info.paramTypes.zipWithIndex.map { case (t, i) => held(t) + " a" + i }.mkString("(", ", ", ");\n"))
            else out.append("  default ").append(tpe(ret(s))).append(' ').append(method(s)).append(s.info.paramTypes.zipWithIndex.map { case (t, i) => held(t) + " a" + i }.mkString("(", ", ", ") { ")).append(if (isUnit(ret(s))) "" else "return ").append(clazz(o)).append('.').append(statics(s)).append(("this" :: s.info.paramTypes.indices.map("a" + _).toList).mkString("(", ", ", "); }\n")) } }
    }
    private def forward(m: Symbol): Unit = out.append("  public static void main(String[] a) { ").append(clazz(m)).append(".MODULE$.main(a); }\n")
    private def params(d: DefDef, f: Fn): List[String] = { f.formals = d.vparamss.flatten.map(_.symbol); f.formals.map(v => held(v.info) + " " + f.declare(v)) }
    /** Where a class of Java without parameters stands between, such as `Spliterator.OfInt`, javac knows the types and makes the bridge. */
    private def javas(s: Symbol): Boolean = sym.ancestors.exists(j => j.isJavaDefined && j != definitions.ObjectClass && enteringErasure(j.typeParams.isEmpty) && j.ancestors.exists(b => b.isJavaDefined && enteringErasure(b.typeParams.nonEmpty) && b.info.decl(s.name).alternatives.exists(x => x.isMethod && key(x) == key(s))))
    private def bridge(s: Symbol): Boolean = s.isBridge && javas(s) || s.isBridge && sym.info.decl(s.name).alternatives.exists(x => x != s && !x.isBridge && key(x) == key(s) && method(x) == method(s))
    /** Interfaces can't have a default method for what each object has. Classes get a method of their own for that from scalac. */
    private def objects(s: Symbol) = face && Set("toString()", "hashCode()", "equals(Object)").contains(key(s)) && method(s) == s.name.toString
    private def method1(d: DefDef): Unit = {
      val s = d.symbol; if (bridge(s) || Component.compiles(s)) return; val n = method(s); val r = tpe(s.info.resultType); val st = s.isStaticMember || s.hasStaticFlag; val pub = (if (s.isPrivate) "private " else "public ") + (if (s.hasFlag(scala.reflect.internal.Flags.SYNCHRONIZED) && !d.rhs.isEmpty) "synchronized " else "")
      // Java's name for it, and the one that Scala's classes above know.
      if (!face && !s.isBridge && n == word(encoded(s.name)) && clash(key(s)) && sym.ancestors.exists(b => !b.isJavaDefined && b != definitions.ObjectClass && b.info.decl(s.name).alternatives.exists(x => same(x, s) && method(x) != n))) { val f = new Fn(this, s, false); val ps = params(d, f); out.append("  public ").append(r).append(' ').append(n).append('$').append(short(ret(s))).append('(').append(ps.mkString(", ")).append(") { ").append(if (r == "void") "" else "return ").append(n).append(ps.map(_.split(' ').last).mkString("(", ", ", ")")).append("; }\n") }
      if (d.rhs.isEmpty) { if (!objects(s)) out.append("  ").append(if (face) "" else "public abstract ").append(r).append(' ').append(n).append('(').append(params(d, new Fn(this, s, false)).mkString(", ")).append(");\n"); return }
      if (s.name.toString == "$init$" && face || face && !st) {
        val f = new Fn(this, s, true); val ps = params(d, f); out.append("  public static ").append(r).append(' ').append(statics(s)).append('(').append((simple + " $this" :: ps).mkString(", ")).append(") {\n"); f.whole(d.rhs, s.info.resultType); out.append(f.text).append("  }\n")
        if (s.name.toString != "$init$" && !objects(s)) { out.append("  ").append(if (s.isPrivate) "private " else "default ").append(r).append(' ').append(n).append('(').append(ps.mkString(", ")).append(") { ").append(if (r == "void") "" else "return ").append(statics(s)).append(("this" :: ps.map(_.split(' ').last)).mkString("(", ", ", ")")).append("; }\n") }
      } else { val f = new Fn(this, s, false); val ps = params(d, f); out.append("  ").append(pub).append(if (st) "static " else "").append(r).append(' ').append(n).append('(').append(ps.mkString(", ")).append(") {\n"); f.whole(d.rhs, s.info.resultType); out.append(f.text).append("  }\n") }
    }
    private def constructor(d: DefDef): Unit = {
      val s = d.symbol; val f = new Fn(this, s, false); val ps = params(d, f); out.append("  public ").append(simple).append(' ').append(maker(sym)).append('(').append(ps.mkString(", ")).append(") {\n"); f.whole(d.rhs, definitions.UnitTpe); out.append(f.text); if (f.open) out.append("    return this;\n"); out.append("  }\n")
    }
    /** For a class with one of Java's above it: Java wants the call of the superclass first. */
    private def real(d: DefDef): Unit = {
      val s = d.symbol; val f = new Fn(this, s, false); val ps = params(d, f); out.append("  public ").append(simple).append('(').append(ps.mkString(", ")).append(") {\n"); f.first(d.rhs); out.append(f.text).append("  }\n")
    }
    private val aboves = mutable.LinkedHashSet.empty[String]
    /** `super.m()` of another object of this class: a method of its own. */
    def above(s: Symbol): String = {
      val n = "$super$" + method(s); val ps = s.info.paramTypes.zipWithIndex; if (aboves.add(n + key(s))) extra.append("  private ").append(tpe(ret(s))).append(' ').append(n).append(ps.map { case (t, i) => held(t) + " a" + i }.mkString("(", ", ", ") { ")).append(if (isUnit(ret(s))) "" else "return ").append("super.").append(method(s)).append(ps.map(p => "a" + p._2).mkString("(", ", ", ")")).append("; }\n"); n
    }
    private var helpers = 0; private val extra = new StringBuilder
    /** A method that puts these into an array from one place on. It gets all names that they use. */
    def part(l: List[Tree], at: Int, array: String, ty: String, e: Type, s: Symbol, f: Fn): String = {
      helpers += 1; val n = "$part$" + helpers; val g = new Fn(this, s, f.fixed); val used = f.uses(l); val ps = used.map(v => (f.typed(v), g.declare(v), f.name(v)))
      g.text.append(""); l.zipWithIndex.foreach { case (x, i) => g.put(x, "a$" + "[" + (at + i) + "]", e) }
      extra.append("  private ").append(if (f.fixed || f.bare) "static " else "").append("void ").append(n).append('(').append((List(ty + "[] a$") ++ (if (f.fixed) List(simple + " $this") else Nil) ++ ps.map(p => "final " + p._1 + " " + p._2)).mkString(", ")).append(") {\n").append(g.text).append("  }\n")
      n + (List(array) ++ (if (f.fixed) List(f.me) else Nil) ++ ps.map(_._3)).mkString("(", ", ", ")")
    }
    /** A method for a part of a long method: what it is called with, whether it comes back, and the type of its value. */
    def outlined(t: Tree, to: Option[Type], s: Symbol, f: Fn): (String, Boolean) = {
      helpers += 1; val n = "$part$" + helpers; val g = new Fn(this, s, f.fixed); val ps = f.uses(List(t)).map(v => (f.typed(v), g.declare(v), f.name(v))); val ends = g.valued(t, to)
      extra.append("  private ").append(if (f.fixed || f.bare) "static " else "").append(to.fold("void")(held)).append(' ').append(n).append('(').append(((if (f.fixed) List(simple + " $this") else Nil) ++ ps.map(p => "final " + p._1 + " " + p._2)).mkString(", ")).append(") {\n").append(g.text).append("  }\n")
      (n + ((if (f.fixed) List(f.me) else Nil) ++ ps.map(_._3)).mkString("(", ", ", ")"), ends)
    }
    /** An argument for a constructor of Java that needs statements: a static method works it out. */
    def helper(a: Tree, s: Symbol, f: Fn): String = {
      helpers += 1; val n = "$arg$" + helpers; val g = new Fn(this, s, false); val ps = f.formals.map(v => (held(v.info), g.declare(v), f.name(v))); extra.append("  private static ").append(held(a.tpe)).append(' ').append(n).append('(').append(ps.map(p => p._1 + " " + p._2).mkString(", ")).append(") {\n"); g.value(a); extra.append(g.text).append("  }\n"); n + ps.map(_._3).mkString("(", ", ", ")")
    }
    private def clinit(d: DefDef): Unit = { val f = new Fn(this, d.symbol, false); f.whole(d.rhs, definitions.UnitTpe); out.append("  static {\n").append(f.text).append("  }\n") }
  }
  private def statics(s: Symbol): String = if (s.name.toString == "$init$") "$init$" else method(s) + "$"
  private def field(s: Symbol): String = variable(encoded(s.name))
  class Unsupported(s: String) extends RuntimeException(s)

  // ---------------------------------------------------------------- a method

  /** Where the value of an expression goes. */
  private sealed trait To
  private case object Back extends To
  /** Nobody wants it. */ private case object Drop extends To
  private case class Var(name: String, t: Type) extends To

  private class Fn(cl: Clazz, owner: Symbol, statik: Boolean) {
    val text = new StringBuilder; private var ind = 2; /** Whether the end of what was written so far can be reached. */ var open = true
    private val names = mutable.HashMap.empty[Symbol, String]; private val used = mutable.HashSet.empty[String]; private var temps = 0; private var labels = 0; private var result: Type = definitions.UnitTpe
    /** In a loop that was a call at the end for another object, `this` is a variable: `_$this`. scalac writes it over the JVM's own. */
    private var moved: String = null
    def me: String = if (moved != null) moved else if (statik) "$this" else "this"
    /** The end of a block, also if nothing comes to it. */
    private def shut(s: String): Unit = { val o = open; open = true; line(s); open = o }
    private def line(s: String): Unit = if (open && s != ";") text.append("  " * ind).append(s).append('\n')
    private def fresh(s: String): String = { var n = s; var i = 1; while (used(n)) { n = s + "$" + i; i += 1 }; used += n; n }
    def declare(s: Symbol): String = { val n = fresh(variable(encoded(s.name))); names(s) = n; n }
    private def temp(): String = { temps += 1; fresh("t$" + temps) }
    private def no(t: Tree, why: String) = throw new Unsupported(why + ": " + t.toString.take(200) + " " + t.getClass.getSimpleName + " at " + (if (t.pos.isDefined) t.pos.source.file.name + ":" + t.pos.line else "?"))

    def name(s: Symbol): String = names(s); var formals: List[Symbol] = Nil; def fixed: Boolean = statik || moved != null; /** Whether the method around has no object at all. */ def bare: Boolean = !fixed && (owner.isStaticMember || owner.hasStaticFlag)
    def typed(s: Symbol): String = held(s.info)
    /** The names of this method that these trees use, in the order of their first use. */
    def uses(l: List[Tree]): List[Symbol] = { val r = mutable.LinkedHashSet.empty[Symbol]; l.foreach(_.foreach { case i @ Ident(_) if names.contains(i.symbol) => r += i.symbol; case _ => }); r.toList }
    /** Works out a value and puts it there. */
    def put(t: Tree, place: String, ty: Type): Unit = if (simple(t) && !isUnit(t.ty) && !isNothing(t.ty)) line(place + " = " + conv(expr(t), t.ty, ty) + ";") else { val n = temp(); line(held(ty) + " " + n + ";"); emit(t, Var(n, ty)); if (open) line(place + " = " + n + ";"); open = true }
    def value(t: Tree): Unit = { result = t.tpe; emit(t, Back) }
    /** The value of a part of a long method; whether it comes to its end. */
    def valued(t: Tree, r: Option[Type]): Boolean = { result = r.getOrElse(definitions.UnitTpe); emit(t, if (r.isEmpty) Drop else Back); if (r.isEmpty) open else text.indexOf("return ") >= 0 }
    private def size(t: Tree): Int = { var n = 0; t.foreach(_ => n += 1); n }
    /** Whether this is a long method. A compiler takes a time for it that grows faster than its length, and one with 5,000 lines takes Blood's a quarter of an hour. So its larger parts become methods of their own. */
    private var huge = false
    /** Whether these statements can stand in another method: they jump nowhere outside, and give no variable another value. */
    private def movable(t: Tree): Boolean = !t.exists { case Apply(f, _) => targets.contains(f.symbol); case Return(_) => true; case Assign(i @ Ident(_), _) => names.contains(i.symbol); case Super(_, _) => true; case _ => false }
    private def outline(t: Tree, to: To): Boolean = {
      val fit = huge && (t match { case Block(_ :: _, _) | If(_, _, _) | Match(_, _) | Apply(_, _) => true; case _ => false }) && !isNothing(t.ty) && { val n = size(t); n >= 60 && n <= 900 } && movable(t); if (!fit) return false
      val ty = to match { case Drop => None; case Var(_, u) => Some(u); case Back => if (isUnit(result) || owner.isClassConstructor) return false else Some(result) }
      val (call, ends) = cl.outlined(t, ty, owner, this); to match { case Drop => line(call + ";"); case Var(n, _) => line(n + " = " + call + ";"); case Back => line("return " + call + ";"); open = false }
      if (!ends && to != Back) { line("throw (Throwable) null;"); open = false }; true
    }
    def whole(t: Tree, r: Type): Unit = { result = r; huge = size(t) > 3000; val to = if (isUnit(r)) Drop else Back; hoist = false; emit(t, to) }
    def first(t: Tree): Unit = {
      // The statements in front of the call come after it.
      def isSuper(x: Tree) = x match { case Apply(Select(Super(_, _) | This(_), nme.CONSTRUCTOR), _) => true; case _ => false }
      val l = t match { case Block(s, e) => s :+ e; case e => List(e) }; val k = l.indexWhere(isSuper); if (k < 0) { emit(t, Drop); return }
      val before = l.take(k); val vals = before.collect { case v: ValDef => v }; val call = l(k).asInstanceOf[Apply]; val f = call.fun.asInstanceOf[Select]; val sup = f.qualifier.isInstanceOf[Super]
      val es = if (call.args.forall(simple)) args(call.args, f.symbol) else fit(call.args.map(a => if (simple(a)) expr(a) else cl.helper(a, owner, this)), call.args, f.symbol)
      if (vals.nonEmpty) no(vals.head, "a value in front of the constructor of a class of Java")
      line((if (sup) "super" else "this") + es.mkString("(", ", ", ");")); before.foreach(emit(_, Drop)); l.drop(k + 1).foreach(emit(_, Drop))
    }
    def constant(t: Tree): String = if (simple(t)) expr(t) else no(t, "a field with statements")

    // ------------------------------------------------ statements

    private var hoist = false
    /** The labels that can be jumped to: what Java writes for that, and the variables for its arguments. */
    private case class Target(jump: String, params: List[Symbol]) { var used = false }
    private val targets = mutable.HashMap.empty[Symbol, Target]
    private def isJump(t: Tree) = t match { case Apply(f, _) => targets.contains(f.symbol); case _ => false }

    private def put(e: String, t: Type, to: To): Unit = to match {
      case Back => line("return " + e + ";"); open = false
      case Var(n, u) => line(n + " = " + e + ";")
      case Drop => line(e + ";")
    }
    /** Works out `t`, and its value goes to `to`. */
    def emit(t: Tree, to: To): Unit = {
      if (!open || outline(t, to)) return
      t match {
        case EmptyTree =>
        case Block(Nil, e) => emit(e, to)
        case Block(l, e) => block(l, e, to)
        case v: ValDef => local(v)
        case If(c, a, b) =>
          val s = cond(c); if (!open) return; line("if (" + s + ") {"); val o = in(emit(a, to)); val none = to == Drop && nothing(b)
          if (none) { shut("}"); open = true } else { shut("} else {"); val q = in(emit(b, to)); shut("}"); open = o || q }
        case Typed(e, _) => emit(e, to)
        case Assign(l, r) => assign(l, r); unit(to)
        case Return(e) => if (isUnit(result) || owner.isClassConstructor) { emit(e, Drop); if (open) { line(if (owner.isClassConstructor && cl.made) "return this;" else "return;"); open = false } } else emit(e, Back)
        case Throw(e) => val s = expr(e); line("throw (Throwable) " + par(s) + ";"); open = false
        case Try(b, cs, f) => tried(b, cs, f, to)
        case Match(s, cs) => switch(s, cs, to)
        case l: LabelDef => loop(l, to)
        case a @ Apply(f, as) if targets.contains(f.symbol) => jump(f.symbol, as)
        case Apply(Select(q, n), List(b)) if t.asInstanceOf[Apply].fun.symbol == definitions.Object_synchronized => val s = expr(q); if (!open) return; line("synchronized (" + s + ") {"); val o = in(emit(b, to)); shut("}"); open = o
        case Apply(TypeApply(Select(q, n), _), List(b)) if t.asInstanceOf[Apply].fun.symbol == definitions.Object_synchronized => val s = expr(q); if (!open) return; line("synchronized (" + s + ") {"); val o = in(emit(b, to)); shut("}"); open = o
        case Literal(Constant(())) => unit(to)
        case _ if to == Drop && pure(t) =>
        case _ if to == Drop && short(t) => // && and || for what their right side does
          val Apply(Select(a, n), List(b)) = t: @unchecked; emit(If(a, b, EmptyTree).setPos(t.pos), Drop)
        case _ =>
          val s = expr(t); val ty = t.ty
          if (isNothing(ty) && !t.isInstanceOf[Literal]) { line("throw " + s + ";"); open = false }
          else if (isUnit(ty)) { line(s + ";"); unit(to) }
          else to match { case Drop if !call(t) => line("Object " + temp() + " = " + s + ";"); case Var(_, u) => put(conv(s, ty, u), ty, to); case Back => put(conv(s, ty, result), ty, to); case _ => put(s, ty, to) }
      }
    }
    private def short(t: Tree) = t match { case Apply(s @ Select(_, _), List(b)) => s.symbol == definitions.Boolean_and && !simple(b); case _ => false }
    private def call(t: Tree) = t match { case Apply(f, _) => !scalaPrimitives.isPrimitive(f.symbol) && !lambda(t) && f.symbol != definitions.Object_isInstanceOf && f.symbol != definitions.Object_asInstanceOf && !boxing(f.symbol); case _ => false }
    private def boxing(s: Symbol) = currentRun.runDefinitions.isBox(s) || currentRun.runDefinitions.isUnbox(s)
    /** Unit as a value. */
    private def unit(to: To): Unit = if (open) to match { case Drop => case Back => if (isUnit(result)) { line("return;"); open = false } else put("scala.runtime.BoxedUnit.UNIT", definitions.UnitTpe, to); case Var(_, _) => put("scala.runtime.BoxedUnit.UNIT", definitions.UnitTpe, to) }
    private def nothing(t: Tree): Boolean = t match { case EmptyTree | Literal(Constant(())) => true; case Block(Nil, e) => nothing(e); case _ => false }
    private def pure(t: Tree): Boolean = t match { case Literal(_) | This(_) => true; case i @ Ident(_) => !i.symbol.isModule && !targets.contains(i.symbol); case Typed(e, _) => pure(e); case _ => false }
    private def in(f: => Unit): Boolean = { ind += 1; open = true; f; ind -= 1; val o = open; open = true; o }

    private def local(v: ValDef): Unit = {
      val s = v.symbol; val had = names.contains(s); val n = if (had) names(s) else declare(s); val t = held(s.info)
      if (v.rhs.isEmpty) { if (!had) line(t + " " + n + " = " + zero(s.info) + ";") else line(n + " = " + zero(s.info) + ";") }
      else if (!had && simple(v.rhs) && !isUnit(v.rhs.ty) && !isNothing(v.rhs.ty)) line(t + " " + n + " = " + conv(expr(v.rhs), v.rhs.ty, s.info) + ";")
      else { if (!had) line(t + " " + n + ";"); emit(v.rhs, Var(n, s.info)) }
    }
    private def zero(t: Type): String = if (!isPrim(t) || isUnit(t)) "null" else if (t.typeSymbol == definitions.BooleanClass) "false" else "0"

    private def block(l: List[Tree], e: Tree, to: To): Unit = {
      val all = l :+ e; val labels1 = all.collect { case d: LabelDef if !loops(d) => d }
      if (labels1.isEmpty) { l.foreach(x => emit(x, Drop)); emit(e, to); return }
      // Names of values in front of a label can be used behind it, so they stand in front of all of it.
      for (x <- all.take(all.indexOf(labels1.last))) x match { case v: ValDef => line(held(v.symbol.info) + " " + declare(v.symbol) + ";"); case _ => }
      for (d <- labels1) { for (p <- d.params) if (!names.contains(p.symbol)) line(held(p.symbol.info) + " " + declare(p.symbol) + ";"); labels += 1; targets(d.symbol) = Target("break " + { val n = fresh("L" + labels); n }, d.params.map(_.symbol)) }
      // A label's block reaches from the first jump to it to the label itself. Many cases then stand side by side, not one inside of the other. Two blocks that would overlap both begin where the first one does.
      val at = labels1.map(d => all.indexWhere(_ eq d)).toArray; val from = labels1.map(d => all.indexWhere(_.exists { case Apply(f, _) => f.symbol == d.symbol; case _ => false })).toArray
      for (b <- labels1.indices if from(b) >= 0) { var again = true; while (again) { again = false; for (a <- 0 until b) if (from(a) >= 0 && from(a) < from(b) && from(b) < at(a)) { from(b) = from(a); again = true } } }
      var blocks = List.empty[(Int, Int)]
      for (i <- all.indices) {
        val k = at.indexOf(i)
        if (k >= 0 && from(k) >= 0 && from(k) < i) {
          val (n, start) = blocks.head; if (n != k) no(all(i), "a jump that cannot be written in Java"); blocks = blocks.tail; ind -= 1; val t = targets(labels1(k).symbol)
          // Only what is jumped out of needs a block with a name.
          val inner = text.substring(start); text.setLength(start); val o = open; open = true; if (t.used) { line(t.jump.substring(6) + ": {"); text.append(inner); line("}") } else text.append(inner.linesIterator.map(_.substring(2) + "\n").mkString); open = o || t.used
        }
        for (b <- labels1.indices.reverse if from(b) == i && at(b) > i) { blocks ::= (b, text.length); ind += 1 }
        all(i) match { case d: LabelDef if k >= 0 => emit(d.rhs, if (d eq e) to else Drop); case x => emit(x, if (x eq e) to else Drop) }
      }
      labels1.foreach(d => targets.remove(d.symbol))
    }
    /** Whether something in it jumps back to it. */
    private def loops(d: LabelDef): Boolean = d.rhs.exists { case Apply(f, _) => f.symbol == d.symbol; case _ => false }
    private def jump(s: Symbol, as0: List[Tree]): Unit = {
      val t = targets(s); val (ps, as) = t.params.zip(as0).filterNot { case (p, a) => p.name == nme.THIS && a.isInstanceOf[This] }.unzip
      if (as.length == 1) emit(as.head, Var(names(ps.head), ps.head.info))
      else if (as.nonEmpty) {
        val vs = exprs(as); val todo = ps.zip(as).zip(vs).filterNot { case ((p, a), v) => v == names(p) }
        if (todo.length == 1) { val ((p, a), v) = todo.head; line(names(p) + " = " + conv(v, a.ty, p.info) + ";") }
        else { val ts = todo.map { case ((p, a), v) => val n = temp(); line(held(p.info) + " " + n + " = " + conv(v, a.ty, p.info) + ";"); n }; for ((((p, _), _), n) <- todo.zip(ts)) line(names(p) + " = " + n + ";") }
      }
      if (open) { t.used = true; line(t.jump + ";"); open = false }
    }
    private def loop(d: LabelDef, to: To): Unit = {
      if (!loops(d)) { emit(d.rhs, to); return }
      val old = moved; for (p <- d.params.headOption if p.symbol.name == nme.THIS && d.rhs.exists { case Apply(f, a :: _) => f.symbol == d.symbol && !a.isInstanceOf[This]; case _ => false }) { moved = names(p.symbol) }
      labels += 1; val n = fresh("L" + labels); for (p <- d.params) if (!names.contains(p.symbol)) no(d, "a loop with a parameter that nobody has declared"); val t = Target("continue " + n, d.params.map(_.symbol)); targets(d.symbol) = t
      def self(x: Tree) = x match { case Apply(f, Nil) => f.symbol == d.symbol; case _ => false }
      d.rhs match {
        case If(c, Block(b, j), e) if self(j) && nothing(e) && simple(c) && !b.exists(_.exists(self)) => line("while (" + expr(c) + ") {"); in(b.foreach(emit(_, Drop))); shut("}"); open = true; unit(to)
        case Block(b, If(c, j, e)) if self(j) && nothing(e) && simple(c) && !b.exists(_.exists(self)) && !b.exists(_.isInstanceOf[ValDef]) => line("do {"); in(b.foreach(emit(_, Drop))); shut("} while (" + expr(c) + ");"); open = true; unit(to)
        case _ => line(n + ": while (true) {"); val o = in { emit(d.rhs, to); if (open) line("break " + n + ";") }; shut("}"); open = o
      }
      targets.remove(d.symbol); moved = old
    }
    private def switch(s: Tree, cs: List[CaseDef], to: To): Unit = {
      // The last case can have a name, and the others jump to it if their conditions don't hold: then it stands behind the switch.
      cs.lastOption match {
        case Some(c @ CaseDef(p, _, l: LabelDef)) if l.params.isEmpty && !loops(l) && cs.init.exists(_.exists { case Apply(f, _) => f.symbol == l.symbol; case _ => false }) =>
          labels += 2; val end = fresh("L" + (labels - 1)); val d = fresh("L" + labels); targets(l.symbol) = Target("break " + d, Nil); line(end + ": {"); ind += 1; line(d + ": {"); ind += 1
          switch(s, cs.init :+ treeCopy.CaseDef(c, p, EmptyTree, Apply(Ident(l.symbol), Nil).setType(definitions.UnitTpe).setSymbol(l.symbol)), to); val o = open; if (o) line("break " + end + ";"); ind -= 1; shut("}"); targets.remove(l.symbol)
          open = true; emit(l.rhs, to); ind -= 1; shut("}"); open = open || o; return
        case _ =>
      }
      val e = expr(s); if (!open) return; labels += 1; val n = fresh("L" + labels); line(n + ": switch (" + e + ") {"); var o = false; var other = false
      for (c <- cs) {
        c.pat match { case Alternative(l) => l.foreach(x => line("case " + expr(x) + ":")); case x @ Literal(_) => line("case " + expr(x) + ":"); case Ident(nme.WILDCARD) | EmptyTree => line("default:"); other = true; case x => no(x, "a case") }
        if (!c.guard.isEmpty) no(c, "a condition of a case"); line("{"); if (in { emit(c.body, to); if (open) line("break " + n + ";") }) o = true; shut("}")
      }
      shut("}"); open = o || !other
    }
    private def tried(b: Tree, cs: List[CaseDef], f: Tree, to: To): Unit = {
      line("try {"); var o = in(emit(b, to))
      for (c <- cs) {
        val (n, t) = c.pat match { case Bind(_, Typed(_, tp)) => (declare(c.pat.symbol), tpe(tp.tpe)); case Bind(_, Ident(nme.WILDCARD)) => (declare(c.pat.symbol), "Throwable"); case Typed(_, tp) => (temp(), tpe(tp.tpe)); case Ident(nme.WILDCARD) => (temp(), "Throwable"); case x => no(x, "a catch") }
        shut("} catch (" + t + " " + n + ") {"); if (in(emit(c.body, to))) o = true
      }
      if (!f.isEmpty) { shut("} finally {"); if (!in(emit(f, Drop))) o = false }; shut("}"); open = o
    }
    private def assign(l: Tree, r: Tree): Unit = l match {
      case Ident(_) => val n = names.getOrElse(l.symbol, no(l, "an unknown variable")); if (simple(r) && !isUnit(r.ty) && !isNothing(r.ty)) line(n + " = " + conv(expr(r), r.ty, l.symbol.info) + ";") else emit(r, Var(n, l.symbol.info))
      // `val Red = Value`: the original finds the name by reflection when somebody asks for it, among the class's fields.
      case Select(q, _) if (r match { case Apply(Select(This(_), n), Nil) => n.toString == "Value" && r.asInstanceOf[Apply].fun.symbol.owner.fullName == "scala.Enumeration"; case _ => false }) => line(place(q, l.symbol) + " = this.Value(\"" + l.symbol.name.toString.trim + "\");")
      case Select(q, _) => val s = l.symbol; if (simple(r) && !isUnit(r.ty) && !isNothing(r.ty)) line(place(q, s) + " = " + conv(expr(r), r.ty, s.info) + ";") else { val o = if (s.isStaticMember || pure(q)) place(q, s) else { val n = temp(); line(tpe(q.ty) + " " + n + " = " + expr(q) + ";"); n + "." + field(s) }; val n = temp(); line(held(s.info) + " " + n + ";"); emit(r, Var(n, s.info)); if (open) line(o + " = " + n + ";") }
      case _ => no(l, "an assignment")
    }

    // ------------------------------------------------ expressions

    /** Whether Java can say it as one expression. */
    def simple(t: Tree): Boolean = t match {
      case Literal(_) | This(_) | Ident(_) | Super(_, _) | New(_) => !isNothing(t.ty) || t.isInstanceOf[Literal]
      case Select(q, _) => simple(q)
      case Typed(e, _) => simple(e); case Block(Nil, e) => simple(e)
      case If(c, a, b) => !isUnit(t.ty) && !isNothing(a.ty) && !isNothing(b.ty) && simple(c) && simple(a) && simple(b)
      case Apply(f, as) => !targets.contains(f.symbol) && f.symbol != definitions.Object_synchronized && simple(f) && as.forall(a => simple(a) && !isNothing(a.ty) && !(isUnit(a.ty) && !a.isInstanceOf[Literal]))
      case TypeApply(f, _) => simple(f)
      case ArrayValue(_, l) => l.forall(simple)
      case ApplyDynamic(q, l) => simple(q) && l.forall(simple)
      case _ => false
    }
    private def par(s: String) = "(" + s + ")"
    /** A value of one type where another one is wanted. Java's own rules do it, but for the types that nobody has a value of. */
    private def conv(s: String, from: Type, to: Type): String = if (s == "null" || from.typeSymbol == definitions.NullClass && s != "null" || !isPrim(from) && !isPrim(to) && !(from <:< to) && !(tpe(from) == tpe(to))) { if (s == "null") s else "((" + held(to) + ") (Object) " + s + ")" } else if (isPrim(to) && isPrim(from) && tpe(from) != tpe(to)) "((" + tpe(to) + ") " + s + ")" else s
    /** For a condition. */
    private def cond(t: Tree): String = expr(t)
    /** All of these, worked out from left to right. */
    def exprs(l: List[Tree]): List[String] = {
      val k = l.lastIndexWhere(x => !simple(x))
      l.zipWithIndex.map { case (x, i) => if (i < k && !stable(x) || i == k && false) { val n = temp(); val e = expr(x); line(held(x.ty) + " " + n + " = " + e + ";"); n } else if (isNothing(x.ty) && !x.isInstanceOf[Literal]) { emit(x, Drop); "null" } else expr(x) }
    }
    private def stable(t: Tree): Boolean = t match { case Literal(_) | This(_) => true; case i @ Ident(_) => i.symbol.isModule || !i.symbol.isVariable; case Typed(e, _) => stable(e); case _ => false }

    /** Java for `t`. What has to come before it is written as statements. */
    def expr(t: Tree): String = {
      if (!simple(t)) {
        t match {
          case Select(q, _) if !t.symbol.isModule && !t.symbol.isStaticMember => return select(t, expr(q))
          case Typed(e, _) => return up(expr(e), e.ty, t.ty)
          case Apply(f, as) if !targets.contains(f.symbol) && f.symbol != definitions.Object_synchronized => return apply(t.asInstanceOf[Apply])
          case ArrayValue(_, l) => return if (long(l)) filled(t, l) else array(t, exprs(l))
          case _ =>
        }
        if (isNothing(t.ty)) { emit(t, Drop); return "null" }
        val n = temp(); line(held(t.ty) + " " + n + (if (t.ty.typeSymbol == definitions.NullClass) " = null" else "") + ";"); emit(t, Var(n, t.ty)); return n
      }
      t match {
        case Literal(c) => literal(c)
        case This(_) => if (t.symbol.isPackageClass) no(t, "a package") else if (t.symbol != cl.sym && t.symbol.isModuleClass) clazz(t.symbol) + ".MODULE$" else if (t.symbol != cl.sym) no(t, "another this") else me
        case Ident(_) => val s = t.symbol; if (names.contains(s)) names(s) else if (s.isModule) clazz(s) + ".MODULE$" else if (s.isStaticMember) clazz(s.owner) + "." + field(s) else no(t, "an unknown name")
        case Select(q, _) => val s = t.symbol; if (s.isModule && !s.isMethod) clazz(s) + ".MODULE$" else if (s.isStaticMember) clazz(s.owner) + "." + field(s) else select(t, expr(q))
        case Typed(e, _) => up(expr(e), e.ty, t.ty); case Block(Nil, e) => expr(e)
        case If(c, a, b) => val x = conv(expr(a), a.ty, t.ty); val y = conv(expr(b), b.ty, t.ty); "((" + tpe(t.ty) + ") (" + expr(c) + " ? " + x + " : " + y + "))"
        case a: Apply => apply(a)
        case ArrayValue(_, l) => if (long(l)) filled(t, l) else array(t, exprs(l))
        case _ => no(t, "an expression")
      }
    }
    /** `e: T`. The type counts where Java looks for a method by the types of its arguments. */
    private def up(s: String, from: Type, to: Type) = if (isPrim(to) || isPrim(from) || isNothing(from) || s == "null" || tpe(from) == tpe(to)) s else "((" + tpe(to) + ") " + s + ")"
    /** Whether so many calls stand in this array that a compiler takes too long for them in one expression. */
    private def long(l: List[Tree]) = l.length > 24 && l.forall(movable) && l.count { case Literal(_) | Ident(_) | This(_) => false; case _ => true } > 24
    /** An array whose members are put in one after the other, a few in each method: Blood's compiler takes a time that grows with the square of a method's length, or more. */
    private def filled(t: Tree, l: List[Tree]): String = {
      val ArrayValue(e, _) = t: @unchecked; val ty = tpe(e.tpe); val n = temp(); line("final " + ty + "[] " + n + " = new " + ty + (if (ty.endsWith("[]")) "[" + l.length + "]" + ty.substring(ty.indexOf('[')) else "[" + l.length + "]") + ";")
      l.grouped(16).zipWithIndex.foreach { case (g, i) => line(cl.part(g, i * 16, n, ty, e.tpe, owner, this) + ";") }; n
    }
    private def array(t: Tree, l: List[String]) = { val ArrayValue(e, _) = t: @unchecked; "new " + tpe(e.tpe) + "[] {" + l.mkString(", ") + "}" }
    private def place(q: Tree, s: Symbol): String = if (s.isStaticMember) clazz(s.owner) + "." + field(s) else { val e = expr(q); (if (q.ty.typeSymbol == s.owner || q.isInstanceOf[This] && cl.sym == s.owner) wrap(e) else "((" + clazz(s.owner) + ") " + e + ")") + "." + field(s) }
    private def select(t: Tree, q: String): String = { val Select(o, _) = t: @unchecked; val s = t.symbol; if (s == definitions.Array_length || s.name == nme.length && o.ty.typeSymbol == definitions.ArrayClass) wrap(q) + ".length" else (if (o.ty.typeSymbol == s.owner || o.isInstanceOf[This]) wrap(q) else "((" + clazz(s.owner) + ") " + q + ")") + "." + field(s) }
    private def wrap(e: String): String = if (e.startsWith("new ") || e.startsWith("-") || e.startsWith("(") && !e.startsWith("((")) par(e) else e

    private def literal(c: Constant): String = c.tag match {
      case UnitTag => "scala.runtime.BoxedUnit.UNIT"; case NullTag => "null"; case BooleanTag => c.booleanValue.toString
      case ByteTag => "((byte) " + c.intValue + ")"; case ShortTag => "((short) " + c.intValue + ")"; case CharTag => "'" + char(c.charValue, '\'') + "'"
      case IntTag => if (c.intValue == Int.MinValue) "Integer.MIN_VALUE" else c.intValue.toString; case LongTag => if (c.longValue == Long.MinValue) "Long.MIN_VALUE" else c.longValue.toString + "L"
      case DoubleTag => val d = c.doubleValue; if (d.isNaN) "Double.NaN" else if (d.isInfinite) (if (d > 0) "Double.POSITIVE_INFINITY" else "Double.NEGATIVE_INFINITY") else d.toString
      case FloatTag => val d = c.floatValue; if (d.isNaN) "Float.NaN" else if (d.isInfinite) (if (d > 0) "Float.POSITIVE_INFINITY" else "Float.NEGATIVE_INFINITY") else d.toString + "f"
      case StringTag => "\"" + c.stringValue.map(char(_, '"')).mkString + "\""
      case ClazzTag => val t = c.typeValue; "((Class) " + (if (isUnit(t)) "void" else tpe(t)) + ".class)"
      case EnumTag => clazz(c.symbolValue.owner) + "." + c.symbolValue.name
      case _ => throw new Unsupported("constant " + c)
    }
    private def char(c: Char, q: Char): String = if (c == q || c == '\\') "\\" + c else if (c == '\n') "\\n" else if (c == '\r') "\\r" else if (c == '\t') "\\t" else if (c < 32 || c > 126) "\\u%04x".format(c.toInt) else c.toString

    private def lambda(t: Tree) = t.hasAttachment[LambdaMetaFactoryCapable]
    /** The arguments of a method, each with exactly the type that the parameter has, so that Java comes to the same method. */
    private def args(l: List[Tree], m: Symbol): List[String] = fit(exprs(l), l, m)
    private def fit(es: List[String], l: List[Tree], m: Symbol): List[String] = {
      val ps = m.info.paramTypes; val many = m.isMethod && (if (m.isClassConstructor) m.owner.info.decl(m.name) else m.owner.info.member(m.name)).alternatives.length > 1
      es.zip(l).zipWithIndex.map { case ((e, a), i) => if (i >= ps.length) e else { val p = ps(i); if (e == "null") "(" + held(p) + ") null" else if (tpe(p) == tpe(a.ty)) e else { val c = conv(e, a.ty, p); if (c == e && many && !generic(m, i)) "(" + held(p) + ") " + e else c } } }
    }
    /** Whether Java knows more about the type of this parameter than what is left of it: `compareTo(E)` of an enum takes only its own members. */
    private def generic(m: Symbol, i: Int) = m.isJavaDefined && enteringErasure { val l = m.info.paramTypes; i < l.length && l(i).typeSymbol.isTypeParameter }
    private def apply(t: Apply): String = {
      val Apply(f0, as) = t; val f = f0 match { case TypeApply(x, _) => x; case x => x }; val s = f.symbol
      if (lambda(t)) return function(t, s, as)
      f match {
        case _ if currentRun.runDefinitions.isBox(s) => val a = as.head; return if (isUnit(a.ty)) { emit(a, Drop); "scala.runtime.BoxedUnit.UNIT" } else "scala.runtime.BoxesRunTime.boxTo" + boxed(a.ty) + par(expr(a))
        case _ if currentRun.runDefinitions.isUnbox(s) => return { val r = t.ty.typeSymbol; if (r == definitions.UnitClass) { emit(as.head, Drop); "scala.runtime.BoxedUnit.UNIT" } else "scala.runtime.BoxesRunTime.unboxTo" + r.name.toString.replace("Boolean", "Boolean") + par(expr(as.head)) }
        case Select(New(tp), nme.CONSTRUCTOR) =>
          val ty = tp.tpe; if (ty.typeSymbol == definitions.ArrayClass) { val es = exprs(as); var e = ty; var n = 0; while (e.typeSymbol == definitions.ArrayClass && n < es.length) { e = e.typeArgs.head; n += 1 }; var rest = 0; while (e.typeSymbol == definitions.ArrayClass) { e = e.typeArgs.head; rest += 1 }; return "(new " + tpe(e) + es.map("[" + _ + "]").mkString + "[]" * rest + ")" }
          val c = ty.typeSymbol; return if (ours(c)) "new " + clazz(c) + "()." + maker(c) + args(as, s).mkString("(", ", ", ")") else "new " + clazz(c) + args(as, s).mkString("(", ", ", ")")
        case Select(Super(_, _), nme.CONSTRUCTOR) => val c = s.owner; return if (c == definitions.ObjectClass) "" else "super." + maker(c) + args(as, s).mkString("(", ", ", ")")
        case Select(This(_), nme.CONSTRUCTOR) => return "this." + maker(s.owner) + args(as, s).mkString("(", ", ", ")")
        case Select(Super(_, _), _) if s.owner.isTrait && !s.owner.isJavaDefined => return clazz(s.owner) + "." + statics(s) + (me :: args(as, s)).mkString("(", ", ", ")")
        case Select(Super(_, _), _) if moved != null && moved != "this" => return moved + "." + cl.above(s) + args(as, s).mkString("(", ", ", ")")
        case Select(Super(_, _), _) => return (if (s.owner.isTraitOrInterface) clazz(s.owner) + "." else "") + "super." + method(s) + args(as, s).mkString("(", ", ", ")")
        case Select(q, n) if s == definitions.Object_isInstanceOf => return "((Object) " + expr(q) + " instanceof " + { val u = f0.asInstanceOf[TypeApply].args.head.tpe; if (isUnit(u)) "scala.runtime.BoxedUnit" else if (isPrim(u)) boxed(u) else tpe(u) } + ")"
        case Select(q, n) if s == definitions.Object_asInstanceOf => return { val ty = f0.asInstanceOf[TypeApply].args.head.tpe; val e = expr(q); if (isPrim(ty) || isPrim(q.ty)) "((" + tpe(ty) + ") " + e + ")" else if (ty.typeSymbol == definitions.ObjectClass) "((Object) " + e + ")" else "((" + tpe(ty) + ") " + (if (q.ty.typeSymbol == definitions.ObjectClass || ty <:< q.ty || q.ty <:< ty) "" else "(Object) ") + e + ")" }
        case Select(q, n) if scalaPrimitives.isPrimitive(s) => return primitive(t, q, s, as)
        case Select(q, n) if s.isStaticMember || s.owner.isModuleClass && s.isJavaDefined => return clazz(s.owner) + "." + method(s) + args(as, s).mkString("(", ", ", ")")
        case Select(q, n) => val es = exprs(q :: as); val o = es.head; return (if (q.ty.typeSymbol == definitions.ArrayClass) wrap(o) else if (q.ty.typeSymbol.isNonBottomSubClass(s.owner) || s.owner == definitions.ObjectClass || s.owner == definitions.AnyClass) wrap(o) else "((" + clazz(s.owner) + ") " + o + ")") + "." + method(s) + fit(es.tail, as, s).mkString("(", ", ", ")")
        case Ident(_) if s.isStaticMember || s.owner.isClass => return clazz(s.owner) + "." + method(s) + args(as, s).mkString("(", ", ", ")")
        case _ => no(t, "a call")
      }
    }
    private def boxed(t: Type) = t.typeSymbol match { case definitions.IntClass => "Integer"; case definitions.CharClass => "Character"; case s => s.name.toString }
    /** A lambda, as what is left of it: a static method that gets the values of its surroundings first. */
    private def function(t: Apply, s: Symbol, as: List[Tree]): String = {
      val l = t.attachments.get[LambdaMetaFactoryCapable].get; val caught = exprs(as).zip(as).map { case (e, a) => if (a.isInstanceOf[Literal] || a.isInstanceOf[This] && !statik && moved == null) e else { val n = temp(); line("final " + held(a.ty) + " " + n + " = " + e + ";"); n } }
      val target = l.lambdaTarget.asInstanceOf[Symbol]; val ps = target.info.paramTypes; val sam = l.sam.asInstanceOf[Symbol].info.paramTypes; val vs = (1 to l.arity).map(i => fresh("a" + i)).toList; val rest = ps.drop(as.length)
      val call = clazz(target.owner) + "." + method(target) + (fit(caught, as, target) ::: vs.zip(rest).zip(sam).map { case ((v, p), q) => if (tpe(p) == tpe(q)) v else if (isPrim(p) || isPrim(q)) "((" + tpe(p) + ") " + v + ")" else "((" + tpe(p) + ") (Object) " + v + ")" }).mkString("(", ", ", ")")
      "((" + clazz(l.functionalInterface.asInstanceOf[Symbol]) + ") " + vs.mkString("(", ", ", ")") + " -> " + call + ")"
    }

    private def primitive(t: Apply, q: Tree, s: Symbol, as: List[Tree]): String = {
      import scalaPrimitives._
      val code = scalaPrimitives.getPrimitive(s, q.ty)
      def two(op: String) = { val l = exprs(List(q, as.head)); "(" + l(0) + " " + op + " " + l(1) + ")" }
      def refs(op: String) = { val l = exprs(List(q, as.head)); "((Object) " + l(0) + " " + op + " (Object) " + l(1) + ")" }
      def logic(op: String) = if (simple(as.head)) "(" + expr(q) + " " + op + " " + expr(as.head) + ")" else { val n = temp(); line("boolean " + n + ";"); val c = expr(q); line("if (" + (if (op == "&&") c else "!" + par(c)) + ") {"); in(emit(as.head, Var(n, definitions.BooleanTpe))); shut("} else {"); in(line(n + " = " + (if (op == "&&") "false" else "true") + ";")); shut("}"); n }
      if (scalaPrimitives.isArrayGet(code)) { val l = exprs(q :: as); wrap(l(0)) + "[" + l(1) + "]" }
      else if (scalaPrimitives.isArraySet(code)) { val l = exprs(q :: as); wrap(l(0)) + "[" + l(1) + "] = " + conv(l(2), as(1).ty, q.ty.typeArgs.head) }
      else if (scalaPrimitives.isArrayLength(code)) wrap(expr(q)) + ".length"
      else code match {
        case POS => "(+" + expr(q) + ")"; case NEG => "(- " + expr(q) + ")"; case NOT => "(~" + expr(q) + ")"; case ZNOT => "(!" + expr(q) + ")"
        case ADD => two("+"); case SUB => two("-"); case MUL => two("*"); case DIV => two("/"); case MOD => two("%"); case LSL => two("<<"); case LSR => two(">>>"); case ASR => two(">>"); case OR => two("|"); case AND => two("&"); case XOR => two("^")
        case LT => two("<"); case LE => two("<="); case GT => two(">"); case GE => two(">=")
        case ID => refs("=="); case NI => refs("!=")
        case ZOR => logic("||"); case ZAND => logic("&&")
        case EQ | NE => val no = if (code == NE) "!" else ""
          if (isPrim(q.ty) && isPrim(as.head.ty)) two(if (code == EQ) "==" else "!=")
          else { val List(a, b) = exprs(List(q, as.head)): @unchecked; if (a == "null" || b == "null") "(" + a + " " + (if (code == EQ) "==" else "!=") + " " + b + ")" else if (numbers(q.ty) && numbers(as.head.ty)) no + "scala.runtime.BoxesRunTime.equals(" + a + ", " + b + ")" else no + "tojava.Eq.eq(" + a + ", " + b + ")" }
        case HASH => "scala.runtime.Statics.anyHash(" + expr(q) + ")"
        case CONCAT => val l = exprs(q :: as); "(" + (if (q.ty.typeSymbol == definitions.StringClass) "" else "\"\" + ") + l(0) + " + " + l(1) + ")"
        case SYNCHRONIZED => no(t, "synchronized")
        case B2S | S2S | C2S | I2S | L2S | F2S | D2S => "((short) " + expr(q) + ")"
        case B2B | S2B | C2B | I2B | L2B | F2B | D2B => "((byte) " + expr(q) + ")"
        case B2C | S2C | C2C | I2C | L2C | F2C | D2C => "((char) " + expr(q) + ")"
        case B2I | S2I | C2I | I2I | L2I | F2I | D2I => "((int) " + expr(q) + ")"
        case B2L | S2L | C2L | I2L | L2L | F2L | D2L => "((long) " + expr(q) + ")"
        case B2F | S2F | C2F | I2F | L2F | F2F | D2F => "((float) " + expr(q) + ")"
        case B2D | S2D | C2D | I2D | L2D | F2D | D2D => "((double) " + expr(q) + ")"
        case _ => no(t, "the primitive " + code)
      }
    }
    /** Whether a value of this type can be a number in a box: then 1 and 1L are equal. */
    private def numbers(t: Type): Boolean = { val s = t.typeSymbol; s == definitions.ObjectClass || s == definitions.AnyClass || s == definitions.BoxedNumberClass || s == definitions.BoxedCharacterClass || s.isNonBottomSubClass(definitions.BoxedNumberClass) || s == definitions.ComparableClass || s == definitions.SerializableClass || s.isNonBottomSubClass(definitions.BoxedBooleanClass) || s.isRefinementClass }
  }
}
