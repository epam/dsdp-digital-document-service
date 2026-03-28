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
import com.epam.digital.data.platform.dgtldcmnt.mapper.DocumentMetadataDtoMapper;
import com.epam.digital.data.platform.storage.file.dto.FileDataDto;
import com.epam.digital.data.platform.storage.file.dto.FileMetadataDto;
import com.epam.digital.data.platform.storage.file.service.FormDataFileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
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
  private final FormDataFileStorageService storage;
  private final DocumentMetadataDtoMapper mapper;

  /**
   * Uploads a digital document to storage with metadata and checksum calculation.
   * Reads the entire file content into memory, calculates SHA-256 checksum,
   * URL-encodes the filename, and saves to underlying storage.
   *
   * @param documentDto the upload request containing file metadata and input stream
   * @return document metadata including generated checksum and storage details
   * @throws IllegalStateException if unable to read bytes from input stream
   */
  @Override
  public DownloadDigitalDocumentDto upload(UploadDigitalDocumentDto documentDto, String host) {
    var id = documentDto.getId();
    log.debug("Uploading file {}, id {}", documentDto.getFilename(), id);
    byte[] data;
    try (var inputStream = documentDto.getFileInputStream()) {
      data = inputStream.readAllBytes();
    } catch (IOException e) {
      throw new IllegalStateException("Can not build document digest", e);
    }
    var checksum = DigestUtils.sha256Hex(data);
    var fileMetadata = buildFileMetadata(id, checksum, documentDto);
    var fileDataDto = FileDataDto.builder().content(new ByteArrayInputStream(data)).metadata(fileMetadata).build();
    var savedFileMetadata = storage.save(id, fileDataDto);
    log.debug("File {} uploaded. Id {}", documentDto.getFilename(), id);
    return DownloadDigitalDocumentDto.builder()
        .size(savedFileMetadata.getContentLength())
        .filename(documentDto.getFilename())
        .contentType(savedFileMetadata.getContentType())
        .checksum(checksum)
        .url(host != null ? generateGetDocumentUrl(host, id) : null)
        .id(id)
        .build();
  }

  /**
   * Downloads a document from storage by its identifier.
   * Retrieves file data and metadata, automatically decoding URL-encoded filename to UTF-8.
   *
   * @param id the unique document identifier
   * @return document DTO with decoded filename, content type, size and input stream
   */
  @Override
  public DocumentDto download(String id) {
    log.debug("Getting document with id {}", id);
    var fileData = storage.loadByKey(id);
    log.debug("File downloaded. Id {}", id);
    return DocumentDto.builder()
        .name(Optional.ofNullable(fileData.getMetadata().getFilename())
            .map(v -> URLDecoder.decode(v, StandardCharsets.UTF_8))
            .orElse(null))
        .contentType(fileData.getMetadata().getContentType())
        .size(fileData.getMetadata().getContentLength())
        .content(fileData.getContent())
        .build();
  }

  @Override
  public List<DocumentMetadataDto> getMetadata(GetDocumentsMetadataDto getMetadataDto) {
    log.debug("Getting documents metadata by ids {}", getMetadataDto.getDocuments());
    var result = storage.getMetadata(getMetadataDto.getDocuments()).stream()
        .map(objectMetadata -> map(objectMetadata, getMetadataDto.getOriginRequestUrl()))
        .collect(Collectors.toList());
    log.debug("Documents metadata by ids {} received", getMetadataDto.getDocuments());
    return result;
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
   * Builds file metadata for storage.
   * URL-encodes the filename to handle special characters and creates metadata DTO
   * with all necessary file information including checksum.
   *
   * @param id                the unique document identifier
   * @param checksum          the SHA-256 checksum of file content
   * @param uploadDocumentDto the upload request containing file metadata
   * @return file metadata DTO with encoded filename and complete file information
   */
  private FileMetadataDto buildFileMetadata(String id, String checksum,
                                            UploadDigitalDocumentDto uploadDocumentDto) {
    return FileMetadataDto.builder()
        .filename(URLEncoder.encode(uploadDocumentDto.getFilename(), StandardCharsets.UTF_8))
        .contentType(uploadDocumentDto.getContentType())
        .contentLength(uploadDocumentDto.getSize())
        .fieldName(uploadDocumentDto.getFilename())
        .checksum(checksum)
        .id(id)
        .build();
  }

  private DocumentMetadataDto map(FileMetadataDto fileMetadataDto, String originRequestUrl) {
    var id = fileMetadataDto.getId();
    var url = generateGetDocumentUrl(originRequestUrl, id);
    return mapper.toDocumentMetadataDto(fileMetadataDto, url);
  }

  private String generateGetDocumentUrl(String host, String id) {
    return UriComponentsBuilder.newInstance().scheme("https").host(host)
        .pathSegment("documents")
        .pathSegment("v1alpha")
        .pathSegment(id)
        .toUriString();
  }

}
