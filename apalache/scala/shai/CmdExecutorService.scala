package at.forsyte.apalache.shai.v1

import at.forsyte.apalache.infra.passes.{Pass, PassChainExecutor}
import at.forsyte.apalache.io.OutputManager
import at.forsyte.apalache.io.annotations.PrettyWriterWithAnnotations
import at.forsyte.apalache.io.annotations.store._
import at.forsyte.apalache.io.config.Constants.SERVER
import at.forsyte.apalache.io.config.{ApalacheConfig, ApalacheConfigResolver, ConfigParseResult, RemoteConfigValidator}
import at.forsyte.apalache.io.json.ujsonimpl.TlaToUJson
import at.forsyte.apalache.tla.bmcmt.config.CheckerModule
import at.forsyte.apalache.tla.lir.TlaModule
import at.forsyte.apalache.tla.passes.imp.ParserModule
import at.forsyte.apalache.tla.passes.typecheck.TypeCheckerModule
import com.typesafe.scalalogging.Logger
import stla.grpc.Failure

import java.io.{PrintWriter, StringWriter}
import scala.util.Try

/**
 * Provides the [[CmdExecutorService]]
 *
 * ==Overview==
 *
 * The [[CmdExecutorService]] exposes an RPC interface to execute Apalache's CLI subcommand, thus enabling clients to
 * utilize much of Apalache's CLI functionality with the benefit of structured configuration, input, and output and
 * avoiding the repeated startup costs of the JVM.
 *
 * [[CmdExecutorService]] is meant to be registered with the [[RpcServer]], and should not need to be used directly.
 */

class CmdExecutorService(logger: Logger, outputScope: OutputManager.Scope) {
  def this(logger: Logger) = this(logger, OutputManager.withScope(OutputManager.captureScope()))

  val _todo = logger

  /** What a call gives: a value, or the status that it ends with */
  type Result[T] = Either[Failure, T]

  /** No-op RPC used to check the connection */
  def run(req: CmdRequest): Result[Array[Byte]] = for {
    cmd <- validateCmd(req.cmd)
    cfg <- validateConfig(req.config)
  } yield executeCmd(cmd, cfg) match {
    case Left(err) => CmdResponse.failure(err)
    case Right(r)  => CmdResponse.success(r.toString())
  }

  // Convert pass error results into the JSON representation
  private object Converters {
    import ujson._

    def passErr(err: Pass.PassFailure): CmdError = {
      CmdError(errorType = CmdErrorType.PASS_FAILURE, data = ujson.write(err))
    }

    def throwableErr(err: Throwable): CmdError = {
      val errData = Obj("msg" -> err.getMessage, "stack_trace" -> err.getStackTrace.map(_.toString()).toList)
      CmdError(errorType = CmdErrorType.UNEXPECTED, data = ujson.write(errData))
    }

    // When sequencing the setup and execution of commands, any `Failure(v : Throwable)` can be automatically converted into
    // into a `CmdError` via `throwableErr`
    implicit class TryCmdErr[O](v: Try[O]) {
      def toCmdResult: Either[CmdError, O] = v.toEither.left.map(throwableErr)
    }

    /**
     * Adapts configuration loading and resolution results to the command executor's `Either` pipeline.
     *
     * Successful results expose their value. Failed results combine their diagnostics into an
     * `IllegalArgumentException`, which [[throwableErr]] reports as an `UNEXPECTED` command error.
     */
    implicit class ConfigParseResultCmdErr[O](result: ConfigParseResult[O]) {

      /** Return the configured value or its errors encoded as a command error. */
      def toCmdResult: Either[CmdError, O] =
        if (result.isSuccess) Right(result.requireValue())
        else {
          val message = result.errors.mkString("; ")
          Left(throwableErr(new IllegalArgumentException(message)))
        }
    }
  }

  import Converters._

  private def executeCmd(cmd: Cmd, cfg: ApalacheConfig): Either[CmdError, ujson.Value] = outputScope.run {
    for {
      toolModule <- {
        cmd match {
          case Cmd.PARSE | Cmd.TLA =>
            ApalacheConfigResolver.resolveParse(cfg).toCmdResult.map(new ParserModule(_))
          case Cmd.CHECK =>
            ApalacheConfigResolver.resolveCheck(cfg).toCmdResult.map(new CheckerModule(_))
          case Cmd.TYPECHECK =>
            ApalacheConfigResolver.resolveTypecheck(cfg).toCmdResult.map(new TypeCheckerModule(_))
          case Cmd.Unrecognized(_) =>
            throw new IllegalArgumentException("programmer error: executeCmd applied before validateCmd")
        }
      }

      tlaModule <-
        try { PassChainExecutor(toolModule).run().left.map(passErr) }
        catch {
          case err: Throwable => Left(throwableErr(err))
        }
    } yield cmd match {
      case Cmd.TLA => tlaModuleToJsonString(tlaModule)
      case _       => TlaToUJson(tlaModule)
    }
  }

  private def tlaModuleToJsonString(module: TlaModule): ujson.Value = {
    val annotationStore = createAnnotationStore()

    val buf = new StringWriter()
    val prettyWriter = new PrettyWriterWithAnnotations(annotationStore, new PrintWriter(buf))
    val modules_to_extend = List("Integers", "Sequences", "FiniteSets", "TLC", "Apalache", "Variants")
    prettyWriter.write(module, modules_to_extend)
    val moduleString = buf.toString

    val modifiedModule = extractLetFromFolds(moduleString)
    ujson.Str(modifiedModule)
  }

  // Apalache inlines fold operator arguments as LET .. IN expressions, but this
  // is not valid for SANY. In order to produce a valid TLA+ module from Quint
  // files, we transform expressions like:
  // ```
  // ApaFoldSet(LET __QUINT_LAMBDAn(a, b) == c IN __QUINT_LAMBDAn, init, set)
  // ```
  //
  // into:
  // ```
  // LET __QUINT_LAMBDAn(a, b) == c IN ApaFoldSet(__QUINT_LAMBDAn, init, set)
  // ```
  private def extractLetFromFolds(module: String): String = {
    val regex = """(?s)(ApaFold[\w]*\()\s*(LET\s.*?\sIN\s+)(__QUINT_LAMBDA)"""
    return module.replaceAll(regex, "$2 $1$3")
  }

  // Allows us to handle invalid protobuf messages, before
  // passing the `cmd` to a sequence in the `Either` monad.
  private def validateCmd(cmd: Cmd): Result[Cmd] = cmd match {
    case Cmd.Unrecognized(_) =>
      val msg = s"Invalid protobuf value for Cmd enum: ${cmd}"
      Left(new Failure(Failure.INVALID_ARGUMENT, msg))
    case cmd => Right(cmd)
  }

  /** Parse untrusted request JSON without configuration-file discovery and reject filesystem-capable fields. */
  private def validateConfig(config: String): Result[ApalacheConfig] = {
    val parsed = RemoteConfigValidator.parse(config)
    if (parsed.isSuccess) {
      Right(parsed.requireValue().withCommand(SERVER))
    } else {
      Left(new Failure(Failure.INVALID_ARGUMENT, parsed.errors.mkString("; ")))
    }
  }
}
