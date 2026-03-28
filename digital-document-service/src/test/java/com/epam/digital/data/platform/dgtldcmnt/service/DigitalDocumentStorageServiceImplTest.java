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

package com.epam.digital.data.platform.dgtldcmnt.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.GetDocumentsMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.mapper.DocumentMetadataDtoMapper;
import org.apache.commons.codec.digest.DigestUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.epam.digital.data.platform.dgtldcmnt.dto.UploadDigitalDocumentDto;
import com.epam.digital.data.platform.storage.file.dto.FileDataDto;
import com.epam.digital.data.platform.storage.file.dto.FileMetadataDto;
import com.epam.digital.data.platform.storage.file.service.FormDataFileStorageService;

@ExtendWith(MockitoExtension.class)
class DigitalDocumentStorageServiceImplTest {

  private static final String TEST_DOCUMENT_ID = "test-doc-id";
  private static final String TEST_FILENAME = "test-file.pdf";
  private static final String TEST_FILENAME_WITH_SPACES = "test file with spaces.pdf";
  private static final String TEST_FILENAME_WITH_SPECIAL_CHARS = "test file with spaces & special.pdf";
  private static final String TEST_CONTENT_TYPE = "application/pdf";
  private static final String TEST_CONTENT = "test content";
  private static final String TEST_CONTENT_FOR_CHECKSUM = "specific test content for checksum";
  private static final long TEST_FILE_SIZE = 100L;
  private static final String TEST_FILE_CHECKSUM = "some checksum";
  private final String TEST_HOST = "mygov-biz-portal";

  @Mock
  private FormDataFileStorageService storage;

  @Spy
  private DocumentMetadataDtoMapper mapper = Mappers.getMapper(DocumentMetadataDtoMapper.class);

  @InjectMocks
  private DigitalDocumentStorageServiceImpl service;

  @Test
  void upload_shouldUploadFileSuccessfully() {
    // Given
    var fileContent = TEST_CONTENT.getBytes(StandardCharsets.UTF_8);
    var fileSize = Long.valueOf(fileContent.length);

    var inputStream = new BufferedInputStream(new ByteArrayInputStream(fileContent));

    var uploadDto = UploadDigitalDocumentDto.builder()
        .id(TEST_DOCUMENT_ID)
        .filename(TEST_FILENAME)
        .contentType(TEST_CONTENT_TYPE)
        .size(fileSize)
        .fileInputStream(inputStream)
        .build();

    var expectedChecksum = DigestUtils.sha256Hex(fileContent);

    var savedMetadata = FileMetadataDto.builder()
        .id(TEST_DOCUMENT_ID)
        .filename(URLEncoder.encode(TEST_FILENAME, StandardCharsets.UTF_8))
        .contentType(TEST_CONTENT_TYPE)
        .contentLength(fileSize)
        .checksum(expectedChecksum)
        .build();

    when(storage.save(eq(TEST_DOCUMENT_ID), any(FileDataDto.class))).thenReturn(savedMetadata);

    // When
    var result = service.upload(uploadDto, TEST_HOST);

    // Then
    assertThat(result).isNotNull();
    assertThat(result.getId()).isEqualTo(TEST_DOCUMENT_ID);
    assertThat(result.getFilename()).isEqualTo(TEST_FILENAME);
    assertThat(result.getContentType()).isEqualTo(TEST_CONTENT_TYPE);
    assertThat(result.getSize()).isEqualTo(fileSize);
    assertThat(result.getChecksum()).isEqualTo(expectedChecksum);

    var fileDataCaptor = ArgumentCaptor.forClass(FileDataDto.class);
    verify(storage).save(eq(TEST_DOCUMENT_ID), fileDataCaptor.capture());

    var capturedFileData = fileDataCaptor.getValue();
    assertThat(capturedFileData.getMetadata().getFilename()).isEqualTo(URLEncoder.encode(TEST_FILENAME, StandardCharsets.UTF_8));
    assertThat(capturedFileData.getMetadata().getContentType()).isEqualTo(TEST_CONTENT_TYPE);
    assertThat(capturedFileData.getMetadata().getContentLength()).isEqualTo(fileSize);
    assertThat(capturedFileData.getMetadata().getChecksum()).isEqualTo(expectedChecksum);
  }

