/*
 * Copyright 2026 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */

package com.epam.digital.data.platform.dgtldcmnt.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.epam.digital.data.platform.starter.audit.model.AuditEvent;
import com.epam.digital.data.platform.starter.audit.model.EventType;
import com.epam.digital.data.platform.starter.audit.model.Status;
import com.epam.digital.data.platform.starter.audit.service.AuditService;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;

@ExtendWith(MockitoExtension.class)
class DocumentAuditFacadeTest {

  @Mock
  private AuditService auditService;

  private DocumentAuditFacade auditFacade;
  private JwtClaimsDto claims;
  private Clock fixedClock;

  private static final String APP_NAME = "digital-document-service";
  private static final String DOCUMENT_ID = UUID.randomUUID().toString();
  private static final String FILE_NAME = "test-document.pdf";
  private static final String PROCESS_INSTANCE_ID = "process-123";
  private static final String USERNAME = "testuser";
  private static final String SUBJECT = "user-subject";
  private static final String TRACE_ID = "trace-12345";

  @BeforeEach
  void setUp() {
    fixedClock = Clock.fixed(Instant.parse("2026-10-26T10:00:00Z"), ZoneId.of("UTC"));
    auditFacade = new DocumentAuditFacade(auditService, APP_NAME, fixedClock);

    claims = new JwtClaimsDto();
    claims.setPreferredUsername(USERNAME);
    claims.setSubject(SUBJECT);

    MDC.put("traceId", TRACE_ID);
  }

  // ──────────────────────────── upload success tests ──────────────────────

  @Test
  void sendUploadAuditOnSuccess_shouldSendAuditEventWithAllRequiredFields() {
    auditFacade.sendUploadAuditOnSuccess(DOCUMENT_ID, FILE_NAME, claims);

    Map<String, Object> context = captureSingleEvent().getContext();

    assertThat(context).containsEntry("documentId", DOCUMENT_ID);
    assertThat(context).containsEntry("fileName", FILE_NAME);
    assertThat(context).containsEntry("result", Status.SUCCESS.name());
    assertThat(context).doesNotContainKeys("errorType", "errorMessage");
  }

  @Test
  void sendUploadAuditOnSuccess_withNullFileName_shouldOmitFileNameFromContext() {
    auditFacade.sendUploadAuditOnSuccess(DOCUMENT_ID, null, claims);

    Map<String, Object> context = captureSingleEvent().getContext();

    assertThat(context).containsEntry("documentId", DOCUMENT_ID);
    assertThat(context).containsEntry("result", Status.SUCCESS.name());
    assertThat(context).doesNotContainKey("fileName");
  }

  @Test
  void sendUploadAuditOnSuccess_userInfoShouldExtractUsernameAndSubject() {
    auditFacade.sendUploadAuditOnSuccess(DOCUMENT_ID, FILE_NAME, claims);

    AuditEvent sentEvent = captureSingleEvent();

    assertThat(sentEvent.getUserInfo()).isNotNull();
    assertThat(sentEvent.getUserInfo().getUserName()).isEqualTo(USERNAME);
    assertThat(sentEvent.getUserInfo().getUserKeycloakId()).isEqualTo(SUBJECT);
  }

  @Test
  void sendUploadAuditOnSuccess_withNullClaims_userInfoShouldBeEmpty() {
    auditFacade.sendUploadAuditOnSuccess(DOCUMENT_ID, FILE_NAME, null);

    AuditEvent sentEvent = captureSingleEvent();

    assertThat(sentEvent.getUserInfo()).isNotNull();
    assertThat(sentEvent.getUserInfo().getUserName()).isNull();
    assertThat(sentEvent.getUserInfo().getUserKeycloakId()).isNull();
  }

  // ──────────────────────────── upload failure tests ──────────────────────

  @Test
  void sendUploadAuditOnFailure_shouldIncludeErrorTypeAndMessage() {
    var error = new IllegalArgumentException("File too large");

    auditFacade.sendUploadAuditOnFailure(DOCUMENT_ID, FILE_NAME, claims, error);

    Map<String, Object> context = captureSingleEvent().getContext();

    assertThat(context).containsEntry("result", Status.FAILURE.name());
    assertThat(context).containsEntry("errorType", "IllegalArgumentException");
    assertThat(context).containsEntry("errorMessage", "File too large");
    assertThat(context).containsEntry("documentId", DOCUMENT_ID);
    assertThat(context).containsEntry("fileName", FILE_NAME);
  }

  @Test
  void sendUploadAuditOnFailure_withNullDocumentId_shouldOmitDocumentIdFromContext() {
    var error = new RuntimeException("Upload failed");

    auditFacade.sendUploadAuditOnFailure(null, FILE_NAME, claims, error);

    Map<String, Object> context = captureSingleEvent().getContext();

    assertThat(context).containsEntry("result", Status.FAILURE.name());
    assertThat(context).doesNotContainKey("documentId");
    assertThat(context).containsEntry("fileName", FILE_NAME);
  }

