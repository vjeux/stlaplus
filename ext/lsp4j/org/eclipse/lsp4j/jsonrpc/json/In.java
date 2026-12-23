package org.eclipse.lsp4j.jsonrpc.json;

import com.google.gson.*;
import com.google.gson.internal.LinkedTreeMap;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.*;
import org.eclipse.lsp4j.debug.*;
import org.eclipse.lsp4j.jsonrpc.messages.Either;

/** Reads values out of a message. */
public final class In {
  /** Stands for a request that the server does not know. */
  public static final CompletableFuture<?> UNKNOWN = new CompletableFuture<>();
  private static boolean none(JsonElement e) { return e == null || e.isJsonNull(); }
  public static String string(JsonElement e) { return none(e) ? null : e.getAsString(); }
  public static Integer integer(JsonElement e, Integer d) { return none(e) ? d : Integer.valueOf(e.getAsInt()); }
  public static Boolean bool(JsonElement e, Boolean d) { return none(e) ? d : Boolean.valueOf(e.getAsBoolean()); }
  public static Double number(JsonElement e) { return none(e) ? null : Double.valueOf(e.getAsDouble()); }
  public static int[] integers(JsonElement e) { if (none(e)) return null; JsonArray a = e.getAsJsonArray(); int[] r = new int[a.size()]; for (int i = 0; i < r.length; i++) r[i] = a.get(i).getAsInt(); return r; }
  /** A value of an unknown kind: numbers are doubles. */
  public static Object any(JsonElement e) {
    if (none(e)) return null;
    if (e.isJsonArray()) { List<Object> l = new ArrayList<>(); for (JsonElement x : e.getAsJsonArray()) l.add(any(x)); return l; }
    if (e.isJsonObject()) return map(e);
    JsonPrimitive p = e.getAsJsonPrimitive();
    if (p.isString()) return p.getAsString();
    return p.isBoolean() ? (Object) p.getAsBoolean() : (Object) p.getAsDouble();
  }
  @SuppressWarnings("unchecked") public static <V> Map<String, V> map(JsonElement e) {
    if (none(e)) return null;
    Map<String, V> m = new LinkedTreeMap<>();
    for (Map.Entry<String, JsonElement> x : e.getAsJsonObject().entrySet()) m.put(x.getKey(), (V) any(x.getValue()));
    return m;
  }
  public static <T extends Data> T data(JsonElement e, Supplier<T> make) { if (none(e)) return null; T t = make.get(); t.read(e.getAsJsonObject()); return t; }
  public static <T> T[] array(JsonElement e, Function<JsonElement, T> read, IntFunction<T[]> make) { if (none(e)) return null; JsonArray a = e.getAsJsonArray(); T[] r = make.apply(a.size()); for (int i = 0; i < r.length; i++) r[i] = read.apply(a.get(i)); return r; }
  public static <T extends Named> T constant(JsonElement e, T[] all) { if (none(e)) return null; for (T t : all) if (t.json().equals(e.getAsString())) return t; return null; }
  public static Either<Integer, String> integerOrString(JsonElement e) { if (none(e)) return null; return e.getAsJsonPrimitive().isNumber() ? Either.forLeft(e.getAsInt()) : Either.forRight(e.getAsString()); }
  public static Either<LaunchRequestArguments, AttachRequestArguments> launchOrAttach(JsonElement e) { if (none(e)) return null; return e.getAsJsonObject().has("noDebug") ? Either.forLeft(data(e, LaunchRequestArguments::new)) : Either.forRight(data(e, AttachRequestArguments::new)); }
}
