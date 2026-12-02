/*
 * Copyright 2026 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */

package com.epam.digital.data.platform.dgtldcmnt.config;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.security.SecureRandom;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

/**
 * Utility class for generating JWT tokens for integration tests.
 */
public class TestTokenUtils {

  private TestTokenUtils() {
  }

  /**
   * Generates a valid JWT token for testing.
   *
   * @return a signed JWT token string
   * @throws JOSEException if token generation fails
   */
  public static String generateValidToken() throws JOSEException {
    return generateToken("external-task-user");
  }

  /**
   * Generates an invalid JWT token with wrong issuer for testing authorization failures.
   *
   * @return a signed JWT token string with wrong issuer
   * @throws JOSEException if token generation fails
   */
  public static String generateInvalidToken() throws JOSEException {
    return generateToken( "invalid-user");
  }

  /**
   * Generates a JWT token with specified issuer and subject.
   *
   * @param subject the subject claim
   * @return a signed JWT token string
   * @throws JOSEException if token generation fails
   */
  private static String generateToken(String subject) throws JOSEException {
    byte[] secret = new byte[32];
    new SecureRandom().nextBytes(secret);
    JWSSigner signer = new MACSigner(secret);

    JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
        .subject(UUID.randomUUID().toString())
        .issuer("https://gov")
        .audience("www.example.com")
        .expirationTime(new Date(System.currentTimeMillis() + 3600 * 1000))
        .notBeforeTime(new Date())
        .issueTime(new Date())
        .jwtID(UUID.randomUUID().toString())
        .claim("preferred_username", subject)
        .claim("user", Map.of("pin", subject))
        .claim("loginType", "asanSign")
        .claim("certificate", Map.of(
            "structureData",
            Map.of(
                "voen", "1234567890",
                "hasStamp", true
            )
        ))
        .claim("azp", subject)
        .build();

    SignedJWT signedJWT = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claimsSet);
    signedJWT.sign(signer);
    return signedJWT.serialize();
  }
}
