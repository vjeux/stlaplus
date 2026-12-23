package javax.naming.directory;

import javax.naming.*;

/** Name server lookups for mail are not available. */
public class InitialDirContext {
  public InitialDirContext() throws NamingException {}
  public Attributes getAttributes(String name, String[] ids) throws NamingException { throw new NamingException("no name service"); }
}
