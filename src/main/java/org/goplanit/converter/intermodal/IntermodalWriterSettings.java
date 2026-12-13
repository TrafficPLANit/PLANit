package org.goplanit.converter.intermodal;

import java.util.stream.Stream;

import org.geotools.api.referencing.crs.CoordinateReferenceSystem;
import org.goplanit.converter.ConverterWriterSettings;
import org.goplanit.converter.FileBasedConverterWriterSettings;
import org.goplanit.utils.settings.YamlWriteSettingsSupport;
import org.goplanit.utils.settings.annotations.DelegatedToSyncedInternalSettingsKeys;
import org.goplanit.utils.settings.annotations.NoSettingsKey;

/**
 * Settings of an intermodal writer: the settings of each writer it writes with, such as its network and zoning writers
 * <p>
 * Every intermodal writer writes with several writers, each with settings of its own made from a settings file of its
 * own. Code often wants them all to write to one folder, for one country, in one coordinate reference system, so
 * setting one of those here sets it for every writer held, as such a key at the top level of their settings file does.
 * This class does that for every converter, so a converter's intermodal writer settings only hold their nested
 * settings, with the keys giving them ({@link org.goplanit.utils.settings.annotations.NestedSettingsKey}), and give the
 * schema of their files. For
 * example, settings holding a network and a zoning writer's settings list them as
 * </p>
 * <pre>
 * protected Stream&lt;? extends FileBasedConverterWriterSettings&gt; streamNestedSettings() {
 *   return Stream.of(getNetworkSettings(), getZoningSettings());
 * }
 * </pre>
 *
 * @author markr
 */
public abstract class IntermodalWriterSettings implements ConverterWriterSettings, YamlWriteSettingsSupport {

  /** Default constructor */
  public IntermodalWriterSettings() {
  }

  /**
   * The settings of every writer held, in the order they are reset and logged
   *
   * @return the nested settings
   */
  protected abstract Stream<? extends FileBasedConverterWriterSettings> streamNestedSettings();

  /**
   * Set the folder every writer held writes to
   *
   * @param outputDirectory to use
   */
  @DelegatedToSyncedInternalSettingsKeys("outputDirectory")
  public void setOutputDirectory(String outputDirectory) {
    streamNestedSettings().forEach(nestedSettings -> nestedSettings.setOutputDirectory(outputDirectory));
  }

  /**
   * Set the country of every writer held
   *
   * @param countryName to use
   */
  @DelegatedToSyncedInternalSettingsKeys("country")
  public void setCountry(String countryName) {
    streamNestedSettings().forEach(nestedSettings -> nestedSettings.setCountry(countryName));
  }

  /**
   * Set the coordinate reference system every writer held writes in
   *
   * @param destinationCoordinateReferenceSystem to use
   */
  @DelegatedToSyncedInternalSettingsKeys("destinationCrs")
  public void setDestinationCoordinateReferenceSystem(CoordinateReferenceSystem destinationCoordinateReferenceSystem) {
    streamNestedSettings().forEach(
        nestedSettings -> nestedSettings.setDestinationCoordinateReferenceSystem(destinationCoordinateReferenceSystem));
  }

  /**
   * Give the folder to every writer held whose settings have none, such as when their settings files give none, and
   * keep the folder of the others
   *
   * @param outputDirectory to give
   */
  @NoSettingsKey(reason = "fills in the folder only where the settings of a writer held have none; the settings file "
      + "of each writer gives its own outputDirectory")
  public void populateMissingOutputDirectories(String outputDirectory) {
    streamNestedSettings().filter(nestedSettings -> nestedSettings.getOutputDirectory() == null)
        .forEach(nestedSettings -> nestedSettings.setOutputDirectory(outputDirectory));
  }

  /**
   * Reset the settings of every writer held
   */
  @Override
  public void reset() {
    streamNestedSettings().forEach(ConverterWriterSettings::reset);
  }

  /**
   * Log the settings of every writer held
   *
   * @param level at which to log
   */
  @Override
  public void logSettings(int level) {
    streamNestedSettings().forEach(nestedSettings -> nestedSettings.logSettings(level));
  }
}
