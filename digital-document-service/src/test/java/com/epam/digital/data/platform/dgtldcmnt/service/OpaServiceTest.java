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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.dgtldcmnt.config.OpaPolicyMetadataProperties;
import com.epam.digital.data.platform.dgtldcmnt.dto.OpaRequest;
import com.epam.digital.data.platform.dgtldcmnt.dto.OpaResponse;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ExtendWith(MockitoExtension.class)
class OpaServiceTest {

  private static final String OPA_URL = "http://opa-service:8181";
  private static final String OPA_PATH = "/v1/data/http/allow";

  @Mock
  private RestTemplate restTemplate;

  @Spy
  private JsonMapper jsonMapper;

  @Mock
  private OpaPolicyMetadataProperties opaPolicyMetadataProperties;

  @InjectMocks
  private OpaService opaService;

  @BeforeEach
  void setUp() {
    ReflectionTestUtils.setField(opaService, "url", OPA_URL);
    ReflectionTestUtils.setField(opaService, "path", OPA_PATH);
  }

  @Test
  void isAllowed_shouldReturnTrueWhenOpaAllowsAccess() {
    // Given
    var documentMetadata = Map.of(
        "doc_owner_id", "1234567890",
        "doc_owner_edrpou", "12345678"
    );

    var userClaims = createJwtClaims(Map.of(
        "drfo", "1234567890",
        "edrpou", "12345678"
    ));

    var opaResponse = createOpaResponse(true);

    when(opaPolicyMetadataProperties.getDocumentFields())
        .thenReturn(List.of("doc_owner_id", "doc_owner_edrpou"));
    when(opaPolicyMetadataProperties.getRequestMap())
        .thenReturn(Map.of(
            "request_user_drfo", "/drfo",
            "request_user_edrpou", "/edrpou"
        ));
    when(restTemplate.postForObject(eq(OPA_URL + OPA_PATH), any(OpaRequest.class), eq(OpaResponse.class)))
        .thenReturn(opaResponse);

    // When
    var result = opaService.isAllowed(documentMetadata, userClaims, opaPolicyMetadataProperties);

    // Then
    assertThat(result).isTrue();
    verify(restTemplate).postForObject(eq(OPA_URL + OPA_PATH), any(OpaRequest.class), eq(OpaResponse.class));
  }

  @Test
  void isAllowed_shouldThrowAccessDeniedExceptionWhenOpaDenieAccess() {
    // Given
    var documentMetadata = Map.of(
        "doc_owner_id", "1234567890"
    );

    var userClaims = createJwtClaims(Map.of(
        "drfo", "0987654321"
    ));

    var opaResponse = createOpaResponse(false);

    when(opaPolicyMetadataProperties.getDocumentFields())
        .thenReturn(List.of("doc_owner_id"));
    when(opaPolicyMetadataProperties.getRequestMap())
        .thenReturn(Map.of("request_user_drfo", "/drfo"));
    when(restTemplate.postForObject(eq(OPA_URL + OPA_PATH), any(OpaRequest.class), eq(OpaResponse.class)))
        .thenReturn(opaResponse);

    // When & Then
    assertThatThrownBy(() -> opaService.isAllowed(documentMetadata, userClaims, opaPolicyMetadataProperties))
        .isInstanceOf(AccessDeniedException.class)
        .hasMessageContaining("Current user doesn't have permission to manage the document");
  }

  @Test
  void isAllowed_shouldThrowAccessDeniedExceptionWhenOpaResponseIsNull() {
    // Given
    var documentMetadata = Map.of("doc_owner_id", "1234567890");
    var userClaims = createJwtClaims(Map.of("drfo", "1234567890"));

    when(opaPolicyMetadataProperties.getDocumentFields())
        .thenReturn(List.of("doc_owner_id"));
    when(opaPolicyMetadataProperties.getRequestMap())
        .thenReturn(Map.of("request_user_drfo", "/drfo"));
    when(restTemplate.postForObject(eq(OPA_URL + OPA_PATH), any(OpaRequest.class), eq(OpaResponse.class)))
        .thenReturn(null);

    // When & Then
    assertThatThrownBy(() -> opaService.isAllowed(documentMetadata, userClaims, opaPolicyMetadataProperties))
        .isInstanceOf(AccessDeniedException.class)
        .hasMessageContaining("Current user doesn't have permission to manage the document");
  }

