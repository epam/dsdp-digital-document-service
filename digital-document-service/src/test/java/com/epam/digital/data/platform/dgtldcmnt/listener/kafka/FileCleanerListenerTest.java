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
import net.bytebuddy.utility.RandomString;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class FileCleanerListenerTest {

  @InjectMocks
  FileCleanerListener listener;
  @Mock
  DigitalDocumentStorageService digitalDocumentStorageService;
  @Mock
  DocumentMetadataService documentMetadataService;
  @Mock
  DocumentAuditFacade documentAuditFacade;

  @Test
  void processFileCleanupMessages_shouldDeleteFilesAndSendSuccessAudit() {
    // given
    var processInstanceId = RandomString.make();
    var documentId1 = RandomString.make();
    var documentId2 = RandomString.make();
    var dto = new FileStorageCleanupDto(processInstanceId);
    Mockito.when(documentMetadataService.findDocumentIdByApplicationId(processInstanceId))
        .thenReturn(List.of(documentId1, documentId2));

    // when
    listener.processFileCleanupMessages(dto);

    // then
    verify(digitalDocumentStorageService).delete(documentId1);
    verify(digitalDocumentStorageService).delete(documentId2);
    verify(documentMetadataService).deleteByApplicationIds(Set.of(processInstanceId));
    verify(documentAuditFacade).sendDeleteSystemAuditOnSuccess(documentId1, processInstanceId);
    verify(documentAuditFacade).sendDeleteSystemAuditOnSuccess(documentId2, processInstanceId);
  }

  @Test
  void processFileCleanupMessages_shouldSendFailureAuditAndRethrow_whenDeleteFails() {
    // given
    var processInstanceId = RandomString.make();
    var documentId = RandomString.make();
    var dto = new FileStorageCleanupDto(processInstanceId);
    var exception = new RuntimeException("S3 error");
    Mockito.when(documentMetadataService.findDocumentIdByApplicationId(processInstanceId))
        .thenReturn(List.of(documentId));
    doThrow(exception).when(digitalDocumentStorageService).delete(documentId);

    // when / then
    assertThatThrownBy(() -> listener.processFileCleanupMessages(dto))
        .isSameAs(exception);
    verify(documentAuditFacade).sendDeleteSystemAuditOnFailure(documentId, processInstanceId, exception);
  }
}
