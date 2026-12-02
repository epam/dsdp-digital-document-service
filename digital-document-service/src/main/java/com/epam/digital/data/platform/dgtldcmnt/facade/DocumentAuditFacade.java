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

package com.epam.digital.data.platform.dgtldcmnt.facade;

import com.epam.digital.data.platform.starter.audit.model.AuditSourceInfo;
import com.epam.digital.data.platform.starter.audit.model.AuditUserInfo;
import com.epam.digital.data.platform.starter.audit.model.EventType;
import com.epam.digital.data.platform.starter.audit.model.Status;
import com.epam.digital.data.platform.starter.audit.service.AbstractAuditFacade;
import com.epam.digital.data.platform.starter.audit.service.AuditService;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Audit facade for digital document operations.
 */
@Slf4j
public class DocumentAuditFacade extends AbstractAuditFacade {

  // ── event name constants ─────────────────────────────────────────────────
  public static final String EVENT_UPLOAD_DOCUMENT = "UPLOAD_DOCUMENT";
  public static final String EVENT_DOWNLOAD_DOCUMENT = "DOWNLOAD_DOCUMENT";
  public static final String EVENT_DELETE_DOCUMENT = "DELETE_DOCUMENT";
  public static final String EVENT_SYSTEM_DELETE = "DOCUMENT_DELETE";

  // ── payload field names ──────────────────────────────────────────────────
  private static final String FIELD_DOCUMENT_ID = "documentId";
  private static final String FIELD_FILE_NAME = "fileName";
  private static final String FIELD_PROCESS_INSTANCE_ID = "processInstanceId";
  private static final String FIELD_RESULT = "result";
  private static final String FIELD_ERROR_TYPE = "errorType";
  private static final String FIELD_ERROR_MESSAGE = "errorMessage";
  private static final String FIELD_ACTION_TIME = "actionTime";

  // ── MDC keys ─────────────────────────────────────────────────────────────
  private static final String MDC_TRACE_ID_HEADER = "traceId";

  /** UTC clock supplied by the platform; {@code actionTime} is therefore in UTC. */
  private final Clock clock;
  private final AuditSourceInfo sourceInfo;

  public DocumentAuditFacade(AuditService auditService, String appName, Clock clock) {
    super(auditService, appName, clock);
    this.clock = clock;
    this.sourceInfo = AuditSourceInfo.AuditSourceInfoBuilder
      .anAuditSourceInfo()
      .system(appName)
      .build();
  }

  // ─────────────────────────────── user actions ───────────────────────────

  /**
   * Sends a SUCCESS audit event for a document upload.
   *
   * @param documentId the identifier of the uploaded document
   * @param fileName   the original file name, may be {@code null}
   * @param claims     parsed JWT claims of the caller, may be {@code null}
   */
  public void sendUploadAuditOnSuccess(String documentId, String fileName, JwtClaimsDto claims) {
    doSend(EVENT_UPLOAD_DOCUMENT, EventType.USER_ACTION,
      buildDetails(documentId, fileName, null), claims, null);
  }

  /**
   * Sends a FAILURE audit event for a document upload.
   *
   * @param documentId the identifier of the document, may be {@code null} if not yet assigned
   * @param fileName   the original file name, may be {@code null}
   * @param claims     parsed JWT claims of the caller, may be {@code null}
   * @param error      the error that caused the failure
   */
  public void sendUploadAuditOnFailure(String documentId, String fileName, JwtClaimsDto claims,
                                       Throwable error) {
    doSend(EVENT_UPLOAD_DOCUMENT, EventType.USER_ACTION,
      buildDetails(documentId, fileName, null), claims, error);
  }

  /**
   * Sends a SUCCESS audit event for a document download.
   *
   * @param documentId the identifier of the downloaded document
   * @param fileName   the resolved file name, may be {@code null}
   * @param claims     parsed JWT claims of the caller, may be {@code null}
   */
  public void sendDownloadAuditOnSuccess(String documentId, String fileName, JwtClaimsDto claims) {
    doSend(EVENT_DOWNLOAD_DOCUMENT, EventType.USER_ACTION,
      buildDetails(documentId, fileName, null), claims, null);
  }

  /**
   * Sends a FAILURE audit event for a document download.
   *
   * @param documentId the identifier of the requested document
   * @param claims     parsed JWT claims of the caller, may be {@code null}
   * @param error      the error that caused the failure
   */
  public void sendDownloadAuditOnFailure(String documentId, JwtClaimsDto claims, Throwable error) {
    doSend(EVENT_DOWNLOAD_DOCUMENT, EventType.USER_ACTION,
      buildDetails(documentId, null, null), claims, error);
  }