  @Test
  void isAllowed_shouldIncludeAllDocumentFieldsInRequest() {
    // Given
    var documentMetadata = Map.of(
        "doc_owner_id", "1234567890",
        "doc_owner_edrpou", "12345678",
        "shared_with_system", "external-system"
    );

    var userClaims = createJwtClaims(Map.of("drfo", "1234567890"));

    var opaResponse = createOpaResponse(true);

    when(opaPolicyMetadataProperties.getDocumentFields())
        .thenReturn(List.of("doc_owner_id", "doc_owner_edrpou", "shared_with_system"));
    when(opaPolicyMetadataProperties.getRequestMap())
        .thenReturn(Map.of("request_user_drfo", "/drfo"));
    when(restTemplate.postForObject(eq(OPA_URL + OPA_PATH), any(OpaRequest.class), eq(OpaResponse.class)))
        .thenReturn(opaResponse);

    // When
    opaService.isAllowed(documentMetadata, userClaims, opaPolicyMetadataProperties);

    // Then
    var requestCaptor = ArgumentCaptor.forClass(OpaRequest.class);
    verify(restTemplate).postForObject(eq(OPA_URL + OPA_PATH), requestCaptor.capture(), eq(OpaResponse.class));

    var capturedRequest = requestCaptor.getValue();
    assertThat(capturedRequest.getInput())
        .containsEntry("doc_owner_id", "1234567890")
        .containsEntry("doc_owner_edrpou", "12345678")
        .containsEntry("shared_with_system", "external-system")
        .containsEntry("request_user_drfo", "1234567890");
  }

  @Test
  void isAllowed_shouldIncludeAllRequestMappingsInRequest() {
    // Given
    var documentMetadata = Map.of("doc_owner_id", "1234567890");

    var userClaims = createJwtClaims(Map.of(
        "drfo", "1234567890",
        "edrpou", "12345678",
        "fullName", "John Doe"
    ));

    var opaResponse = createOpaResponse(true);

    when(opaPolicyMetadataProperties.getDocumentFields())
        .thenReturn(List.of("doc_owner_id"));
    when(opaPolicyMetadataProperties.getRequestMap())
        .thenReturn(Map.of(
            "request_user_drfo", "/drfo",
            "request_user_edrpou", "/edrpou",
            "request_user_name", "/fullName"
        ));
    when(restTemplate.postForObject(eq(OPA_URL + OPA_PATH), any(OpaRequest.class), eq(OpaResponse.class)))
        .thenReturn(opaResponse);

    // When
    opaService.isAllowed(documentMetadata, userClaims, opaPolicyMetadataProperties);

    // Then
    var requestCaptor = ArgumentCaptor.forClass(OpaRequest.class);
    verify(restTemplate).postForObject(eq(OPA_URL + OPA_PATH), requestCaptor.capture(), eq(OpaResponse.class));

    var capturedRequest = requestCaptor.getValue();
    assertThat(capturedRequest.getInput())
        .containsEntry("doc_owner_id", "1234567890")
        .containsEntry("request_user_drfo", "1234567890")
        .containsEntry("request_user_edrpou", "12345678")
        .containsEntry("request_user_name", "John Doe");
  }

  @Test
  void isAllowed_shouldSkipNullValuesInDocumentMetadata() {
    // Given
    var documentMetadata = new HashMap<String, String>();
    documentMetadata.put("doc_owner_id", "1234567890");
    documentMetadata.put("doc_owner_edrpou", null);

    var userClaims = createJwtClaims(Map.of("drfo", "1234567890"));

    var opaResponse = createOpaResponse(true);

    when(opaPolicyMetadataProperties.getDocumentFields())
        .thenReturn(List.of("doc_owner_id", "doc_owner_edrpou"));
    when(opaPolicyMetadataProperties.getRequestMap())
        .thenReturn(Map.of("request_user_drfo", "/drfo"));
    when(restTemplate.postForObject(eq(OPA_URL + OPA_PATH), any(OpaRequest.class), eq(OpaResponse.class)))
        .thenReturn(opaResponse);

    // When
    opaService.isAllowed(documentMetadata, userClaims, opaPolicyMetadataProperties);

    // Then
    var requestCaptor = ArgumentCaptor.forClass(OpaRequest.class);
    verify(restTemplate).postForObject(eq(OPA_URL + OPA_PATH), requestCaptor.capture(), eq(OpaResponse.class));

    var capturedRequest = requestCaptor.getValue();
    assertThat(capturedRequest.getInput())
        .containsEntry("doc_owner_id", "1234567890")
        .doesNotContainKey("doc_owner_edrpou");
  }

