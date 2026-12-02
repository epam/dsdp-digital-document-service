/*
 * Copyright 2023 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.epam.digital.data.platform.dgtldcmnt.util;

import java.io.BufferedInputStream;
import java.io.IOException;
import org.apache.commons.io.input.CloseShieldInputStream;
import org.apache.tika.detect.Detector;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.mime.MediaType;
import org.apache.tika.parser.ParseContext;

/** Provides Tika detection without closing or advancing a caller-owned document stream. */
public final class MediaTypeDetectionUtils {

  private MediaTypeDetectionUtils() {
  }

  /**
   * Detects the content type and restores the original stream position.
   *
   * @param detector the configured detector
   * @param input the caller-owned document stream
   * @param metadata document metadata
   * @return the detected content type
   * @throws IOException if detection or restoring the stream fails
   */
  public static MediaType detect(Detector detector, BufferedInputStream input, Metadata metadata)
      throws IOException {
    input.mark(Integer.MAX_VALUE);
    try (var tikaInput = TikaInputStream.get(CloseShieldInputStream.wrap(input))) {
      tikaInput.enableRewind();
      return detector.detect(tikaInput, metadata, new ParseContext());
    } finally {
      input.reset();
    }
  }
}