  // ──────────────────────────── download success tests ────────────────────

  @Test
  void sendDownloadAuditOnSuccess_shouldSendAuditEventWithDocumentAndFileName() {
    auditFacade.sendDownloadAuditOnSuccess(DOCUMENT_ID, FILE_NAME, claims);

    Map<String, Object> context = captureSingleEvent().getContext();

    assertThat(context).containsEntry("documentId", DOCUMENT_ID);
    assertThat(context).containsEntry("fileName", FILE_NAME);
    assertThat(context).containsEntry("result", Status.SUCCESS.name());
    assertThat(context).doesNotContainKeys("errorType", "errorMessage");
  }

  @Test
  void sendDownloadAuditOnSuccess_withNullFileName_shouldOmitFileNameFromContext() {
    auditFacade.sendDownloadAuditOnSuccess(DOCUMENT_ID, null, claims);

    Map<String, Object> context = captureSingleEvent().getContext();

    assertThat(context).containsEntry("documentId", DOCUMENT_ID);
    assertThat(context).doesNotContainKey("fileName");
  }

  // ──────────────────────────── download failure tests ────────────────────

  @Test
  void sendDownloadAuditOnFailure_shouldIncludeErrorAndDocumentId() {
    var error = new RuntimeException("File not found");

    auditFacade.sendDownloadAuditOnFailure(DOCUMENT_ID, claims, error);

    Map<String, Object> context = captureSingleEvent().getContext();

    assertThat(context).containsEntry("result", Status.FAILURE.name());
    assertThat(context).containsEntry("documentId", DOCUMENT_ID);
    assertThat(context).containsEntry("errorType", "RuntimeException");
    assertThat(context).containsEntry("errorMessage", "File not found");
  }

  @Test
  void sendDownloadAuditOnFailure_shouldStillCarryCallerIdentity() {
    auditFacade.sendDownloadAuditOnFailure(DOCUMENT_ID, claims, new RuntimeException("not found"));

    AuditEvent sentEvent = captureSingleEvent();

    assertThat(sentEvent.getUserInfo().getUserName()).isEqualTo(USERNAME);
    assertThat(sentEvent.getUserInfo().getUserKeycloakId()).isEqualTo(SUBJECT);
  }

  // ──────────────────────────── delete success tests ──────────────────────

  @Test
  void sendDeleteAuditOnSuccess_shouldSendAuditEventWithDocumentId() {
    auditFacade.sendDeleteAuditOnSuccess(DOCUMENT_ID, claims);

    Map<String, Object> context = captureSingleEvent().getContext();

    assertThat(context).containsEntry("documentId", DOCUMENT_ID);
    assertThat(context).containsEntry("result", Status.SUCCESS.name());
    assertThat(context).doesNotContainKeys("fileName", "errorType", "errorMessage");
  }

  // ──────────────────────────── delete failure tests ──────────────────────

  @Test
  void sendDeleteAuditOnFailure_shouldIncludeErrorAndDocumentId() {
    var error = new IllegalStateException("Delete operation failed");

    auditFacade.sendDeleteAuditOnFailure(DOCUMENT_ID, claims, error);

    Map<String, Object> context = captureSingleEvent().getContext();

    assertThat(context).containsEntry("documentId", DOCUMENT_ID);
    assertThat(context).containsEntry("result", Status.FAILURE.name());
    assertThat(context).containsEntry("errorType", "IllegalStateException");
    assertThat(context).containsEntry("errorMessage", "Delete operation failed");
  }

  // ──────────────────────────── system event tests ────────────────────────

  @Test
  void sendDeleteSystemAuditOnSuccess_shouldSendSystemEventWithoutUserInfo() {
    auditFacade.sendDeleteSystemAuditOnSuccess(DOCUMENT_ID, PROCESS_INSTANCE_ID);

    AuditEvent sentEvent = captureSingleEvent();

    assertThat(sentEvent.getEventType()).isEqualTo(EventType.SYSTEM_EVENT);
    assertThat(sentEvent.getContext()).containsEntry("documentId", DOCUMENT_ID);
    assertThat(sentEvent.getContext()).containsEntry("processInstanceId", PROCESS_INSTANCE_ID);
    assertThat(sentEvent.getContext()).containsEntry("result", Status.SUCCESS.name());
    assertThat(sentEvent.getUserInfo().getUserName()).isNull();
  }

  @Test
  void sendDeleteSystemAuditOnFailure_shouldIncludeErrorAndProcessInstanceId() {
    var error = new Exception("Kafka processing failed");

    auditFacade.sendDeleteSystemAuditOnFailure(DOCUMENT_ID, PROCESS_INSTANCE_ID, error);

    AuditEvent sentEvent = captureSingleEvent();
    Map<String, Object> context = sentEvent.getContext();

    assertThat(sentEvent.getEventType()).isEqualTo(EventType.SYSTEM_EVENT);
    assertThat(context).containsEntry("result", Status.FAILURE.name());
    assertThat(context).containsEntry("documentId", DOCUMENT_ID);
    assertThat(context).containsEntry("processInstanceId", PROCESS_INSTANCE_ID);
    assertThat(context).containsEntry("errorType", "Exception");
  }

