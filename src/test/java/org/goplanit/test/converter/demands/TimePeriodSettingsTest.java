package org.goplanit.test.converter.demands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.goplanit.converter.demands.TimePeriodSettings;
import org.goplanit.utils.settings.DurationWithUnitSettingsConverter;
import org.goplanit.utils.settings.SettingsSchema;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.settings.annotations.SettingsHeader;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsSection;
import org.goplanit.utils.settings.problem.SettingsProblemKind;
import org.goplanit.utils.test.SettingsYamlAssertionUtils;
import org.goplanit.utils.unit.DurationWithUnit;
import org.goplanit.utils.unit.Unit;
import org.junit.jupiter.api.Test;

/**
 * Tests the time period a demands reader's demands are for: its start and length read from a file, the defaults it is
 * made with, its reset, and the values refused
 * <p>
 * A demands reader holds these settings as a section of its own settings, so they are read here through a test section
 * </p>
 *
 * @author markr
 */
public class TimePeriodSettingsTest {

  /** Settings holding the time period settings as a section, as the settings of a demands reader do */
  @SettingsHeader(key = "planitTimePeriodTestSettings", version = 1)
  @SettingsSection(key = "test", level = SettingsKeyLevel.STANDARD,
      description = "Settings holding the time period settings")
  public static final class TestTimePeriodHolderSettings {

    /** the time period settings held, by default from 8:00 for one hour */
    private final TimePeriodSettings timePeriodSettings =
        new TimePeriodSettings(DurationWithUnit.of(8, Unit.HOUR), DurationWithUnit.of(1, Unit.HOUR));

    /** @return the time period settings held */
    @SettingsSection(key = "timePeriod", level = SettingsKeyLevel.STANDARD,
        description = "The time period the demands are for")
    public TimePeriodSettings getTimePeriodSettings() {
      return timePeriodSettings;
    }
  }

  /** The schema of the test sources, durations made by their converter */
  private static final SettingsSchema SCHEMA =
      new SettingsSchema(List.of(new DurationWithUnitSettingsConverter()), TestTimePeriodHolderSettings.class);

  /**
   * The time period settings made from a text under the test header
   *
   * @param body the lines after the header
   * @return the time period settings of the test section
   */
  private static TimePeriodSettings createFromText(String body) {
    return new SettingsYamlLoader(SCHEMA, List.of(SettingsSource.ofText(SCHEMA, body)))
        .create(TestTimePeriodHolderSettings.class).getTimePeriodSettings();
  }

  /** The start and length read from a file, each by its value and unit: from 7:00 for 30 minutes */
  @Test
  public void startAndDurationReadFromAFile() {
    var settings = createFromText("test:\n  timePeriod:\n    startTimeSinceMidnight: {value: 7, unit: HOUR}\n"
        + "    duration: {value: 30, unit: MINUTE}\n");
    assertEquals(DurationWithUnit.of(7, Unit.HOUR), settings.getStartTimeSinceMidnight());
    assertEquals(DurationWithUnit.of(30, Unit.MINUTE), settings.getDuration());
  }

  /** A start given without its unit is one problem, of that key */
  @Test
  public void startWithoutItsUnitIsAProblem() {
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.VALUE_REFUSED,
        () -> createFromText("test:\n  timePeriod:\n    startTimeSinceMidnight: 3\n"));
    assertEquals("test.timePeriod.startTimeSinceMidnight", problem.getSubject());
  }

  /** The defaults are those the settings are made with, each reader giving its own */
  @Test
  public void defaultsAreThoseMadeWith() {
    var settings = new TimePeriodSettings(DurationWithUnit.of(0, Unit.HOUR), DurationWithUnit.of(86399, Unit.SECOND));
    assertEquals(DurationWithUnit.of(0, Unit.HOUR), settings.getStartTimeSinceMidnight());
    assertEquals(DurationWithUnit.of(86399, Unit.SECOND), settings.getDuration());
  }

  /** Reset gives the defaults the settings were made with */
  @Test
  public void resetGivesTheDefaultsMadeWith() {
    var settings = new TimePeriodSettings(DurationWithUnit.of(8, Unit.HOUR), DurationWithUnit.of(1, Unit.HOUR));
    settings.setStartTimeSinceMidnight(DurationWithUnit.of(7, Unit.HOUR));
    settings.setDuration(DurationWithUnit.of(2, Unit.HOUR));
    settings.reset();
    assertEquals(DurationWithUnit.of(8, Unit.HOUR), settings.getStartTimeSinceMidnight());
    assertEquals(DurationWithUnit.of(1, Unit.HOUR), settings.getDuration());
  }

  /** A null start or length is refused, the setting kept as it was */
  @Test
  public void nullStartOrDurationIsRefused() {
    var settings = new TimePeriodSettings(DurationWithUnit.of(8, Unit.HOUR), DurationWithUnit.of(1, Unit.HOUR));
    assertThrows(IllegalArgumentException.class, () -> settings.setStartTimeSinceMidnight(null));
    assertThrows(IllegalArgumentException.class, () -> settings.setDuration(null));
    assertEquals(DurationWithUnit.of(8, Unit.HOUR), settings.getStartTimeSinceMidnight());
    assertEquals(DurationWithUnit.of(1, Unit.HOUR), settings.getDuration());
  }
}
