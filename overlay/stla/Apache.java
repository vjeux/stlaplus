package stla;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * What the CommunityModules use of Apache Commons Lang. It is no part of this program, so its class comes from the class path of the user, as in Java. Without it there is the same error.
 */
public final class Apache {
  private static final String UTILS = "org.apache.commons.lang3.StringUtils";
  private static Method one, all;
  private static synchronized Method method(boolean once) {
    try {
      if (one == null) { Class<?> c = Class.forName(UTILS); all = c.getMethod("replace", String.class, String.class, String.class); one = c.getMethod("replaceOnce", String.class, String.class, String.class); }
    } catch (ClassNotFoundException e) { throw new NoClassDefFoundError(UTILS.replace('.', '/')); } catch (NoSuchMethodException e) { throw new NoSuchMethodError(e.getMessage()); }
    return once ? one : all;
  }
  private static String call(boolean once, String text, String what, String with) {
    try { return (String) method(once).invoke(null, text, what, with); } catch (IllegalAccessException e) { throw new IllegalStateException(e); } catch (InvocationTargetException e) { if (e.getCause() instanceof Error) throw (Error) e.getCause(); throw (RuntimeException) e.getCause(); }
  }
  public static String replaceOnce(String text, String what, String with) { return call(true, text, what, with); }
  public static String replace(String text, String what, String with) { return call(false, text, what, with); }
}
