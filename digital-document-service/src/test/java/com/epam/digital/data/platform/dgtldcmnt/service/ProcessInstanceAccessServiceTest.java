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

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.bpms.client.ProcessInstanceRestClient;
import com.epam.digital.data.platform.bpms.client.exception.AuthorizationException;
import com.epam.digital.data.platform.bpms.client.exception.NotFoundException;
import com.epam.digital.data.platform.starter.errorhandling.dto.SystemErrorDto;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import com.epam.digital.data.platform.starter.security.jwt.TokenParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProcessInstanceAccessServiceTest {

  private static final String PROCESS_INSTANCE_ID = "test-process-id";
  private static final String ACCESS_TOKEN = "test-access-token";
  private static final String ADMIN_ISSUER = "https://keycloak.example.com/realms/admin";
  private static final String USER_ISSUER = "https://keycloak.example.com/realms/mygov-biz";

  @Mock
  private ProcessInstanceRestClient processInstanceRestClient;
  @Mock
  private TokenParser tokenParser;

  @InjectMocks
  private ProcessInstanceAccessService service;

  @BeforeEach
  void setUp() {
    ReflectionTestUtils.setField(service, "adminIssuer", ADMIN_ISSUER);
  }

  @Test
  void checkAccess_shouldSkipBpmsCheck_whenAdminToken() {
    var claims = new JwtClaimsDto();
    claims.issuer(ADMIN_ISSUER);
    when(tokenParser.parseClaims(ACCESS_TOKEN)).thenReturn(claims);

    service.checkAccess(PROCESS_INSTANCE_ID, ACCESS_TOKEN);

    verify(processInstanceRestClient, never()).getProcessInstanceById(ACCESS_TOKEN, PROCESS_INSTANCE_ID);
  }

  @Test
  void checkAccess_shouldCallBpms_whenUserToken() {
    var claims = new JwtClaimsDto();
    claims.issuer(USER_ISSUER);
    when(tokenParser.parseClaims(ACCESS_TOKEN)).thenReturn(claims);

    service.checkAccess(PROCESS_INSTANCE_ID, ACCESS_TOKEN);

    verify(processInstanceRestClient).getProcessInstanceById(ACCESS_TOKEN, PROCESS_INSTANCE_ID);
  }

  @Test
  void checkAccess_shouldPropagateAuthorizationException() {
    var claims = new JwtClaimsDto();
    claims.issuer(USER_ISSUER);
    when(tokenParser.parseClaims(ACCESS_TOKEN)).thenReturn(claims);
    when(processInstanceRestClient.getProcessInstanceById(ACCESS_TOKEN, PROCESS_INSTANCE_ID))
        .thenThrow(new AuthorizationException(new SystemErrorDto()));

    assertThatThrownBy(() -> service.checkAccess(PROCESS_INSTANCE_ID, ACCESS_TOKEN))
        .isInstanceOf(AuthorizationException.class);
  }

  @Test
  void checkAccess_shouldPropagateNotFoundException() {
    var claims = new JwtClaimsDto();
    claims.issuer(USER_ISSUER);
    when(tokenParser.parseClaims(ACCESS_TOKEN)).thenReturn(claims);
    when(processInstanceRestClient.getProcessInstanceById(ACCESS_TOKEN, PROCESS_INSTANCE_ID))
        .thenThrow(new NotFoundException(new SystemErrorDto()));

    assertThatThrownBy(() -> service.checkAccess(PROCESS_INSTANCE_ID, ACCESS_TOKEN))
        .isInstanceOf(NotFoundException.class);
  }
}
