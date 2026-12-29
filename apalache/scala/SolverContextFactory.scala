package at.forsyte.apalache.tla.bmcmt.smt

import at.forsyte.apalache.io.ConfigurationError
import at.forsyte.apalache.io.config.SMTSolver

/**
 * Creates concrete SMT solver contexts from solver configuration. The port has only Z3.
 */
object SolverContextFactory {

  def create(config: SolverConfig): SolverContext = {
    config.smtSolver match {
      case SMTSolver.Z3 =>
        new Z3SolverContext(config)

      case SMTSolver.CVC5 =>
        throw new ConfigurationError("This program does not have the solver cvc5, only z3")
    }
  }
}
