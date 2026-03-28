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

package com.epam.digital.data.platform.dgtldcmnt.validator;

import java.io.IOException;
import java.util.Objects;
import java.util.Set;

import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.tika.Tika;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.server.UnsupportedMediaTypeStatusException;

import com.epam.digital.data.platform.dgtldcmnt.constant.DocumentConstants;
import com.epam.digital.data.platform.dgtldcmnt.dto.UploadDocument;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Class that validates input file Content-Type and file extension.
 * <ol>
 * <li>Checks if input Content-Type is in list of supported types</li>
 * <li>Checks if file extension corresponds to input Content-Type</li>
 * <li>Checks if real file Content-Type is equal to input Content-Type
 * <p>
 * Note: If signedFileDetectionEnabled == false and real Content-Type is
 * application/pkcs7-signature then it will be passed
 * </li>
 * </ol>
 */
@Slf4j
@RequiredArgsConstructor
public class AllowedUploadedDocumentValidator implements
    ConstraintValidator<AllowedUploadedDocument, UploadDocument> {

  private static final String FILE_EXTENSION_NOT_CORRESPOND = "file.validation.exception.format";
  private static final String FILE_EXTENSION_NOT_PRESENT = "file.validation.exception.no-extension";
  private static final String FILE_TYPE_UNMATCHED = "file.validation.exception.unmatched-type";
  private static final String FILE_INPUT_STREAM_PROPERTY = "fileInputStream";
  private static final String FILENAME_PROPERTY = "filename";

  private final Tika tika;
  @Value("${media-type-validation.enabled:true}")
  private final boolean mediaTypeValidationEnabled;
  @Value("${media-type-validation.signed-file-detection.enabled:true}")
  private final boolean signedFileDetectionEnabled;

  private boolean isFilenameExtensionValid(UploadDocument uploadDocument,
      ConstraintValidatorContext context) {
    log.debug("Validating filename extension for process-instance");

    final var fileExtension = FilenameUtils.getExtension(uploadDocument.getFilename());
    if (StringUtils.isBlank(fileExtension)) {
      context.buildConstraintViolationWithTemplate(FILE_EXTENSION_NOT_PRESENT)
          .addPropertyNode(FILENAME_PROPERTY)
          .addConstraintViolation()
          .disableDefaultConstraintViolation();
      return false;
    }
    log.trace("Filename extension - '{}'", fileExtension);

    final var contentType = uploadDocument.getContentType();
    var acceptedExtensions = getAcceptedExtensions(contentType);

    var isExtensionValid = acceptedExtensions.contains(fileExtension.toLowerCase());
    if (!isExtensionValid) {
      context.buildConstraintViolationWithTemplate(
              FILE_EXTENSION_NOT_CORRESPOND)
          .addPropertyNode(FILENAME_PROPERTY)
          .addConstraintViolation()
          .disableDefaultConstraintViolation();
    }
    log.debug("Filename extension '{}' with content-type '{}'  is valid - '{}'",
        fileExtension, contentType, isExtensionValid);
    return isExtensionValid;
  }

  private Set<String> getAcceptedExtensions(String contentType) {
    log.trace("Founding accepted extension for input content-type - '{}'", contentType);
    var acceptedExtensions = DocumentConstants.MEDIA_TYPE_TO_EXTENSIONS_MAP.get(contentType);
    if (Objects.nonNull(acceptedExtensions)) {
      log.trace("Found extension for input content-type '{}' - '{}'", contentType,
          acceptedExtensions);
      return acceptedExtensions;
    }
    throw new UnsupportedMediaTypeStatusException(FILE_EXTENSION_NOT_CORRESPOND);
  }

  private boolean isDetectedFileContentTypeEqualsToInputContentType(
      UploadDocument uploadDocument, ConstraintValidatorContext context) {
    log.debug("Validating file content type");
    final var filename = uploadDocument.getFilename();
    final var inputFile = uploadDocument.getFileInputStream();
    final String fileContentType;
    try {
      fileContentType = tika.detect(inputFile, filename);
    } catch (IOException e) {
      log.error("Couldn't read the file to detect content type for filename '{}'", filename, e);
      context.buildConstraintViolationWithTemplate(
              "Couldn't read the file to detect file content type")
          .addPropertyNode(FILE_INPUT_STREAM_PROPERTY)
          .addConstraintViolation()
          .disableDefaultConstraintViolation();
      return false;
    }

    final var inputContentType = uploadDocument.getContentType();
    final var isDetectedContentTypeEqualsToInputContentType = fileContentType.equals(
        inputContentType);
    final var isDetectedContentTypeCorrespondsToInputContentType =
        DocumentConstants.CORRESPONDED_MEDIA_TYPES
            .getOrDefault(inputContentType, Set.of())
            .contains(fileContentType);
    final var shouldPassSignatureType = !signedFileDetectionEnabled && fileContentType.equals(
        DocumentConstants.SIGNATURE_TYPE);

    final var isValid = isDetectedContentTypeEqualsToInputContentType
        || isDetectedContentTypeCorrespondsToInputContentType
        || shouldPassSignatureType;
    if (!isValid) {
      context.buildConstraintViolationWithTemplate(
              FILE_TYPE_UNMATCHED)
          .addPropertyNode(FILE_INPUT_STREAM_PROPERTY)
          .addConstraintViolation()
          .disableDefaultConstraintViolation();
    }
    log.debug("Detected file content type '{}' corresponds to input content-type '{}' - '{}'."
            + "Content type detection for singed files enabled - '{}'",
        fileContentType, inputContentType, isValid, signedFileDetectionEnabled);
    return isValid;
  }

  @Override
  public boolean isValid(UploadDocument value, ConstraintValidatorContext context) {
    log.debug("Validating input document. Validation enabled - '{}'", mediaTypeValidationEnabled);
    var isValid = !mediaTypeValidationEnabled || (isFilenameExtensionValid(value, context)
        && isDetectedFileContentTypeEqualsToInputContentType(value, context));
    log.debug("Input document is valid - '{}'.", isValid);
    return isValid;
  }
}
