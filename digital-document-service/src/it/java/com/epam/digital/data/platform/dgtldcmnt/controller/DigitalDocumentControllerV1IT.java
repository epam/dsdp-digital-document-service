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

package com.epam.digital.data.platform.dgtldcmnt.controller;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.epam.digital.data.platform.bpms.client.exception.AuthorizationException;
import com.epam.digital.data.platform.bpms.client.exception.NotFoundException;
import com.epam.digital.data.platform.dgtldcmnt.BaseIT;
import com.epam.digital.data.platform.dgtldcmnt.dto.SharedWithRequestDto;
import com.epam.digital.data.platform.starter.errorhandling.dto.SystemErrorDto;
import com.epam.digital.data.platform.starter.security.jwt.JwtAuthenticationFilter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

class DigitalDocumentControllerV1IT extends BaseIT {

  private static final String BASE_URL = "/v1alpha/documents";
  private static final String PROCESS_INSTANCE_ID = "test-process-instance-id";
  private static final String FILENAME = "test.pdf";
  private static final String CONTENT_TYPE = "application/pdf";
  private static final byte[] DATA = new byte[]{1, 2, 3};

  @Test
  void shouldUploadDocument_whenValidRequest() throws Exception {
    mockMvc.perform(multipart(BASE_URL)
            .file(new MockMultipartFile("file", FILENAME, CONTENT_TYPE, DATA))
            .header(DigitalDocumentControllerV1.HEADER_X_ACCESS_TOKEN, accessToken)
            .header(DigitalDocumentControllerV1.APPLICATION_ID, PROCESS_INSTANCE_ID)
            .header(DigitalDocumentControllerV1.X_FORWARDED_HOST_HEADER, host)
            .contentType(MediaType.MULTIPART_FORM_DATA_VALUE))
        .andExpect(status().isOk());
  }

  @Test
  void shouldReturn400_whenApplicationIdHeaderMissing() throws Exception {
    mockMvc.perform(multipart(BASE_URL)
            .file(new MockMultipartFile("file", FILENAME, CONTENT_TYPE, DATA))
            .header(JwtAuthenticationFilter.AUTHORIZATION_HEADER, accessToken)
            .header(DigitalDocumentControllerV1.HEADER_X_ACCESS_TOKEN, accessToken)
            .header(DigitalDocumentControllerV1.X_FORWARDED_HOST_HEADER, host)
            .contentType(MediaType.MULTIPART_FORM_DATA_VALUE))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldReturn403_whenBpmsReturnsForbidden() throws Exception {
    doThrow(new AuthorizationException(new SystemErrorDto()))
        .when(processInstanceAccessService).checkAccess(anyString(), anyString());

    mockMvc.perform(multipart(BASE_URL)
            .file(new MockMultipartFile("file", FILENAME, CONTENT_TYPE, DATA))
            .header(JwtAuthenticationFilter.AUTHORIZATION_HEADER, accessToken)
            .header(DigitalDocumentControllerV1.HEADER_X_ACCESS_TOKEN, accessToken)
            .header(DigitalDocumentControllerV1.APPLICATION_ID, PROCESS_INSTANCE_ID)
            .header(DigitalDocumentControllerV1.X_FORWARDED_HOST_HEADER, host)
            .contentType(MediaType.MULTIPART_FORM_DATA_VALUE))
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldReturn404_whenBpmsReturnsNotFound() throws Exception {
    doThrow(new NotFoundException(new SystemErrorDto()))
        .when(processInstanceAccessService).checkAccess(anyString(), anyString());

    mockMvc.perform(multipart(BASE_URL)
            .file(new MockMultipartFile("file", FILENAME, CONTENT_TYPE, DATA))
            .header(JwtAuthenticationFilter.AUTHORIZATION_HEADER, accessToken)
            .header(DigitalDocumentControllerV1.HEADER_X_ACCESS_TOKEN, accessToken)
            .header(DigitalDocumentControllerV1.APPLICATION_ID, PROCESS_INSTANCE_ID)
            .header(DigitalDocumentControllerV1.X_FORWARDED_HOST_HEADER, host)
            .contentType(MediaType.MULTIPART_FORM_DATA_VALUE))
        .andExpect(status().isNotFound());
  }

  @Test
  void shouldReturn204_whenSharedWithValidTrustedSystemToken() throws Exception {
    var requestDto = new SharedWithRequestDto("external-system-123", List.of("file-id-1"));

    mockMvc.perform(post("/v1alpha/documents/shared-with")
            .header(DigitalDocumentControllerV1.HEADER_X_ACCESS_TOKEN, accessToken)
            .header(DigitalDocumentControllerV1.X_FORWARDED_HOST_HEADER, host)
            .contentType(MediaType.APPLICATION_JSON_VALUE)
            .content(jsonMapper.writeValueAsString(requestDto)))
        .andExpect(status().isNoContent());
  }

  @Test
  void shouldReturn403_whenSharedWithInvalidIssuer() throws Exception {
    var requestDto = new SharedWithRequestDto("external-system-123", List.of("file-id-1"));

    mockMvc.perform(post("/v1alpha/documents/shared-with")
            .header(DigitalDocumentControllerV1.HEADER_X_ACCESS_TOKEN, accessWrongToken)
            .header(DigitalDocumentControllerV1.X_FORWARDED_HOST_HEADER, host)
            .contentType(MediaType.APPLICATION_JSON_VALUE)
            .content(jsonMapper.writeValueAsString(requestDto)))
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldReturn400_whenSearchDocumentsExceedsLimit() throws Exception {
    // Given - 11 documents when max is 10 (from application-test.yml)
    Set<String> tooManyDocuments = new HashSet<>();
    for (int i = 1; i <= 11; i++) {
      tooManyDocuments.add("doc-" + i);
    }
    var requestJson = "{\"documents\":" + jsonMapper.writeValueAsString(tooManyDocuments) + "}";

    // When & Then
    mockMvc.perform(post(BASE_URL + "/search")
            .header(DigitalDocumentControllerV1.HEADER_X_ACCESS_TOKEN, accessToken)
            .header(DigitalDocumentControllerV1.X_FORWARDED_HOST_HEADER, host)
            .contentType(MediaType.APPLICATION_JSON_VALUE)
            .content(requestJson))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Bad Request")));
  }

  @Test
  void shouldReturn200_whenSearchDocumentsWithinLimit() throws Exception {
    // Given - 5 documents (at the limit from application-test.yml)
    Set<String> documents = new HashSet<>();
    for (int i = 1; i <= 5; i++) {
      documents.add("doc-" + i);
    }
    var requestJson = "{\"documents\":" + jsonMapper.writeValueAsString(documents) + "}";

    // When & Then
    mockMvc.perform(post(BASE_URL + "/search")
            .header(DigitalDocumentControllerV1.HEADER_X_ACCESS_TOKEN, accessToken)
            .header(DigitalDocumentControllerV1.X_FORWARDED_HOST_HEADER, host)
            .contentType(MediaType.APPLICATION_JSON_VALUE)
            .content(requestJson))
        .andExpect(status().isOk());
  }
}
