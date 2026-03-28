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

package com.epam.digital.data.platform.dgtldcmnt.config;

import com.epam.digital.data.platform.integration.ceph.model.CephObject;
import com.epam.digital.data.platform.integration.ceph.model.CephObjectMetadata;
import com.epam.digital.data.platform.integration.ceph.service.CephService;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Data;
import lombok.SneakyThrows;
import org.apache.commons.io.IOUtils;

public class TestS3ObjectCephService implements CephService {

  private final Map<String, StorageObject> storage = new HashMap<>();

  @Override
  @SneakyThrows
  public CephObjectMetadata put(String cephBucketName, String key, String contentType,
                                Map<String, String> userMetadata, InputStream fileInputStream) {
    byte[] fileContent = IOUtils.toByteArray(fileInputStream);
    StorageObjectMetadata objectMetadata = StorageObjectMetadata.builder()
        .contentType(contentType)
        .contentLength(fileContent.length)
        .userMetadata(userMetadata)
        .build();
    StorageObject storageObject = StorageObject.builder()
        .objectContent(fileContent)
        .objectMetadata(objectMetadata)
        .build();
    storage.put(key, storageObject);
    return toCephObjectMetadata(storageObject.getObjectMetadata());
  }

  @SneakyThrows
  @Override
  public CephObjectMetadata put(String cephBucketName, String key, String contentType,
                                long contentLength, Map<String, String> userMetadata, InputStream fileInputStream) {
    byte[] fileContent = IOUtils.toByteArray(fileInputStream);
    StorageObjectMetadata objectMetadata = StorageObjectMetadata.builder()
        .contentType(contentType)
        .contentLength(contentLength)
        .userMetadata(userMetadata)
        .build();
    StorageObject storageObject = StorageObject.builder()
        .objectContent(fileContent)
        .objectMetadata(objectMetadata)
        .build();
    storage.put(key, storageObject);
    return toCephObjectMetadata(storageObject.getObjectMetadata());
  }

  @Override
  public Optional<CephObject> get(String cephBucketName, String key) {
    StorageObject storageObject = storage.get(key);
    if (Objects.isNull(storageObject)) {
      return Optional.empty();
    }
    return Optional.of(toCephObject(storageObject));
  }

  @Override
  public Optional<String> getAsString(String s, String s1) {
    throw new UnsupportedOperationException("Not used in tests");
  }

  @Override
  public void put(String cephBucketName, String key, String content) {
    throw new UnsupportedOperationException("Not used in tests");
  }

  @Override
  public List<CephObjectMetadata> getMetadata(String cephBucketName, Set<String> keys) {
    var objectMetadata = keys.stream().filter(storage::containsKey)
        .map(k -> storage.get(k).getObjectMetadata())
        .toList();
    return toCephObjectMetadataList(objectMetadata);
  }

  @Override
  public List<CephObjectMetadata> getMetadata(String cephBucketName, String prefix) {
    var keys = storage.keySet().stream().filter(k -> k.startsWith(prefix))
        .toList();
    var objectMetadata = keys.stream().map(k -> storage.get(k).getObjectMetadata())
        .toList();
    return toCephObjectMetadataList(objectMetadata);
  }

  @Override
  public CephObjectMetadata setUserMetadata(String cephBucketName, String key,
                                            Map<String, String> userMetadata) {
    var storageObject = storage.containsKey(key) ? storage.get(key)
        : StorageObject.builder().build();
    StorageObjectMetadata objectMetadata =
        Objects.isNull(storageObject.getObjectMetadata())
            ? StorageObjectMetadata.builder().build()
            : storageObject.getObjectMetadata();
    objectMetadata.setUserMetadata(userMetadata);
    storageObject.setObjectMetadata(objectMetadata);
    storage.put(key, storageObject);
    return toCephObjectMetadata(storageObject.getObjectMetadata());
  }

  @Override
  public void delete(String cephBucketName, Set<String> keys) {
    keys.forEach(storage::remove);
  }

  @Override
  public Boolean exist(String cephBucketName, String key) {
    return Objects.nonNull(storage.get(key));
  }

  @Override
  public Boolean exist(String cephBucketName, Set<String> keys) {
    return keys.stream().allMatch(storage::containsKey);
  }

  @Override
  public Set<String> getKeys(String cephBucketName, String prefix) {
    return storage.keySet().stream().filter(k -> k.startsWith(prefix)).collect(Collectors.toSet());
  }

  @Override
  public Set<String> getKeys(String cephBucketName) {
    throw new UnsupportedOperationException("Not used in tests");
  }

  private List<CephObjectMetadata> toCephObjectMetadataList(
      List<StorageObjectMetadata> objectMetadataList) {
    return objectMetadataList.stream().map(this::toCephObjectMetadata).toList();
  }

  private CephObjectMetadata toCephObjectMetadata(StorageObjectMetadata objectMetadata) {
    return CephObjectMetadata.builder()
        .contentType(objectMetadata.getContentType())
        .userMetadata(objectMetadata.getUserMetadata())
        .contentLength(objectMetadata.getContentLength())
        .build();
  }

  private CephObject toCephObject(StorageObject storageObject) {
    return CephObject.builder()
        .metadata(toCephObjectMetadata(storageObject.getObjectMetadata()))
        .content(new ByteArrayInputStream(storageObject.getObjectContent()))
        .build();
  }

  // Inner class to replace AWS SDK v1 S3Object for AWS SDK v2 compatibility
  @Data
  @Builder
  private static class StorageObject {
    private byte[] objectContent;
    private StorageObjectMetadata objectMetadata;
  }

  // Inner class to replace AWS SDK v1 ObjectMetadata for AWS SDK v2 compatibility
  @Data
  @Builder
  private static class StorageObjectMetadata {
    private String contentType;
    private long contentLength;
    private Map<String, String> userMetadata;
  }
}