  @Test
  void upload_shouldUploadFileWithSpecialCharactersInFilename() {
    // Given
    var fileContent = TEST_CONTENT.getBytes(StandardCharsets.UTF_8);
    var fileSize = Long.valueOf(fileContent.length);

    var inputStream = new BufferedInputStream(new ByteArrayInputStream(fileContent));

    var uploadDto = UploadDigitalDocumentDto.builder()
        .id(TEST_DOCUMENT_ID)
        .filename(TEST_FILENAME_WITH_SPACES)
        .contentType(TEST_CONTENT_TYPE)
        .size(fileSize)
        .fileInputStream(inputStream)
        .build();

    var expectedChecksum = DigestUtils.sha256Hex(fileContent);
    var encodedFilename = URLEncoder.encode(TEST_FILENAME_WITH_SPACES, StandardCharsets.UTF_8);

    var savedMetadata = FileMetadataDto.builder()
        .id(TEST_DOCUMENT_ID)
        .filename(encodedFilename)
        .contentType(TEST_CONTENT_TYPE)
        .contentLength(fileSize)
        .checksum(expectedChecksum)
        .build();

    when(storage.save(eq(TEST_DOCUMENT_ID), any(FileDataDto.class))).thenReturn(savedMetadata);

    // When
    var result = service.upload(uploadDto, TEST_HOST);

    // Then
    assertThat(result).isNotNull();
    assertThat(result.getFilename()).isEqualTo(TEST_FILENAME_WITH_SPACES);

    var fileDataCaptor = ArgumentCaptor.forClass(FileDataDto.class);
    verify(storage).save(eq(TEST_DOCUMENT_ID), fileDataCaptor.capture());

    assertThat(fileDataCaptor.getValue().getMetadata().getFilename()).isEqualTo(encodedFilename);
  }

  @Test
  void upload_shouldThrowExceptionWhenInputStreamCannotBeRead() throws IOException {
    // Given
    var inputStream = org.mockito.Mockito.mock(BufferedInputStream.class);
    when(inputStream.readAllBytes()).thenThrow(new IOException("Unable to read stream"));

    var uploadDto = UploadDigitalDocumentDto.builder()
        .id(TEST_DOCUMENT_ID)
        .filename(TEST_FILENAME)
        .contentType(TEST_CONTENT_TYPE)
        .size(TEST_FILE_SIZE)
        .fileInputStream(inputStream)
        .build();

    // When & Then
    assertThatThrownBy(() -> service.upload(uploadDto, TEST_HOST))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Can not build document digest")
        .hasCauseInstanceOf(IOException.class);
  }

  @Test
  void download_shouldDownloadFileSuccessfully() {
    // Given
    var fileContent = TEST_CONTENT.getBytes(StandardCharsets.UTF_8);
    var fileSize = Long.valueOf(fileContent.length);

    var contentStream = new ByteArrayInputStream(fileContent);

    var metadata = FileMetadataDto.builder()
        .id(TEST_DOCUMENT_ID)
        .filename(URLEncoder.encode(TEST_FILENAME, StandardCharsets.UTF_8))
        .contentType(TEST_CONTENT_TYPE)
        .contentLength(fileSize)
        .build();

    var fileData = FileDataDto.builder()
        .metadata(metadata)
        .content(contentStream)
        .build();

    when(storage.loadByKey(TEST_DOCUMENT_ID)).thenReturn(fileData);

    // When
    var result = service.download(TEST_DOCUMENT_ID);

    // Then
    assertThat(result).isNotNull();
    assertThat(result.getName()).isEqualTo(TEST_FILENAME);
    assertThat(result.getContentType()).isEqualTo(TEST_CONTENT_TYPE);
    assertThat(result.getSize()).isEqualTo(fileSize);
    assertThat(result.getContent()).isEqualTo(contentStream);

    verify(storage).loadByKey(TEST_DOCUMENT_ID);
  }

  @Test
  void download_shouldHandleFilenameWithSpecialCharacters() {
    // Given
    var encodedFilename = URLEncoder.encode(TEST_FILENAME_WITH_SPECIAL_CHARS, StandardCharsets.UTF_8);
    var fileContent = TEST_CONTENT.getBytes(StandardCharsets.UTF_8);
    var fileSize = Long.valueOf(fileContent.length);

    var contentStream = new ByteArrayInputStream(fileContent);

    var metadata = FileMetadataDto.builder()
        .id(TEST_DOCUMENT_ID)
        .filename(encodedFilename)
        .contentType(TEST_CONTENT_TYPE)
        .contentLength(fileSize)
        .build();

    var fileData = FileDataDto.builder()
        .metadata(metadata)
        .content(contentStream)
        .build();

    when(storage.loadByKey(TEST_DOCUMENT_ID)).thenReturn(fileData);

    // When
    var result = service.download(TEST_DOCUMENT_ID);

    // Then
    assertThat(result).isNotNull();
    assertThat(result.getName()).isEqualTo(TEST_FILENAME_WITH_SPECIAL_CHARS);
    assertThat(result.getContentType()).isEqualTo(TEST_CONTENT_TYPE);
    assertThat(result.getSize()).isEqualTo(fileSize);
  }

