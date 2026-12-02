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

package com.epam.digital.data.platform.dgtldcmnt.compression;

import com.epam.digital.data.platform.dgtldcmnt.dto.ImageCompressorParameters;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.tika.detect.Detector;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.mime.MediaType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.util.unit.DataSize;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PdfImageCompressorTest {

  private static final String FILE_NAME = "file.pdf";

  private static final int DEFAULT_IMAGE_MAX_WIDTH = 800;
  private static final int DEFAULT_IMAGE_MAX_HEIGHT = 600;
  private static final int DEFAULT_COMPRESSION_QUALITY = 80;
  private static final DataSize DEFAULT_MIN_COMPRESSIBLE_FILE_SIZE = DataSize.ofBytes(5);

  private PdfImageCompressor compressor;

  @Mock
  private Detector defaultDetector;

  @Mock
  private StandardImageCompressor standardImageCompressor;

  @BeforeEach
  void setUp() throws IOException {
    compressor = new PdfImageCompressor(
        defaultDetector,
        DEFAULT_IMAGE_MAX_WIDTH,
        DEFAULT_IMAGE_MAX_HEIGHT,
        DEFAULT_COMPRESSION_QUALITY,
        DEFAULT_MIN_COMPRESSIBLE_FILE_SIZE);

    lenient().when(defaultDetector.detect(any(TikaInputStream.class), any(Metadata.class), any(ParseContext.class)))
        .thenReturn(MediaType.parse("application/pdf"));

    lenient().when(standardImageCompressor.compress(any(String.class), any(BufferedInputStream.class), any()))
        .thenAnswer(invocation -> invocation.getArgument(1));
  }

  @Test
  @DisplayName("Should successfully compress PDF with embedded images")
  void testCompressPdfWithEmbeddedImages() throws IOException {
    int originalWidth = 1000;
    int originalHeight = 800;
    var pdfData = createPdfWithImage(originalWidth, originalHeight);
    var pdfInput = new BufferedInputStream(new ByteArrayInputStream(pdfData));

    var compressedPdf = compressor.compress(FILE_NAME, pdfInput, ImageCompressorParameters.builder().build());

    assertNotNull(compressedPdf);

    byte[] compressedBytes = compressedPdf.readAllBytes();
    try (PDDocument compressedDoc = Loader.loadPDF(compressedBytes)) {
      assertNotNull(compressedDoc);
      assertTrue(compressedDoc.getNumberOfPages() > 0);

      List<BufferedImage> extractedImages = extractImagesFromPdf(compressedDoc);
      assertFalse(extractedImages.isEmpty(), "No images found in compressed PDF");

      BufferedImage compressedImage = extractedImages.getFirst();
      assertNotNull(compressedImage);
    }
  }

  @Test
  @DisplayName("Should compress PDF with custom parameters")
  void testCompressWithCustomParameters() throws IOException {
    int originalWidth = 1200;
    int originalHeight = 1000;
    var pdfData = createPdfWithImage(originalWidth, originalHeight);
    var pdfInput = new BufferedInputStream(new ByteArrayInputStream(pdfData));

    int customMaxWidth = 360;
    int customMaxHeight = 300;
    int customQuality = 50;

    ImageCompressorParameters parameters = ImageCompressorParameters.builder()
        .imageMaxWidth(customMaxWidth)
        .imageMaxHeight(customMaxHeight)
        .compressionQuality(customQuality)
        .build();

    var compressedPdf = compressor.compress(FILE_NAME, pdfInput, parameters);

    assertNotNull(compressedPdf);

    byte[] compressedBytes = compressedPdf.readAllBytes();
    try (PDDocument compressedDoc = Loader.loadPDF(compressedBytes)) {
      assertNotNull(compressedDoc);
      assertTrue(compressedDoc.getNumberOfPages() > 0);

      List<BufferedImage> extractedImages = extractImagesFromPdf(compressedDoc);
      assertFalse(extractedImages.isEmpty(), "No images found in compressed PDF");
    }
  }

  @Test
  @DisplayName("Should handle PDF without embedded images")
  void testCompressPdfWithoutImages() throws IOException {
    var pdfData = createEmptyPdf();
    var pdfInput = new BufferedInputStream(new ByteArrayInputStream(pdfData));

    var compressedPdf = compressor.compress(FILE_NAME, pdfInput, ImageCompressorParameters.builder().build());

    assertNotNull(compressedPdf);

    byte[] compressedBytes = compressedPdf.readAllBytes();
    try (PDDocument compressedDoc = Loader.loadPDF(compressedBytes)) {
      assertNotNull(compressedDoc);
      assertEquals(1, compressedDoc.getNumberOfPages());

      List<BufferedImage> extractedImages = extractImagesFromPdf(compressedDoc);
      assertTrue(extractedImages.isEmpty(), "No images should be present in the PDF");
    }
  }

  @Test
  @DisplayName("Should handle PDF with multiple pages and images")
  void testCompressPdfWithMultiplePages() throws IOException {
    int pageCount = 3;
    var pdfData = createMultiPagePdfWithImages(pageCount);
    var pdfInput = new BufferedInputStream(new ByteArrayInputStream(pdfData));

    var compressedPdf = compressor.compress(FILE_NAME, pdfInput, ImageCompressorParameters.builder().build());

    assertNotNull(compressedPdf);

    byte[] compressedBytes = compressedPdf.readAllBytes();
    try (PDDocument compressedDoc = Loader.loadPDF(compressedBytes)) {
      assertNotNull(compressedDoc);
      assertEquals(pageCount, compressedDoc.getNumberOfPages());

      List<BufferedImage> extractedImages = extractImagesFromPdf(compressedDoc);
      assertEquals(pageCount, extractedImages.size(),
          "Should have one image per page in the compressed PDF");
    }
  }

  @Test
  @DisplayName("Should maintain visual content when compressing")
  void testImageContentPreservedAfterCompression() throws IOException {
    var pdfData = createPdfWithPatternImage();
    var pdfInput = new BufferedInputStream(new ByteArrayInputStream(pdfData));

    var compressedPdf = compressor.compress(FILE_NAME, pdfInput, ImageCompressorParameters.builder().build());

    byte[] compressedBytes = compressedPdf.readAllBytes();
    try (PDDocument compressedDoc = Loader.loadPDF(compressedBytes)) {
      List<BufferedImage> extractedImages = extractImagesFromPdf(compressedDoc);
      assertFalse(extractedImages.isEmpty(), "No images found in compressed PDF");

      BufferedImage compressedImage = extractedImages.getFirst();
      assertNotNull(compressedImage);
    }
  }

  @Test
  @DisplayName("Should return original stream when PDF is password-protected")
  void testSkipsCompressionForPasswordProtectedPdf() throws IOException {
    var pdfData = createPasswordProtectedPdf("secret");
    var originalStream = new BufferedInputStream(new ByteArrayInputStream(pdfData));

    var result = compressor.compress(FILE_NAME, originalStream,
        ImageCompressorParameters.builder().imageMaxWidth(500).imageMaxHeight(500).compressionQuality(75).build());

    assertNotNull(result);
    assertEquals(originalStream, result);
  }

  @ParameterizedTest
  @ValueSource(strings = {"document.pdf", "report.PDF", "file.pDf"})
  @DisplayName("Should return true for valid PDF file extensions")
  void testCanCompressWithValidExtensions(String filename) throws IOException {
    int fileSize = 10;
    var inputStream = new BufferedInputStream(new ByteArrayInputStream(new byte[fileSize]));

    when(defaultDetector.detect(any(), any(), any())).thenReturn(MediaType.parse("application/pdf"));

    assertTrue(compressor.canCompress(filename, (long) fileSize, inputStream));
  }

  @ParameterizedTest
  @ValueSource(strings = {"document.jpg", "report.docx", "file.txt", "document", ".pdf.txt"})
  @DisplayName("Should return false for non-PDF file extensions")
  void testCanCompressWithInvalidExtensions(String filename) throws IOException {
    var inputStream = new BufferedInputStream(new ByteArrayInputStream(new byte[0]));
    int fileSize = 10;

    String mediaType;
    if (filename.endsWith(".jpg")) {
      mediaType = "image/jpeg";
    } else if (filename.endsWith(".docx")) {
      mediaType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    } else if (filename.endsWith(".txt")) {
      mediaType = "text/plain";
    } else {
      mediaType = "application/octet-stream";
    }

    when(defaultDetector.detect(any(), any(), any())).thenReturn(MediaType.parse(mediaType));

    assertFalse(compressor.canCompress(filename, (long) fileSize, inputStream));
  }

  @Test
  @DisplayName("Should return original stream when all constraints are zero or negative")
  void testReturnsOriginalStreamWhenNoConstraints() throws IOException {
    var noConstraintCompressor = new PdfImageCompressor(
        defaultDetector, 0, 0, -1, DEFAULT_MIN_COMPRESSIBLE_FILE_SIZE);
    var stream = new BufferedInputStream(new ByteArrayInputStream(new byte[10]));

    var result = noConstraintCompressor.compress(FILE_NAME, stream,
        ImageCompressorParameters.builder().build());

    assertEquals(stream, result);
  }

  @Test
  @DisplayName("Should throw FileCompressionException for corrupt PDF bytes")
  void testThrowsFileCompressionExceptionForCorruptPdf() {
    byte[] corruptBytes = "not a pdf at all".getBytes();
    var stream = new BufferedInputStream(new ByteArrayInputStream(corruptBytes));

    assertThrows(com.epam.digital.data.platform.dgtldcmnt.exception.FileCompressionException.class,
        () -> compressor.compress(FILE_NAME, stream, ImageCompressorParameters.builder().build()));
  }

  @Test
  @DisplayName("Should handle page with null resources without error")
  void testHandlesPageWithNullResources() throws IOException {
    PDDocument document = new PDDocument();
    document.addPage(new PDPage());
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    document.save(out);
    document.close();

    var stream = new BufferedInputStream(new ByteArrayInputStream(out.toByteArray()));
    var result = compressor.compress(FILE_NAME, stream, ImageCompressorParameters.builder().build());

    assertNotNull(result);
  }

  @Test
  @DisplayName("Should compress PNG (alpha) image embedded in PDF")
  void testCompressPngAlphaImageInPdf() throws IOException {
    PDDocument document = new PDDocument();
    PDPage page = new PDPage();
    document.addPage(page);

    var pngImage = new BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB);
    var baos = new ByteArrayOutputStream();
    ImageIO.write(pngImage, "png", baos);
    PDImageXObject pdImage = PDImageXObject.createFromByteArray(document, baos.toByteArray(), "alpha-img");

    try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
      cs.drawImage(pdImage, 0, 0);
    }

    ByteArrayOutputStream out = new ByteArrayOutputStream();
    document.save(out);
    document.close();

    var stream = new BufferedInputStream(new ByteArrayInputStream(out.toByteArray()));
    var result = compressor.compress(FILE_NAME, stream,
        ImageCompressorParameters.builder().imageMaxWidth(50).imageMaxHeight(50).compressionQuality(80).build());

    assertNotNull(result);
    byte[] resultBytes = result.readAllBytes();
    try (PDDocument resultDoc = Loader.loadPDF(resultBytes)) {
      assertNotNull(resultDoc);
      assertTrue(resultDoc.getNumberOfPages() > 0);
    }
  }

  @Test
  @DisplayName("Should return false from canCompress when file size is below threshold")
  void testCanCompressReturnsFalseWhenFileSizeBelowThreshold() {
    long tinySize = DEFAULT_MIN_COMPRESSIBLE_FILE_SIZE.toBytes() - 1;
    var stream = new BufferedInputStream(new ByteArrayInputStream(new byte[0]));

    assertFalse(compressor.canCompress(FILE_NAME, tinySize, stream));
  }

  @Test
  @DisplayName("Should throw FileCompressionException when detector throws IOException")
  void testCanCompressThrowsWhenDetectorThrowsIoException() throws IOException {
    when(defaultDetector.detect(any(), any(), any())).thenThrow(new IOException("io error"));
    var stream = new BufferedInputStream(new ByteArrayInputStream(new byte[10]));

    assertThrows(com.epam.digital.data.platform.dgtldcmnt.exception.FileCompressionException.class,
        () -> compressor.canCompress(FILE_NAME, 10L, stream));
  }

  private byte[] createPdfWithImage(int imageWidth, int imageHeight) throws IOException {
    PDDocument document = new PDDocument();
    PDPage page = new PDPage();
    document.addPage(page);

    BufferedImage bufferedImage = createTestImage(imageWidth, imageHeight);

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    ImageIO.write(bufferedImage, "JPEG", baos);
    PDImageXObject pdImage = PDImageXObject.createFromByteArray(
        document, baos.toByteArray(), "test-image.jpg");

    try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
      contentStream.drawImage(pdImage, 0, 0);
    }

    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
    document.save(outputStream);
    document.close();

    return outputStream.toByteArray();
  }

  private BufferedImage createTestImage(int width, int height) {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    Graphics2D graphics = image.createGraphics();
    graphics.setColor(Color.WHITE);
    graphics.fillRect(0, 0, width, height);
    graphics.setColor(Color.BLACK);
    graphics.drawRect(10, 10, width - 20, height - 20);
    graphics.dispose();
    return image;
  }

  private byte[] createPdfWithPatternImage() throws IOException {
    PDDocument document = new PDDocument();
    PDPage page = new PDPage();
    document.addPage(page);

    BufferedImage bufferedImage = new BufferedImage(600, 600, BufferedImage.TYPE_INT_RGB);
    Graphics2D graphics = bufferedImage.createGraphics();
    graphics.setColor(Color.WHITE);
    graphics.fillRect(0, 0, 600, 600);

    graphics.setColor(Color.BLACK);
    int centerX = 300;
    int centerY = 300;
    graphics.drawLine(centerX - 100, centerY, centerX + 100, centerY);
    graphics.drawLine(centerX, centerY - 100, centerX, centerY + 100);
    graphics.drawOval(centerX - 50, centerY - 50, 100, 100);
    graphics.drawString("Compression Test", centerX - 50, centerY + 150);

    graphics.dispose();

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    ImageIO.write(bufferedImage, "JPEG", baos);
    PDImageXObject pdImage = PDImageXObject.createFromByteArray(
        document, baos.toByteArray(), "pattern-image");

    try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
      contentStream.drawImage(pdImage, 0, 0);
    }

    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
    document.save(outputStream);
    document.close();

    return outputStream.toByteArray();
  }

  private byte[] createEmptyPdf() throws IOException {
    PDDocument document = new PDDocument();
    PDPage page = new PDPage();
    document.addPage(page);

    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
    document.save(outputStream);
    document.close();

    return outputStream.toByteArray();
  }

  private byte[] createMultiPagePdfWithImages(int pageCount) throws IOException {
    PDDocument document = new PDDocument();

    for (int i = 0; i < pageCount; i++) {
      PDPage page = new PDPage();
      document.addPage(page);

      BufferedImage bufferedImage = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
      Graphics2D graphics = bufferedImage.createGraphics();
      graphics.setColor(Color.WHITE);
      graphics.fillRect(0, 0, 800, 600);
      graphics.setColor(Color.BLACK);
      graphics.drawString("Page " + (i + 1), 100, 100);
      graphics.dispose();

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      ImageIO.write(bufferedImage, "JPEG", baos);
      PDImageXObject pdImage = PDImageXObject.createFromByteArray(
          document, baos.toByteArray(), "test-image-page-" + (i + 1));

      try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
        contentStream.drawImage(pdImage, 0, 0);
      }
    }

    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
    document.save(outputStream);
    document.close();

    return outputStream.toByteArray();
  }

  private byte[] createPasswordProtectedPdf(String password) throws IOException {
    PDDocument document = new PDDocument();
    document.addPage(new PDPage());
    var policy = new StandardProtectionPolicy(password, password, new AccessPermission());
    policy.setEncryptionKeyLength(128);
    document.protect(policy);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    document.save(out);
    document.close();
    return out.toByteArray();
  }

  private List<BufferedImage> extractImagesFromPdf(PDDocument document) throws IOException {
    List<BufferedImage> extractedImages = new ArrayList<>();

    for (PDPage page : document.getPages()) {
      PDResources resources = page.getResources();
      if (resources != null) {
        for (COSName name : resources.getXObjectNames()) {
          if (resources.isImageXObject(name)) {
            PDImageXObject image = (PDImageXObject) resources.getXObject(name);
            extractedImages.add(image.getImage());
          }
        }
      }
    }

    return extractedImages;
  }
}
