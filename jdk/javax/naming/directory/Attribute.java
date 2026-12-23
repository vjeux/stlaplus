package javax.naming.directory;

import javax.naming.*;

public interface Attribute {
  Object get() throws NamingException;
  Object get(int i) throws NamingException;
  int size();
}
