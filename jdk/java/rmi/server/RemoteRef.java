package java.rmi.server;

import java.io.*;
import java.lang.reflect.Method;
import java.rmi.Remote;

/** The way to a remote object. */
public interface RemoteRef extends Serializable {
  long serialVersionUID = 3632638527362204081L;
  Object invoke(Remote self, Method m, Object[] args, long hash) throws Exception;
  /** The name that stands before what writeExternal writes. */
  String getRefClass(ObjectOutput o);
  void writeExternal(ObjectOutput o) throws IOException;
  int remoteHashCode();
  boolean remoteEquals(RemoteRef o);
  String remoteToString();
}
