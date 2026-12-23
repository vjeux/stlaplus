package javax.mail;

import java.util.*;

public abstract class Multipart {
  protected final List<BodyPart> parts = new ArrayList<>();
  public void addBodyPart(BodyPart p) throws MessagingException { parts.add(p); }
}