  @Test
  void isAllowed_shouldSkipEmptyValuesInDocumentMetadata() {
    // Given
    var documentMetadata = Map.of(
        "doc_owner_id", "1234567890",
        "doc_owner_edrpou", ""
    );

    var userClaims = createJwtClaims(Map.of("drfo", "1234567890"));

    var opaResponse = createOpaResponse(true);

    when(opaPolicyMetadataProperties.getDocumentFields())
        .thenReturn(List.of("doc_owner_id", "doc_owner_edrpou"));
    when(opaPolicyMetadataProperties.getRequestMap())
        .thenReturn(Map.of("request_user_drfo", "/drfo"));
    when(restTemplate.postForObject(eq(OPA_URL + OPA_PATH), any(OpaRequest.class), eq(OpaResponse.class)))
        .thenReturn(opaResponse);

    // When
    opaService.isAllowed(documentMetadata, userClaims, opaPolicyMetadataProperties);

    // Then
    var requestCaptor = ArgumentCaptor.forClass(OpaRequest.class);
    verify(restTemplate).postForObject(eq(OPA_URL + OPA_PATH), requestCaptor.capture(), eq(OpaResponse.class));

    var capturedRequest = requestCaptor.getValue();
    assertThat(capturedRequest.getInput())
        .containsEntry("doc_owner_id", "1234567890")
        .doesNotContainKey("doc_owner_edrpou");
  }

  @Test
  void isAllowed_shouldSkipMissingFieldsInDocumentMetadata() {
    // Given
    var documentMetadata = Map.of("doc_owner_id", "1234567890");

    var userClaims = createJwtClaims(Map.of("drfo", "1234567890"));

    var opaResponse = createOpaResponse(true);

    when(opaPolicyMetadataProperties.getDocumentFields())
        .thenReturn(List.of("doc_owner_id", "doc_owner_edrpou", "shared_with_system"));
    when(opaPolicyMetadataProperties.getRequestMap())
        .thenReturn(Map.of("request_user_drfo", "/drfo"));
    when(restTemplate.postForObject(eq(OPA_URL + OPA_PATH), any(OpaRequest.class), eq(OpaResponse.class)))
        .thenReturn(opaResponse);

    // When
    opaService.isAllowed(documentMetadata, userClaims, opaPolicyMetadataProperties);

    // Then
    var requestCaptor = ArgumentCaptor.forClass(OpaRequest.class);
    verify(restTemplate).postForObject(eq(OPA_URL + OPA_PATH), requestCaptor.capture(), eq(OpaResponse.class));

    var capturedRequest = requestCaptor.getValue();
    assertThat(capturedRequest.getInput())
        .containsEntry("doc_owner_id", "1234567890")
        .doesNotContainKey("doc_owner_edrpou")
        .doesNotContainKey("shared_with_system");
  }

  @Test
  void isAllowed_shouldHandleNestedJsonPathsInUserClaims() {
    // Given
    var documentMetadata = Map.of("doc_owner_id", "1234567890");

    var userClaims = createJwtClaims(Map.of(
        "subject", Map.of(
            "drfo", "1234567890",
            "fullName", "John Doe"
        )
    ));

    var opaResponse = createOpaResponse(true);

    when(opaPolicyMetadataProperties.getDocumentFields())
        .thenReturn(List.of("doc_owner_id"));
    when(opaPolicyMetadataProperties.getRequestMap())
        .thenReturn(Map.of(
            "request_user_drfo", "/subject/drfo",
            "request_user_name", "/subject/fullName"
        ));
    when(restTemplate.postForObject(eq(OPA_URL + OPA_PATH), any(OpaRequest.class), eq(OpaResponse.class)))
        .thenReturn(opaResponse);

    // When
    opaService.isAllowed(documentMetadata, userClaims, opaPolicyMetadataProperties);

    // Then
    var requestCaptor = ArgumentCaptor.forClass(OpaRequest.class);
    verify(restTemplate).postForObject(eq(OPA_URL + OPA_PATH), requestCaptor.capture(), eq(OpaResponse.class));

    var capturedRequest = requestCaptor.getValue();
    assertThat(capturedRequest.getInput())
        .containsEntry("doc_owner_id", "1234567890")
        .containsEntry("request_user_drfo", "1234567890")
        .containsEntry("request_user_name", "John Doe");
  }

