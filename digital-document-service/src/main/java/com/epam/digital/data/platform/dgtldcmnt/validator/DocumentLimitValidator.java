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

package com.epam.digital.data.platform.dgtldcmnt.validator;

import com.epam.digital.data.platform.dgtldcmnt.config.DigitalDocumentsConfigurationProperties;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentMetadataSearchRequestV1Dto;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import lombok.RequiredArgsConstructor;

/**
 * Validates document collection size against configured maximum per search request.
 * The limit is taken from {@link DigitalDocumentsConfigurationProperties} property
 * {@code digital-documents.max-documents-per-search-request}, which allows
 * environment-specific configuration.
 */
@RequiredArgsConstructor
public class DocumentLimitValidator
  implements ConstraintValidator<ValidatedDocumentLimit, DocumentMetadataSearchRequestV1Dto> {

  private final DigitalDocumentsConfigurationProperties properties;

  @Override
  public boolean isValid(DocumentMetadataSearchRequestV1Dto value, ConstraintValidatorContext context) {
    if (value == null || value.getDocuments() == null) {
      return true;
    }

    var maxAllowed = properties.getMaxDocumentsPerSearchRequest();
    var actual = value.getDocuments().size();
    if (actual <= maxAllowed) {
      return true;
    }

    context.disableDefaultConstraintViolation();
    context.buildConstraintViolationWithTemplate(
        "Document search request contains too many documents. Maximum allowed: "
          + maxAllowed + ", requested: " + actual)
      .addConstraintViolation();
    return false;
  }
}