  @Test
  void download_shouldReturnNullNameWhenFilenameIsNull() {
    // Given
    var fileContent = TEST_CONTENT.getBytes(StandardCharsets.UTF_8);
    var fileSize = Long.valueOf(fileContent.length);

    var contentStream = new ByteArrayInputStream(fileContent);

    var metadata = FileMetadataDto.builder()
        .id(TEST_DOCUMENT_ID)
        .filename(null)
        .contentType(TEST_CONTENT_TYPE)
        .contentLength(fileSize)
        .build();

    var fileData = FileDataDto.builder()
        .metadata(metadata)
        .content(contentStream)
        .build();

    when(storage.loadByKey(TEST_DOCUMENT_ID)).thenReturn(fileData);

    // When
    var result = service.download(TEST_DOCUMENT_ID);

    // Then
    assertThat(result).isNotNull();
    assertThat(result.getName()).isNull();
    assertThat(result.getContentType()).isEqualTo(TEST_CONTENT_TYPE);
    assertThat(result.getSize()).isEqualTo(fileSize);
    assertThat(result.getContent()).isEqualTo(contentStream);
  }

  @Test
  void upload_shouldCalculateCorrectChecksum() {
    // Given
    var fileContent = TEST_CONTENT_FOR_CHECKSUM.getBytes(StandardCharsets.UTF_8);
    var fileSize = Long.valueOf(fileContent.length);

    var inputStream = new BufferedInputStream(new ByteArrayInputStream(fileContent));

    var uploadDto = UploadDigitalDocumentDto.builder()
        .id(TEST_DOCUMENT_ID)
        .filename(TEST_FILENAME)
        .contentType(TEST_CONTENT_TYPE)
        .size(fileSize)
        .fileInputStream(inputStream)
        .build();

    var expectedChecksum = DigestUtils.sha256Hex(fileContent);

    var savedMetadata = FileMetadataDto.builder()
        .id(TEST_DOCUMENT_ID)
        .filename(URLEncoder.encode(TEST_FILENAME, StandardCharsets.UTF_8))
        .contentType(TEST_CONTENT_TYPE)
        .contentLength(fileSize)
        .checksum(expectedChecksum)
        .build();

    when(storage.save(eq(TEST_DOCUMENT_ID), any(FileDataDto.class))).thenReturn(savedMetadata);

    // When
    var result = service.upload(uploadDto, TEST_HOST);

    // Then
    assertThat(result.getChecksum()).isEqualTo(expectedChecksum);

    var fileDataCaptor = ArgumentCaptor.forClass(FileDataDto.class);
    verify(storage).save(eq(TEST_DOCUMENT_ID), fileDataCaptor.capture());

    assertThat(fileDataCaptor.getValue().getMetadata().getChecksum()).isEqualTo(expectedChecksum);
  }

  @Test
  void getMetadata() {
    // Given
    var getDocumentsMetadataDto = GetDocumentsMetadataDto.builder()
        .documents(Set.of(TEST_DOCUMENT_ID))
        .originRequestUrl("originHost")
        .build();

    var expectedMetadata = DocumentMetadataDto.builder()
        .id(TEST_DOCUMENT_ID)
        .name(TEST_FILENAME)
        .checksum(TEST_FILE_CHECKSUM)
        .type(TEST_CONTENT_TYPE)
        .url("https://originHost/documents/v1alpha/" + TEST_DOCUMENT_ID)
        .size(TEST_FILE_SIZE)
        .build();

    when(storage.getMetadata(Set.of(TEST_DOCUMENT_ID))).thenReturn(List.of(
        FileMetadataDto.builder()
            .id(TEST_DOCUMENT_ID)
            .filename(TEST_FILENAME)
            .contentType(TEST_CONTENT_TYPE)
            .contentLength(TEST_FILE_SIZE)
            .checksum(TEST_FILE_CHECKSUM)
            .build()
    ));

    // When
    var result = service.getMetadata(getDocumentsMetadataDto);

    // Then
    assertThat(result).isNotNull()
        .hasSize(1)
        .element(0)
        .isEqualTo(expectedMetadata);
  }

  @Test
  void delete_shouldDeleteDocumentById() {
    // Given
    var documentId = TEST_DOCUMENT_ID;

    // When
    service.delete(documentId);

    // Then
    verify(storage).delete(documentId);
  }
}
