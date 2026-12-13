package org.goplanit.converter.network;

/**
 * Factory class for creating network converters
 * 
 * @author markr
 *
 */
public class NetworkConverterFactory {

  /** Default constructor */
  public NetworkConverterFactory() {
  }

  /**
   * Create the network converter
   * 
   * @param reader the reader to use
   * @param writer the writer to use
   * @return the converter that is created
   */
  public static NetworkConverter create(NetworkReader reader, NetworkWriter writer) {
    return new NetworkConverter(reader, writer);
  }
}
