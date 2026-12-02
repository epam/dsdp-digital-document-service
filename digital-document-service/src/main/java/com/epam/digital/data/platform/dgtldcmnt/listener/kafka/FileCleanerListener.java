/*
 * Copyright 2023 EPAM Systems.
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

package com.epam.digital.data.platform.dgtldcmnt.listener.kafka;

import com.epam.digital.data.platform.bpms.api.dto.FileStorageCleanupDto;
import com.epam.digital.data.platform.dgtldcmnt.facade.DocumentAuditFacade;
import com.epam.digital.data.platform.dgtldcmnt.service.DigitalDocumentStorageService;
import com.epam.digital.data.platform.storage.file.service.DocumentMetadataService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.Set;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "data-platform", name = "kafka.consumer.enabled", havingValue = "true")
@RequiredArgsConstructor
public class FileCleanerListener {

  private final DigitalDocumentStorageService documentStorageService;
  private final DocumentMetadataService applicationDigitalDocumentService;
  private final DocumentAuditFacade documentAuditFacade;

  @KafkaListener(topics = "#{kafkaProperties.topics.get('lowcode-file-storage-cleanup-topic')}",
      groupId = "#{kafkaProperties.consumer.groupId}",
      containerFactory = "concurrentKafkaListenerContainerFactory")
  public void processFileCleanupMessages(@Payload FileStorageCleanupDto fileStorageCleanupDto) {
    var processInstanceId = fileStorageCleanupDto.getProcessInstanceId();
    log.debug("Received file cleanup message for process instance: {}", processInstanceId);
    var documentIds = applicationDigitalDocumentService.findDocumentIdByApplicationId(processInstanceId);
    for (var documentId : documentIds) {
      try {
        documentStorageService.delete(documentId);
        documentAuditFacade.sendDeleteSystemAuditOnSuccess(documentId, processInstanceId);
      } catch (Exception e) {
        documentAuditFacade.sendDeleteSystemAuditOnFailure(documentId, processInstanceId, e);
        throw e;
      }
    }
    applicationDigitalDocumentService.deleteByApplicationIds(Set.of(processInstanceId));
    log.debug("File cleanup completed successfully for process instance: {}", processInstanceId);
  }
}
