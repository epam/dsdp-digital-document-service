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

import com.epam.digital.data.platform.dgtldcmnt.config.DigitalDocumentsConfigurationProperties;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentMetadataSearchRequestV1Dto;
import com.epam.digital.data.platform.dgtldcmnt.dto.DownloadDigitalDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.GetDocumentsMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.InternalApiDocumentMetadataDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.RemoteDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.dto.UploadDigitalDocumentDto;
import com.epam.digital.data.platform.dgtldcmnt.service.DigitalDocumentStorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * REST controller for digital document management operations.
 * Provides endpoints for uploading and downloading digital documents with metadata.
 * All operations require X-Access-Token header for authentication.
 * Supports multiple file formats including PDF, PNG, JPG/JPEG, CSV, ASICs, and P7S.
 */
@RestController
@RequestMapping("/v1alpha/documents")
@RequiredArgsConstructor
@MultipartConfig
@Tag(description = "Digital document service Rest API", name = "digital-document-service-api-v1alpha")
public class DigitalDocumentControllerV1 {
  public static final String X_FORWARDED_HOST_HEADER = "x-forwarded-host";
  public static final String HEADER_X_ACCESS_TOKEN = "X-Access-Token";
  public static final String PARAM_FILE = "file";
  public static final String PARAM_FILENAME = "filename";

  private final DigitalDocumentStorageService documentStorageService;
  private final DigitalDocumentsConfigurationProperties digitalDocumentsProperties;

