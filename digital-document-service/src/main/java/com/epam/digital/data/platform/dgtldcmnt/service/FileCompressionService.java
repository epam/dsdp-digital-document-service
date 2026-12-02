/*
 * Copyright 2025 EPAM Systems.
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

package com.epam.digital.data.platform.dgtldcmnt.service;

import com.epam.digital.data.platform.dgtldcmnt.compression.ImageCompressor;
import com.epam.digital.data.platform.dgtldcmnt.dto.ImageCompressorParameters;
import com.epam.digital.data.platform.dgtldcmnt.dto.UploadDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.exception.FileCompressionException;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FileCompressionService {

  private final List<ImageCompressor> imageCompressors;

  @Value("${digital-documents.compression.enabled:false}")
  private final boolean enabled;

  public void compress(UploadDocumentDto uploadDocumentDto) {
    if (!enabled) {
      return;
    }
    var filename = uploadDocumentDto.getFilename();
    var fileSize = uploadDocumentDto.getSize();
    var originalInputStream = uploadDocumentDto.getFileInputStream();
    var compressorParams = ImageCompressorParameters.builder()
        .imageMaxWidth(uploadDocumentDto.getImageMaxWidth())
        .imageMaxHeight(uploadDocumentDto.getImageMaxHeight())
        .compressionQuality(uploadDocumentDto.getCompressionQuality())
        .build();
    imageCompressors.stream()
        .filter(compressor -> compressor.canCompress(filename, fileSize, originalInputStream))
        .forEach(compressor -> {
          try {
            var compressedInputStream = compressor.compress(filename, originalInputStream, compressorParams);
            if (compressedInputStream.available() <= originalInputStream.available()) {
              uploadDocumentDto.setFileInputStream(compressedInputStream);
              uploadDocumentDto.setSize((long) compressedInputStream.available());
              if (Objects.isNull(uploadDocumentDto.getImageMaxWidth())) {
                uploadDocumentDto.setImageMaxWidth(compressor.getImageMaxWidth());
              }
              if (Objects.isNull(uploadDocumentDto.getImageMaxHeight())) {
                uploadDocumentDto.setImageMaxHeight(compressor.getImageMaxHeight());
              }
              if (Objects.isNull(uploadDocumentDto.getCompressionQuality())) {
                uploadDocumentDto.setCompressionQuality(compressor.getCompressionQuality());
              }
            }
          } catch (IOException e) {
            throw new FileCompressionException("Failed to read file", e);
          }
        });
  }
}
