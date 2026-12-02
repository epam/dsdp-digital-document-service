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

import com.epam.digital.data.platform.bpms.client.config.FeignConfig;
import jakarta.servlet.MultipartConfigElement;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.http.converter.autoconfigure.ClientHttpMessageConvertersCustomizer;
import org.springframework.boot.servlet.autoconfigure.MultipartProperties;
import org.springframework.cloud.openfeign.support.FeignHttpMessageConverters;
import org.springframework.cloud.openfeign.support.HttpMessageConverterCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.unit.DataSize;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.net.http.HttpClient;

@Configuration
@RequiredArgsConstructor
@Import({FeignConfig.class})
public class GeneralConfig implements WebMvcConfigurer {

  private final MultipartProperties multipartProperties;
  private final DigitalDocumentsConfigurationProperties digitalDocumentsProperties;

  @Bean
  @Primary
  public MultipartConfigElement multipartConfigElement() {
    multipartProperties.setMaxFileSize(
        DataSize.ofBytes(digitalDocumentsProperties.getMaxFileSize().toBytes()));
    multipartProperties.setMaxRequestSize(
        DataSize.ofBytes(digitalDocumentsProperties.getMaxTotalFileSize().toBytes()));
    return this.multipartProperties.createMultipartConfig();
  }

  @Bean
  @ConditionalOnMissingBean
  public FeignHttpMessageConverters feignHttpMessageConverters(
      ObjectProvider<ClientHttpMessageConvertersCustomizer> customizers,
      ObjectProvider<HttpMessageConverterCustomizer> cloudCustomizers) {
    return new FeignHttpMessageConverters(customizers, cloudCustomizers);
  }

  @Bean
  @ConditionalOnMissingBean(RestTemplate.class)
  public RestTemplate restTemplate() {
    var template = new RestTemplate();
    template.setRequestFactory(
        new JdkClientHttpRequestFactory(HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()));
    return template;
  }
}
