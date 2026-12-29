package com.fasterxml.jackson.module.scala

import com.fasterxml.jackson.core.JsonProcessingException
import com.fasterxml.jackson.core.io.NumberInput
import com.fasterxml.jackson.databind.node.{ArrayNode, NullNode, ObjectNode, TextNode, ValueNode}
import com.fasterxml.jackson.databind.{JsonNode, Module}
import com.github.apalachemc.apalache.jsonrpc._

import _root_.scala.collection.mutable

/** What Jackson says about a value that does not fit, and where the value was */
class Wrong(text: String, where: List[String] = List()) extends JsonProcessingException(text) {
  def in(place: String): Wrong = new Wrong(text, place :: where)
  override def getMessage: String =
    text + "\n at [Source: UNKNOWN; byte offset: #UNKNOWN]" +
      (if (where.isEmpty) "" else where.mkString(" (through reference chain: ", "->", ")"))
}

/**
 * Between JSON and the case classes of the JSON-RPC server. Jackson finds their fields by reflection and makes code for
 * them; here they are named, with Jackson's rules for values of other types and with its messages.
 */
object DefaultScalaModule extends Module {
  override def read(n: JsonNode, c: Class[_]): Object = if (n.isMissingNode || n.isNull) null else c.getSimpleName match {
    case "LoadSpecParams" =>
      val f = new Fields(n, c, List("init", "next", "format", "sources", "exports", "invariants"))
      f.read { case "sources" => f.texts("Seq"); case "init" => f.text; case "next" => f.text; case "invariants" => f.texts("List"); case "exports" => f.texts("List"); case "format" => f.text }
      f.done()
      new LoadSpecParams(f.list("sources"), f.string("init", "Init"), f.string("next", "Next"), f.list("invariants"), f.list("exports"), f.string("format", "tla"))
    case "DisposeSpecParams" =>
      val f = new Fields(n, c, List("sessionId"))
      f.read { case "sessionId" => f.text }
      f.done()
      new DisposeSpecParams(f.string("sessionId", null))
    case "RollbackParams" =>
      val f = new Fields(n, c, List("sessionId", "snapshotId"))
      f.read { case "sessionId" => f.text; case "snapshotId" => f.int }
      f.done()
      new RollbackParams(f.string("sessionId", null), f.number("snapshotId"))
    case "AssumeTransitionParams" =>
      val f = new Fields(n, c, List("transitionId", "sessionId", "checkEnabled", "timeoutSec"))
      f.read { case "sessionId" => f.text; case "transitionId" => f.int; case "checkEnabled" => f.bool; case "timeoutSec" => f.int }
      f.done()
      new AssumeTransitionParams(f.string("sessionId", null), f.number("transitionId"), f.flag("checkEnabled"), f.number("timeoutSec"))
    case "NextStepParams" =>
      val f = new Fields(n, c, List("sessionId"))
      f.read { case "sessionId" => f.text }
      f.done()
      new NextStepParams(f.string("sessionId", null))
    case "CheckInvariantParams" =>
      val f = new Fields(n, c, List("timeoutSec", "sessionId", "invariantId", "kind"))
      f.read { case "sessionId" => f.text; case "invariantId" => f.int; case "kind" => f.text; case "timeoutSec" => f.int }
      f.done()
      new CheckInvariantParams(f.string("sessionId", null), f.number("invariantId"), f.string("kind", InvariantKind.STATE), f.number("timeoutSec"))
    case "QueryParams" =>
      val f = new Fields(n, c, List("timeoutSec", "sessionId", "operator", "kinds"))
      f.read { case "sessionId" => f.text; case "kinds" => f.texts("List"); case "operator" => f.text; case "timeoutSec" => f.int }
      f.done()
      new QueryParams(f.string("sessionId", null), f.list("kinds"), f.string("operator", ""), f.number("timeoutSec"))
    case "NextModelParams" =>
      val f = new Fields(n, c, List("timeoutSec", "sessionId", "operator"))
      f.read { case "sessionId" => f.text; case "operator" => f.text; case "timeoutSec" => f.int }
      f.done()
      new NextModelParams(f.string("sessionId", null), f.string("operator", ""), f.number("timeoutSec"))
    case "AssumeStateParams" =>
      val f = new Fields(n, c, List("equalities", "sessionId", "checkEnabled", "timeoutSec"))
      f.read { case "sessionId" => f.text; case "equalities" => f.node; case "checkEnabled" => f.bool; case "timeoutSec" => f.int }
      f.done()
      new AssumeStateParams(f.string("sessionId", null), f.tree("equalities"), f.flag("checkEnabled"), f.number("timeoutSec"))
    case "CompactParams" =>
      val f = new Fields(n, c, List("timeoutSec", "sessionId", "snapshotId"))
      f.read { case "sessionId" => f.text; case "snapshotId" => f.int; case "timeoutSec" => f.int }
      f.done()
      new CompactParams(f.string("sessionId", null), f.number("snapshotId"), f.number("timeoutSec"))
    case "ApplyInOrderCall" =>
      val f = new Fields(n, c, List("method", "params"))
      f.read { case "method" => f.text; case "params" => f.node }
      f.done()
      new ApplyInOrderCall(f.string("method", null), f.tree("params"))
    case "ApplyInOrderParams" =>
      val f = new Fields(n, c, List("sessionId", "calls"))
      f.read { case "sessionId" => f.text; case "calls" => f.calls }
      f.done()
      new ApplyInOrderParams(f.string("sessionId", null), f.list("calls"))
  }

