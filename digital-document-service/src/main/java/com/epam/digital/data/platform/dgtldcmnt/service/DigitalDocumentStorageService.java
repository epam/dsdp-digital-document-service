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

import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentReference;
import com.epam.digital.data.platform.dgtldcmnt.dto.DownloadDigitalDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.GetDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.GetDocumentsMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.InternalApiDocumentMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.UploadDigitalDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.UploadDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.validator.AllowedUploadedDocument;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Service interface for digital document storage operations.
 * Provides methods for uploading and downloading documents with metadata management.
 */
@Validated
public interface DigitalDocumentStorageService {
  /**
   * Uploads a digital document to storage.
   * Reads file content, calculates SHA-256 checksum, encodes filename,
   * and stores the document with complete metadata.
   *
   * @param documentDto the upload request containing file metadata and input stream
   * @param host the host URL for constructing document access links
   * @param token the authentication token for authorization
   * @return document metadata including generated checksum and storage details
   */
  DownloadDigitalDocumentDto upload(@AllowedUploadedDocument UploadDigitalDocumentDto documentDto, String host, String token, String applicationId);

  /**
   * Downloads a document from storage by its identifier.
   * Retrieves file content and metadata, automatically decoding URL-encoded filename.
   *
   * @param id the unique document identifier
   * @param token the authentication token for authorization
   * @return document DTO containing decoded filename, content type, size and input stream
   */
  DocumentDto download(String id, String token);

  /**
   * Downloads a document from storage by its identifier with application ID validation.
   * For internal/trusted system use only. Validates that the document belongs to the specified application.
   *
   * @param id the unique document identifier
   * @param token the authentication token for authorization
   * @param applicationId the application ID for ownership validation
   * @return document DTO containing decoded filename, content type, size and input stream
   */
  DocumentDto downloadWithApplicationIdValidation(String id, String token, String applicationId);

  /**
   * Searches for a documents metadata in storage by identifiers.
   *
   * @param getDocumentsMetadataDto contains document ids
   * @param token the authentication token for authorization
   * @return list of documents metadata.
   */
  List<DocumentMetadataDto> getMetadata(GetDocumentsMetadataDto getDocumentsMetadataDto, String token);

  /**
   * Checks submitted documents against stored content metadata, uploader and application.
   *
   * @param applicationId application that receives the submission
   * @param token authenticated submitter's access token
   * @param references document identifiers and checksums from the submission
   * @throws org.springframework.security.access.AccessDeniedException if a reference is invalid
   */
  void validateReferences(String applicationId, String token, List<DocumentReference> references);

  /**
   * Deletes a document from storage by its identifier and policy check.
   *
   * @param id the unique document identifier
   * @param token the authentication token for authorization
   */
  void delete(String id, String token);

  /**
   * Deletes a document from storage by its identifier.
   *
   * @param id the unique document identifier
   */
  void delete(String id);

  /**
   * Shares documents with another system by its identifier
   *
   * @param systemId the unique system identifier
   * @param fileIds the list of document identifiers to be shared
   */
  void sharedWith(String systemId, List<String> fileIds);

  /**
   * Deletes all documents from storage whose keys start with the given prefix.
   * No OPA policy checks are performed.
   *
   * @param prefix the process instance identifier used to derive the storage key prefix
   */
  void deleteByPrefix(String prefix);

  /**
   * Stores a document without an authentication token (internal API).
   * No OPA policy checks are performed.
   *
   * @param uploadDocumentDto contains file input stream, metadata, and document context info.
   * @return {@link DocumentMetadataDto} of the saved document (id contains only the document UUID,
   *     not the composed key).
   */
  DocumentMetadataDto put(UploadDocumentDto uploadDocumentDto);

  /**
   * Retrieves a document from storage without an authentication token (internal API).
   * No OPA policy checks are performed.
   *
   * @param getDocumentDto contains the document id and root process instance identifier
   * @return document DTO containing decoded filename, content type, size and input stream
   */
  DocumentDto get(GetDocumentDto getDocumentDto);

  /**
   * Retrieves document metadata without an authentication token (internal API).
   * No OPA policy checks are performed.
   *
   * @param rootProcessInstanceId the identifier of the process instance the document belongs to
   * @param documentId            the unique document identifier (plain UUID, not the composed key)
   * @return document metadata, or {@code null} if not found
   */
  InternalApiDocumentMetadataDto getMetadata(String rootProcessInstanceId, String documentId);
}
