package org.goplanit.converter.demands;

import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Logger;

import org.goplanit.converter.Converter;
import org.goplanit.converter.ConverterReader;
import org.goplanit.converter.ConverterWriter;
import org.goplanit.demands.Demands;
import org.goplanit.utils.exceptions.PlanItException;

/**
 * Demands converter class able to convert demands from one type to another
 * 
 * @author markr
 *
 */
public class DemandsConverter extends Converter<Demands> {

  /** the logger */
  @SuppressWarnings("unused")
  private static final Logger LOGGER = Logger.getLogger(DemandsConverter.class.getCanonicalName());

  /**
   * {@inheritDoc}
   * <p>
   * The writer is given the zoning the reader read the demands onto when it holds none, as that zoning is only there
   * once the demands are read, see {@link #autoSetReferenceComponentsWhenMissing(Supplier, Supplier, Consumer)}
   * </p>
   *
   * @param demands demands to write
   */
  @Override
  protected void write(Demands demands) {
    autoSetReferenceComponentsWhenMissing(
        getReader()::getReferenceZoning, getWriter()::getReferenceZoning, getWriter()::setReferenceZoning);
    super.write(demands);
  }

  /**
   * constructor
   * 
   * @param reader to use for parsing
   * @param writer to use for persisting
   */
  protected DemandsConverter(DemandsReader reader, DemandsWriter writer) {
    super(reader, writer);
  }

  /**
   * get the reader
   * 
   * @return the reader
   */
  public DemandsReader getReader() {
    return (DemandsReader) super.getReader();
  }

  /**
   * get the writer
   * 
   * @return the writer
   */
  public DemandsWriter getWriter() {
    return (DemandsWriter) super.getWriter();
  }

}
