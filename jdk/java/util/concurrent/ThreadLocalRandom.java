package java.util.concurrent;

import java.util.Random;

public class ThreadLocalRandom extends Random {
  private static final ThreadLocal<ThreadLocalRandom> MINE = new ThreadLocal<ThreadLocalRandom>() { @Override protected ThreadLocalRandom initialValue() { return new ThreadLocalRandom(); } };
  private ThreadLocalRandom() {}
  public static ThreadLocalRandom current() { return MINE.get(); }
}
