package at.forsyte.apalache.shai.v1

import stla.grpc.Message

// What the server and its clients send each other: shai/src/main/protobuf of the original, by hand.

/** A command by its number. `Unrecognized` stands for all numbers that are none. */
sealed abstract class Cmd(val value: Int)
object Cmd {
  case object PARSE extends Cmd(0)
  case object CHECK extends Cmd(1)
  case object TYPECHECK extends Cmd(3)
  case object TLA extends Cmd(4)
  case class Unrecognized(n: Int) extends Cmd(n) { override def toString = "UNRECOGNIZED" }

  def fromValue(n: Int): Cmd = n match {
    case 0 => PARSE
    case 1 => CHECK
    case 3 => TYPECHECK
    case 4 => TLA
    case _ => Unrecognized(n)
  }
}

case class CmdRequest(cmd: Cmd, config: String)
object CmdRequest {
  def parseFrom(m: Message): CmdRequest = {
    var cmd: Cmd = Cmd.PARSE
    var config = ""
    while (m.next()) {
      if (m.field == 1 && m.kind == 0) cmd = Cmd.fromValue(m.number().toInt)
      else if (m.field == 2 && m.kind == 2) config = m.text()
      else m.skip()
    }
    CmdRequest(cmd, config)
  }
}

object CmdErrorType {
  val PASS_FAILURE = 0
  val UNEXPECTED = 1
}
case class CmdError(errorType: Int, data: String) {
  override def toString = s"CmdError(${if (errorType == 0) "PASS_FAILURE" else "UNEXPECTED"},$data)"
  def toByteArray: Array[Byte] = {
    val o = new Message.Out()
    if (errorType != 0) o.number(1, errorType.toLong)
    if (data.nonEmpty) o.text(2, data)
    o.done()
  }
}

object CmdResponse {
  def success(s: String): Array[Byte] = new Message.Out().text(1, s).done()
  def failure(e: CmdError): Array[Byte] = new Message.Out().bytes(2, e.toByteArray).done()
}

case class Connection(id: String) { def toByteArray: Array[Byte] = if (id.isEmpty) Array() else new Message.Out().text(1, id).done() }
object Connection {
  def parseFrom(m: Message): Connection = {
    var id = ""
    while (m.next()) { if (m.field == 1 && m.kind == 2) id = m.text() else m.skip() }
    Connection(id)
  }
}

case class LoadModelRequest(conn: Option[Connection], spec: String, aux: Seq[String])
object LoadModelRequest {
  def parseFrom(m: Message): LoadModelRequest = {
    var conn: Option[Connection] = None
    var spec = ""
    val aux = Seq.newBuilder[String]
    while (m.next()) {
      if (m.field == 1 && m.kind == 2) conn = Some(Connection.parseFrom(m.inner()))
      else if (m.field == 2 && m.kind == 2) spec = m.text()
      else if (m.field == 3 && m.kind == 2) aux += m.text()
      else m.skip()
    }
    LoadModelRequest(conn, spec, aux.result())
  }
}

object TransExplorerErrorType {
  val PASS_FAILURE = 0
  val UNEXPECTED = 1
}
case class TransExplorerError(errorType: Int, data: String) {
  override def toString = s"TransExplorerError(${if (errorType == 0) "PASS_FAILURE" else "UNEXPECTED"},$data)"
  def toByteArray: Array[Byte] = {
    val o = new Message.Out()
    if (errorType != 0) o.number(1, errorType.toLong)
    if (data.nonEmpty) o.text(2, data)
    o.done()
  }
}

object LoadModelResponse {
  def spec(s: String): Array[Byte] = new Message.Out().text(1, s).done()
  def err(e: TransExplorerError): Array[Byte] = new Message.Out().bytes(2, e.toByteArray).done()
}
