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
import com.epam.digital.data.platform.dgtldcmnt.util.unit.FractionalDataSize;
import com.epam.digital.data.platform.integration.formprovider.client.FormValidationClient;
import com.epam.digital.data.platform.integration.formprovider.dto.FileDataValidationDto;
import com.epam.digital.data.platform.integration.formprovider.exception.BatchFileMaxSizeException;
import com.epam.digital.data.platform.integration.formprovider.exception.SubmissionValidationException;
import com.epam.digital.data.platform.starter.errorhandling.dto.ErrorDetailDto;
import com.epam.digital.data.platform.starter.errorhandling.dto.ErrorsListDto;
import com.epam.digital.data.platform.starter.errorhandling.dto.ValidationErrorDto;
import com.epam.digital.data.platform.starter.errorhandling.exception.ValidationException;
import com.epam.digital.data.platform.storage.file.dto.FileMetadataDto;
import com.epam.digital.data.platform.storage.file.service.FormDataFileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static com.epam.digital.data.platform.dgtldcmnt.service.ValidationService.TOTAL_FILES_SIZE_EXCEEDS_MAX_BATCH_FILES_SIZE_MSG;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ValidationServiceTest {

  private final String taskId = "testTaskId";
  private final String rootProcessInstanceId = "testProcessInstanceId";
  private final String fieldName = "testUpload1";
  private final String filePattern = "application/pdf";
  private final String formKey = "formKey";
  private final Long size = 1000L;
  private final HashSet<String> emptyFilesList = new HashSet<>();
  private final HashSet<String> multipleFilesList = new HashSet<>(List.of("fileId1", "fileId2"));

  @Mock
  private FormValidationClient formValidationClient;
  @Mock
  private FormDataFileStorageService formDataFileStorageService;

  private ValidationService validationService;

  @BeforeEach
  public void init() {
    validationService = new ValidationService(formValidationClient, formDataFileStorageService);
  }

  @Test
  void shouldValidate() {
    var uploadDto = UploadDocumentFromUserFormDto.builder()
        .rootProcessInstanceId(rootProcessInstanceId)
        .contentType(filePattern)
        .fieldName(fieldName)
        .formKey(formKey)
        .taskId(taskId)
        .size(size)
        .fileIds(emptyFilesList)
        .build();

    validationService.validate(uploadDto);
  }

  @Test
  void shouldNotValidateBatchFileSizeExceedsMaxBatchFileSize() {
    var uploadDto = UploadDocumentFromUserFormDto.builder()
        .rootProcessInstanceId(rootProcessInstanceId)
        .contentType(filePattern)
        .fieldName(fieldName)
        .formKey(formKey)
        .taskId(taskId)
        .size(size)
        .fileIds(multipleFilesList)
        .build();
    var formValidationDto = FileDataValidationDto.builder()
        .contentType(filePattern)
        .size(size)
        .documentKey(fieldName)
        .uploadedFilesSize(BigDecimal.valueOf(114857700L))
        .build();
    var metadata = new FileMetadataDto(114857700L, null, Map.of(
        "formKey", formKey,
        "fieldName", fieldName
    ));
    when(formDataFileStorageService.getMetadata(rootProcessInstanceId, multipleFilesList)).thenReturn(List.of(metadata));
    doThrow(new BatchFileMaxSizeException(
        "The total size of the downloaded files exceeds 100.0MB"))
        .when(formValidationClient)
        .validateFileField("formKey", fieldName, formValidationDto);
    var exception = assertThrows(BatchFileMaxSizeException.class,
        () -> validationService.validate(uploadDto));

    assertThat(exception.getMessage()).isEqualTo(
        String.format(TOTAL_FILES_SIZE_EXCEEDS_MAX_BATCH_FILES_SIZE_MSG,
            100D));
  }

  @Test
  void shouldNotValidateDocumentTypeNotSupported() {
    var unsupportedContentType = "image/png";
    var errorMessage = "The type of the downloaded file is not supported.";
    var uploadDto = UploadDocumentFromUserFormDto.builder()
        .rootProcessInstanceId(rootProcessInstanceId)
        .contentType(unsupportedContentType)
        .fieldName(fieldName)
        .formKey(formKey)
        .taskId(taskId)
        .size(size)
        .filename("fileName")
        .fileIds(multipleFilesList)
        .build();
    var formValidationDto = FileDataValidationDto.builder()
        .contentType(unsupportedContentType)
        .size(size)
        .fileName("fileName")
        .documentKey(fieldName)
        .uploadedFilesSize(BigDecimal.valueOf(0))
        .build();

    doThrow(new SubmissionValidationException(
        ValidationErrorDto.builder().code("VALIDATION_ERROR").message(errorMessage)
            .traceId("traceId")
            .details(new ErrorsListDto(List.of(new ErrorDetailDto()))).build()))
        .when(formValidationClient)
        .validateFileField("formKey", fieldName, formValidationDto);
    var exception = assertThrows(ValidationException.class,
        () -> validationService.validate(uploadDto));

    assertThat(exception.getMessage()).isEqualTo(errorMessage);
  }

  @Test
  void shouldNotValidateSingleFileSizeExceedsMaxBatchFileSize() {
    var uploadDto = UploadDocumentFromUserFormDto.builder()
        .rootProcessInstanceId(rootProcessInstanceId)
        .contentType(filePattern)
        .fieldName(fieldName)
        .formKey(formKey)
        .taskId(taskId)
        .size(114857700L)
        .fileIds(emptyFilesList)
        .build();
    var formValidationDto = FileDataValidationDto.builder()
        .contentType(filePattern)
        .size(114857700L)
        .documentKey(fieldName)
        .uploadedFilesSize(BigDecimal.valueOf(0))
        .build();

    doThrow(new BatchFileMaxSizeException(
        "The total size of the downloaded files exceeds 100.0MB"))
        .when(formValidationClient)
        .validateFileField(formKey, fieldName, formValidationDto);
    var exception = assertThrows(BatchFileMaxSizeException.class,
        () -> validationService.validate(uploadDto));

    assertThat(exception.getMessage()).isEqualTo(
        String.format(TOTAL_FILES_SIZE_EXCEEDS_MAX_BATCH_FILES_SIZE_MSG,
            100D));

  }
}
