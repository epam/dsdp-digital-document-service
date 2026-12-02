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

import com.epam.digital.data.platform.dgtldcmnt.dto.UploadDocumentFromUserFormDto;
import com.epam.digital.data.platform.integration.formprovider.client.FormValidationClient;
import com.epam.digital.data.platform.integration.formprovider.dto.FileDataValidationDto;
import com.epam.digital.data.platform.integration.formprovider.dto.FormFieldListValidationDto;
import com.epam.digital.data.platform.integration.formprovider.exception.SubmissionValidationException;
import com.epam.digital.data.platform.starter.errorhandling.exception.ValidationException;
import com.epam.digital.data.platform.storage.file.service.FormDataFileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Validation service that validates the document metadata based on the form metadata.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ValidationService {

  public static final String TOTAL_FILES_SIZE_EXCEEDS_MAX_BATCH_FILES_SIZE_MSG =
      "The total size of the downloaded files exceeds %sMB";

  private final FormValidationClient formValidationClient;
  private final FormDataFileStorageService formDataFileStorageService;

  /**
   * Validate the uploaded document metadata based on the ui form metadata.
   *
   * @param uploadDto contains uploaded document metadata.
   */
  public void validate(UploadDocumentFromUserFormDto uploadDto) {
    log.info("Validating file {} in task {} in form {}", uploadDto.getFieldName(),
        uploadDto.getTaskId(), uploadDto.getFormKey());
    var fileData = FileDataValidationDto.builder()
        .contentType(uploadDto.getContentType())
        .documentKey(uploadDto.getFieldName())
        .fileName(uploadDto.getFilename())
        .size(uploadDto.getSize())
        .uploadedFilesSize(getTotalFileSize(uploadDto))
        .build();
    try {
      formValidationClient
          .validateFileField(uploadDto.getFormKey(), uploadDto.getFieldName(), fileData);
    } catch (SubmissionValidationException exception) {
      log.trace("File validation failed for form '{}' and field '{}'",
          uploadDto.getFormKey(), uploadDto.getFieldName(), exception);
      throw new ValidationException(exception.getErrors());
    }
    log.info("File {} type and size are valid. Task {}", uploadDto.getFieldName(),
        uploadDto.getTaskId());
  }

  public void checkFieldNamesExistence(List<String> fieldNames, String formKey) {
    try {
      formValidationClient.checkFieldNames(formKey,
          FormFieldListValidationDto.builder().fields(fieldNames).build());
    } catch (SubmissionValidationException exception) {
      log.trace("Field name validation failed for form '{}'", formKey, exception);
      throw new AccessDeniedException(exception.getErrors().getMessage());
    }
  }

  private BigDecimal getTotalFileSize(UploadDocumentFromUserFormDto uploadDto) {
    log.debug("File ids list size is {}", uploadDto.getFileIds().size());
    if (uploadDto.getFileIds().isEmpty()) {
      return BigDecimal.ZERO;
    }
    var metadata = formDataFileStorageService.getMetadata(uploadDto.getRootProcessInstanceId(), uploadDto.getFileIds());
    log.debug("Metadata list size is {}", metadata.size());
    var size = metadata.stream()
        .map(md -> BigDecimal.valueOf(md.getContentLength()))
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    log.debug("Total size is {}", size);
    return size;
  }
}