  /** Fields in the order in which they are declared */
  override def write(v: Object): JsonNode = v match {
    case null                    => NullNode.getInstance()
    case n: JsonNode             => n
    case s: String               => new TextNode(s)
    case i: java.lang.Integer    => new ValueNode(i)
    case b: java.lang.Boolean    => new ValueNode(b)
    case l: Iterable[_]          => val r = new ArrayNode(); l.foreach(x => r.add(write(x.asInstanceOf[Object]))); r
    case p: Product =>
      val r = new ObjectNode()
      p.productElementNames.zip(p.productIterator).foreach { case (k, x) => r.set[JsonNode](k, write(x.asInstanceOf[Object])) }
      r
  }

  /** The fields of the object `n` for the class `c`, whose names are `known`, in Jackson's order */
  private class Fields(n: JsonNode, c: Class[_], known: List[String]) {
    private val name = c.getName
    private val values = mutable.Map[String, Any]()
    private var unknown: Option[String] = None

    if (!n.isObject) {
      if (n.isArray) cannot(name, n)
      if (n.isTextual && n.asText().trim.isEmpty)
        throw new Wrong("Cannot coerce empty String (\"\") to `" + name + "` value (but could if coercion was enabled using `CoercionConfig`)")
      val what =
        if (n.isTextual) "String-argument constructor/factory method to deserialize from String value ('" + n.asText() + "')"
        else if (n.isBoolean) "boolean/Boolean-argument constructor/factory method to deserialize from boolean value (" + n.asText() + ")"
        else {
          val t = if (n.isInt) "int/Int" else if (!n.isIntegralNumber) "double/Double" else if (n.isLong) "long/Long" else "BigInteger"
          t + "-argument constructor/factory method to deserialize from Number value (" + n.asText() + ")"
        }
      throw new Wrong("Cannot construct instance of `" + name + "` (although at least one Creator exists): no " + what)
    }

    /** What is wrong with a value is said before a field that nobody knows */
    def read(reader: PartialFunction[String, JsonNode => Any]): Unit = {
      val it = n.properties().iterator()
      while (it.hasNext) {
        val e = it.next()
        if (reader.isDefinedAt(e.getKey)) {
          try values(e.getKey) = reader(e.getKey)(e.getValue)
          catch { case w: Wrong => throw w.in(name + "[\"" + e.getKey + "\"]") }
        } else if (unknown.isEmpty) unknown = Some(e.getKey)
      }
    }
    def done(): Unit = unknown.foreach { k =>
      val l = known.map("\"" + _ + "\"").mkString(", ")
      throw new Wrong("Unrecognized field \"" + k + "\" (class " + name + "), not marked as ignorable (" +
        (if (known.size == 1) "one known property: " else known.size.toString + " known properties: ") + l + ")", List(name + "[\"" + k + "\"]"))
    }

