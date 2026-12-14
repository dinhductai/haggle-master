package com.hagglemaster.game.shared;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Time of day inside the game, as minutes since 00:00. The API sends the plain int; content files
 * write {@code "HH:MM"}. A shopping day never crosses midnight, so the value stays in one day.
 */
public record GameClock(int minutes) implements Comparable<GameClock> {

  public static final int MINUTES_PER_DAY = 24 * 60;

  private static final Pattern HH_MM = Pattern.compile("([01]\\d|2[0-3]):([0-5]\\d)");

  public GameClock {
    if (minutes < 0 || minutes >= MINUTES_PER_DAY) {
      throw new IllegalArgumentException("Clock must be within one day: " + minutes);
    }
  }

  public static GameClock ofMinutes(int minutes) {
    return new GameClock(minutes);
  }

  /** Parses {@code "HH:MM"} (24-hour, two digits each), as written in content files. */
  public static GameClock parse(String hhmm) {
    Matcher matcher = HH_MM.matcher(hhmm == null ? "" : hhmm);
    if (!matcher.matches()) {
      throw new IllegalArgumentException("Clock must be HH:MM: " + hhmm);
    }
    return new GameClock(
        Integer.parseInt(matcher.group(1)) * 60 + Integer.parseInt(matcher.group(2)));
  }

  /** Throws if the result would pass midnight; callers stop the day at the deadline first. */
  public GameClock plusMinutes(int delta) {
    return new GameClock(minutes + delta);
  }

  public boolean isBefore(GameClock other) {
    return minutes < other.minutes;
  }

  public boolean isAtOrAfter(GameClock other) {
    return minutes >= other.minutes;
  }

  @Override
  public int compareTo(GameClock other) {
    return Integer.compare(minutes, other.minutes);
  }

  /** {@code "HH:MM"}, for logs and content round-trips; never sent as display text. */
  @Override
  public String toString() {
    return String.format("%02d:%02d", minutes / 60, minutes % 60);
  }
}
