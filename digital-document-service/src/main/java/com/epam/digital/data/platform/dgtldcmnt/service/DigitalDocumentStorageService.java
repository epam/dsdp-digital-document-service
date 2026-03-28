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
import com.epam.digital.data.platform.dgtldcmnt.dto.DownloadDigitalDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.GetDocumentsMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.UploadDigitalDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.validator.AllowedUploadedDocument;
import org.springframework.security.core.Authentication;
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
   * @return document metadata including generated checksum and storage details
   */
  DownloadDigitalDocumentDto upload(@AllowedUploadedDocument UploadDigitalDocumentDto documentDto, String host);

  /**
   * Downloads a document from storage by its identifier.
   * Retrieves file content and metadata, automatically decoding URL-encoded filename.
   *
   * @param id the unique document identifier
   * @return document DTO containing decoded filename, content type, size and input stream
   */
  DocumentDto download(String id);

  /**
   * Searches for a documents metadata in storage by identifiers.
   *
   * @param getDocumentsMetadataDto contains document ids
   * @return list of documents metadata.
   */
  List<DocumentMetadataDto> getMetadata(GetDocumentsMetadataDto getDocumentsMetadataDto);

  /**
   * Deletes a document from storage by its identifier.
   *
   * @param id the unique document identifier
   */
  void delete(String id);
}