    val text: JsonNode => Any = n => if (n.isNull) null else if (n.isContainerNode) cannot("java.lang.String", n) else n.asText()
    val node: JsonNode => Any = n => n
    val int: JsonNode => Any = n => {
      if (n.isNull) 0
      else if (n.isTextual) {
        val s = n.asText().trim
        def no(why: String) = throw new Wrong("Cannot deserialize value of type `int` from String \"" + s + "\": " + why)
        if (s.isEmpty || s == "null") 0
        else {
          val l: Long =
            try { if (s.length > 9) NumberInput.parseLong(s) else NumberInput.parseInt(s).toLong }
            catch { case _: IllegalArgumentException => no("not a valid `int` value") }
          if (l != l.toInt) no("Overflow: numeric value (" + s + ") out of range of int (-2147483648 -2147483647)")
          l.toInt
        }
      } else if (n.isContainerNode || n.isBoolean) cannot("int", n)
      else if (n.canConvertToInt) n.intValue()
      else throw new Wrong("Numeric value (" + n.asText() + ") out of range of int (-2147483648 - 2147483647)")
    }
    val bool: JsonNode => Any = n => {
      if (n.isNull) false
      else if (n.isTextual) {
        n.asText().trim match {
          case "true" | "True" | "TRUE"                          => true
          case "false" | "False" | "FALSE" | "" | "null" => false
          case s =>
            throw new Wrong("Cannot deserialize value of type `boolean` from String \"" + s + "\": only \"true\"/\"True\"/\"TRUE\" or \"false\"/\"False\"/\"FALSE\" recognized")
        }
      } else if (n.isBoolean) n.booleanValue()
      else if (n.isIntegralNumber) n.asText() != "0"
      else cannot("boolean", n)
    }
    def texts(kind: String): JsonNode => Any = elements("scala.collection.immutable." + kind + "<java.lang.String>", text)
    def calls: JsonNode => Any =
      elements("scala.collection.immutable.List<" + classOf[ApplyInOrderCall].getName + ">", DefaultScalaModule.read(_, classOf[ApplyInOrderCall]))
    private def elements(t: String, f: JsonNode => Any): JsonNode => Any = n => {
      if (n.isNull) List()
      else if (!n.isArray) cannot(t, n)
      else
        List.range(0, n.size()).map { i =>
          try f(n.get(i))
          catch { case w: Wrong => throw w.in("com.fasterxml.jackson.module.scala.deser.GenericFactoryDeserializerResolver$BuilderWrapper[" + i + "]") }
        }
    }

    // What is missing or null has the value of the declaration, 0, false, null or an empty list.
    def string(k: String, default: String): String = values.get(k) match { case Some(s: String) => s; case _ => default }
    def number(k: String): Int = values.get(k) match { case Some(i: Int) => i; case _ => 0 }
    def flag(k: String): Boolean = values.get(k) match { case Some(b: Boolean) => b; case _ => false }
    def tree(k: String): JsonNode = values.get(k) match { case Some(n: JsonNode) => n; case _ => null }
    def list[T](k: String): List[T] = values.get(k) match { case Some(l: List[_]) => l.asInstanceOf[List[T]]; case _ => List() }
  }

  private def cannot(t: String, n: JsonNode): Nothing = {
    val kind =
      if (n.isArray) "Array" else if (n.isObject) "Object" else if (n.isTextual) "String" else if (n.isBoolean) "Boolean"
      else if (n.isIntegralNumber) "Integer" else "Floating-point"
    throw new Wrong("Cannot deserialize value of type `" + t + "` from " + kind + " value (token `JsonToken." + n.asToken().toString + "`)")
  }
}
