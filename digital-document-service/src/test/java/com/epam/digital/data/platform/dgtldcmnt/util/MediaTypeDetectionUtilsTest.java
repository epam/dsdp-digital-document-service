package com.epam.digital.data.platform.dgtldcmnt.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.apache.tika.detect.DefaultDetector;
import org.apache.tika.detect.Detector;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.mime.MediaType;
import org.junit.jupiter.api.Test;

class MediaTypeDetectionUtilsTest {

  @Test
  void detect_shouldPreserveCallerStream_whenDetectorReadsAhead() throws Exception {
    var bytes = "%PDF-1.7\ncontent".getBytes(StandardCharsets.UTF_8);
    try (var input = new BufferedInputStream(new ByteArrayInputStream(bytes))) {
      Detector detector = (stream, metadata, context) -> {
        stream.readAllBytes();
        return MediaType.parse("application/pdf");
      };

      assertThat(MediaTypeDetectionUtils.detect(detector, input, new Metadata()))
          .isEqualTo(MediaType.parse("application/pdf"));
      assertThat(input.readAllBytes()).isEqualTo(bytes);
    }
  }

  @Test
  void detect_shouldRestoreCallerStream_whenDetectorFails() throws Exception {
    var bytes = "document".getBytes(StandardCharsets.UTF_8);
    try (var input = new BufferedInputStream(new ByteArrayInputStream(bytes))) {
      Detector detector = (stream, metadata, context) -> {
        stream.readNBytes(3);
        throw new IOException("detection failed");
      };

      assertThatThrownBy(() -> MediaTypeDetectionUtils.detect(detector, input, new Metadata()))
          .isInstanceOf(IOException.class).hasMessage("detection failed");
      assertThat(input.readAllBytes()).isEqualTo(bytes);
    }
  }

  @Test
  void detect_shouldIdentifyPdf_withRealTikaDetector() throws Exception {
    var bytes = "%PDF-1.7\ncontent".getBytes(StandardCharsets.UTF_8);
    try (var input = new BufferedInputStream(new ByteArrayInputStream(bytes))) {
      assertThat(MediaTypeDetectionUtils.detect(new DefaultDetector(), input, new Metadata()))
          .isEqualTo(MediaType.parse("application/pdf"));
      assertThat(input.readAllBytes()).isEqualTo(bytes);
    }
  }
}
