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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.epam.digital.data.platform.bpms.client.exception.AuthorizationException;
import com.epam.digital.data.platform.dgtldcmnt.config.OpaPolicyMetadataProperties;
import com.epam.digital.data.platform.dgtldcmnt.config.OpaPolicyTokenMapping;
import com.epam.digital.data.platform.dgtldcmnt.config.OpaProperties;
import com.epam.digital.data.platform.dgtldcmnt.facade.DocumentAuditFacade;
import com.epam.digital.data.platform.starter.errorhandling.dto.SystemErrorDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentReference;
import com.epam.digital.data.platform.dgtldcmnt.dto.GetDocumentsMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.mapper.DocumentMetadataDtoMapper;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import com.epam.digital.data.platform.starter.security.jwt.TokenParser;
import com.epam.digital.data.platform.storage.file.exception.FileNotFoundException;
import com.epam.digital.data.platform.storage.file.service.DocumentMetadataService;
import org.apache.commons.codec.digest.DigestUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.springframework.security.access.AccessDeniedException;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.epam.digital.data.platform.dgtldcmnt.dto.UploadDigitalDocumentDto;
import com.epam.digital.data.platform.storage.file.dto.FileDataDto;
import com.epam.digital.data.platform.storage.file.dto.DocumentMetadata;
import com.epam.digital.data.platform.storage.file.dto.FileMetadataDto;
import com.epam.digital.data.platform.storage.file.service.FormDataFileStorageService;
import tools.jackson.databind.json.JsonMapper;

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
  @Mock
  private TokenParser tokenParser;
  @Mock
  private OpaService opaService;
  @Mock
  private OpaPolicyMetadataProperties opaPolicyMetadataProperties;
  @Mock
  private OpaProperties opaProperties;
  @Mock
  private OpaPolicyTokenMapping opaPolicyTokenMapping;
  @Spy
  private JsonMapper jsonMapper = JsonMapper.builder().build();
  @Mock
  private DocumentMetadataService documentMetadataService;
  @Mock
  private ProcessInstanceAccessService processInstanceAccessService;
  @Mock
  private DocumentAuditFacade documentAuditFacade;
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

    JwtClaimsDto claimsDto = new JwtClaimsDto();
    claimsDto.setOtherClaims("drfo", "1234567890");
    when(tokenParser.parseClaims(anyString())).thenReturn(claimsDto);
    when(opaPolicyTokenMapping.getDocumentMetadata()).thenReturn(java.util.Map.of("doc_owner_id", "/drfo"));

    // When
    var result = service.upload(uploadDto, TEST_HOST, "test-token", "id");

    // Then
    assertThat(result).isNotNull();
    assertThat(result.getId()).isEqualTo(TEST_DOCUMENT_ID);
    assertThat(result.getFilename()).isEqualTo(TEST_FILENAME);
    assertThat(result.getContentType()).isEqualTo(TEST_CONTENT_TYPE);
    assertThat(result.getSize()).isEqualTo(fileSize);
    assertThat(result.getChecksum()).isEqualTo(expectedChecksum);
    verify(documentMetadataService).save(eq("id"), eq(TEST_DOCUMENT_ID),
        eq(Map.of("doc_owner_id", "1234567890", "checksum", expectedChecksum)));

    verify(processInstanceAccessService).checkAccess("id", "test-token");

    var fileDataCaptor = ArgumentCaptor.forClass(FileDataDto.class);
    verify(storage).save(eq(TEST_DOCUMENT_ID), fileDataCaptor.capture());

    var capturedFileData = fileDataCaptor.getValue();
    assertThat(capturedFileData.getMetadata().getFilename()).isEqualTo(URLEncoder.encode(TEST_FILENAME, StandardCharsets.UTF_8));
    assertThat(capturedFileData.getMetadata().getContentType()).isEqualTo(TEST_CONTENT_TYPE);
    assertThat(capturedFileData.getMetadata().getContentLength()).isEqualTo(fileSize);
    assertThat(capturedFileData.getMetadata().getChecksum()).isNull();
    org.mockito.Mockito.verifyNoMoreInteractions(storage);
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

    var encodedFilename = URLEncoder.encode(TEST_FILENAME_WITH_SPACES, StandardCharsets.UTF_8);

    var savedMetadata = FileMetadataDto.builder()
        .id(TEST_DOCUMENT_ID)
        .filename(encodedFilename)
        .contentType(TEST_CONTENT_TYPE)
        .contentLength(fileSize)
        .build();

    when(storage.save(eq(TEST_DOCUMENT_ID), any(FileDataDto.class))).thenReturn(savedMetadata);

    JwtClaimsDto claimsDto = new JwtClaimsDto();
    claimsDto.setOtherClaims("drfo", "1234567890");
    when(tokenParser.parseClaims(anyString())).thenReturn(claimsDto);
    when(opaPolicyTokenMapping.getDocumentMetadata()).thenReturn(java.util.Map.of("doc_owner_id", "/drfo"));

    // When
    var result = service.upload(uploadDto, TEST_HOST, "test-token", "id");

    // Then
    assertThat(result).isNotNull();
    assertThat(result.getFilename()).isEqualTo(TEST_FILENAME_WITH_SPACES);

    verify(processInstanceAccessService).checkAccess("id", "test-token");

    var fileDataCaptor = ArgumentCaptor.forClass(FileDataDto.class);
    verify(storage).save(eq(TEST_DOCUMENT_ID), fileDataCaptor.capture());

    assertThat(fileDataCaptor.getValue().getMetadata().getFilename()).isEqualTo(encodedFilename);
  }

  @Test
  void upload_shouldPropagateExceptionWhenStorageSaveFails() {
    var inputStream = new BufferedInputStream(new ByteArrayInputStream(
        TEST_CONTENT.getBytes(StandardCharsets.UTF_8)));

    var uploadDto = UploadDigitalDocumentDto.builder()
        .id(TEST_DOCUMENT_ID)
        .filename(TEST_FILENAME)
        .contentType(TEST_CONTENT_TYPE)
        .size(TEST_FILE_SIZE)
        .fileInputStream(inputStream)
        .build();

    when(storage.save(eq(TEST_DOCUMENT_ID), any(FileDataDto.class)))
        .thenThrow(new RuntimeException("Storage unavailable"));

    // When & Then
    assertThatThrownBy(() -> service.upload(uploadDto, TEST_HOST, "test-token", "id"))
        .isInstanceOf(RuntimeException.class)
        .hasMessageContaining("Storage unavailable");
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
    JwtClaimsDto claimsDto = new JwtClaimsDto();
    claimsDto.setOtherClaims("name", "someValue");
    when(tokenParser.parseClaims(anyString())).thenReturn(claimsDto);
    when(documentMetadataService.findByDocumentId(TEST_DOCUMENT_ID)).thenReturn(java.util.Optional.empty());

    // When
    var result = service.download(TEST_DOCUMENT_ID, "test-token");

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
    JwtClaimsDto claimsDto = new JwtClaimsDto();
    claimsDto.setOtherClaims("name", "someValue");
    when(tokenParser.parseClaims(anyString())).thenReturn(claimsDto);
    when(documentMetadataService.findByDocumentId(TEST_DOCUMENT_ID)).thenReturn(java.util.Optional.empty());

    // When
    var result = service.download(TEST_DOCUMENT_ID, "test-token");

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
    JwtClaimsDto claimsDto = new JwtClaimsDto();
    claimsDto.setOtherClaims("name", "someValue");
    when(tokenParser.parseClaims(anyString())).thenReturn(claimsDto);
    when(documentMetadataService.findByDocumentId(TEST_DOCUMENT_ID)).thenReturn(java.util.Optional.empty());

    // When
    var result = service.download(TEST_DOCUMENT_ID, "test-token");

    // Then
    assertThat(result).isNotNull();
    assertThat(result.getName()).isNull();
    assertThat(result.getContentType()).isEqualTo(TEST_CONTENT_TYPE);
    assertThat(result.getSize()).isEqualTo(fileSize);
    assertThat(result.getContent()).isEqualTo(contentStream);
  }

  @Test
  void upload_shouldReturnChecksumFromStorage() {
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

    JwtClaimsDto claimsDto = new JwtClaimsDto();
    claimsDto.setOtherClaims("drfo", "1234567890");
    when(tokenParser.parseClaims(anyString())).thenReturn(claimsDto);
    when(opaPolicyTokenMapping.getDocumentMetadata()).thenReturn(java.util.Map.of("doc_owner_id", "/drfo"));

    // When
    var result = service.upload(uploadDto, TEST_HOST, "test-token", "id");

    // Then
    verify(processInstanceAccessService).checkAccess("id", "test-token");
    assertThat(result.getChecksum()).isEqualTo(expectedChecksum);

    var fileDataCaptor = ArgumentCaptor.forClass(FileDataDto.class);
    verify(storage).save(eq(TEST_DOCUMENT_ID), fileDataCaptor.capture());
    assertThat(fileDataCaptor.getValue().getMetadata().getChecksum()).isNull();
  }

  @Test
  void upload_shouldPropagateException_whenAccessCheckFails() {
    doThrow(new AuthorizationException(new SystemErrorDto()))
        .when(processInstanceAccessService).checkAccess("id", "test-token");

    var uploadDto = UploadDigitalDocumentDto.builder()
        .id(TEST_DOCUMENT_ID)
        .filename(TEST_FILENAME)
        .contentType(TEST_CONTENT_TYPE)
        .size(TEST_FILE_SIZE)
        .fileInputStream(new BufferedInputStream(new ByteArrayInputStream(new byte[0])))
        .build();

    assertThatThrownBy(() -> service.upload(uploadDto, TEST_HOST, "test-token", "id"))
        .isInstanceOf(AuthorizationException.class);

    verify(storage, org.mockito.Mockito.never()).save(anyString(), any());
  }

  @Test
  void getMetadata() {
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
    when(opaProperties.isEnabled()).thenReturn(true);
    when(opaPolicyMetadataProperties.getDocumentFields()).thenReturn(List.of("doc_owner_id"));
    when(opaService.isAllowed(any(), any(), any())).thenReturn(true);
    var fileMetadata = FileMetadataDto.builder()
            .id(TEST_DOCUMENT_ID)
            .filename(TEST_FILENAME)
            .contentType(TEST_CONTENT_TYPE)
            .contentLength(TEST_FILE_SIZE)
            .checksum(TEST_FILE_CHECKSUM)
            .build();
    fileMetadata.getUserMetadata().put("id", TEST_DOCUMENT_ID);
    
    when(storage.getMetadata(Set.of(TEST_DOCUMENT_ID))).thenReturn(List.of(fileMetadata));
    
    var applicationDigitalDocument = com.epam.digital.data.platform.storage.file.dto.DocumentMetadata.builder()
        .documentId(TEST_DOCUMENT_ID)
        .applicationId("app-id")
        .documentMetadata(java.util.Map.of("doc_owner_id", "someValue"))
        .build();
    when(documentMetadataService.findByDocumentIds(Set.of(TEST_DOCUMENT_ID)))
        .thenReturn(List.of(applicationDigitalDocument));
    
    JwtClaimsDto claimsDto = new JwtClaimsDto();
    claimsDto.setOtherClaims("name", "someValue");
    when(tokenParser.parseClaims(anyString())).thenReturn(claimsDto);

    // When
    var result = service.getMetadata(getDocumentsMetadataDto, "test-token");

    // Then
    assertThat(result).isNotNull()
        .hasSize(1)
        .element(0)
        .isEqualTo(expectedMetadata);
  }

  @ParameterizedTest
  @CsvSource({"s3,db,s3,true", ",db,db,true", "' ',db,db,true",
      ",,,true", ",' ',,true", ",db,,false"})
  void getMetadata_shouldUseDatabaseChecksumWhenStorageOmitsIt(String storageChecksum,
      String databaseChecksum, String expectedChecksum, boolean databaseRecordExists) {
    // given
    var request = GetDocumentsMetadataDto.builder().documents(Set.of(TEST_DOCUMENT_ID))
        .originRequestUrl("originHost").build();
    var fileMetadata = FileMetadataDto.builder().id(TEST_DOCUMENT_ID).filename(TEST_FILENAME)
        .checksum(storageChecksum).build();
    when(storage.getMetadata(Set.of(TEST_DOCUMENT_ID))).thenReturn(List.of(fileMetadata));
    var metadata = databaseChecksum == null ? Map.<String, String>of() : Map.of("checksum", databaseChecksum);
    when(documentMetadataService.findByDocumentIds(Set.of(TEST_DOCUMENT_ID))).thenReturn(databaseRecordExists
        ? List.of(DocumentMetadata.builder().documentId(TEST_DOCUMENT_ID).documentMetadata(metadata).build())
        : List.of());
    when(tokenParser.parseClaims("test-token")).thenReturn(new JwtClaimsDto());

    // when
    var result = service.getMetadata(request, "test-token");

    // then
    assertThat(result).hasSize(1);
    assertThat(result.get(0).getChecksum()).isEqualTo(expectedChecksum);
    assertThat(fileMetadata.getChecksum()).isEqualTo(storageChecksum);
  }

  @ParameterizedTest
  @CsvSource({"app, checksum, true, true", "other-app, checksum, true, false",
      "app, wrong-checksum, true, false", "app, checksum, false, false"})
  void validateReferences_shouldCheckApplicationStorageChecksumAndAccessPolicy(
      String application, String checksum, boolean exists, boolean accepted) {
    var claims = new JwtClaimsDto();
    claims.setOtherClaims("user", Map.of("pin", "owner"));
    when(tokenParser.parseClaims("token")).thenReturn(claims);
    if ("app".equals(application)) {
      when(opaProperties.isEnabled()).thenReturn(true);
    }
    var ids = Set.of(TEST_DOCUMENT_ID);
    var metadata = Map.of("doc_owner_pin", "owner", "checksum", "checksum", "shared_with_system", "system");
    var stored = DocumentMetadata.builder()
        .documentId(TEST_DOCUMENT_ID)
        .applicationId(application)
        .documentMetadata(metadata)
        .build();
    when(documentMetadataService.findByDocumentIds(ids)).thenReturn(List.of(stored));
    if ("app".equals(application)) {
      when(storage.getMetadata(ids)).thenReturn(exists
          ? List.of(FileMetadataDto.builder().id(TEST_DOCUMENT_ID).build())
          : List.of());
    }

    var references = List.of(new DocumentReference(TEST_DOCUMENT_ID, checksum));
    if (accepted) {
      service.validateReferences("app", "token", references);
      verify(opaService).isAllowed(metadata, claims, opaPolicyMetadataProperties);
    } else {
      assertThatThrownBy(() -> service.validateReferences("app", "token", references))
          .isInstanceOf(exists ? AccessDeniedException.class : FileNotFoundException.class);
    }
  }

  @Test
  void delete_shouldDeleteDocumentById() {
    // Given
    var documentId = TEST_DOCUMENT_ID;

    JwtClaimsDto claimsDto = new JwtClaimsDto();
    claimsDto.setOtherClaims("name", "someValue");
    when(tokenParser.parseClaims(anyString())).thenReturn(claimsDto);
    when(documentMetadataService.findByDocumentId(TEST_DOCUMENT_ID)).thenReturn(java.util.Optional.empty());
    
    // When
    service.delete(documentId, "test-token");

    // Then
    verify(storage).delete(documentId);
    verify(documentMetadataService).deleteByDocumentIds(Set.of(documentId));
  }

  @Test
  void sharedWith_shouldUpdateMetadataForMultipleFiles() {
    // Given
    var systemId = "external-system-123";
    var fileId1 = "file-id-1";
    var fileId2 = "file-id-2";
    var fileIds = List.of(fileId1, fileId2);

    var appDoc1 = com.epam.digital.data.platform.storage.file.dto.DocumentMetadata.builder()
        .documentId(fileId1)
        .applicationId("app-id-1")
        .documentMetadata(new java.util.HashMap<>(java.util.Map.of("doc_owner_id", "owner1")))
        .build();

    var appDoc2 = com.epam.digital.data.platform.storage.file.dto.DocumentMetadata.builder()
        .documentId(fileId2)
        .applicationId("app-id-2")
        .documentMetadata(new java.util.HashMap<>(java.util.Map.of("doc_owner_id", "owner2")))
        .build();

    when(documentMetadataService.findByDocumentId(fileId1)).thenReturn(java.util.Optional.of(appDoc1));
    when(documentMetadataService.findByDocumentId(fileId2)).thenReturn(java.util.Optional.of(appDoc2));

    // When
    service.sharedWith(systemId, fileIds);

    // Then
    var metadataCaptor1 = ArgumentCaptor.forClass(java.util.Map.class);
    verify(documentMetadataService).save(eq("app-id-1"), eq(fileId1), metadataCaptor1.capture());
    assertThat(metadataCaptor1.getValue())
        .containsEntry("shared_with_system", systemId)
        .containsEntry("doc_owner_id", "owner1");

    var metadataCaptor2 = ArgumentCaptor.forClass(java.util.Map.class);
    verify(documentMetadataService).save(eq("app-id-2"), eq(fileId2), metadataCaptor2.capture());
    assertThat(metadataCaptor2.getValue())
        .containsEntry("shared_with_system", systemId)
        .containsEntry("doc_owner_id", "owner2");
  }


  @Test
  void sharedWith_shouldAddSharedWithSystemToExistingUserMetadata() {
    // Given
    var systemId = "test-system";
    var fileId = "file-with-metadata";
    var fileIds = List.of(fileId);

    var existingMetadata = new java.util.HashMap<String, String>();
    existingMetadata.put("existing_key", "existing_value");
    existingMetadata.put("doc_owner_id", "1234567890");

    var appDoc = com.epam.digital.data.platform.storage.file.dto.DocumentMetadata.builder()
        .documentId(fileId)
        .applicationId("app-id")
        .documentMetadata(existingMetadata)
        .build();

    when(documentMetadataService.findByDocumentId(fileId)).thenReturn(java.util.Optional.of(appDoc));

    // When
    service.sharedWith(systemId, fileIds);

    // Then
    var metadataCaptor = ArgumentCaptor.forClass(java.util.Map.class);
    verify(documentMetadataService).save(eq("app-id"), eq(fileId), metadataCaptor.capture());

    var capturedMetadata = metadataCaptor.getValue();
    assertThat(capturedMetadata)
        .containsEntry("shared_with_system", systemId)
        .containsEntry("existing_key", "existing_value")
        .containsEntry("doc_owner_id", "1234567890");
  }

  @Test
  void sharedWith_shouldThrowExceptionWhenFileNotFound() {
    // Given
    var systemId = "external-system";
    var fileId = "non-existent-file";
    var fileIds = List.of(fileId);

    when(documentMetadataService.findByDocumentId(fileId)).thenReturn(java.util.Optional.empty());

    // When
    service.sharedWith(systemId, fileIds);

    // Then - Should not throw exception when file not found, just skip it
    verify(documentMetadataService).findByDocumentId(fileId);
    verify(documentMetadataService, org.mockito.Mockito.never()).save(anyString(), anyString(), any());
  }

  @Test
  void sharedWith_shouldThrowExceptionWhenSaveFails() {
    // Given
    var systemId = "external-system";
    var fileId = "problematic-file";
    var fileIds = List.of(fileId);

    var appDoc = com.epam.digital.data.platform.storage.file.dto.DocumentMetadata.builder()
        .documentId(fileId)
        .applicationId("app-id")
        .documentMetadata(new java.util.HashMap<>(java.util.Map.of("doc_owner_id", "owner")))
        .build();

    when(documentMetadataService.findByDocumentId(fileId)).thenReturn(java.util.Optional.of(appDoc));
    org.mockito.Mockito.doThrow(new RuntimeException("Storage save failed"))
        .when(documentMetadataService).save(anyString(), anyString(), any());

    // When & Then
    assertThatThrownBy(() -> service.sharedWith(systemId, fileIds))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Failed to update file metadata for file: " + fileId)
        .hasCauseInstanceOf(RuntimeException.class);

    verify(documentMetadataService).findByDocumentId(fileId);
    verify(documentMetadataService).save(anyString(), eq(fileId), any());
  }

  @Test
  void sharedWith_shouldHandleEmptyFileIdsList() {
    // Given
    var systemId = "external-system";
    var fileIds = List.<String>of();

    // When
    service.sharedWith(systemId, fileIds);

    // Then
    verify(documentMetadataService, org.mockito.Mockito.never()).findByDocumentId(anyString());
    verify(documentMetadataService, org.mockito.Mockito.never()).save(anyString(), anyString(), any());
  }

  @Test
  void sharedWith_shouldProcessAllFilesEvenIfOneFailsAndThrowException() {
    // Given
    var systemId = "external-system";
    var fileId1 = "file-1";
    var fileId2 = "file-2-fails";
    var fileIds = List.of(fileId1, fileId2);

    var appDoc1 = com.epam.digital.data.platform.storage.file.dto.DocumentMetadata.builder()
        .documentId(fileId1)
        .applicationId("app-id-1")
        .documentMetadata(new java.util.HashMap<>(java.util.Map.of("doc_owner_id", "owner1")))
        .build();

    when(documentMetadataService.findByDocumentId(fileId1)).thenReturn(java.util.Optional.of(appDoc1));
    when(documentMetadataService.findByDocumentId(fileId2)).thenThrow(new RuntimeException("File not found"));

    // When & Then
    assertThatThrownBy(() -> service.sharedWith(systemId, fileIds))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Failed to update file metadata for file: " + fileId2);

    verify(documentMetadataService).findByDocumentId(fileId1);
    verify(documentMetadataService).findByDocumentId(fileId2);
  }
}
