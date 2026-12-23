package org.eclipse.lsp4j.jsonrpc.services;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface JsonNotification {
  String value() default "";
  boolean useSegment() default true;
}
