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

package com.epam.digital.data.platform.dgtldcmnt.service;

import com.epam.digital.data.platform.bpms.client.ProcessInstanceRestClient;
import com.epam.digital.data.platform.starter.security.jwt.TokenParser;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Verifies that the caller has access to a runtime process instance before allowing file upload.
 *
 * <p>Admin realm tokens (identified by the Keycloak issuer URL) bypass the BPMS check.
 * For all other tokens, the check is delegated to BPMS via {@link ProcessInstanceRestClient}:
 * a 200 response allows the operation; 403 raises
 * {@link com.epam.digital.data.platform.bpms.client.exception.AuthorizationException}
 * and 404 raises
 * {@link com.epam.digital.data.platform.bpms.client.exception.NotFoundException}.
 */
@Service
@RequiredArgsConstructor
public class ProcessInstanceAccessService {

  @Value("${bpms.admin-issuer}")
  private String adminIssuer;

  private final ProcessInstanceRestClient processInstanceRestClient;
  private final TokenParser tokenParser;

  /**
   * Checks whether the caller identified by {@code accessToken} has access to the process
   * instance identified by {@code processInstanceId}.
   *
   * <p>Admin realm tokens skip the remote call entirely. All other tokens are forwarded to BPMS;
   * if BPMS returns 403 or 404 the corresponding exception propagates to the caller.
   *
   * @param processInstanceId the runtime process instance ID (equals {@code Application-Id})
   * @param accessToken       the caller's JWT forwarded from the originating request
   * @throws com.epam.digital.data.platform.bpms.client.exception.AuthorizationException
   *     when BPMS returns 403
   * @throws com.epam.digital.data.platform.bpms.client.exception.NotFoundException
   *     when BPMS returns 404
   */
  public void checkAccess(String processInstanceId, String accessToken) {
    if (isAdminToken(accessToken)) {
      return;
    }
    processInstanceRestClient.getProcessInstanceById(accessToken, processInstanceId);
  }

  private boolean isAdminToken(String accessToken) {
    return tokenParser.parseClaims(accessToken).getIssuer().equals(adminIssuer);
  }
}
