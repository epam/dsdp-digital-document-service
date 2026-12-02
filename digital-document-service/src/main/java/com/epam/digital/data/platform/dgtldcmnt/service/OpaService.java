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

import com.epam.digital.data.platform.dgtldcmnt.config.OpaPolicyMetadataProperties;
import com.epam.digital.data.platform.dgtldcmnt.dto.OpaRequest;
import com.epam.digital.data.platform.dgtldcmnt.dto.OpaResponse;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.Map;

/**
 * Service for interaction with OPA policy agent for authorization checks.
 */
@Service
@RequiredArgsConstructor
public class OpaService {

  @Value("${opa.url}")
  private String url;
  @Value("${opa.path}")
  private String path;
  private final RestTemplate restTemplate;
  private final JsonMapper jsonMapper;

  public boolean isAllowed(Map<String, String> documentUserMetadata, JwtClaimsDto userClaims,
                           OpaPolicyMetadataProperties opaPolicyMetadataProperties) {
    var request = prepareRequest(documentUserMetadata, userClaims, opaPolicyMetadataProperties);
    var response = restTemplate.postForObject(url + path, request, OpaResponse.class);
    var allowed =  response != null && response.isResult();
    if(!allowed) {
      throw new AccessDeniedException("Current user doesn't have permission to manage the document");
    }
    return true;
  }

  @NotNull
  private OpaRequest prepareRequest(Map<String, String> documentUserMetadata, JwtClaimsDto userClaims,
                                    OpaPolicyMetadataProperties opaPolicyMetadataProperties) {
    var requestData = new HashMap<String, String>();

    opaPolicyMetadataProperties.getDocumentFields().forEach(field -> {
      documentUserMetadata.get(field);
      putIfNotBlank(requestData, field, documentUserMetadata.get(field));
    });

    JsonNode node = jsonMapper.valueToTree(userClaims);
    opaPolicyMetadataProperties.getRequestMap().forEach((k, v) -> {
      var value = node.at(v).asText();
      putIfNotBlank(requestData, k, value);
    });

    var request = new OpaRequest();
    request.setInput(requestData);
    return request;
  }

  private void putIfNotBlank(Map<String, String> map, String key, String value) {
    if (value != null && !value.isEmpty()) {
      map.put(key, value);
    }
  }
}
