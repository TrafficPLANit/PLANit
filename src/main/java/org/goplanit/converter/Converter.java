package org.goplanit.converter;

import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Logger;

import org.goplanit.utils.exceptions.PlanItException;

/**
 * Convert PLANit entities parsed by a reader from one format and persisted with a writer to another
 * 
 * @param <T> planit entity to convert
 * 
 * @author markr
 *
 */
public abstract class Converter<T> extends ConverterBase {

  /** the logger */
  private static final Logger LOGGER = Logger.getLogger(Converter.class.getCanonicalName());

  /**
   * Give the writer a reference component the reader holds, such as the zoning the demands are read onto, when the
   * writer has none
   * <p>
   * For example, in the write of the demands converter:
   * </p>
   * <pre>
   * autoSetReferenceComponentsWhenMissing(
   *     getReader()::getReferenceZoning, getWriter()::getReferenceZoning, getWriter()::setReferenceZoning);
   * </pre>
   * <p>
   * A reader may read the zoning or network its entity refers to only while reading, so a user cannot give the writer
   * that component before converting. The converter of each type needing reference components hands them over this
   * way before writing, so no user has to, while a component the user gave the writer is kept.
   * </p>
   *
   * @param <C> the type of the reference component
   * @param readerComponent gives the reader's component
   * @param writerComponent gives the writer's component, null when it has none
   * @param setOnWriter sets the component on the writer
   */
  protected static <C> void autoSetReferenceComponentsWhenMissing(
      Supplier<C> readerComponent, Supplier<C> writerComponent, Consumer<C> setOnWriter) {
    if (writerComponent.get() == null) {
      setOnWriter.accept(readerComponent.get());
    }
  }

  /**
   * constructor
   * 
   * @param reader to use for parsing
   * @param writer to use for persisting
   */
  protected Converter(ConverterReader<T> reader, ConverterWriter<T> writer) {
    super(reader, writer);
  }

  /**
   * Read the source
   *
   * @return read content
   */
  protected T read(){
    var reader = ((ConverterReader<T>) getReader());
    LOGGER.info(String.format("****************** [START] CONVERTER: READ %s [START] ********************",
            reader.getTypeDescription()));
    T entity = reader.read();
    reader.reset();
    LOGGER.info(String.format("****************** [END]   CONVERTER: READ %s [END]   ********************",
            reader.getTypeDescription()));
    return entity;
  }

  /**
   * write the sink
   *
   * @param readEntity  read content
   */
  protected void write(T readEntity) {
    ConverterWriter<T> writer = ((ConverterWriter<T>) getWriter());
    LOGGER.info(String.format("****************** [START] CONVERTER: WRITE %s [START] ********************",
            writer.getTypeDescription()));
    writer.write(readEntity);
    writer.reset();
    LOGGER.info(String.format("****************** [END]   CONVERTER: WRITE %s [END]   ********************",
            writer.getTypeDescription()));
  }

  /**
   * Convert the reader's parsed content by passing it on to the writer. It is assumed both reader and writer are
   * fully configured when this method is called
   *
   */
  @SuppressWarnings("unchecked")
  public void convert() {
    write(read());
  }

}
