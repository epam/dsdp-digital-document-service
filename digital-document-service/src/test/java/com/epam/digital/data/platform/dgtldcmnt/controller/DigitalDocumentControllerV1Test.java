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

package com.epam.digital.data.platform.dgtldcmnt.controller;

import static org.assertj.core.api.Assertions.assertThat;
import org.assertj.core.error.ShouldStartWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.dgtldcmnt.config.DigitalDocumentsConfigurationProperties;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentMetadataSearchRequestV1Dto;
import com.epam.digital.data.platform.dgtldcmnt.dto.DownloadDigitalDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.GetDocumentsMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.service.DigitalDocumentStorageService;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class DigitalDocumentControllerV1Test {

  @Mock
  private DigitalDocumentStorageService documentStorageService;

  @Mock
  private DigitalDocumentsConfigurationProperties digitalDocumentsProperties;

  @Mock
  private DigitalDocumentsConfigurationProperties.ContentConfigurationProperties contentProperties;

  @Captor
  private ArgumentCaptor<com.epam.digital.data.platform.dgtldcmnt.dto.UploadDigitalDocumentDto> uploadDtoCaptor;

  private DigitalDocumentControllerV1 controller;

  private final String filename = "test-document.pdf";
  private final String contentType = "application/pdf";
  private final String host = "mygov-biz-portal";
  private final byte[] fileContent = new byte[]{1, 2, 3};
  private final String documentId = "test-document-id";
  private final String checksum = "test-checksum-123";

  @BeforeEach
  void setUp() {
    controller = new DigitalDocumentControllerV1(documentStorageService, digitalDocumentsProperties);
  }

  @Test
  void shouldUploadDocumentWithProvidedFilename() throws IOException {
    // Given
    var file = new MockMultipartFile("file", "original.pdf", contentType, fileContent);
    var expectedResponse = DownloadDigitalDocumentDto.builder()
        .id(documentId)
        .filename(filename)
        .contentType(contentType)
        .checksum(checksum)
        .size(fileContent.length)
        .build();
    when(documentStorageService.upload(any(), anyString())).thenReturn(expectedResponse);

    // When
    var result = controller.upload(file, filename, host);

    // Then
    assertThat(result).isNotNull();
    assertThat(result.getId()).isEqualTo(documentId);
    assertThat(result.getFilename()).isEqualTo(filename);
    assertThat(result.getContentType()).isEqualTo(contentType);
    assertThat(result.getChecksum()).isEqualTo(checksum);
    assertThat(result.getSize()).isEqualTo(fileContent.length);

    verify(documentStorageService).upload(uploadDtoCaptor.capture(), eq(host));
    var capturedDto = uploadDtoCaptor.getValue();
    assertThat(capturedDto.getFilename()).isEqualTo(filename);
    assertThat(capturedDto.getContentType()).isEqualTo(contentType);
    assertThat(capturedDto.getSize()).isEqualTo(fileContent.length);
    assertThat(capturedDto.getId()).isNotNull();
  }

  @Test
  void shouldUploadDocumentWithOriginalFilenameWhenFilenameNotProvided() throws IOException {
    // Given
    var originalFilename = "original-file.pdf";
    var file = new MockMultipartFile("file", originalFilename, contentType, fileContent);
    var expectedResponse = DownloadDigitalDocumentDto.builder()
        .id(documentId)
        .filename(originalFilename)
        .contentType(contentType)
        .checksum(checksum)
        .size(fileContent.length)
        .build();
    when(documentStorageService.upload(any(), any())).thenReturn(expectedResponse);

    // When
    var result = controller.upload(file, null, host);

    // Then
    assertThat(result).isNotNull();
    assertThat(result.getFilename()).isEqualTo(originalFilename);

    verify(documentStorageService).upload(uploadDtoCaptor.capture(), eq(host));
    var capturedDto = uploadDtoCaptor.getValue();
    assertThat(capturedDto.getFilename()).isEqualTo(originalFilename);
  }

  @Test
  void shouldDownloadDocument() {
    // Given
    when(digitalDocumentsProperties.getContent()).thenReturn(contentProperties);
    when(contentProperties.getDispositionType()).thenReturn("inline");

    var documentDto = DocumentDto.builder()
        .name(filename)
        .contentType(contentType)
        .size(fileContent.length)
        .content(new ByteArrayInputStream(fileContent))
        .build();
    when(documentStorageService.download(documentId)).thenReturn(documentDto);

    // When
    var response = controller.download(documentId);

    // Then
    assertThat(response).isNotNull();
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isInstanceOf(InputStreamResource.class);
    assertThat(response.getHeaders().getContentType()).hasToString(contentType);
    assertThat(response.getHeaders().getContentLength()).isEqualTo(fileContent.length);
    assertThat(response.getHeaders().getContentDisposition().getFilename()).isEqualTo(filename);

    verify(documentStorageService).download(documentId);
  }

  @Test
  void shouldSetCorrectContentDispositionType() {
    // Given
    var dispositionType = "attachment";
    when(digitalDocumentsProperties.getContent()).thenReturn(contentProperties);
    when(contentProperties.getDispositionType()).thenReturn(dispositionType);

    var documentDto = DocumentDto.builder()
        .name(filename)
        .contentType(contentType)
        .size(fileContent.length)
        .content(new ByteArrayInputStream(fileContent))
        .build();
    when(documentStorageService.download(documentId)).thenReturn(documentDto);

    // When
    var response = controller.download(documentId);

    // Then
    assertThat(response.getHeaders().getContentDisposition().getType()).isEqualTo(dispositionType);
  }

  @Test
  void shouldHandlePdfFileType() throws IOException {
    // Given - PDF file
    var pdfFilename = "document.pdf";
    var pdfContentType = "application/pdf";
    var pdfFile = new MockMultipartFile("file", pdfFilename, pdfContentType, fileContent);
    var pdfResponse = DownloadDigitalDocumentDto.builder()
        .id(documentId)
        .filename(pdfFilename)
        .contentType(pdfContentType)
        .checksum(checksum)
        .size(fileContent.length)
        .build();
    when(documentStorageService.upload(any(), any())).thenReturn(pdfResponse);

    // When
    var result = controller.upload(pdfFile, pdfFilename, host);

    // Then
    assertThat(result.getContentType()).isEqualTo(pdfContentType);
    assertThat(result.getFilename()).isEqualTo(pdfFilename);
  }

  @Test
  void shouldPreserveFileSizeInUpload() throws IOException {
    // Given
    var largeContent = new byte[1024];
    var file = new MockMultipartFile("file", filename, contentType, largeContent);
    var expectedResponse = DownloadDigitalDocumentDto.builder()
        .id(documentId)
        .filename(filename)
        .contentType(contentType)
        .checksum(checksum)
        .size(largeContent.length)
        .build();
    when(documentStorageService.upload(any(), eq(host))).thenReturn(expectedResponse);

    // When
    var result = controller.upload(file, filename, host);

    // Then
    assertThat(result.getSize()).isEqualTo(largeContent.length);

    verify(documentStorageService).upload(uploadDtoCaptor.capture(), eq(host));
    assertThat(uploadDtoCaptor.getValue().getSize()).isEqualTo(largeContent.length);
  }

  @Test
  void shouldCreateBufferedInputStreamForUpload() throws IOException {
    // Given
    var file = new MockMultipartFile("file", filename, contentType, fileContent);
    var expectedResponse = DownloadDigitalDocumentDto.builder()
        .id(documentId)
        .filename(filename)
        .contentType(contentType)
        .checksum(checksum)
        .size(fileContent.length)
        .build();
    when(documentStorageService.upload(any(), any())).thenReturn(expectedResponse);

    // When
    controller.upload(file, filename, host);

    // Then
    verify(documentStorageService).upload(uploadDtoCaptor.capture(), eq(host));
    var capturedDto = uploadDtoCaptor.getValue();
    assertThat(capturedDto.getFileInputStream()).isNotNull();
  }

  @Test
  void shouldReturnInputStreamResourceInDownloadResponse() {
    // Given
    when(digitalDocumentsProperties.getContent()).thenReturn(contentProperties);
    when(contentProperties.getDispositionType()).thenReturn("inline");

    var documentDto = DocumentDto.builder()
        .name(filename)
        .contentType(contentType)
        .size(fileContent.length)
        .content(new ByteArrayInputStream(fileContent))
        .build();
    when(documentStorageService.download(documentId)).thenReturn(documentDto);

    // When
    var response = controller.download(documentId);

    // Then
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody()).isInstanceOf(InputStreamResource.class);
  }

  @Test
  void shouldReturnMetadata() {
    // Given
    var expectedMetadata = DocumentMetadataDto.builder()
        .id(documentId)
        .url("someUrl")
        .build();
    var getDocumentsMetadataDto = GetDocumentsMetadataDto.builder()
        .documents(Set.of(documentId))
        .originRequestUrl("someHost")
        .build();

    when(documentStorageService.getMetadata(getDocumentsMetadataDto)).thenReturn(List.of(expectedMetadata));

    // When
    var response = controller.searchMetadata("someHost",
        new DocumentMetadataSearchRequestV1Dto(Set.of(documentId)));

    // Then
    assertThat(response).isNotNull()
        .hasSize(1)
        .element(0)
        .isSameAs(expectedMetadata);
  }

  @Test
  void shouldDeleteDocumentWithCorrectId() {
    // Given
    var expectedDocumentId = documentId;

    // When
    controller.delete(expectedDocumentId);

    // Then
    verify(documentStorageService).delete(expectedDocumentId);
  }
}
