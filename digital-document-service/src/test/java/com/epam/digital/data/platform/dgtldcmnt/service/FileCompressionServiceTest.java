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

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.dgtldcmnt.compression.ImageCompressor;
import com.epam.digital.data.platform.dgtldcmnt.dto.ImageCompressorParameters;
import com.epam.digital.data.platform.dgtldcmnt.dto.UploadDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.exception.FileCompressionException;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FileCompressionServiceTest {

  @Mock
  private ImageCompressor compressor;

  @Captor
  private ArgumentCaptor<ImageCompressorParameters> paramsCaptor;

  private FileCompressionService service;

  private final byte[] content = new byte[2048];
  private final String filename = "image.jpg";

  @BeforeEach
  void setUp() {
    service = new FileCompressionService(List.of(compressor), true);
  }

  @Test
  void shouldNotCompressWhenCanCompressReturnsFalse() {
    var dto = buildDto(filename, null, null, null);
    when(compressor.canCompress(eq(filename), any(), any())).thenReturn(false);

    service.compress(dto);

    verify(compressor, never()).compress(any(), any(), any());
    assertThat(dto.getFileInputStream()).isNotNull();
  }

  @Test
  void shouldReplaceStreamAndSizeWhenCompressedIsSmaller() throws Exception {
    var smallerContent = new byte[512];
    var compressedStream = new BufferedInputStream(new ByteArrayInputStream(smallerContent));

    var dto = buildDto(filename, 800, 600, 75);
    when(compressor.canCompress(eq(filename), any(), any())).thenReturn(true);
    when(compressor.compress(eq(filename), any(), any())).thenReturn(compressedStream);

    service.compress(dto);

    assertThat(dto.getFileInputStream()).isSameAs(compressedStream);
    assertThat(dto.getSize()).isEqualTo(smallerContent.length);
  }

  @Test
  void shouldNotReplaceStreamWhenCompressedIsLarger() throws Exception {
    var largerContent = new byte[4096];
    var compressedStream = new BufferedInputStream(new ByteArrayInputStream(largerContent));

    var originalStream = new BufferedInputStream(new ByteArrayInputStream(content));
    var dto = UploadDocumentDto.builder()
        .filename(filename)
        .size((long) content.length)
        .fileInputStream(originalStream)
        .contentType("image/jpeg")
        .build();

    when(compressor.canCompress(eq(filename), any(), any())).thenReturn(true);
    when(compressor.compress(eq(filename), any(), any())).thenReturn(compressedStream);

    service.compress(dto);

    assertThat(dto.getFileInputStream()).isSameAs(originalStream);
    assertThat(dto.getSize()).isEqualTo(content.length);
  }

  @Test
  void shouldPassCompressionParamsFromDto() throws Exception {
    var compressedStream = new BufferedInputStream(new ByteArrayInputStream(new byte[1]));
    var dto = buildDto(filename, 800, 600, 75);

    when(compressor.canCompress(eq(filename), any(), any())).thenReturn(true);
    when(compressor.compress(eq(filename), any(), paramsCaptor.capture())).thenReturn(compressedStream);

    service.compress(dto);

    var params = paramsCaptor.getValue();
    assertThat(params.getImageMaxWidth()).isEqualTo(800);
    assertThat(params.getImageMaxHeight()).isEqualTo(600);
    assertThat(params.getCompressionQuality()).isEqualTo(75);
  }

  @Test
  void shouldFillDefaultParamsFromCompressorWhenDtoParamsAreNull() throws Exception {
    var compressedStream = new BufferedInputStream(new ByteArrayInputStream(new byte[1]));
    var dto = buildDto(filename, null, null, null);

    when(compressor.canCompress(eq(filename), any(), any())).thenReturn(true);
    when(compressor.compress(eq(filename), any(), any())).thenReturn(compressedStream);
    when(compressor.getImageMaxWidth()).thenReturn(1920);
    when(compressor.getImageMaxHeight()).thenReturn(1080);
    when(compressor.getCompressionQuality()).thenReturn(85);

    service.compress(dto);

    assertThat(dto.getImageMaxWidth()).isEqualTo(1920);
    assertThat(dto.getImageMaxHeight()).isEqualTo(1080);
    assertThat(dto.getCompressionQuality()).isEqualTo(85);
  }

  @Test
  void shouldNotOverwriteExistingDtoParamsWithCompressorDefaults() throws Exception {
    var compressedStream = new BufferedInputStream(new ByteArrayInputStream(new byte[1]));
    var dto = buildDto(filename, 500, 400, 50);

    when(compressor.canCompress(eq(filename), any(), any())).thenReturn(true);
    when(compressor.compress(eq(filename), any(), any())).thenReturn(compressedStream);

    service.compress(dto);

    assertThat(dto.getImageMaxWidth()).isEqualTo(500);
    assertThat(dto.getImageMaxHeight()).isEqualTo(400);
    assertThat(dto.getCompressionQuality()).isEqualTo(50);
    verify(compressor, never()).getImageMaxWidth();
    verify(compressor, never()).getImageMaxHeight();
    verify(compressor, never()).getCompressionQuality();
  }

  @Test
  void shouldWrapIoExceptionInFileCompressionException() throws Exception {
    var brokenStream = new BufferedInputStream(new ByteArrayInputStream(new byte[1])) {
      @Override
      public int available() throws IOException {
        throw new IOException("disk error");
      }
    };
    var dto = buildDto(filename, null, null, null);

    when(compressor.canCompress(eq(filename), any(), any())).thenReturn(true);
    when(compressor.compress(eq(filename), any(), any())).thenReturn(brokenStream);

    assertThrows(FileCompressionException.class, () -> service.compress(dto));
  }

  @Test
  void shouldDoNothingWhenNoCompressors() {
    var emptyService = new FileCompressionService(List.of(), true);
    var dto = buildDto(filename, null, null, null);
    var originalStream = dto.getFileInputStream();

    emptyService.compress(dto);

    assertThat(dto.getFileInputStream()).isSameAs(originalStream);
  }

  @Test
  void shouldSkipAllCompressorsWhenCompressionDisabled() {
    var disabledService = new FileCompressionService(List.of(compressor), false);
    var dto = buildDto(filename, 800, 600, 75);
    var originalStream = dto.getFileInputStream();

    disabledService.compress(dto);

    assertThat(dto.getFileInputStream()).isSameAs(originalStream);
    verify(compressor, never()).canCompress(any(), any(), any());
  }

  private UploadDocumentDto buildDto(String filename, Integer maxWidth, Integer maxHeight,
      Integer quality) {
    return UploadDocumentDto.builder()
        .filename(filename)
        .size((long) content.length)
        .fileInputStream(new BufferedInputStream(new ByteArrayInputStream(content)))
        .contentType("image/jpeg")
        .imageMaxWidth(maxWidth)
        .imageMaxHeight(maxHeight)
        .compressionQuality(quality)
        .build();
  }
}
