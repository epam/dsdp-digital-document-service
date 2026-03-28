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

package com.epam.digital.data.platform.dgtldcmnt.util.unit;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;
import org.springframework.util.unit.DataSize;
import org.springframework.util.unit.DataUnit;

@RequiredArgsConstructor
public class FractionalDataSize {

  private static final Pattern SUFFIX_PATTERN = Pattern.compile("[a-zA-Z]{0,2}$");
  private static final BigDecimal BYTES_IN_MEGABYTE = BigDecimal.valueOf(
      DataSize.ofMegabytes(1).toBytes());

  private final long bytes;

  public static FractionalDataSize parse(@NonNull String text) {
    String trimmed = StringUtils.trimAllWhitespace(text);
    Matcher suffixMatcher = SUFFIX_PATTERN.matcher(trimmed);
    Assert.state(suffixMatcher.find(), "Does not match data size pattern");
    String suffix = suffixMatcher.group(0);
    String numberPart = trimmed.substring(0, trimmed.length() - suffix.length());
    DataUnit unit = DataUnit.fromSuffix(suffix);
    BigDecimal bytesInUnit = BigDecimal.valueOf(DataSize.of(1L, unit).toBytes());
    BigDecimal amountUnits = BigDecimal.valueOf(parseNumberOrThrow(numberPart));
    return new FractionalDataSize(amountUnits.multiply(bytesInUnit).longValue());
  }

  private static double parseNumberOrThrow(String numberPart) {
    double number;
    try {
      number = Double.parseDouble(numberPart);
    } catch (NumberFormatException e) {
      throw new IllegalStateException("Does not match data size pattern");
    }
    if (number < 0) {
      throw new IllegalStateException("Does not match data size pattern");
    }
    return number;
  }

  public long toBytes() {
    return this.bytes;
  }

  public double toMegabytes() {
    return BigDecimal.valueOf(bytes).divide(BYTES_IN_MEGABYTE, 2, RoundingMode.HALF_UP)
        .doubleValue();
  }
}
