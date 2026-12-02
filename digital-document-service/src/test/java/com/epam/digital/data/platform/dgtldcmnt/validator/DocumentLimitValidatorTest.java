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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.dgtldcmnt.config.DigitalDocumentsConfigurationProperties;
import com.epam.digital.data.platform.dgtldcmnt.dto.DocumentMetadataSearchRequestV1Dto;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.ConstraintValidatorContext.ConstraintViolationBuilder;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentLimitValidatorTest {

  @Mock private ConstraintValidatorContext context;
  @Mock private ConstraintViolationBuilder violationBuilder;

  @Test
  void shouldBeValidWhenRequestIsNull() {
    var validator = validatorWithLimit(3);

    assertThat(validator.isValid(null, context)).isTrue();
    verifyNoInteractions(context);
  }

  @Test
  void shouldBeValidWhenDocumentsAreNull() {
    var validator = validatorWithLimit(3);
    var request = DocumentMetadataSearchRequestV1Dto.builder().documents(null).build();

    assertThat(validator.isValid(request, context)).isTrue();
    verifyNoInteractions(context);
  }

  @Test
  void shouldBeValidWhenDocumentsAreEmpty() {
    var validator = validatorWithLimit(3);
    var request = DocumentMetadataSearchRequestV1Dto.builder().documents(Set.of()).build();

    assertThat(validator.isValid(request, context)).isTrue();
    verifyNoInteractions(context);
  }

  @Test
  void shouldBeValidWhenDocumentsCountIsLessThanLimit() {
    var validator = validatorWithLimit(5);

    assertThat(validator.isValid(request(2), context)).isTrue();
    verifyNoInteractions(context);
  }

  @Test
  @DisplayName("boundary: count == limit is still valid")
  void shouldBeValidWhenDocumentsCountEqualsLimit() {
    var validator = validatorWithLimit(3);

    assertThat(validator.isValid(request(3), context)).isTrue();
    verifyNoInteractions(context);
  }

  @Test
  void shouldBeInvalidWhenDocumentsCountExceedsLimit() {
    var validator = validatorWithLimit(3);
    mockViolationBuilder();

    assertThat(validator.isValid(request(4), context)).isFalse();

    var messageCaptor = ArgumentCaptor.forClass(String.class);
    verify(context).buildConstraintViolationWithTemplate(messageCaptor.capture());
    assertThat(messageCaptor.getValue())
      .isEqualTo("Document search request contains too many documents. "
        + "Maximum allowed: 3, requested: 4");
    verify(violationBuilder).addConstraintViolation();
  }

  @Test
  @DisplayName("default violation must be disabled before the custom one is added")
  void shouldDisableDefaultViolationBeforeAddingCustomOne() {
    var validator = validatorWithLimit(1);
    mockViolationBuilder();

    validator.isValid(request(2), context);

    InOrder inOrder = Mockito.inOrder(context, violationBuilder);
    inOrder.verify(context).disableDefaultConstraintViolation();
    inOrder.verify(context).buildConstraintViolationWithTemplate(Mockito.anyString());
    inOrder.verify(violationBuilder).addConstraintViolation();
  }

  @Test
  @DisplayName("limit is taken from configuration properties, not hardcoded")
  void shouldUseConfiguredLimit() {
    var permissiveValidator = validatorWithLimit(100);
    assertThat(permissiveValidator.isValid(request(50), context)).isTrue();

    var strictValidator = validatorWithLimit(1);
    mockViolationBuilder();
    assertThat(strictValidator.isValid(request(2), context)).isFalse();
  }

  private DocumentLimitValidator validatorWithLimit(int maxDocumentsPerSearchRequest) {
    var properties = new DigitalDocumentsConfigurationProperties(
      null, null, null, maxDocumentsPerSearchRequest);
    return new DocumentLimitValidator(properties);
  }

  private DocumentMetadataSearchRequestV1Dto request(int documentsCount) {
    var documents = IntStream.rangeClosed(1, documentsCount)
      .mapToObj(i -> "doc-" + i)
      .collect(Collectors.toSet());
    return DocumentMetadataSearchRequestV1Dto.builder().documents(documents).build();
  }

  private void mockViolationBuilder() {
    when(context.buildConstraintViolationWithTemplate(Mockito.anyString()))
      .thenReturn(violationBuilder);
  }
}