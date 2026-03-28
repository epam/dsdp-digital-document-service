package com.epam.digital.data.platform.dgtldcmnt.util.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

public class FractionalDataSizeTest {

  private static final long BYTES_IN_1_5MB = 1572864L;

  @Test
  void testParse_success() {
    FractionalDataSize result = FractionalDataSize.parse("1.5MB");

    assertThat(result.toBytes()).isEqualTo(BYTES_IN_1_5MB);
  }

  @Test
  void testToMegabytes_success() {
    FractionalDataSize size = FractionalDataSize.parse("1.5MB");

    assertThat(size.toMegabytes()).isEqualTo(1.5);
  }

  @Test
  void testParse_invalidNumberFormat_throwsException() {
    assertThatThrownBy(() -> FractionalDataSize.parse("not-a-number"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Unknown data unit suffix");
  }

  @Test
  void testParse_invalidNumberWithValidSuffix_throwsException() {
    assertThatThrownBy(() -> FractionalDataSize.parse("adfMB"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Does not match data size pattern");
  }

  @Test
  void testParse_negativeNumber_throwsException() {
    assertThatThrownBy(() -> FractionalDataSize.parse("-1.5MB"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Does not match data size pattern");
  }
}
