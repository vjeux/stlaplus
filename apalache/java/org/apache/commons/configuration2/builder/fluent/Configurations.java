package org.apache.commons.configuration2.builder.fluent;

import java.io.File;
import org.apache.commons.configuration2.PropertiesConfiguration;
import org.apache.commons.configuration2.ex.ConfigurationException;

public final class Configurations {
  public PropertiesConfiguration properties(File f) throws ConfigurationException { PropertiesConfiguration c = new PropertiesConfiguration(); c.load(f); return c; }
}