  /**
   * Uploads a multipart document file to the storage.
   * Generates unique document ID, validates file format and size, calculates checksum,
   * and stores the document with metadata. Returns document metadata upon successful upload.
   *
   * @param file the multipart file to upload (PDF, PNG, JPG/JPEG, CSV, ASICs, P7S formats)
   * @param filename optional custom filename; if not provided, uses original filename from multipart file
   * @return document metadata including generated ID, filename, content type, checksum, and size
   * @throws IOException if an error occurs while reading the file input stream
   */
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(summary = "Upload MultiPart document",
      description = """
          ### Endpoint purpose:
          This endpoint allows to upload a document as part of a specified process instance.
          It accepts a multi-part file and an optional file name.
          The uploaded document's metadata is returned upon successful storage.
          
          ### Validation:
          The file size should not exceed the system limit; otherwise,
          a _413 Payload Too Large_ status code is returned.
          For batch file uploads, the total file size should not exceed the expected limit.
          Media type validation accepts the following formats: PDF, PNG, JPG/JPEG, CSV, ASICs, P7S.
          If a different format is used, a _422 Unprocessable Entity_ status code is returned.
          """,
      parameters = @Parameter(
          in = ParameterIn.HEADER,
          name = HEADER_X_ACCESS_TOKEN,
          description = "Token used for endpoint security",
          required = true,
          schema = @Schema(type = "string")
      ),
      requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
          content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE)),
      responses = {
          @ApiResponse(
              description = "Document uploaded, returns uploaded document metadata",
              responseCode = "200",
              content = @Content(schema = @Schema(implementation = InternalApiDocumentMetadataDto.class),
                  examples = {
                      @ExampleObject(value = """
                          {
                            "id": "my-file-id",
                            "name": "my-file-name.pdf",
                            "type": "application/pdf",
                            "checksum": "039058c6f2c0cb492c533b0a4d14ef77cc0f78abccced5287d84a1a2011cfb81",
                            "size": 3
                          }
                          """)
                  })),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "415",
              description = "Unsupported Media Type",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              description = "Unprocessable Entity",
              responseCode = "422",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "500",
              description = "Internal server error",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          )
      })
  public DownloadDigitalDocumentDto upload(
      @RequestParam(PARAM_FILE) @Parameter(description = "File to upload", required = true) MultipartFile file,
      @RequestParam(required = false, value = PARAM_FILENAME) String filename,
      @RequestHeader(value = X_FORWARDED_HOST_HEADER, required = false) String host) throws IOException {
    var documentDto = UploadDigitalDocumentDto.builder()
        .contentType(file.getContentType())
        .size(file.getSize())
        .filename(Objects.isNull(filename) ? file.getOriginalFilename() : filename)
        .fileInputStream(new BufferedInputStream(file.getInputStream()))
        .id(UUID.randomUUID().toString())
        .build();
    return documentStorageService.upload(documentDto, host);
  }

  /**
   * Downloads a document by its unique identifier.
   * Retrieves document content and metadata from storage, prepares HTTP response
   * with appropriate headers including Content-Disposition based on configuration.
   *
   * @param id the unique document identifier (must not be blank)
   * @return ResponseEntity containing document as downloadable resource with proper headers
   */
  @GetMapping("/{id}")
  @Operation(summary = "Download document by id",
      description = """
          ### Endpoint purpose:
          This endpoint allows to download a document associated with the document ID.
          The document is returned as a downloadable resource.
          """,
      parameters = @Parameter(
          in = ParameterIn.HEADER,
          name = HEADER_X_ACCESS_TOKEN,
          description = "Token used for endpoint security",
          required = true,
          schema = @Schema(type = "string")
      ),
      responses = {
          @ApiResponse(
              description = "Returns uploaded document metadata",
              responseCode = "200",
              content = @Content(mediaType = MediaType.APPLICATION_OCTET_STREAM_VALUE)
          ),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "404",
              description = "Not Found",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "500",
              description = "Internal server error",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          )
      }
  )
  public ResponseEntity<Resource> download(
      @PathVariable("id") @NotBlank @Parameter(description = "Document ID", required = true) String id) {
    var documentDto = documentStorageService.download(id);
    var resource = new InputStreamResource(documentDto.getContent());
    var contentDisposition = ContentDisposition.builder(
            digitalDocumentsProperties.getContent().getDispositionType())
        .filename(documentDto.getName()).build();
    var headers = new HttpHeaders();
    headers.setContentDisposition(contentDisposition);
    return ResponseEntity.ok()
        .contentType(MediaType.valueOf(documentDto.getContentType()))
        .contentLength(documentDto.getSize())
        .headers(headers)
        .body(resource);
  }

  @PostMapping("/search")
  @Operation(summary = "Search documents metadata",
      description = """
          ### Endpoint purpose:
           This endpoint allows to search for document metadata. Document IDs are provided in the request body, and a
           list of matching document metadata is returned. Server returns every metadata that found and missing files
           are ignored.
          ### Authorization:
           This endpoint requires valid user authentication. To access this endpoint, the request must include a valid
           access token in the _X-Access-Token_ header, otherwise, the API will return a _401 Unauthorized_ status
           code.""",
      parameters = @Parameter(
          in = ParameterIn.HEADER,
          name = "X-Access-Token",
          description = "Token used for endpoint security",
          required = true,
          schema = @Schema(type = "string")
      ),
      requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
          content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
              schema = @Schema(implementation = RemoteDocumentDto.class),
              examples = {
                  @ExampleObject(value = """
                      {
                        "documents": [
                          "file-id-1",
                          "file-id-2"
                        ]
                      }""")
              }
          )
      ),
      responses = {
          @ApiResponse(
              description = "Returns list of document metadata",
              responseCode = "200",
              content = @Content(schema = @Schema(implementation = DocumentMetadataDto.class),
                  examples = {
                      @ExampleObject(value = """
                          [{
                            "id": "file-id-1",
                            "url": "https://my-file-url",
                            "name": "my-file-name.pdf",
                            "type": "application/pdf",
                            "checksum": "039058c6f2c0cb492c533b0a4d14ef77cc0f78abccced5287d84a1a2011cfb81",
                            "size": 3
                          },
                          {
                            "id": "file-id-2",
                            "url": "https://my-file-url2",
                            "name": "my-file-name2.pdf",
                            "type": "application/pdf",
                            "checksum": "039058c6f2c0cb492c533b0a4d14ef77cc0f78abccced5287d84a1a2011cfb81",
                            "size": 5
                          }]""")
                  })),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              description = "Forbidden. Validation of rootProcessInstanceId or taskId not passed.",
              responseCode = "403",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "500",
              description = "Internal server error",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          )
      }
  )
  public List<DocumentMetadataDto> searchMetadata(
      @RequestHeader(X_FORWARDED_HOST_HEADER) String originRequestUrl,
      @Valid @RequestBody DocumentMetadataSearchRequestV1Dto requestDto) {
    var getDocumentsMetadataDto = GetDocumentsMetadataDto.builder()
        .documents(requestDto.getDocuments())
        .originRequestUrl(originRequestUrl)
        .build();
    return documentStorageService.getMetadata(getDocumentsMetadataDto);
  }

  /**
   * Deletes a document by its unique identifier.
   * Removes the document from storage permanently.
   *
   * @param id the unique document identifier (must not be blank)
   */
  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Delete document by id",
      description = """
          ### Endpoint purpose:
          This endpoint allows to delete a document by its unique identifier.
          The document is permanently removed from storage.
          """,
      parameters = @Parameter(
          in = ParameterIn.HEADER,
          name = HEADER_X_ACCESS_TOKEN,
          description = "Token used for endpoint security",
          required = true,
          schema = @Schema(type = "string")
      ),
      responses = {
          @ApiResponse(
              description = "Document deleted successfully",
              responseCode = "204"
          ),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "404",
              description = "Not Found",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "500",
              description = "Internal server error",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          )
      }
  )
  public void delete(
      @PathVariable("id") @NotBlank @Parameter(description = "Document ID", required = true) String id) {
    documentStorageService.delete(id);
  }
}
