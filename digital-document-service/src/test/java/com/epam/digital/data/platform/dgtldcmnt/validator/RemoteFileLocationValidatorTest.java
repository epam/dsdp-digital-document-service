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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

import com.epam.digital.data.platform.dgtldcmnt.dto.RemoteDocumentDto;
import java.net.InetAddress;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.UnknownHostException;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class RemoteFileLocationValidatorTest {

  private final RemoteFileLocationValidator validator = new RemoteFileLocationValidator();

  @Test
  void shouldRejectNullDto() {
    assertFalse(validator.isValid(null, null));
  }

  @Test
  void shouldRejectDtoWithNullRemoteFileLocation() {
    var dto = RemoteDocumentDto.builder().filename("file.pdf").build();
    assertFalse(validator.isValid(dto, null));
  }

  @Test
  void shouldAcceptDtoWithValidRemoteFileLocation() throws Exception {
    var dto = RemoteDocumentDto.builder()
        .remoteFileLocation(new URL("https://8.8.8.8/file.pdf"))
        .filename("file.pdf")
        .build();
    assertTrue(validator.isValid(dto, null));
  }

  @Test
  void shouldRejectNonHttpSchemes() throws MalformedURLException {
    assertFalse(isValid(new URL("file:///etc/passwd")));
  }

  @Test
  void shouldRejectFtpScheme() throws MalformedURLException {
    assertFalse(isValid(new URL("ftp://ftp.example.com/file.pdf")));
  }

  @Test
  void shouldAcceptHttpScheme() throws MalformedURLException {
    assertTrue(isValid(new URL("http://8.8.8.8/file.pdf")));
  }

  @Test
  void shouldAcceptHttpsScheme() throws MalformedURLException {
    assertTrue(isValid(new URL("https://8.8.8.8/file.pdf")));
  }

  @Test
  void shouldRejectUrlWithEmptyHost() throws MalformedURLException {
    var dto = RemoteDocumentDto.builder()
        .remoteFileLocation(new URL("http:///file.pdf"))
        .filename("file.pdf")
        .build();
    assertFalse(validator.isValid(dto, null));
  }

  @Test
  void shouldRejectUnknownHostException() throws MalformedURLException {
    try (MockedStatic<InetAddress> mockInetAddress = mockStatic(InetAddress.class)) {
      mockInetAddress.when(() -> InetAddress.getAllByName("unknown.invalid"))
          .thenThrow(new UnknownHostException("Host not found"));
      
      assertFalse(isValid(new URL("https://unknown.invalid/file.pdf")));
    }
  }

  @Test
  void shouldRejectLoopbackAddress() throws MalformedURLException {
    assertFalse(isValid(new URL("http://127.0.0.1/file.pdf")));
  }

  @Test
  void shouldRejectIpv6Loopback() throws MalformedURLException {
    assertFalse(isValid(new URL("http://[::1]/file.pdf")));
  }

  @Test
  void shouldRejectLinkLocalMetadataAddress() throws MalformedURLException {
    assertFalse(isValid(new URL("http://169.254.169.254/latest/meta-data/")));
  }

  @Test
  void shouldRejectIpv6LinkLocalAddress() throws MalformedURLException {
    assertFalse(isValid(new URL("http://[fe80::1]/file.pdf")));
  }

  @Test
  void shouldRejectIpv6SiteLocalAddress() throws MalformedURLException {
    assertFalse(isValid(new URL("http://[fec0::1]/file.pdf")));
  }

  @Test
  void shouldRejectAnyLocalAddress() throws MalformedURLException {
    assertFalse(isValid(new URL("http://0.0.0.0/file.pdf")));
  }

  @Test
  void shouldRejectIpv6AnyLocalAddress() throws MalformedURLException {
    assertFalse(isValid(new URL("http://[::]/file.pdf")));
  }

  @Test
  void shouldRejectMulticastAddress() throws MalformedURLException {
    assertFalse(isValid(new URL("http://224.0.0.1/file.pdf")));
  }

  @Test
  void shouldRejectIpv6MulticastAddress() throws MalformedURLException {
    assertFalse(isValid(new URL("http://[ff00::1]/file.pdf")));
  }

  @Test
  void shouldRejectPrivateIpv4Class_A() throws MalformedURLException {
    assertFalse(isValid(new URL("https://10.0.0.5/file.pdf")));
  }

  @Test
  void shouldRejectPrivateIpv4Class_B() throws MalformedURLException {
    assertFalse(isValid(new URL("https://172.16.0.1/file.pdf")));
  }

  @Test
  void shouldRejectPrivateIpv4Class_C() throws MalformedURLException {
    assertFalse(isValid(new URL("https://192.168.1.10/file.pdf")));
  }

  @Test
  void shouldRejectIpv6UniqueLocalAddressFd() throws MalformedURLException {
    assertFalse(isValid(new URL("http://[fd12:3456:789a:bcde:f012:3456:789a:bcde]/file.pdf")));
  }

  @Test
  void shouldRejectIpv6UniqueLocalAddressFc() throws MalformedURLException {
    assertFalse(isValid(new URL("http://[fc00::1]/file.pdf")));
  }

  @Test
  void shouldAcceptIpv6PublicAddress() throws MalformedURLException {
    assertTrue(isValid(new URL("http://[2001:db8::1]/file.pdf")));
  }

  @Test
  void shouldAcceptPublicIpv4Address() throws MalformedURLException {
    assertTrue(isValid(new URL("https://8.8.8.8/file.pdf")));
  }

  @Test
  void shouldAcceptPublicDomainName() throws MalformedURLException {
    assertTrue(isValid(new URL("https://example.com/file.pdf")));
  }

  private boolean isValid(URL url) {
    var dto = RemoteDocumentDto.builder().remoteFileLocation(url).filename("file.pdf").build();
    return validator.isValid(dto, null);
  }
}
