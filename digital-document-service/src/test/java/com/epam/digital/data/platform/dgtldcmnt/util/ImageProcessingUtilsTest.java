/*
 * Copyright 2025 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.epam.digital.data.platform.dgtldcmnt.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageProcessingUtilsTest {

  @Test
  @DisplayName("requiresAlphaChannel returns false for RGB image")
  void requiresAlphaChannel_rgbImage_returnsFalse() {
    var image = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
    assertFalse(ImageProcessingUtils.requiresAlphaChannel(image));
  }

  @Test
  @DisplayName("requiresAlphaChannel returns true for ARGB image")
  void requiresAlphaChannel_argbImage_returnsTrue() {
    var image = new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB);
    assertTrue(ImageProcessingUtils.requiresAlphaChannel(image));
  }

  @Test
  @DisplayName("requiresAlphaChannel returns true for 4BYTE_ABGR image")
  void requiresAlphaChannel_4ByteAbgrImage_returnsTrue() {
    var image = new BufferedImage(10, 10, BufferedImage.TYPE_4BYTE_ABGR);
    assertTrue(ImageProcessingUtils.requiresAlphaChannel(image));
  }

  @Test
  @DisplayName("requiresAlphaChannel returns true for ARGB_PRE image")
  void requiresAlphaChannel_argbPreImage_returnsTrue() {
    var image = new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB_PRE);
    assertTrue(ImageProcessingUtils.requiresAlphaChannel(image));
  }

  @Test
  @DisplayName("calculateNewImageDimensions returns original size when within bounds")
  void calculateNewDimensions_withinBounds_returnsOriginal() {
    var image = new BufferedImage(500, 300, BufferedImage.TYPE_INT_RGB);
    var dims = ImageProcessingUtils.calculateNewImageDimensions(image, 1000, 1000);
    assertEquals(500, dims.getWidth());
    assertEquals(300, dims.getHeight());
  }

  @Test
  @DisplayName("calculateNewImageDimensions scales down by width when only width exceeded")
  void calculateNewDimensions_widthExceeded_scalesDownByWidth() {
    var image = new BufferedImage(2000, 500, BufferedImage.TYPE_INT_RGB);
    var dims = ImageProcessingUtils.calculateNewImageDimensions(image, 1000, 2000);
    assertEquals(1000, dims.getWidth());
    assertEquals(250, dims.getHeight());
  }

  @Test
  @DisplayName("calculateNewImageDimensions scales down by height when only height exceeded")
  void calculateNewDimensions_heightExceeded_scalesDownByHeight() {
    var image = new BufferedImage(500, 2000, BufferedImage.TYPE_INT_RGB);
    var dims = ImageProcessingUtils.calculateNewImageDimensions(image, 2000, 1000);
    assertEquals(250, dims.getWidth());
    assertEquals(1000, dims.getHeight());
  }

  @Test
  @DisplayName("calculateNewImageDimensions applies both constraints when both exceeded")
  void calculateNewDimensions_bothExceeded_respectsBothConstraints() {
    var image = new BufferedImage(2000, 2000, BufferedImage.TYPE_INT_RGB);
    var dims = ImageProcessingUtils.calculateNewImageDimensions(image, 800, 600);
    assertTrue(dims.getWidth() <= 800);
    assertTrue(dims.getHeight() <= 600);
  }

  @Test
  @DisplayName("calculateNewImageDimensions ignores zero max width")
  void calculateNewDimensions_zeroMaxWidth_onlyConstrainsByHeight() {
    var image = new BufferedImage(5000, 2000, BufferedImage.TYPE_INT_RGB);
    var dims = ImageProcessingUtils.calculateNewImageDimensions(image, 0, 1000);
    assertEquals(1000, dims.getHeight());
    assertEquals(2500, dims.getWidth());
  }

  @Test
  @DisplayName("calculateNewImageDimensions ignores zero max height")
  void calculateNewDimensions_zeroMaxHeight_onlyConstrainsByWidth() {
    var image = new BufferedImage(2000, 5000, BufferedImage.TYPE_INT_RGB);
    var dims = ImageProcessingUtils.calculateNewImageDimensions(image, 1000, 0);
    assertEquals(1000, dims.getWidth());
    assertEquals(2500, dims.getHeight());
  }

  @Test
  @DisplayName("resizeImage creates RGB image when preserveAlpha is false")
  void resizeImage_noAlpha_createsRgbImage() {
    var image = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
    var dims = new ImageProcessingUtils.ImageDimensions(100, 50);
    var result = ImageProcessingUtils.resizeImage(image, dims, false);
    assertEquals(100, result.getWidth());
    assertEquals(50, result.getHeight());
    assertEquals(BufferedImage.TYPE_INT_RGB, result.getType());
  }

  @Test
  @DisplayName("resizeImage creates ARGB image when preserveAlpha is true")
  void resizeImage_withAlpha_createsArgbImage() {
    var image = new BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB);
    var dims = new ImageProcessingUtils.ImageDimensions(100, 50);
    var result = ImageProcessingUtils.resizeImage(image, dims, true);
    assertEquals(100, result.getWidth());
    assertEquals(50, result.getHeight());
    assertEquals(BufferedImage.TYPE_INT_ARGB, result.getType());
  }

  @Test
  @DisplayName("writeImageAsJpeg returns valid JPEG bytes")
  void writeImageAsJpeg_validImage_returnsJpegBytes() throws IOException {
    var image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
    byte[] bytes = ImageProcessingUtils.writeImageAsJpeg(image, 0.8f);
    assertNotNull(bytes);
    assertTrue(bytes.length > 0);
    assertNotNull(ImageIO.read(new ByteArrayInputStream(bytes)));
  }

  @Test
  @DisplayName("writeImageAsJpeg with quality 0 skips compression mode")
  void writeImageAsJpeg_zeroQuality_returnsJpegBytes() throws IOException {
    var image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
    byte[] bytes = ImageProcessingUtils.writeImageAsJpeg(image, 0f);
    assertNotNull(bytes);
    assertTrue(bytes.length > 0);
  }

  @Test
  @DisplayName("writeImageAsPng returns valid PNG bytes")
  void writeImageAsPng_validImage_returnsPngBytes() throws IOException {
    var image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
    byte[] bytes = ImageProcessingUtils.writeImageAsPng(image);
    assertNotNull(bytes);
    assertTrue(bytes.length > 0);
    assertNotNull(ImageIO.read(new ByteArrayInputStream(bytes)));
  }
}
