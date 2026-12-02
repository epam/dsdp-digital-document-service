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
import com.epam.digital.data.platform.dgtldcmnt.dto.SharedWithRequestDto;
import com.epam.digital.data.platform.dgtldcmnt.service.DigitalDocumentStorageService;
import com.epam.digital.data.platform.dgtldcmnt.service.FileCompressionService;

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

  @Mock
  private FileCompressionService fileCompressionService;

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
    controller = new DigitalDocumentControllerV1(documentStorageService, digitalDocumentsProperties,
        fileCompressionService);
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
    when(documentStorageService.upload(any(), anyString(), anyString(), anyString())).thenReturn(expectedResponse);

    // When
    var result = controller.upload(file, filename, null, null, null, host, "test-token", "id");

    // Then
    assertThat(result).isNotNull();
    assertThat(result.getId()).isEqualTo(documentId);
    assertThat(result.getFilename()).isEqualTo(filename);
    assertThat(result.getContentType()).isEqualTo(contentType);
    assertThat(result.getChecksum()).isEqualTo(checksum);
    assertThat(result.getSize()).isEqualTo(fileContent.length);

    verify(documentStorageService).upload(uploadDtoCaptor.capture(), eq(host), eq("test-token"), eq("id"));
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
    when(documentStorageService.upload(any(), any(), anyString(), anyString())).thenReturn(expectedResponse);

    // When
    var result = controller.upload(file, null, null, null, null, host, "test-token", "id");

    // Then
    assertThat(result).isNotNull();
    assertThat(result.getFilename()).isEqualTo(originalFilename);

    verify(documentStorageService).upload(uploadDtoCaptor.capture(), eq(host), eq("test-token"), eq("id"));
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
    when(documentStorageService.download(documentId, "test-token")).thenReturn(documentDto);

    // When
    var response = controller.download(documentId, "test-token", null);

    // Then
    assertThat(response).isNotNull();
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isInstanceOf(InputStreamResource.class);
    assertThat(response.getHeaders().getContentType()).hasToString(contentType);
    assertThat(response.getHeaders().getContentLength()).isEqualTo(fileContent.length);
    assertThat(response.getHeaders().getContentDisposition().getFilename()).isEqualTo(filename);

    verify(documentStorageService).download(documentId, "test-token");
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
    when(documentStorageService.download(documentId, "test-token")).thenReturn(documentDto);

    // When
    var response = controller.download(documentId, "test-token", null);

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
    when(documentStorageService.upload(any(), any(), anyString(), anyString())).thenReturn(pdfResponse);

    // When
    var result = controller.upload(pdfFile, pdfFilename, null, null, null, host, "test-token", "id");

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
    when(documentStorageService.upload(any(), eq(host), eq("test-token"), eq("id"))).thenReturn(expectedResponse);

    // When
    var result = controller.upload(file, filename, null, null, null, host, "test-token", "id");

    // Then
    assertThat(result.getSize()).isEqualTo(largeContent.length);

    verify(documentStorageService).upload(uploadDtoCaptor.capture(), eq(host), eq("test-token"), eq("id"));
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
    when(documentStorageService.upload(any(), any(), anyString(), anyString())).thenReturn(expectedResponse);

    // When
    controller.upload(file, filename, null, null, null, host, "test-token", "id");

    // Then
    verify(documentStorageService).upload(uploadDtoCaptor.capture(), eq(host), eq("test-token"), eq("id"));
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
    when(documentStorageService.download(documentId, "test-token")).thenReturn(documentDto);

    // When
    var response = controller.download(documentId, "test-token", null);

    // Then
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody()).isInstanceOf(InputStreamResource.class);
  }

  @Test
  void shouldUseDispositionParamWhenPresent() {
    // Given
    var documentDto = DocumentDto.builder()
        .name(filename)
        .contentType(contentType)
        .size(fileContent.length)
        .content(new ByteArrayInputStream(fileContent))
        .build();
    when(documentStorageService.download(documentId, "test-token")).thenReturn(documentDto);

    // When
    var response = controller.download(documentId, "test-token", "inline");

    // Then
    assertThat(response.getHeaders().getContentDisposition().getType()).isEqualTo("inline");
  }

  @Test
  void shouldUseDispositionParamOverridesConfig() {
    // Given — no config stubs: config must NOT be consulted when param is present
    var documentDto = DocumentDto.builder()
        .name(filename)
        .contentType(contentType)
        .size(fileContent.length)
        .content(new ByteArrayInputStream(fileContent))
        .build();
    when(documentStorageService.download(documentId, "test-token")).thenReturn(documentDto);

    // When — explicit inline param overrides the config "attachment"
    var response = controller.download(documentId, "test-token", "inline");

    // Then — config is never consulted
    assertThat(response.getHeaders().getContentDisposition().getType()).isEqualTo("inline");
    assertThat(response.getHeaders().getContentDisposition().getFilename()).isEqualTo(filename);
  }

  @Test
  void shouldFallbackToConfigWhenDispositionParamAbsent() {
    // Given
    var configType = "attachment";
    when(digitalDocumentsProperties.getContent()).thenReturn(contentProperties);
    when(contentProperties.getDispositionType()).thenReturn(configType);

    var documentDto = DocumentDto.builder()
        .name(filename)
        .contentType(contentType)
        .size(fileContent.length)
        .content(new ByteArrayInputStream(fileContent))
        .build();
    when(documentStorageService.download(documentId, "test-token")).thenReturn(documentDto);

    // When — no disposition param
    var response = controller.download(documentId, "test-token", null);

    // Then — config value used
    assertThat(response.getHeaders().getContentDisposition().getType()).isEqualTo(configType);
    assertThat(response.getHeaders().getContentDisposition().getFilename()).isEqualTo(filename);
  }

  @Test
  void shouldDownloadWithApplicationIdValidation() {
    // Given
    var applicationId = "app-123";
    var documentDto = DocumentDto.builder()
        .name(filename)
        .contentType(contentType)
        .size(fileContent.length)
        .content(new ByteArrayInputStream(fileContent))
        .build();
    when(digitalDocumentsProperties.getContent()).thenReturn(contentProperties);
    when(contentProperties.getDispositionType()).thenReturn("inline");
    when(documentStorageService.downloadWithApplicationIdValidation(documentId, "test-token", applicationId))
        .thenReturn(documentDto);

    // When
    var response = controller.download(documentId, "test-token", applicationId, null);

    // Then
    assertThat(response).isNotNull();
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isInstanceOf(InputStreamResource.class);
    assertThat(response.getHeaders().getContentType()).hasToString(contentType);
    assertThat(response.getHeaders().getContentLength()).isEqualTo(fileContent.length);
    assertThat(response.getHeaders().getContentDisposition().getFilename()).isEqualTo(filename);

    verify(documentStorageService).downloadWithApplicationIdValidation(documentId, "test-token", applicationId);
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

    when(documentStorageService.getMetadata(getDocumentsMetadataDto, "test-token")).thenReturn(List.of(expectedMetadata));

    // When
    var response = controller.searchMetadata("someHost", "test-token",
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
    controller.delete(expectedDocumentId, "test-token");

    // Then
    verify(documentStorageService).delete(expectedDocumentId, "test-token");
  }

  @Test
  void shouldShareDocumentsWithExternalSystem() {
    // Given
    var systemId = "external-system-123";
    var fileIds = List.of("file-id-1", "file-id-2", "file-id-3");
    var requestDto = SharedWithRequestDto.builder()
        .systemId(systemId)
        .fileIds(fileIds)
        .build();

    // When
    controller.sharedWith(requestDto);

    // Then
    verify(documentStorageService).sharedWith(systemId, fileIds);
  }

  @Test
  void shouldShareSingleDocumentWithExternalSystem() {
    // Given
    var systemId = "external-system-456";
    var fileIds = List.of("single-file-id");
    var requestDto = SharedWithRequestDto.builder()
        .systemId(systemId)
        .fileIds(fileIds)
        .build();

    // When
    controller.sharedWith(requestDto);

    // Then
    verify(documentStorageService).sharedWith(systemId, fileIds);
  }

  @Test
  void shouldPassCorrectParametersToServiceWhenSharingDocuments() {
    // Given
    var systemId = "test-system";
    var fileId1 = "doc-1";
    var fileId2 = "doc-2";
    var fileIds = List.of(fileId1, fileId2);
    var requestDto = SharedWithRequestDto.builder()
        .systemId(systemId)
        .fileIds(fileIds)
        .build();

    // When
    controller.sharedWith(requestDto);

    // Then
    verify(documentStorageService).sharedWith(eq(systemId), eq(fileIds));
  }
}
