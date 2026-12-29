package java.time.temporal;

public interface Temporal extends TemporalAccessor {
  /** How long it is from this time to the other one, for `ChronoUnit.between`. */
  long nanosUntil(Temporal end);
}
