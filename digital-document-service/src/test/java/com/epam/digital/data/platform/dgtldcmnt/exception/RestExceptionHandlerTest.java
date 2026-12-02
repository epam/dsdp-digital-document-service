/*
 * Copyright 2026 EPAM Systems.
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.epam.digital.data.platform.dgtldcmnt.config.DigitalDocumentsConfigurationProperties;
import com.epam.digital.data.platform.dgtldcmnt.constant.DocumentConstants;
import com.epam.digital.data.platform.dgtldcmnt.util.unit.FractionalDataSize;
import com.epam.digital.data.platform.dgtldcmnt.validator.AllowedUploadedDocument;
import com.epam.digital.data.platform.dgtldcmnt.validator.ValidatedRemoteFileLocation;
import com.epam.digital.data.platform.integration.formprovider.exception.BatchFileMaxSizeException;
import com.epam.digital.data.platform.starter.errorhandling.BaseRestExceptionHandler;
import com.epam.digital.data.platform.starter.errorhandling.dto.SystemErrorDto;
import com.epam.digital.data.platform.starter.errorhandling.dto.ValidationErrorDto;
import com.epam.digital.data.platform.storage.file.exception.FileNotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.UnsupportedMediaTypeStatusException;

@ExtendWith(MockitoExtension.class)
class RestExceptionHandlerTest {

  @Mock
  private DigitalDocumentsConfigurationProperties digitalDocumentsProperties;

  @InjectMocks
  private RestExceptionHandler exceptionHandler;

  private static final String TRACE_ID = "traceId";
  private static final Map<String, String> SUPPORTED_EXTENSIONS_MAP =
      Map.of("supportedExtensions", StringUtils.join(DocumentConstants.SUPPORTED_EXTENSIONS, ", "));

  @BeforeEach
  void setUp() {
    MDC.put(BaseRestExceptionHandler.TRACE_ID_KEY, TRACE_ID);
  }

  @Test
  void handleJakartaValidationException_generic() {
    var ex = new jakarta.validation.ValidationException("validation failed");

    var response = exceptionHandler.handleJakartaValidationException(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(response.getBody()).isEqualTo(ValidationErrorDto.builder()
        .traceId(TRACE_ID)
        .code(String.valueOf(HttpStatus.UNPROCESSABLE_ENTITY.value()))
        .message(HttpStatus.UNPROCESSABLE_ENTITY.getReasonPhrase())
        .messageKey("validation failed")
        .build());
  }

  @Test
  void handleJakartaValidationException_withUnsupportedMediaTypeCause() {
    var cause = new UnsupportedMediaTypeStatusException("Unsupported type");
    var ex = new jakarta.validation.ValidationException(cause);

    var response = exceptionHandler.handleJakartaValidationException(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    assertThat(response.getBody()).isEqualTo(ValidationErrorDto.builder()
        .traceId(TRACE_ID)
        .code(String.valueOf(HttpStatus.UNSUPPORTED_MEDIA_TYPE.value()))
        .message(HttpStatus.UNSUPPORTED_MEDIA_TYPE.getReasonPhrase())
        .messageKey(cause.getReason())
        .messageParameters(SUPPORTED_EXTENSIONS_MAP)
        .build());
  }

  @Test
  void handleDocumentNotFound() {
    var ex = new FileNotFoundException(List.of("document.pdf"));

    var response = exceptionHandler.handleDocumentNotFound(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(response.getBody()).isEqualTo(SystemErrorDto.builder()
        .traceId(TRACE_ID)
        .code(String.valueOf(HttpStatus.NOT_FOUND.value()))
        .message(ex.getMessage())
        .messageKey(ex.getMessage())
        .build());
  }

  @Test
  void handleUnsupportedMediaTypeStatusException() {
    var ex = new UnsupportedMediaTypeStatusException("unsupported");

    var response = exceptionHandler.handleUnsupportedMediaTypeStatusException(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    assertThat(response.getBody()).isEqualTo(SystemErrorDto.builder()
        .traceId(TRACE_ID)
        .code(String.valueOf(HttpStatus.UNSUPPORTED_MEDIA_TYPE.value()))
        .message(ex.getMessage())
        .messageKey(ex.getReason())
        .messageParameters(SUPPORTED_EXTENSIONS_MAP)
        .build());
  }

  @Test
  @SuppressWarnings("unchecked")
  void handleJakartaConstraintViolationException_withAllowedUploadedDocumentAnnotation() {
    var allowedUploadedDocument = mock(AllowedUploadedDocument.class);
    var constraintDescriptor = mock(jakarta.validation.metadata.ConstraintDescriptor.class);
    ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
    Mockito.when(constraintDescriptor.getAnnotation()).thenReturn(allowedUploadedDocument);
    Mockito.when(violation.getConstraintDescriptor()).thenReturn(constraintDescriptor);
    Mockito.when(violation.getMessage()).thenReturn("file.validation.exception.unmatched-type");

    var exception = new ConstraintViolationException("Constraint violated", Set.of(violation));

    var response = exceptionHandler.handleJakartaConstraintViolationException(exception);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(response.getBody()).isEqualTo(SystemErrorDto.builder()
        .traceId(TRACE_ID)
        .code(HttpStatus.UNPROCESSABLE_ENTITY.getReasonPhrase())
        .message(exception.getMessage())
        .messageKey("file.validation.exception.unmatched-type")
        .messageParameters(SUPPORTED_EXTENSIONS_MAP)
        .build());
  }

  @Test
  @SuppressWarnings("unchecked")
  void handleJakartaConstraintViolationException_withRemoteFileLocationAnnotation() {
    var remoteFileLocation = mock(ValidatedRemoteFileLocation.class);
    var constraintDescriptor = mock(jakarta.validation.metadata.ConstraintDescriptor.class);
    ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
    Mockito.when(constraintDescriptor.getAnnotation()).thenReturn(remoteFileLocation);
    Mockito.when(violation.getConstraintDescriptor()).thenReturn(constraintDescriptor);
    Mockito.when(violation.getMessage()).thenReturn("Remote file location address is not allowed");

    var exception = new ConstraintViolationException("Constraint violated", Set.of(violation));

    var response = exceptionHandler.handleJakartaConstraintViolationException(exception);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(response.getBody()).isEqualTo(SystemErrorDto.builder()
        .traceId(TRACE_ID)
        .code(HttpStatus.UNPROCESSABLE_ENTITY.getReasonPhrase())
        .message(exception.getMessage())
        .messageKey("Remote file location address is not allowed")
        .build());
  }

  @Test
  @SuppressWarnings("unchecked")
  void handleJakartaConstraintViolationException_withOtherAnnotation() {
    var otherAnnotation = mock(java.lang.annotation.Annotation.class);
    var constraintDescriptor = mock(jakarta.validation.metadata.ConstraintDescriptor.class);
    ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
    Mockito.when(constraintDescriptor.getAnnotation()).thenReturn(otherAnnotation);
    Mockito.when(violation.getConstraintDescriptor()).thenReturn(constraintDescriptor);

    var exception = new ConstraintViolationException("Some constraint violation", Set.of(violation));

    var response = exceptionHandler.handleJakartaConstraintViolationException(exception);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(response.getBody()).isEqualTo(SystemErrorDto.builder()
        .traceId(TRACE_ID)
        .code(HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase())
        .message(exception.getMessage())
        .build());
  }

  @Test
  void handleJakartaConstraintViolationException_withNullConstraintViolations() {
    var exception = new ConstraintViolationException("Some constraint violation", null);

    var response = exceptionHandler.handleJakartaConstraintViolationException(exception);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(response.getBody()).isEqualTo(SystemErrorDto.builder()
        .traceId(TRACE_ID)
        .code(HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase())
        .message(exception.getMessage())
        .build());
  }

  @Test
  void handleFileNotFoundException() {
    var ex = new java.io.FileNotFoundException("http://example.com/file.pdf");

    var response = exceptionHandler.handleFileNotFoundException(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    var expectedMessage = "The file could not be found at the provided URL http://example.com/file.pdf";
    assertThat(response.getBody()).isEqualTo(SystemErrorDto.builder()
        .traceId(TRACE_ID)
        .code(String.valueOf(HttpStatus.INTERNAL_SERVER_ERROR))
        .message(expectedMessage)
        .messageKey(expectedMessage)
        .build());
  }

  @Test
  void handleMaxUploadSizeExceededException() {
    var maxFileSize = FractionalDataSize.parse("10MB");
    Mockito.when(digitalDocumentsProperties.getMaxFileSize()).thenReturn(maxFileSize);

    var response = exceptionHandler.handleMaxUploadSizeExceededException(
        new MaxUploadSizeExceededException(maxFileSize.toBytes()),
        HttpHeaders.EMPTY,
        HttpStatus.PAYLOAD_TOO_LARGE,
        mock(WebRequest.class));

    assertThat(response).isNotNull();
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
    var expectedMessage = String.format("The size of the uploaded file exceeds %sMB",
        maxFileSize.toMegabytes());
    assertThat(response.getBody()).isEqualTo(SystemErrorDto.builder()
        .traceId(TRACE_ID)
        .code("FILE_SIZE_IS_TOO_LARGE")
        .message(expectedMessage)
        .messageKey(expectedMessage)
        .build());
  }

  @Test
  void handleBatchFileMaxSizeException() {
    var ex = new BatchFileMaxSizeException("Total batch size exceeds limit");

    var response = exceptionHandler.handleBatchFileMaxSizeException(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
    assertThat(response.getBody()).isEqualTo(SystemErrorDto.builder()
        .traceId(TRACE_ID)
        .code("BATCH_FILE_SIZE_IS_TOO_LARGE")
        .message("Total batch size exceeds limit")
        .messageKey("Total batch size exceeds limit")
        .build());
  }
}

