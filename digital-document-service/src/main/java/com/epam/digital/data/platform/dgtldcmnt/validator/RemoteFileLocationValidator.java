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

import com.epam.digital.data.platform.dgtldcmnt.dto.RemoteDocumentDto;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.net.InetAddress;
import java.net.URL;
import java.net.UnknownHostException;

/**
 * Checks that a remote file location is safe to fetch: the URL must be http/https, its host must
 * resolve, and no resolved address may be loopback, link-local, private (RFC1918 / IPv6 ULA)
 * or otherwise local. Any failed check makes the value invalid, with the default message.
 */
public class RemoteFileLocationValidator implements ConstraintValidator<ValidatedRemoteFileLocation, RemoteDocumentDto> {

  @Override
  public boolean isValid(RemoteDocumentDto value, ConstraintValidatorContext context) {
    if (value == null || value.getRemoteFileLocation() == null) {
      return false;
    }
    URL url = value.getRemoteFileLocation();

    // only http and https, so file:, jar:, ftp: and other schemes are never read
    var scheme = url.getProtocol();
    if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
      return false;
    }

    // the host must resolve, and every address it resolves to must be public
    var host = url.getHost();
    if (host == null || host.isEmpty()) {
      return false;
    }
    InetAddress[] addresses;
    try {
      addresses = InetAddress.getAllByName(host);
    } catch (UnknownHostException e) {
      return false;
    }
    for (var address : addresses) {
      if (isLocalOrPrivate(address)) {
        return false;
      }
    }
    return true;
  }

  private static boolean isLocalOrPrivate(InetAddress address) {
    if (address.isLoopbackAddress()
        || address.isLinkLocalAddress()
        || address.isSiteLocalAddress()
        || address.isAnyLocalAddress()
        || address.isMulticastAddress()) {
      return true;
    }
    // IPv6 unique local addresses fc00::/7 (RFC 4193) are not covered by isSiteLocalAddress()
    var bytes = address.getAddress();
    return bytes.length == 16 && (bytes[0] & 0xFE) == 0xFC;
  }
}