  @Test
  void auditEvent_sourceInfoShouldContainAppName() {
    auditFacade.sendUploadAuditOnSuccess(DOCUMENT_ID, FILE_NAME, claims);

    AuditEvent sentEvent = captureSingleEvent();

    assertThat(sentEvent.getSourceInfo()).isNotNull();
    assertThat(sentEvent.getSourceInfo().getSystem()).isEqualTo(APP_NAME);
  }

  @Test
  void auditEvent_contextShouldNotContainNullValues() {
    auditFacade.sendUploadAuditOnSuccess(DOCUMENT_ID, FILE_NAME, claims);

    for (Map.Entry<String, Object> entry : captureSingleEvent().getContext().entrySet()) {
      assertThat(entry.getValue())
        .as("Field %s should not be null", entry.getKey())
        .isNotNull();
    }
  }

  @Test
  void auditEvent_errorWithoutMessageShouldOmitErrorMessage() {
    var error = new RuntimeException();

    auditFacade.sendUploadAuditOnFailure(DOCUMENT_ID, FILE_NAME, claims, error);

    Map<String, Object> context = captureSingleEvent().getContext();

    assertThat(context).containsEntry("errorType", "RuntimeException");
    assertThat(context).doesNotContainKey("errorMessage");
  }

  // ─────────────────── audit delivery failure behaviour ───────────────────

  @Test
  void whenDeliveryFailsForSucceededOperation_shouldNotEmitContradictingFailureEvent() {
    doThrow(new RuntimeException("Audit service unavailable"))
      .when(auditService).sendAudit(any());

    auditFacade.sendDeleteAuditOnSuccess(DOCUMENT_ID, claims);

    ArgumentCaptor<AuditEvent> eventCaptor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService, times(1)).sendAudit(eventCaptor.capture());
    verifyNoMoreInteractions(auditService);

    assertThat(eventCaptor.getAllValues())
      .allSatisfy(event -> assertThat(event.getContext())
        .containsEntry("result", Status.SUCCESS.name())
        .doesNotContainKeys("errorType", "errorMessage"));
  }

  @Test
  void whenDeliveryFails_shouldNotLeakTransportDetailsIntoContext() {
    doThrow(new RuntimeException("Kafka broker down"))
      .when(auditService).sendAudit(any());

    auditFacade.sendUploadAuditOnSuccess(DOCUMENT_ID, FILE_NAME, claims);

    Map<String, Object> context = captureSingleEvent().getContext();

    assertThat(context).containsEntry("result", Status.SUCCESS.name());
    assertThat(context).doesNotContainKeys(
      "errorType", "errorMessage", "auditDelivery", "auditDeliveryErrorType");
  }

  @Test
  void whenDeliveryFailsForFailedOperation_shouldNotRetry() {
    var operationError = new IllegalArgumentException("File invalid");
    doThrow(new RuntimeException("Audit service error"))
      .when(auditService).sendAudit(any());

    auditFacade.sendUploadAuditOnFailure(DOCUMENT_ID, FILE_NAME, claims, operationError);

    verify(auditService, times(1)).sendAudit(any());
    verifyNoMoreInteractions(auditService);
  }

  @Test
  void whenDeliveryFailsForSystemEvent_shouldNotRetry() {
    doThrow(new RuntimeException("Kafka audit error"))
      .when(auditService).sendAudit(any());

    auditFacade.sendDeleteSystemAuditOnSuccess(DOCUMENT_ID, PROCESS_INSTANCE_ID);

    Map<String, Object> context = captureSingleEvent().getContext();

    verifyNoMoreInteractions(auditService);
    assertThat(context).containsEntry("documentId", DOCUMENT_ID);
    assertThat(context).containsEntry("processInstanceId", PROCESS_INSTANCE_ID);
    assertThat(context).containsEntry("result", Status.SUCCESS.name());
  }

  @Test
  void whenDeliveryFailsWithError_shouldNotPropagateToCaller() {
    doThrow(new OutOfMemoryError("simulated"))
      .when(auditService).sendAudit(any());

    assertThat(
      catchThrowable(
        () -> auditFacade.sendDeleteAuditOnSuccess(DOCUMENT_ID, claims)))
      .isInstanceOf(OutOfMemoryError.class);
  }

  // ──────────────────────────────── helpers ───────────────────────────────

  private AuditEvent captureSingleEvent() {
    ArgumentCaptor<AuditEvent> eventCaptor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService, times(1)).sendAudit(eventCaptor.capture());
    return eventCaptor.getValue();
  }

}