  /**
   * Sends a SUCCESS audit event for a user-initiated document deletion.
   *
   * @param documentId the identifier of the deleted document
   * @param claims     parsed JWT claims of the caller, may be {@code null}
   */
  public void sendDeleteAuditOnSuccess(String documentId, JwtClaimsDto claims) {
    doSend(EVENT_DELETE_DOCUMENT, EventType.USER_ACTION,
      buildDetails(documentId, null, null), claims, null);
  }

  /**
   * Sends a FAILURE audit event for a user-initiated document deletion.
   *
   * @param documentId the identifier of the document that failed to be deleted
   * @param claims     parsed JWT claims of the caller, may be {@code null}
   * @param error      the error that caused the failure
   */
  public void sendDeleteAuditOnFailure(String documentId, JwtClaimsDto claims, Throwable error) {
    doSend(EVENT_DELETE_DOCUMENT, EventType.USER_ACTION,
      buildDetails(documentId, null, null), claims, error);
  }

  // ───────────────────────── system (kafka-driven) events ─────────────────

  /**
   * Emits a {@link EventType#SYSTEM_EVENT} audit record for a Kafka-driven file deletion
   * (success path). User info is intentionally empty — no HTTP/user context is available.
   *
   * @param documentId        the identifier of the deleted file
   * @param processInstanceId the process instance that triggered the cleanup
   */
  public void sendDeleteSystemAuditOnSuccess(String documentId, String processInstanceId) {
    doSend(EVENT_SYSTEM_DELETE, EventType.SYSTEM_EVENT,
      buildDetails(documentId, null, processInstanceId), null, null);
  }

  /**
   * Emits a {@link EventType#SYSTEM_EVENT} audit record for a Kafka-driven file deletion
   * (failure path). User info is intentionally empty — no HTTP/user context is available.
   *
   * @param documentId        the identifier of the file that failed to be deleted
   * @param processInstanceId the process instance that triggered the cleanup
   * @param error             the error that caused the failure
   */
  public void sendDeleteSystemAuditOnFailure(String documentId, String processInstanceId,
                                             Throwable error) {
    doSend(EVENT_SYSTEM_DELETE, EventType.SYSTEM_EVENT,
      buildDetails(documentId, null, processInstanceId), null, error);
  }

  // ───────────────────────────── internals ────────────────────────────────

  /**
   * Builds and sends the audit event. {@code operationError} determines the recorded result:
   * {@code null} means the business operation succeeded (SUCCESS), otherwise FAILURE with
   * {@code errorType}/{@code errorMessage} added to the context.
   *
   * <p>If the event cannot be built or delivered, the failure is logged
   */
  private void doSend(String actionName, EventType eventType, Map<String, Object> details,
                      JwtClaimsDto claims, Throwable operationError) {
    try {
      var status = statusOf(operationError);
      var context = new HashMap<>(details);
      context.put(FIELD_RESULT, status.name());
      putError(context, operationError);

      var event = createBaseAuditEvent(eventType, actionName, MDC.get(MDC_TRACE_ID_HEADER))
        .setSourceInfo(sourceInfo)
        .setUserInfo(extractUserInfo(eventType, claims))
        .setContext(context)
        .build();

      auditService.sendAudit(event);
      log.debug("Audit event sent: action={}, result={}", actionName, status);
    } catch (Exception e) {
      log.error("Failed to send audit event: {} — {}", actionName, e.getMessage(), e);
    }
  }

  private Map<String, Object> buildDetails(String documentId, String fileName,
                                           String processInstanceId) {
    var details = new HashMap<String, Object>();
    putIfNotNull(details, FIELD_DOCUMENT_ID, documentId);
    putIfNotNull(details, FIELD_FILE_NAME, fileName);
    putIfNotNull(details, FIELD_PROCESS_INSTANCE_ID, processInstanceId);
    details.put(FIELD_ACTION_TIME, LocalDateTime.now(clock).toString());
    return details;
  }

  private static void putError(Map<String, Object> ctx, Throwable error) {
    if (error == null) {
      return;
    }
    ctx.put(FIELD_ERROR_TYPE, error.getClass().getSimpleName());
    putIfNotNull(ctx, FIELD_ERROR_MESSAGE, error.getMessage());
  }

  private static void putIfNotNull(Map<String, Object> ctx, String key, Object value) {
    if (value != null) {
      ctx.put(key, value);
    }
  }

  private static Status statusOf(Throwable error) {
    return error == null ? Status.SUCCESS : Status.FAILURE;
  }

  private static AuditUserInfo extractUserInfo(EventType eventType, JwtClaimsDto claims) {
    if (claims == null) {
      if (eventType == EventType.USER_ACTION) {
        log.warn("No JWT claims available for USER_ACTION audit event — sending empty user info");
      }
      return new AuditUserInfo();
    }
    return new AuditUserInfo(claims.getPreferredUsername(), claims.getSubject());
  }
}