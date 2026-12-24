package org.eclipse.lsp4j.jsonrpc.json;

import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;
import com.google.gson.internal.Streams;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.lang.reflect.*;
import java.util.*;
import org.eclipse.lsp4j.jsonrpc.messages.Either;

/** Writes values the way they appear in messages. Values that are null are left out of objects. */
public final class JsonOut {
  public static void write(JsonWriter w, Object o) throws IOException {
    if (o == null) w.nullValue();
    else if (o instanceof Data) {
      w.beginObject();
      // Fields that subclasses in other packages add come first.
      for (Class<?> c = o.getClass(); !c.getName().startsWith("org.eclipse.lsp4j."); c = c.getSuperclass()) for (Field v : c.getDeclaredFields()) {
        if ((v.getModifiers() & (Modifier.STATIC | Modifier.TRANSIENT)) != 0 || v.isSynthetic()) continue;
        Object x;
        try { v.setAccessible(true); x = v.get(o); } catch (IllegalAccessException e) { throw new IOException(e); }
        SerializedName n = v.getAnnotation(SerializedName.class);
        if (x != null) { w.name(n == null ? v.getName() : n.value()); write(w, x); }
      }
      Object[] f = ((Data) o).fields();
      for (int i = 0; i < f.length; i += 2) {
        if (f[i + 1] == null) continue;
        String n = (String) f[i];
        w.name(n.endsWith("_") ? n.substring(0, n.length() - 1) : n);
        write(w, f[i + 1]);
      }
      w.endObject();
    } else if (o instanceof String || o instanceof Character) w.value(o.toString());
    else if (o instanceof Boolean) w.value((Boolean) o);
    else if (o instanceof Number) w.value((Number) o);
    else if (o instanceof Named) w.value(((Named) o).json());
    else if (o instanceof Either) write(w, ((Either<?, ?>) o).get());
    else if (o instanceof JsonElement) Streams.write((JsonElement) o, w);
    else if (o instanceof int[]) { w.beginArray(); for (int x : (int[]) o) w.value(x); w.endArray(); }
    else if (o instanceof Object[]) { w.beginArray(); for (Object x : (Object[]) o) write(w, x); w.endArray(); }
    else if (o instanceof Collection) { w.beginArray(); for (Object x : (Collection<?>) o) write(w, x); w.endArray(); }
    else if (o instanceof Map) { w.beginObject(); for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) { if (e.getValue() == null) continue; w.name(String.valueOf(e.getKey())); write(w, e.getValue()); } w.endObject(); }
    else throw new IllegalArgumentException("cannot write " + o.getClass());
  }
}