  @Test
  void isAllowed_shouldHandleEmptyDocumentMetadata() {
    // Given
    var documentMetadata = Map.<String, String>of();

    var userClaims = createJwtClaims(Map.of("drfo", "1234567890"));

    var opaResponse = createOpaResponse(true);

    when(opaPolicyMetadataProperties.getDocumentFields())
        .thenReturn(List.of("doc_owner_id"));
    when(opaPolicyMetadataProperties.getRequestMap())
        .thenReturn(Map.of("request_user_drfo", "/drfo"));
    when(restTemplate.postForObject(eq(OPA_URL + OPA_PATH), any(OpaRequest.class), eq(OpaResponse.class)))
        .thenReturn(opaResponse);

    // When
    opaService.isAllowed(documentMetadata, userClaims, opaPolicyMetadataProperties);

    // Then
    var requestCaptor = ArgumentCaptor.forClass(OpaRequest.class);
    verify(restTemplate).postForObject(eq(OPA_URL + OPA_PATH), requestCaptor.capture(), eq(OpaResponse.class));

    var capturedRequest = requestCaptor.getValue();
    assertThat(capturedRequest.getInput())
        .containsEntry("request_user_drfo", "1234567890")
        .doesNotContainKey("doc_owner_id");
  }

  @Test
  void isAllowed_shouldHandleEmptyDocumentFieldsList() {
    // Given
    var documentMetadata = Map.of("doc_owner_id", "1234567890");

    var userClaims = createJwtClaims(Map.of("drfo", "1234567890"));

    var opaResponse = createOpaResponse(true);

    when(opaPolicyMetadataProperties.getDocumentFields())
        .thenReturn(List.of());
    when(opaPolicyMetadataProperties.getRequestMap())
        .thenReturn(Map.of("request_user_drfo", "/drfo"));
    when(restTemplate.postForObject(eq(OPA_URL + OPA_PATH), any(OpaRequest.class), eq(OpaResponse.class)))
        .thenReturn(opaResponse);

    // When
    opaService.isAllowed(documentMetadata, userClaims, opaPolicyMetadataProperties);

    // Then
    var requestCaptor = ArgumentCaptor.forClass(OpaRequest.class);
    verify(restTemplate).postForObject(eq(OPA_URL + OPA_PATH), requestCaptor.capture(), eq(OpaResponse.class));

    var capturedRequest = requestCaptor.getValue();
    assertThat(capturedRequest.getInput())
        .containsEntry("request_user_drfo", "1234567890")
        .doesNotContainKey("doc_owner_id");
  }

  @Test
  void isAllowed_shouldHandleEmptyRequestMap() {
    // Given
    var documentMetadata = Map.of("doc_owner_id", "1234567890");

    var userClaims = createJwtClaims(Map.of("drfo", "1234567890"));

    var opaResponse = createOpaResponse(true);

    when(opaPolicyMetadataProperties.getDocumentFields())
        .thenReturn(List.of("doc_owner_id"));
    when(opaPolicyMetadataProperties.getRequestMap())
        .thenReturn(Map.of());
    when(restTemplate.postForObject(eq(OPA_URL + OPA_PATH), any(OpaRequest.class), eq(OpaResponse.class)))
        .thenReturn(opaResponse);

    // When
    opaService.isAllowed(documentMetadata, userClaims, opaPolicyMetadataProperties);

    // Then
    var requestCaptor = ArgumentCaptor.forClass(OpaRequest.class);
    verify(restTemplate).postForObject(eq(OPA_URL + OPA_PATH), requestCaptor.capture(), eq(OpaResponse.class));

    var capturedRequest = requestCaptor.getValue();
    assertThat(capturedRequest.getInput())
        .containsEntry("doc_owner_id", "1234567890")
        .hasSize(1);
  }

  private JwtClaimsDto createJwtClaims(Map<String, Object> otherClaims) {
    var claims = new JwtClaimsDto();
    otherClaims.forEach(claims::setOtherClaims);
    return claims;
  }

  private OpaResponse createOpaResponse(boolean allowed) {
    return jsonMapper.convertValue(Map.of("result", allowed), OpaResponse.class);
  }
}
