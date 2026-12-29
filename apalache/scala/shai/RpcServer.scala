package at.forsyte.apalache.shai.v1

import at.forsyte.apalache.io.OutputManager
import com.typesafe.scalalogging.LazyLogging
import stla.grpc.{Message, Reflection, Server}

import java.net.BindException
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

/**
 * The Shai RPC server handling gRPC requests to interact with the model checker
 *
 * We extend LazyLogging to give the server process access to the same logger configured for the rest of Apalache.
 */
class RpcServer(val port: Int, outputScope: OutputManager.Scope) extends LazyLogging {
  def this(port: Int) = this(port, OutputManager.withScope(OutputManager.captureScope()))

  private def welcome(): Unit =
    println(s"The Apalache server is running on port ${port}. Press Ctrl-C to stop.")

  // A thread safe mutable reference to the active connections
  private val transExplorer =
    new TransExplorerService(new AtomicReference(Map[UUID, Conn]()), logger, outputScope)
  private val cmdExecutor = new CmdExecutorService(logger, outputScope)

  /** An answer of one of the services: bytes, or the status that the call ends with */
  private def answered(r: Either[stla.grpc.Failure, Array[Byte]]): Array[Byte] = r match {
    case Left(failure) => throw failure
    case Right(bytes)  => bytes
  }

  /** What is not in the message `m` does not matter, but it has to be a message */
  private def empty(m: Message): String = { while (m.next()) m.skip(); "" }

  private def method[Q <: AnyRef](parse: Message => Q)(f: Q => Array[Byte]): Server.Method = new Server.Unary[Q] {
    override def read(m: Message): Q = parse(m)
    override def answer(q: Q): Array[Byte] = f(q)
  }

  def main(): Unit = {
    // Set max inbound message size to 1G
    // Fixes `io.grpc.StatusRuntimeException: RESOURCE_EXHAUSTED: gRPC message exceeds maximum size`:
    // https://github.com/apalache-mc/apalache/issues/2622
    val server = new Server(1024 * 1024 * 1024)
    server.add(Reflection.NAME, new Reflection())
    server.add("shai.transExplorer.TransExplorer/openConnection",
        method(empty)(_ => answered(transExplorer.openConnection().map(_.toByteArray))))
    server.add("shai.transExplorer.TransExplorer/loadModel",
        method(LoadModelRequest.parseFrom)(q => answered(transExplorer.loadModel(q))))
    // No-op RPCs used to check the connection
    server.add("shai.transExplorer.TransExplorer/ping", method(empty)(_ => Array[Byte]()))
    server.add("shai.cmdExecutor.CmdExecutor/ping", method(empty)(_ => Array[Byte]()))
    server.add("shai.cmdExecutor.CmdExecutor/run", method(CmdRequest.parseFrom)(q => answered(cmdExecutor.run(q))))

    welcome()
    try {
      server.bind(port)
    } catch {
      // treat "post already in use" error specially
      case e: BindException =>
        logger.error(
            s"${RpcServer.STARTUP_ERROR_PROMPT} Failed to bind to address 0.0.0.0/0.0.0.0:$port: ${e.getMessage}")
        sys.exit(1)
      case t: Throwable =>
        logger.error(RpcServer.STARTUP_ERROR_PROMPT, t)
        sys.exit(1)
    }
    server.serve()
  }
}

object RpcServer {
  val DEFAULT_PORT = 8822
  val STARTUP_ERROR_PROMPT = "Error while starting Apalache server:"

  def apply(port: Int = DEFAULT_PORT): RpcServer = new RpcServer(port)

  def apply(port: Int, outputScope: OutputManager.Scope): RpcServer = new RpcServer(port, outputScope)
}
