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

package com.epam.digital.data.platform.dgtldcmnt.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.epam.digital.data.platform.storage.file.dto.DocumentMetadata;
import com.epam.digital.data.platform.storage.file.repository.DocumentMetadataRepository;
import net.bytebuddy.utility.RandomString;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@DataJpaTest
@ContextConfiguration(classes = {ApplicationDigitalDocumentRepositoryIT.TestConfig.class})
@TestPropertySource(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.show-sql=false",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "spring.datasource.url=jdbc:h2:mem:testdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH"
})
class ApplicationDigitalDocumentRepositoryIT {

  @Configuration
  @EnableJpaRepositories(basePackages = "com.epam.digital.data.platform")
  @EntityScan(basePackages = "com.epam.digital.data.platform")
  static class TestConfig {
  }

  @Autowired
  private DocumentMetadataRepository repository;

  @AfterEach
  void tearDown() {
    repository.deleteAll();
  }

  @Test
  void testSaveAndFindById() {
    var applicationId = RandomString.make();
    var documentId = RandomString.make();
    var metadata = new HashMap<String, String>();
    metadata.put("key1", "value1");
    metadata.put("key2", "value2");

    var document = DocumentMetadata.builder()
        .applicationId(applicationId)
        .documentId(documentId)
        .documentMetadata(metadata)
        .createdAt(LocalDateTime.now(ZoneOffset.UTC))
        .build();

    var saved = repository.save(document);

    assertThat(saved).isNotNull();
    assertThat(saved.getApplicationId()).isEqualTo(applicationId);
    assertThat(saved.getDocumentId()).isEqualTo(documentId);
    assertThat(saved.getDocumentMetadata()).containsEntry("key1", "value1");
    assertThat(saved.getDocumentMetadata()).containsEntry("key2", "value2");
    assertThat(saved.getCreatedAt()).isNotNull();
  }

  @Test
  void testFindDocumentIdByApplicationId() {
    var applicationId = RandomString.make();
    var documentId1 = RandomString.make();
    var documentId2 = RandomString.make();
    var documentId3 = RandomString.make();
    var otherApplicationId = RandomString.make();

    repository.save(createDocument(applicationId, documentId1));
    repository.save(createDocument(applicationId, documentId2));
    repository.save(createDocument(otherApplicationId, documentId3));

    var result = repository.findDocumentIdByApplicationId(applicationId);

    assertThat(result).hasSize(2);
    assertThat(result).containsExactlyInAnyOrder(documentId1, documentId2);
  }

  @Test
  void testFindDocumentIdByApplicationIdReturnsEmptyList() {
    var nonExistentApplicationId = RandomString.make();

    var result = repository.findDocumentIdByApplicationId(nonExistentApplicationId);

    assertThat(result).isEmpty();
  }

  @Test
  void testFindByCreatedAtBefore() {
    var now = LocalDateTime.now(ZoneOffset.UTC);
    var oldDate = now.minusDays(40);
    var recentDate = now.minusDays(10);

    var oldDoc1 = createDocument(RandomString.make(), RandomString.make());
    oldDoc1.setCreatedAt(oldDate);
    var oldDoc2 = createDocument(RandomString.make(), RandomString.make());
    oldDoc2.setCreatedAt(oldDate.minusDays(5));
    var recentDoc = createDocument(RandomString.make(), RandomString.make());
    recentDoc.setCreatedAt(recentDate);

    repository.save(oldDoc1);
    repository.save(oldDoc2);
    repository.save(recentDoc);

    var threshold = now.minusDays(30);
    var result = repository.findByCreatedAtBefore(threshold);

    assertThat(result).hasSize(2);
    assertThat(result).extracting(DocumentMetadata::getDocumentId)
        .containsExactlyInAnyOrder(oldDoc1.getDocumentId(), oldDoc2.getDocumentId());
  }

  @Test
  void testFindByCreatedAtBeforeReturnsEmptyList() {
    var now = LocalDateTime.now(ZoneOffset.UTC);
    var recentDate = now.minusDays(10);

    var recentDoc = createDocument(RandomString.make(), RandomString.make());
    recentDoc.setCreatedAt(recentDate);
    repository.save(recentDoc);

    var threshold = now.minusDays(30);
    var result = repository.findByCreatedAtBefore(threshold);

    assertThat(result).isEmpty();
  }

  @Test
  void testDeleteByApplicationIdIn() {
    var applicationId1 = RandomString.make();
    var applicationId2 = RandomString.make();
    var applicationId3 = RandomString.make();

    repository.save(createDocument(applicationId1, RandomString.make()));
    repository.save(createDocument(applicationId1, RandomString.make()));
    repository.save(createDocument(applicationId2, RandomString.make()));
    repository.save(createDocument(applicationId3, RandomString.make()));

    var deletedCount = repository.deleteByApplicationIdIn(Set.of(applicationId1, applicationId2));

    assertThat(deletedCount).isEqualTo(3);
    var remaining = repository.findAll();
    assertThat(remaining).hasSize(1);
    assertThat(remaining.get(0).getApplicationId()).isEqualTo(applicationId3);
  }

  @Test
  void testDeleteByApplicationIdInReturnsZeroWhenNoMatch() {
    var applicationId = RandomString.make();
    repository.save(createDocument(applicationId, RandomString.make()));

    var deletedCount = repository.deleteByApplicationIdIn(Set.of(RandomString.make(), RandomString.make()));

    assertThat(deletedCount).isEqualTo(0);
    assertThat(repository.findAll()).hasSize(1);
  }

  @Test
  void testDeleteByApplicationIdInWithEmptyCollection() {
    repository.save(createDocument(RandomString.make(), RandomString.make()));

    var deletedCount = repository.deleteByApplicationIdIn(Set.of());

    assertThat(deletedCount).isEqualTo(0);
    assertThat(repository.findAll()).hasSize(1);
  }

  private DocumentMetadata createDocument(String applicationId, String documentId) {
    return DocumentMetadata.builder()
        .applicationId(applicationId)
        .documentId(documentId)
        .documentMetadata(Map.of("test", "metadata"))
        .createdAt(LocalDateTime.now(ZoneOffset.UTC))
        .build();
  }
}
