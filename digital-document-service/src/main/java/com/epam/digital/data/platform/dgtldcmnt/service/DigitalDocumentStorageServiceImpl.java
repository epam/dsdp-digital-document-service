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

import com.epam.digital.data.platform.dgtldcmnt.config.OpaPolicyMetadataProperties;
import com.epam.digital.data.platform.dgtldcmnt.config.OpaPolicyTokenMapping;
import com.epam.digital.data.platform.dgtldcmnt.config.OpaProperties;
import com.epam.digital.data.platform.dgtldcmnt.facade.DocumentAuditFacade;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentReference;
import com.epam.digital.data.platform.dgtldcmnt.dto.DownloadDigitalDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.GetDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.InternalApiDocumentMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.UploadDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.GetDocumentsMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.UploadDigitalDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.mapper.DocumentMetadataDtoMapper;

import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import com.epam.digital.data.platform.starter.security.jwt.TokenParser;
import com.epam.digital.data.platform.storage.file.exception.FileNotFoundException;
import com.epam.digital.data.platform.storage.file.dto.DocumentMetadata;
import com.epam.digital.data.platform.storage.file.dto.FileDataDto;
import com.epam.digital.data.platform.storage.file.dto.FileMetadataDto;
import com.epam.digital.data.platform.storage.file.service.DocumentMetadataService;
import com.epam.digital.data.platform.storage.file.service.FormDataFileStorageService;
import tools.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implementation of {@link DigitalDocumentStorageService} for managing digital document storage.
 * Handles file upload and download operations with automatic checksum calculation,
 * filename encoding/decoding, and integration with underlying file storage service.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DigitalDocumentStorageServiceImpl implements DigitalDocumentStorageService {
  private static final String SHARED_WITH_SYSTEM_CODE = "shared_with_system";

  private final FormDataFileStorageService storage;
  private final DocumentMetadataDtoMapper mapper;
  private final TokenParser tokenParser;
  private final OpaService opaService;
  private final JsonMapper jsonMapper;
  private final OpaPolicyMetadataProperties opaPolicyMetadataProperties;
  private final OpaPolicyTokenMapping opaPolicyTokenMapping;
  private final DocumentMetadataService documentMetadataService;
  private final ProcessInstanceAccessService processInstanceAccessService;
  private final OpaProperties opaProperties;
  private final DocumentAuditFacade documentAuditFacade;

  /**
   * Uploads a digital document to storage with metadata and checksum calculation.
   * Streams the file directly to storage. The SHA-256 checksum is provided by
   * S3/Ceph or calculated by the storage client while streaming and
   * returned in the saved file metadata. The checksum is stored in database metadata
   * for subsequent searches without buffering the full file or copying the S3 object.
   *
   * @param documentDto the upload request containing file metadata and input stream
   * @return document metadata including checksum (populated by storage) and storage details
   */
  @Override
  public DownloadDigitalDocumentDto upload(UploadDigitalDocumentDto documentDto, String host, String token, String applicationId) {
    if (applicationId != null) {
      processInstanceAccessService.checkAccess(applicationId, token);
    }
    var id = documentDto.getId();
    log.debug("Uploading file {}, id {}", documentDto.getFilename(), id);
    JwtClaimsDto userClaims = null;
    try {
      userClaims = tokenParser.parseClaims(token);
      var fileMetadata = buildFileMetadata(id, documentDto);
      var fileDataDto = FileDataDto.builder()
          .content(documentDto.getFileInputStream())
          .metadata(fileMetadata)
          .build();
      var savedFileMetadata = storage.save(id, fileDataDto);
      Map<String, String> userMetadata = buildUserMetadata(userClaims.getOtherClaims(), savedFileMetadata);
      documentMetadataService.save(applicationId, id, userMetadata);

      log.debug("File {} uploaded. Id {}", documentDto.getFilename(), id);
      var result = DownloadDigitalDocumentDto.builder()
          .size(savedFileMetadata.getContentLength())
          .filename(documentDto.getFilename())
          .contentType(savedFileMetadata.getContentType())
          .checksum(savedFileMetadata.getChecksum())
          .url(host != null ? generateGetDocumentUrl(host, id) : null)
          .id(id)
          .build();
      documentAuditFacade.sendUploadAuditOnSuccess(id, documentDto.getFilename(), userClaims);
      return result;
    } catch (Exception e) {
      documentAuditFacade.sendUploadAuditOnFailure(id, documentDto.getFilename(), userClaims, e);
      throw e;
    }
  }

  /**
   * Downloads a document from storage by its identifier.
   * Retrieves file data and metadata, automatically decoding URL-encoded filename to UTF-8.
   *
   * @param id the unique document identifier
   * @return document DTO with decoded filename, content type, size and input stream
   */
  @Override
  public DocumentDto download(String id, String token) {
    log.debug("Getting document with id {}", id);
    return downloadInternal(id, token, null);
  }

  @Override
  public DocumentDto downloadWithApplicationIdValidation(String id, String token, String applicationId) {
    log.debug("Getting document with id {} for application {}", id, applicationId);
    return downloadInternal(id, token, applicationId);
  }

  private DocumentDto downloadInternal(String id, String token, String applicationId) {
    log.debug("Getting document with id {}", id);
    JwtClaimsDto jwtClaimsDto = null;
    try {
      jwtClaimsDto = tokenParser.parseClaims(token);
      var fileData = storage.loadByKey(id);
      var applicationDocument = documentMetadataService.findByDocumentId(id);
      if (applicationId != null
          && !applicationId.equals(applicationDocument.map(DocumentMetadata::getApplicationId).orElse(null))) {
        throw new AccessDeniedException("Document " + id + " does not belong to application " + applicationId);
      }
      checkDocumentAccess(applicationDocument.orElse(null), jwtClaimsDto);
      log.debug("File downloaded. Id {}", id);
      var fileName = Optional.ofNullable(fileData.getMetadata().getFilename())
          .map(v -> URLDecoder.decode(v, StandardCharsets.UTF_8))
          .orElse(null);
      var result = DocumentDto.builder()
          .name(fileName)
          .contentType(fileData.getMetadata().getContentType())
          .size(fileData.getMetadata().getContentLength())
          .content(fileData.getContent())
          .build();
      documentAuditFacade.sendDownloadAuditOnSuccess(id, fileName, jwtClaimsDto);
      return result;
    } catch (Exception e) {
      documentAuditFacade.sendDownloadAuditOnFailure(id, jwtClaimsDto, e);
      throw e;
    }
  }

  @Override
  public List<DocumentMetadataDto> getMetadata(GetDocumentsMetadataDto getMetadataDto, String token) {
    var docs = getMetadataDto.getDocuments();
    log.debug("Getting documents metadata by ids {}", docs);

    List<DocumentMetadata> appDocs = documentMetadataService.findByDocumentIds(docs);

    var docsById = appDocs.stream()
          .collect(Collectors.toMap(DocumentMetadata::getDocumentId, Function.identity()));

    JwtClaimsDto claims = tokenParser.parseClaims(token);
    var result = storage.getMetadata(docs).stream()
          .filter(objectMetadata -> isAllowed(objectMetadata, docsById, claims))
        .map(objectMetadata -> map(objectMetadata, getMetadataDto.getOriginRequestUrl(), docsById))
        .collect(Collectors.toList());
    log.debug("Documents metadata by ids {} received", docs);
    return result;
  }

  @Override
  public void validateReferences(String applicationId, String token, List<DocumentReference> references) {
    var claims = tokenParser.parseClaims(token);
    var ids = references.stream().map(DocumentReference::id).collect(Collectors.toSet());
    var metadataById = documentMetadataService.findByDocumentIds(ids).stream()
        .collect(Collectors.toMap(DocumentMetadata::getDocumentId, Function.identity()));

    for (var id : ids) {
      var document = metadataById.get(id);
      if (document == null || !applicationId.equals(document.getApplicationId())) {
        throw invalidReference();
      }
      checkDocumentAccess(document, claims);
    }

    var filesById = storage.getMetadata(ids).stream()
        .collect(Collectors.toMap(FileMetadataDto::getId, Function.identity()));
    for (var reference : references) {
      var file = filesById.get(reference.id());
      if (file == null) {
        throw new FileNotFoundException(List.of(reference.id()));
      }
      var checksum = file.getChecksum();
      if (checksum == null || checksum.isBlank()) {
        var metadata = metadataById.get(reference.id()).getDocumentMetadata();
        checksum = metadata == null ? null : metadata.get("checksum");
      }
      if (!reference.checksum().equals(checksum)) {
        throw invalidReference();
      }
    }
  }

  private void checkDocumentAccess(DocumentMetadata document, JwtClaimsDto claims) {
    if (opaProperties.isEnabled()) {
      var metadata = document == null ? null : document.getDocumentMetadata();
      opaService.isAllowed(metadata == null ? Map.of() : metadata, claims, opaPolicyMetadataProperties);
    }
  }

  private AccessDeniedException invalidReference() {
    return new AccessDeniedException("Invalid document reference for this application");
  }

  private boolean isAllowed(FileMetadataDto doc, Map<String, DocumentMetadata> documentsById, JwtClaimsDto jwtClaimsDto) {
    if (!opaProperties.isEnabled()) {
      return true;
    }
    var documentId = doc.getUserMetadata().get("id");
    Map<String, String> data = new HashMap<>();
    opaPolicyMetadataProperties.getDocumentFields().forEach(docField -> {
      var docMetadata = documentsById.get(documentId);
      if (docMetadata == null) return;
      var userMetadataValue = docMetadata.getDocumentMetadata().get(docField);
      if(userMetadataValue != null && !userMetadataValue.isEmpty()) {
        data.put(docField, userMetadataValue);
      }
    });
    return opaService.isAllowed(data, jwtClaimsDto, opaPolicyMetadataProperties);
  }

  /**
   * Deletes a document from storage by its identifier and policy check.
   *
   * @param id the unique document identifier
   */
  @Transactional
  @Override
  public void delete(String id, String token) {
    JwtClaimsDto jwtClaimsDto = null;

    try {
      jwtClaimsDto = tokenParser.parseClaims(token);
      var applicationDigitalDocument = documentMetadataService.findByDocumentId(id);
      Map<String, String> documentMetadata = new HashMap<>();
      applicationDigitalDocument.ifPresent(appDocument ->
            documentMetadata.putAll(appDocument.getDocumentMetadata()));

      if (opaProperties.isEnabled()) {
        opaService.isAllowed(documentMetadata, jwtClaimsDto, opaPolicyMetadataProperties);
      }
      delete(id);
      documentMetadataService.deleteByDocumentIds(Set.of(id));
      documentAuditFacade.sendDeleteAuditOnSuccess(id, jwtClaimsDto);
    } catch (Exception e) {
      documentAuditFacade.sendDeleteAuditOnFailure(id, jwtClaimsDto, e);
      throw e;
    }
  }

  /**
   * Deletes a document from storage by its identifier.
   *
   * @param id the unique document identifier
   */
  @Override
  public void delete(String id) {
    log.debug("Deleting document with id {}", id);
    storage.delete(id);
    log.debug("Document with id {} deleted successfully", id);
  }

  /**
   * Builds file metadata for storage without checksum.
   * Checksum is unknown at this point and will be patched after streaming via
   * {@link FormDataFileStorageService}.
   */
  private FileMetadataDto buildFileMetadata(String id, UploadDigitalDocumentDto uploadDocumentDto) {
    return FileMetadataDto.builder()
        .filename(URLEncoder.encode(uploadDocumentDto.getFilename(), StandardCharsets.UTF_8))
        .contentType(uploadDocumentDto.getContentType())
        .contentLength(uploadDocumentDto.getSize())
        .fieldName(URLEncoder.encode(uploadDocumentDto.getFilename(), StandardCharsets.UTF_8))
        .id(id)
        .build();
  }

  private Map<String, String> buildUserMetadata(Map<String, Object> userClaims, FileMetadataDto savedFileMetadata) {
    Map<String, String> userMetadata = new HashMap<>();
    JsonNode node = jsonMapper.valueToTree(userClaims);
    opaPolicyTokenMapping.getDocumentMetadata().forEach((key, value) -> {
      var dataValue = node.at(value).asString();
      if (dataValue != null && !dataValue.isEmpty()) {
        userMetadata.put(key, dataValue);
      }
    });

    var checksum = savedFileMetadata.getChecksum();
    if (checksum != null && !checksum.isBlank()) {
      userMetadata.put("checksum", checksum);
    } else {
      userMetadata.remove("checksum");
    }

    return userMetadata;
  }

  private DocumentMetadataDto map(FileMetadataDto fileMetadataDto, String originRequestUrl,
                                  Map<String, DocumentMetadata> documentsById) {
    var id = fileMetadataDto.getId();
    var url = generateGetDocumentUrl(originRequestUrl, id);
    var resultMetadata = mapper.toDocumentMetadataDto(fileMetadataDto, url);
    if (resultMetadata.getChecksum() == null || resultMetadata.getChecksum().isBlank()) {
      fillChecksumFromDB(resultMetadata, documentsById);
    }
    return resultMetadata;
  }

  private void fillChecksumFromDB(DocumentMetadataDto resultMetadata, Map<String, DocumentMetadata> documentsById) {
    var documentMetadata = documentsById.get(resultMetadata.getId());
    if (documentMetadata == null || documentMetadata.getDocumentMetadata() == null) {
      return;
    }
    var checksum = documentMetadata.getDocumentMetadata().get("checksum");
    if (checksum != null && !checksum.isBlank()) {
      resultMetadata.setChecksum(checksum);
    }
  }

  private String generateGetDocumentUrl(String host, String id) {
    return UriComponentsBuilder.newInstance().scheme("https").host(host)
        .pathSegment("documents")
        .pathSegment("v1alpha")
        .pathSegment(id)
        .toUriString();
  }

  @Override
  public void sharedWith(String systemId, List<String> fileIds) {
    log.debug("Sharing documents with systemId {}, fileIds {}", systemId, fileIds);
    
    for (String fileId : fileIds) {
      try {
        log.debug("Processing file {} to share with system {}", fileId, systemId);
        documentMetadataService.findByDocumentId(fileId).ifPresent(applicationDigitalDocument -> {
          Map<String, String> documentMetadata = new HashMap<>(applicationDigitalDocument.getDocumentMetadata());
          documentMetadata.put(SHARED_WITH_SYSTEM_CODE, systemId);
          documentMetadataService.save(applicationDigitalDocument.getApplicationId(), fileId, documentMetadata);
        });
        log.debug("File {} successfully shared with system {}", fileId, systemId);
      } catch (Exception e) {
        log.error("Failed to share file {} with system {}", fileId, systemId, e);
        throw new IllegalStateException("Failed to update file metadata for file: " + fileId, e);
      }
    }
    log.debug("All documents shared with systemId {}", systemId);
  }

  /**
   * Deletes all documents from storage whose keys start with the given prefix.
   * No OPA policy checks are performed.
   *
   * @param prefix the process instance identifier used to derive the storage key prefix
   */
  @Override
  public void deleteByPrefix(String prefix) {
    log.debug("Deleting all documents with prefix {}", prefix);
    storage.deleteByProcessInstanceId(prefix);
    log.debug("All documents with prefix {} deleted successfully", prefix);
  }

  /**
   * Stores a document without an authentication token (internal API).
   * No OPA policy checks are performed.
   *
   * @param uploadDocumentDto contains file input stream, metadata, and document context info.
   * @return {@link DocumentMetadataDto} of the saved document (id contains only the document UUID,
   *     not the composed key).
   * @throws IllegalStateException if unable to read bytes from input stream
   */
  @Override
  public DocumentMetadataDto put(UploadDocumentDto uploadDocumentDto) {
    var documentId = UUID.randomUUID().toString();
    var composedKey = generateKey(uploadDocumentDto.getRootProcessInstanceId(), documentId);
    log.debug("Uploading file {}, id {}, rootProcessInstanceId {}",
        uploadDocumentDto.getFilename(), documentId, uploadDocumentDto.getRootProcessInstanceId());
    byte[] data;
    try (var inputStream = uploadDocumentDto.getFileInputStream()) {
      data = inputStream.readAllBytes();
    } catch (IOException e) {
      throw new IllegalStateException("Can not build document digest", e);
    }
    var checksum = DigestUtils.sha256Hex(data);
    var fileMetadata = FileMetadataDto.builder()
        .filename(URLEncoder.encode(uploadDocumentDto.getFilename(), StandardCharsets.UTF_8))
        .contentType(uploadDocumentDto.getContentType())
        .contentLength(uploadDocumentDto.getSize())
        .fieldName(URLEncoder.encode(uploadDocumentDto.getFilename(), StandardCharsets.UTF_8))
        .checksum(checksum)
        .id(composedKey)
        .build();
    var fileDataDto = FileDataDto.builder()
        .content(new ByteArrayInputStream(data))
        .metadata(fileMetadata)
        .build();
    var savedMetadata = storage.save(composedKey, fileDataDto);
    log.debug("File {} uploaded. Id {}", uploadDocumentDto.getFilename(), documentId);
    return DocumentMetadataDto.builder()
        .id(documentId)
        .name(uploadDocumentDto.getFilename())
        .type(savedMetadata.getContentType())
        .checksum(checksum)
        .size(savedMetadata.getContentLength())
        .build();
  }

  /**
   * Retrieves a document from storage without an authentication token (internal API).
   * No OPA policy checks are performed.
   *
   * @param getDocumentDto contains the document id and root process instance identifier
   * @return document DTO containing decoded filename, content type, size and input stream
   */
  @Override
  public DocumentDto get(GetDocumentDto getDocumentDto) {
    var composedKey = generateKey(getDocumentDto.getRootProcessInstanceId(), getDocumentDto.getId());
    log.debug("Getting document (internal) with id {}", getDocumentDto.getId());
    var fileData = storage.loadByKey(composedKey);
    log.debug("File downloaded (internal). Id {}", getDocumentDto.getId());
    return DocumentDto.builder()
        .name(Optional.ofNullable(fileData.getMetadata().getFilename())
            .map(v -> URLDecoder.decode(v, StandardCharsets.UTF_8))
            .orElse(null))
        .contentType(fileData.getMetadata().getContentType())
        .size(fileData.getMetadata().getContentLength())
        .content(fileData.getContent())
        .build();
  }

  /**
   * Retrieves document metadata without an authentication token (internal API).
   * No OPA policy checks are performed.
   *
   * @param rootProcessInstanceId the identifier of the process instance the document belongs to
   * @param documentId            the unique document identifier (plain UUID, not the composed key)
   * @return document metadata, or {@code null} if not found
   */
  @Override
  public InternalApiDocumentMetadataDto getMetadata(String rootProcessInstanceId,
      String documentId) {
    var composedKey = generateKey(rootProcessInstanceId, documentId);
    log.debug("Getting document metadata (internal) by id {}", documentId);
    var result = storage.getMetadata(Set.of(composedKey)).stream()
        .map(mapper::toInternalApiDocumentMetadataDto)
        .findFirst()
        .orElse(null);
    if (result != null) {
      result.setId(documentId);
    }
    log.debug("Document metadata (internal) by id {} received", documentId);
    return result;
  }

  private String generateKey(String rootProcessInstanceId, String documentId) {
    return String.format("process/%s/%s", rootProcessInstanceId, documentId);
  }

}
