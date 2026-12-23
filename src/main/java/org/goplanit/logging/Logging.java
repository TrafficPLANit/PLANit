package org.goplanit.logging;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.util.Optional;
import java.util.Properties;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

import org.goplanit.utils.misc.FileUtils;
import org.goplanit.utils.resource.ResourceUtils;

/**
 * Utility class to close the current logger
 * 
 * @author gman6028
 *
 */
public class Logging {

  /** disallow constructor */
  private Logging(){}

  private static final String DEFAULT_LOGGING_PROPERTIES_FILE_NAME = "logging.properties";
  private static final String LEVEL_PROPERTY = "java.util.logging.FileHandler.level";
  private static final String PATTERN_PROPERTY = "java.util.logging.FileHandler.pattern";
  private static final Level DEFAULT_LEVEL = Level.INFO;
    
  /**
   * Create the folder a log file pattern names, such as {@code logs} for {@code logs/PlanItMain.log}, when it is not
   * there yet, as a FileHandler does not create it and logs to no file without it. The pattern's {@code %h} (the user's
   * home), {@code %t} (the temporary folder) and {@code %%} are resolved; a folder holding any other placeholder is
   * left to the FileHandler. Both {@code /} and the platform's separator end a folder
   *
   * @param pattern of the log file, as the FileHandler takes it, null or blank for none
   */
  private static void createFolderOfLogFile(String pattern) {
    if (pattern == null || pattern.isBlank()) {
      return;
    }
    int separatorIndex = Math.max(pattern.lastIndexOf('/'), pattern.lastIndexOf(File.separatorChar));
    if (separatorIndex <= 0) {
      return;
    }
    String folder = pattern.substring(0, separatorIndex)
        .replace("%h", System.getProperty("user.home"))
        .replace("%t", System.getProperty("java.io.tmpdir"))
        .replace("%%", "%");
    if (!folder.contains("%")) {
      FileUtils.createDirectoryFrom(folder);
    }
  }

  /**
   * Close the current logger
   *
   * @param logger the logger to be closed
   */
  public static void closeLogger(Logger logger) {
    Handler[] handlers = logger.getHandlers();
    for (Handler handler : handlers) {
      handler.close();
    }
  }

  /**
   * Create logger using configuration. If no configuration exists, an attempt is made to read it from the available
   * resources. If it does not exist, null is returned, otherwise the logger based on the configuration. Use this to
   * initialise a PLANit application with a particular logging configuration, and to verify, by checking for null, that
   * this worked using the default configuration properties
   * 
   * @param clazz class for which the logger is being created
   * @return the logger for this class
   * @throws Exception thrown if log file cannot be opened
   */
  public static Logger createLogger(Class<?> clazz) throws Exception {
    Optional<Logger> logger = createLogger(clazz, null);
    if(logger.isEmpty()) {
      System.out.println(String.format("Unable to create logger for class %s",clazz.getName()));
      return null;
    }
    return logger.get();
  }

  /**
   * Create logger
   * 
   * This method is unlikely to be used directly since the value of logFileSystemProperty should
   * never be changed from its default.
   * 
   * @param clazz class for which the logger is being created
   * @param loggingFileName name of logging properties file
   * @return the logger for this class, null if not able to configure based on properties file
   * @throws Exception thrown if log file cannot be opened
   */
  public static Optional<Logger> createLogger(Class<?> clazz, String loggingFileName) throws Exception {
    Logger logger = Logger.getLogger("");
    if (loggingFileName != null) {
      
      /* TODO:
       * markr: no idea what this is doing, consider refactoring along the lines of the else clause that I rewrote */
      createFolderOfLogFile(loggingFileName);
      Handler handler = new FileHandler(loggingFileName);
      Formatter formatter = new SimpleFormatter();
      handler.setFormatter(formatter);
      Properties p = new Properties();
      URL url = ClassLoader.getSystemResource(DEFAULT_LOGGING_PROPERTIES_FILE_NAME);
      if (url != null) {
        p.load(url.openStream());
      }
      Level level = null;
      if (p.containsKey(LEVEL_PROPERTY)) {
        level = Level.parse(p.getProperty(LEVEL_PROPERTY));
      } else {
        level = DEFAULT_LEVEL;
      }
      handler.setLevel(level);
      logger.addHandler(handler);
    } else {
      
      LogManager logManager = LogManager.getLogManager();
      
      /* using uris we can deal with jar based resources, or simple files */
      URI resourceUri = ResourceUtils.getResourceUri(DEFAULT_LOGGING_PROPERTIES_FILE_NAME);
      if(resourceUri==null) {
        return Optional.empty();
      }
      byte[] configuration;
      try (InputStream inputStream = ResourceUtils.getResourceAsInputStream(resourceUri)) {
        if (inputStream == null) {
          return Optional.empty();
        }
        configuration = inputStream.readAllBytes();
      }

      /* the log file's folder is created first, as the FileHandler the configuration makes does not */
      Properties properties = new Properties();
      properties.load(new ByteArrayInputStream(configuration));
      createFolderOfLogFile(properties.getProperty(PATTERN_PROPERTY));

      logManager.readConfiguration(new ByteArrayInputStream(configuration));
      logManager.addLogger(logger);
    }

    return Optional.of(logger);
  }

}
