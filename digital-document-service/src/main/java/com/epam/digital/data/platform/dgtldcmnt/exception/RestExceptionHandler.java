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

package com.epam.digital.data.platform.dgtldcmnt.exception;

import com.epam.digital.data.platform.dgtldcmnt.config.DigitalDocumentsConfigurationProperties;
import com.epam.digital.data.platform.dgtldcmnt.constant.DocumentConstants;
import com.epam.digital.data.platform.dgtldcmnt.validator.AllowedUploadedDocument;
import com.epam.digital.data.platform.dgtldcmnt.validator.ValidatedRemoteFileLocation;
import com.epam.digital.data.platform.integration.formprovider.exception.BatchFileMaxSizeException;
import com.epam.digital.data.platform.starter.errorhandling.BaseRestExceptionHandler;
import com.epam.digital.data.platform.starter.errorhandling.dto.SystemErrorDto;
import com.epam.digital.data.platform.starter.errorhandling.dto.ValidationErrorDto;
import com.epam.digital.data.platform.storage.file.exception.FileNotFoundException;
import jakarta.annotation.Nonnull;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.lang.annotation.Annotation;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.UnsupportedMediaTypeStatusException;

@Slf4j
@ControllerAdvice
@RequiredArgsConstructor
public class RestExceptionHandler extends BaseRestExceptionHandler {
  private static final String FILE_SIZE_IS_TOO_LARGE_CODE = "FILE_SIZE_IS_TOO_LARGE";
  private static final String BATCH_FILE_SIZE_IS_TOO_LARGE_CODE = "BATCH_FILE_SIZE_IS_TOO_LARGE";
  private static final String DOCUMENT_SEARCH_LIMIT_EXCEEDED_CODE = "DOCUMENT_SEARCH_LIMIT_EXCEEDED";

  private final DigitalDocumentsConfigurationProperties digitalDocumentsProperties;

