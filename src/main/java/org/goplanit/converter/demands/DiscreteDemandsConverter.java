package org.goplanit.converter.demands;

import org.goplanit.converter.Converter;
import org.goplanit.demands.Demands;
import org.goplanit.demands.discrete.DiscreteDemands;
import org.goplanit.network.MacroscopicNetwork;

import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Discrete demands converter class able to convert discrete demands from one type to another
 * 
 * @author markr
 *
 */
public class DiscreteDemandsConverter extends Converter<DiscreteDemands> {

  /** the logger */
  @SuppressWarnings("unused")
  private static final Logger LOGGER = Logger.getLogger(DiscreteDemandsConverter.class.getCanonicalName());

  /**
   * The reader's network, when it is a macroscopic network, as the writers take
   *
   * @return the network, null when the reader has none or it is of another kind
   */
  private MacroscopicNetwork getReaderMacroscopicNetwork() {
    var network = getReader().getReferenceNetwork();
    return network instanceof MacroscopicNetwork ? (MacroscopicNetwork) network : null;
  }

  /**
   * {@inheritDoc}
   * <p>
   * The writer is given the zoning the reader read the demands onto and the network it is on, each when it holds none,
   * as both are only there once the demands are read, see
   * {@link #autoSetReferenceComponentsWhenMissing(Supplier, Supplier, Consumer)}
   * </p>
   *
   * @param discreteDemands discrete demands to write
   */
  @Override
  protected void write(DiscreteDemands discreteDemands) {
    autoSetReferenceComponentsWhenMissing(
        getReader()::getReferenceZoning, getWriter()::getReferenceZoning, getWriter()::setReferenceZoning);
    autoSetReferenceComponentsWhenMissing(
        this::getReaderMacroscopicNetwork, getWriter()::getReferenceNetwork, getWriter()::setReferenceNetwork);
    super.write(discreteDemands);
  }

  /**
   * constructor
   *
   * @param reader to use for parsing
   * @param writer to use for persisting
   */
  protected DiscreteDemandsConverter(DiscreteDemandsReader reader, DiscreteDemandsWriter writer) {
    super(reader, writer);
  }

  /**
   * get the reader
   * 
   * @return the reader
   */
  public DiscreteDemandsReader getReader() {
    return (DiscreteDemandsReader) super.getReader();
  }

  /**
   * get the writer
   * 
   * @return the writer
   */
  public DiscreteDemandsWriter getWriter() {
    return (DiscreteDemandsWriter) super.getWriter();
  }

}
