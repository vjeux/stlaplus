package javax.mail;

public abstract class BodyPart implements Part { public void setContent(Multipart m) throws MessagingException { throw new MessagingException("nested parts"); } }
