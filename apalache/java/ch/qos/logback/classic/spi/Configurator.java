package ch.qos.logback.classic.spi;

import ch.qos.logback.classic.LoggerContext;

public interface Configurator {
  enum ExecutionStatus { NEUTRAL, INVOKE_NEXT_IF_ANY, DO_NOT_INVOKE_NEXT_IF_ANY }
  ExecutionStatus configure(LoggerContext c);
}