  @ExceptionHandler(jakarta.validation.ValidationException.class)
  public ResponseEntity<ValidationErrorDto> handleJakartaValidationException(
      jakarta.validation.ValidationException ex) {
    log.warn("User data validation is not passed", ex);
    if (ex.getCause() instanceof UnsupportedMediaTypeStatusException cause) {
      var error = ValidationErrorDto.builder()
          .traceId(MDC.get(TRACE_ID_KEY))
          .code(String.valueOf(HttpStatus.UNSUPPORTED_MEDIA_TYPE.value()))
          .message(HttpStatus.UNSUPPORTED_MEDIA_TYPE.getReasonPhrase())
          .messageKey(cause.getReason())
          .messageParameters(getSupportedExtensions())
          .build();
      return new ResponseEntity<>(error, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    var error = ValidationErrorDto.builder()
        .traceId(MDC.get(TRACE_ID_KEY))
        .code(String.valueOf(HttpStatus.UNPROCESSABLE_ENTITY.value()))
        .message(HttpStatus.UNPROCESSABLE_ENTITY.getReasonPhrase())
        .messageKey(ex.getMessage())
        .build();
    return new ResponseEntity<>(error, HttpStatus.UNPROCESSABLE_ENTITY);
  }

  @ExceptionHandler(FileNotFoundException.class)
  public ResponseEntity<SystemErrorDto> handleDocumentNotFound(FileNotFoundException ex) {
    var error = SystemErrorDto.builder()
        .traceId(MDC.get(BaseRestExceptionHandler.TRACE_ID_KEY))
        .code(String.valueOf(HttpStatus.NOT_FOUND.value()))
        .message(ex.getMessage())
        .messageKey(ex.getMessage())
        .build();
    log.warn("Document not found error", ex);
    return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(UnsupportedMediaTypeStatusException.class)
  public ResponseEntity<SystemErrorDto> handleUnsupportedMediaTypeStatusException(
      UnsupportedMediaTypeStatusException ex) {
    var error = SystemErrorDto.builder()
        .traceId(MDC.get(BaseRestExceptionHandler.TRACE_ID_KEY))
        .code(String.valueOf(HttpStatus.UNSUPPORTED_MEDIA_TYPE.value()))
        .message(ex.getMessage())
        .messageKey(ex.getReason())
        .messageParameters(getSupportedExtensions())
        .build();
    log.warn("Unsupported media-type - {}", ex.getContentType(), ex);
    return new ResponseEntity<>(error, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<SystemErrorDto> handleJakartaConstraintViolationException(
      ConstraintViolationException exception) {
    var error = SystemErrorDto.builder()
        .traceId(MDC.get(BaseRestExceptionHandler.TRACE_ID_KEY))
        .build();
    var annotation = getAnnotationFromConstraintViolationException(exception);
    if (annotation instanceof AllowedUploadedDocument) {
      log.warn(exception.getMessage());
      error.setMessageKey(getConstraintMessage(exception));
      error.setMessageParameters(getSupportedExtensions());
      error.setMessage(exception.getMessage());
      error.setCode(HttpStatus.UNPROCESSABLE_ENTITY.getReasonPhrase());
      return new ResponseEntity<>(error, HttpStatus.UNPROCESSABLE_ENTITY);
    }
    if (annotation instanceof ValidatedRemoteFileLocation) {
      log.warn(exception.getMessage());
      error.setMessageKey(getConstraintMessage(exception));
      error.setMessage(exception.getMessage());
      error.setCode(HttpStatus.UNPROCESSABLE_ENTITY.getReasonPhrase());
      return new ResponseEntity<>(error, HttpStatus.UNPROCESSABLE_ENTITY);
    }
    log.error("Constraint violation exception", exception);
    error.setMessage(exception.getMessage());
    error.setCode(HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase());
    return new ResponseEntity<>(error, HttpStatus.INTERNAL_SERVER_ERROR);
  }

  @ExceptionHandler(java.io.FileNotFoundException.class)
  public ResponseEntity<SystemErrorDto> handleFileNotFoundException(
      java.io.FileNotFoundException exception) {
    var message = String.format("The file could not be found at the provided URL %s",
        exception.getMessage());
    var error = SystemErrorDto.builder()
        .traceId(MDC.get(BaseRestExceptionHandler.TRACE_ID_KEY))
        .code(String.valueOf(HttpStatus.INTERNAL_SERVER_ERROR))
        .message(message)
        .messageKey(message)
        .build();
    log.error("File at specified URL not found", exception);
    return new ResponseEntity<>(error, HttpStatus.INTERNAL_SERVER_ERROR);
  }

  @Override
  protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
      @Nonnull MaxUploadSizeExceededException ex, @Nonnull HttpHeaders headers,
      @Nonnull HttpStatusCode status, @Nonnull WebRequest request) {
    var message = String.format("The size of the uploaded file exceeds %sMB",
        digitalDocumentsProperties.getMaxFileSize().toMegabytes());
    var error = SystemErrorDto.builder()
        .traceId(MDC.get(BaseRestExceptionHandler.TRACE_ID_KEY))
        .code(FILE_SIZE_IS_TOO_LARGE_CODE)
        .message(message)
        .messageKey(message)
        .build();
    log.error("File size is too large", ex);
    return new ResponseEntity<>(error, HttpStatus.PAYLOAD_TOO_LARGE);
  }

  @ExceptionHandler(BatchFileMaxSizeException.class)
  public ResponseEntity<SystemErrorDto> handleBatchFileMaxSizeException(
      BatchFileMaxSizeException ex) {
    var error = SystemErrorDto.builder()
        .traceId(MDC.get(BaseRestExceptionHandler.TRACE_ID_KEY))
        .code(BATCH_FILE_SIZE_IS_TOO_LARGE_CODE)
        .message(ex.getMessage())
        .messageKey(ex.getMessage())
        .build();
    log.error("Total file size is too large", ex);
    return new ResponseEntity<>(error, HttpStatus.PAYLOAD_TOO_LARGE);
  }

  private Annotation getAnnotationFromConstraintViolationException(
      ConstraintViolationException exception) {
    var constraintViolations = exception.getConstraintViolations();
    if (constraintViolations != null && !constraintViolations.isEmpty()) {
      var next = constraintViolations.iterator().next();
      if (next != null && next.getConstraintDescriptor() != null) {
        return next.getConstraintDescriptor().getAnnotation();
      }
    }
    return null;
  }

  private String getConstraintMessage(ConstraintViolationException exception) {
    return exception.getConstraintViolations().stream().findFirst()
        .map(ConstraintViolation::getMessage).orElse("Constrain violation exception");
  }

  private Map<String, String> getSupportedExtensions() {
    return Map.of("supportedExtensions",
        StringUtils.join(DocumentConstants.SUPPORTED_EXTENSIONS, ", "));
  }
}
