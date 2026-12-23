package org.junit.runner;

import org.junit.runner.notification.RunNotifier;

/** Runs the tests of one class. */
public abstract class Runner {
  public abstract Description getDescription();
  public abstract void run(RunNotifier n);
}
