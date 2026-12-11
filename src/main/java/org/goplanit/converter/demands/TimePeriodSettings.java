package org.goplanit.converter.demands;

import java.util.logging.Logger;

import org.goplanit.utils.exceptions.ExceptionUtils;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.misc.LoggingUtils;
import org.goplanit.utils.settings.annotations.NoSettingsKey;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsRead;
import org.goplanit.utils.settings.annotations.SettingsWrite;
import org.goplanit.utils.unit.DurationWithUnit;

/**
 * The time period a demands reader's demands are for: its start, as the time since midnight, and its length, each a
 * duration given by its value and unit. Each reader gives the defaults it is made with, which a reset returns to
 * <p>
 * For example, the settings of a demands reader hold the section
 * </p>
 * <pre>
 * private final TimePeriodSettings timePeriodSettings =
 *     new TimePeriodSettings(DurationWithUnit.of(8, Unit.HOUR), DurationWithUnit.of(1, Unit.HOUR));
 *
 * &#64;SettingsSection(key = "timePeriod", level = SettingsKeyLevel.STANDARD,
 *     description = "The time period the demands are for")
 * public TimePeriodSettings getTimePeriodSettings()
 * </pre>
 * <p>
 * which a settings file gives as
 * </p>
 * <pre>
 * timePeriod:
 *   startTimeSinceMidnight: {value: 7, unit: HOUR}
 *   duration: {value: 30, unit: MINUTE}
 * </pre>
 * <p>
 * Several formats of demands give no time period, so their readers give the demands they read the one their settings
 * name. Each such reader holds this section rather than keys of its own, so the period is read, written and logged
 * the same way for every one of them. Neither value may be null, so a reader always has a period to give.
 * </p>
 *
 * @author markr
 */
public final class TimePeriodSettings {

  /** logger to use */
  private static final Logger LOGGER = Logger.getLogger(TimePeriodSettings.class.getCanonicalName());

  /** the start a reset returns to, given by the reader */
  private final DurationWithUnit defaultStartTimeSinceMidnight;

  /** the length a reset returns to, given by the reader */
  private final DurationWithUnit defaultDuration;

  /** the start of the time period, as the time since midnight */
  private DurationWithUnit startTimeSinceMidnight;

  /** the length of the time period */
  private DurationWithUnit duration;

  /**
   * Constructor
   *
   * @param defaultStartTimeSinceMidnight the start of the time period by default, as the time since midnight
   * @param defaultDuration the length of the time period by default
   */
  public TimePeriodSettings(DurationWithUnit defaultStartTimeSinceMidnight, DurationWithUnit defaultDuration) {
    PlanItRunTimeException.throwIfNull(defaultStartTimeSinceMidnight, "The default start of a time period is null");
    PlanItRunTimeException.throwIfNull(defaultDuration, "The default length of a time period is null");
    this.defaultStartTimeSinceMidnight = defaultStartTimeSinceMidnight;
    this.defaultDuration = defaultDuration;
    reset();
  }

  /**
   * The start of the time period the demands are for, as the time since midnight
   *
   * @return the start
   */
  @SettingsRead(key = "startTimeSinceMidnight")
  public DurationWithUnit getStartTimeSinceMidnight() {
    return startTimeSinceMidnight;
  }

  /**
   * Set the start of the time period the demands are for, as the time since midnight
   *
   * @param startTimeSinceMidnight the start
   * @throws IllegalArgumentException the setting unchanged, when null
   */
  @SettingsWrite(key = "startTimeSinceMidnight", level = SettingsKeyLevel.STANDARD,
      description = "The start of the time period the demands are for, as the time since midnight, by its value and "
          + "unit: HOUR, MINUTE, SECOND or MILLISECOND")
  public void setStartTimeSinceMidnight(DurationWithUnit startTimeSinceMidnight) {
    ExceptionUtils.throwIllegalSettingValueIf(startTimeSinceMidnight == null, "Start of the time period", null,
        "a duration with its unit");
    this.startTimeSinceMidnight = startTimeSinceMidnight;
  }

  /**
   * The length of the time period the demands are for
   *
   * @return the length
   */
  @SettingsRead(key = "duration")
  public DurationWithUnit getDuration() {
    return duration;
  }

  /**
   * Set the length of the time period the demands are for
   *
   * @param duration the length
   * @throws IllegalArgumentException the setting unchanged, when null
   */
  @SettingsWrite(key = "duration", level = SettingsKeyLevel.STANDARD,
      description = "The length of the time period the demands are for, by its value and unit: HOUR, MINUTE, SECOND "
          + "or MILLISECOND")
  public void setDuration(DurationWithUnit duration) {
    ExceptionUtils.throwIllegalSettingValueIf(duration == null, "Length of the time period", null,
        "a duration with its unit");
    this.duration = duration;
  }

  /**
   * Put the start and length back to the defaults the settings were made with
   */
  @NoSettingsKey(reason = "puts every setting back to its default")
  public void reset() {
    this.startTimeSinceMidnight = defaultStartTimeSinceMidnight;
    this.duration = defaultDuration;
  }

  /**
   * Log the start and length
   *
   * @param level indentation level to apply
   */
  @NoSettingsKey(reason = "logs the settings")
  public void logSettings(int level) {
    LOGGER.info(LoggingUtils.settingsValue("Start time of period", getStartTimeSinceMidnight(), level));
    LOGGER.info(LoggingUtils.settingsValue("Duration of time period", getDuration(), level));
  }
}
