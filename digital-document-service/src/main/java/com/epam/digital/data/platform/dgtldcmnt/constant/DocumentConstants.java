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

package com.epam.digital.data.platform.dgtldcmnt.constant;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.MediaType;

public final class DocumentConstants {

  public static final String SIGNATURE_TYPE = "application/pkcs7-signature";
  public static final String P7S_EXTENSION = "p7s";
  public static final String OCTET_STREAM_MEDIA_TYPE = "application/octet-stream";

  public static final Map<String, Set<String>> MEDIA_TYPE_TO_EXTENSIONS_MAP = Map.of(
      "application/pdf", Set.of("pdf"),
      "image/png", Set.of("png"),
      "image/jpeg", Set.of("jpg", "jpeg"),
      "text/csv", Set.of("csv"),
      OCTET_STREAM_MEDIA_TYPE, Set.of(P7S_EXTENSION, "asics", "adoc", "edoc", "pdf", "docx", "png", "jpg", "jpeg"),
      SIGNATURE_TYPE, Set.of(P7S_EXTENSION),
      "application/vnd.openxmlformats-officedocument.wordprocessingml.document", Set.of("docx"),
      "application/vnd.bdoc-1.0", Set.of("adoc")
  );

  public static final List<MediaType> SUPPORTED_MEDIA_TYPES =
    List.copyOf(MEDIA_TYPE_TO_EXTENSIONS_MAP.keySet()
      .stream()
      .map(MediaType::parseMediaType)
      .toList());

  public static final List<String> SUPPORTED_EXTENSIONS =
    List.copyOf(MEDIA_TYPE_TO_EXTENSIONS_MAP.values()
      .stream()
      .flatMap(Set::stream).distinct().sorted()
      .toList());

  public static final Map<String, Set<String>> CORRESPONDED_MEDIA_TYPES = Map.of(
      OCTET_STREAM_MEDIA_TYPE, Set.of(SIGNATURE_TYPE, "application/vnd.etsi.asic-s+zip", "application/vnd.bdoc-1.0",
          "application/x-tika-ooxml", "application/pdf",
          "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
          "image/png", "image/jpeg")
  );

  private DocumentConstants() {
  }
}
