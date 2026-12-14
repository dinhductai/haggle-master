package com.hagglemaster.game.content.internal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/** Copies the synthetic content fixture into a temporary directory so a test can break one file. */
final class ContentFixture {

  static final Path SOURCE = Path.of("src", "test", "resources", "content-fixture");

  private final Path directory;

  private ContentFixture(Path directory) {
    this.directory = directory;
  }

  static ContentFixture copyInto(Path target) {
    try (Stream<Path> files = Files.list(SOURCE)) {
      for (Path file : files.toList()) {
        Files.copy(file, target.resolve(file.getFileName()));
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return new ContentFixture(target);
  }

  Path directory() {
    return directory;
  }

  /** Replaces exactly one occurrence of {@code from}; fails if the text is absent or repeated. */
  ContentFixture replace(String file, String from, String to) {
    Path path = directory.resolve(file);
    try {
      String text = Files.readString(path, StandardCharsets.UTF_8);
      int first = text.indexOf(from);
      if (first < 0 || text.indexOf(from, first + 1) >= 0) {
        throw new IllegalArgumentException("'" + from + "' must occur exactly once in " + file);
      }
      Files.writeString(path, text.replace(from, to), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return this;
  }
}
