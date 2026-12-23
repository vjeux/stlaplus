package javax.mail;

public abstract class Transport { public static void send(Message m) throws MessagingException { m.send(); } }
