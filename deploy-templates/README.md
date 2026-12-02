# digital-document-service

![Version: 1.9.10](https://img.shields.io/badge/Version-1.9.10-informational?style=flat-square) ![Type: application](https://img.shields.io/badge/Type-application-informational?style=flat-square) ![AppVersion: 1.9.10](https://img.shields.io/badge/AppVersion-1.9.10-informational?style=flat-square)
digital-document-service
**Homepage:** <https://github.com/epam/dsdp-digital-document-service>
## Maintainers

| Name | Email | Url |
| ---- | ------ | --- |
| DEV Team |  |  |
## Source Code

* <https://github.com/epam/dsdp-digital-document-service>

## Values

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| certificate.issuerName | string | `""` |  |
| certificate.kafka.enabled | bool | `false` |  |
| certificate.postgres.enabled | bool | `false` |  |
| clusterName | string | `""` |  |
| config.audit.kafka.schemaRegistryUrl | string | `""` |  |
| config.bpms.url | string | `"http://bpms:8080"` |  |
| config.data-platform.datasource.connectionTimeout | int | `4000` |  |
| config.data-platform.datasource.maxPoolSize | int | `10` |  |
| config.digitalDocuments.compression.enabled | bool | `false` |  |
| config.digitalDocuments.compressionParams.compressionQuality | int | `-1` |  |
| config.digitalDocuments.compressionParams.imageMaxHeight | int | `0` |  |
| config.digitalDocuments.compressionParams.imageMaxWidth | int | `0` |  |
| config.digitalDocuments.compressionParams.minCompressibleFileSize | string | `"1MB"` |  |
| config.digitalDocuments.maxDocumentsPerSearchRequest | int | `10` |  |
| config.digitalDocuments.maxFileSize | string | `"100MB"` |  |
| config.digitalDocuments.maxTotalFileSize | string | `"100MB"` |  |
| config.digitalDocuments.scheduled.cleanDocuments.batchSize | int | `500` |  |
| config.digitalDocuments.scheduled.cleanDocuments.cron | string | `"0 0 23 * * *"` |  |
| config.digitalDocuments.scheduled.cleanDocuments.enabled | bool | `true` |  |
| config.digitalDocuments.scheduled.cleanDocuments.timezone | string | `"UTC"` |  |
| config.fsv.url | string | `"http://form-submission-validation:8080"` |  |
| config.platform.security.csrf.enabled | bool | `true` |  |
| config.spring.cloud.openfeign.client.config.default.connectTimeout | int | `5000` |  |
| config.spring.cloud.openfeign.client.config.default.readTimeout | int | `30000` |  |
| config.spring.cloud.openfeign.httpclient.hc5.enabled | bool | `true` |  |
| config.spring.cloud.openfeign.httpclient.maxConnections | int | `200` |  |
| config.spring.cloud.openfeign.httpclient.maxConnectionsPerRoute | int | `50` |  |
| config.spring.cloud.openfeign.lazy-attributes-resolution | bool | `true` |  |
| config.tracing.samplingProbability | float | `0.1` |  |
| container.extraEnvVars | string | `""` |  |
| container.extraVolumeMounts | string | `""` |  |
| container.extraVolumes | string | `""` |  |
| container.livenessProbe | string | `"httpGet:\n  path: /actuator/health/liveness\n  port: {{ .Values.container.port }}\n  httpHeaders:\n    - name: X-B3-Sampled\n      value: \"0\"\nfailureThreshold: 10\ninitialDelaySeconds: 70\nperiodSeconds: 10\nsuccessThreshold: 1\ntimeoutSeconds: 5\n"` |  |
| container.port | int | `8080` |  |
| container.readinessProbe | string | `"httpGet:\n  path: /actuator/health/readiness\n  port: {{ .Values.container.port }}\n  httpHeaders:\n    - name: X-B3-Sampled\n      value: \"0\"\nfailureThreshold: 30\ninitialDelaySeconds: 30\nperiodSeconds: 10\nsuccessThreshold: 1\ntimeoutSeconds: 1\n"` |  |
| container.resources.limits | object | `{}` |  |
| container.resources.requests | object | `{}` |  |
| container.securityContext | object | `{}` |  |
| dnsPolicy | string | `""` |  |
| dnsWildcard | string | `""` |  |
| extraInitContainers | string | `""` |  |
| extraTrafficExcludeOutboundPorts | string | `""` |  |
| fileStorageBucket.name | string | `"lowcode-file-storage"` |  |
| global.deploymentMode | string | `nil` |  |
| global.drdp.enabled | bool | `false` |  |
| global.imagePullSecrets | list | `[]` |  |
| global.imageRegistry | string | `nil` |  |
| hpa.enabled | bool | `false` |  |
| hpa.maxReplicas | int | `3` |  |
| hpa.minReplicas | int | `1` |  |
| image.digest | string | `""` |  |
| image.pullPolicy | string | `"Always"` |  |
| image.pullSecrets[0] | string | `"regcred"` |  |
| image.repository | string | `"digital-document-service"` |  |
| image.tag | string | `"latest"` |  |
| ingress.enabled | bool | `true` |  |
| ingress.ingressClassName | string | `""` |  |
| ingress.istioGatewayPort | int | `443` |  |
| istio.sidecar.enabled | bool | `true` |  |
| istio.sidecar.requestsLimitsEnabled | bool | `true` |  |
| istio.sidecar.resources.limits | object | `{}` |  |
| istio.sidecar.resources.replicas | int | `1` |  |
| istio.sidecar.resources.requests | object | `{}` |  |
| jaegerTracing.enabled | bool | `false` |  |
| kafka.bootstrapServers | string | `""` |  |
| kafka.clusterName | string | `"kafka-cluster"` |  |
| kafka.errorHandler.initialInterval | int | `1500` |  |
| kafka.errorHandler.maxElapsedTime | int | `6000` |  |
| kafka.errorHandler.multiplier | int | `2` |  |
| kafka.numPartitions | int | `15` |  |
| kafka.replicationFactor | int | `1` |  |
| kafka.schemaRegistrySecretName | string | `""` |  |
| kafka.secretName | string | `""` |  |
| kafka.ssl.certType | string | `"PEM"` |  |
| kafka.ssl.enabled | bool | `true` |  |
| keycloak.certificatesEndpoint | string | `"/protocol/openid-connect/certs"` |  |
| keycloak.realms.admin | string | `"admin"` |  |
| keycloak.realms.mygov-biz | string | `"mygov-biz-portal"` |  |
| keycloak.realms.officerPortal | string | `"officer-portal"` |  |
| keycloak.url | string | `""` |  |
| logLevel | string | `"info"` |  |
| networkPolicy.enabled | bool | `true` |  |
| networkPolicy.extraIngressFrom | list | `[]` |  |
| networkPolicy.ingressFrom[0].podSelector.matchLabels."app.kubernetes.io/name" | string | `"bpms"` |  |
| networkPolicy.ingressFrom[1].podSelector.matchLabels."app.kubernetes.io/name" | string | `"business-process-administration-portal"` |  |
| networkPolicy.ingressFrom[2].podSelector.matchLabels."app.kubernetes.io/name" | string | `"excerpt-service-api"` |  |
| networkPolicy.ingressFrom[3].podSelector.matchLabels."app.kubernetes.io/name" | string | `"kong"` |  |
| networkPolicy.ingressFrom[4].podSelector.matchLabels."app.kubernetes.io/name" | string | `"user-process-management"` |  |
| networkPolicy.localDevelopmentIngressFrom[0].podSelector.matchLabels.istio | string | `"ingressgateway"` |  |
| nodeSelector | object | `{}` |  |
| opa.args[0] | string | `"run"` |  |
| opa.args[1] | string | `"--server"` |  |
| opa.args[2] | string | `"--addr=0.0.0.0:8181"` |  |
| opa.args[3] | string | `"/policy/policy.rego"` |  |
| opa.enabled | bool | `true` |  |
| opa.image.pullPolicy | string | `"IfNotPresent"` |  |
| opa.image.repository | string | `"openpolicyagent/opa"` |  |
| opa.image.tag | string | `"1.14.1-envoy"` |  |
| opa.livenessProbe | string | `"httpGet:\n  path: /health\n  port: {{ .Values.opa.port }}\nfailureThreshold: 3\ninitialDelaySeconds: 10\nperiodSeconds: 10\nsuccessThreshold: 1\ntimeoutSeconds: 5\n"` |  |
| opa.policy."policy.rego" | string | `"package envoy.authz\ndefault allow = false\n"` |  |
| opa.port | int | `8181` |  |
| opa.readinessProbe | string | `"httpGet:\n  path: /health?bundle=true\n  port: {{ .Values.opa.port }}\nfailureThreshold: 3\ninitialDelaySeconds: 5\nperiodSeconds: 10\nsuccessThreshold: 1\ntimeoutSeconds: 1\n"` |  |
| opa.resources.limits | object | `{}` |  |
| opa.resources.requests | object | `{}` |  |
| opaPolicyMetadata.documentFields | list | `[]` |  |
| opaPolicyMetadata.requestMap | object | `{}` |  |
| opaPolicyTokenMapping.documentMetadata | object | `{}` |  |
| otelExporter.endpoint | string | `"http://jaeger-collector.opentelemetry-operator:4318/v1/traces"` |  |
| podAnnotations | object | `{}` |  |
| podSecurityContext.fsGroup | int | `1000` |  |
| podSecurityContext.runAsGroup | int | `1000` |  |
| podSecurityContext.runAsNonRoot | bool | `true` |  |
| podSecurityContext.runAsUser | int | `1000` |  |
| postgres.appSecretName | string | `"postgresql-app-secrets"` |  |
| postgres.database | string | `"digital_document"` |  |
| postgres.databaseOverwrite | string | `""` |  |
| postgres.host | string | `""` |  |
| postgres.integrationSecretName | string | `"postgresql-connection-details"` |  |
| postgres.port | string | `""` |  |
| postgres.ssl.caFile | string | `"cacert"` |  |
| postgres.ssl.certFile | string | `"cert"` |  |
| postgres.ssl.defaultMode | int | `288` |  |
| postgres.ssl.enabled | bool | `false` |  |
| postgres.ssl.keyFile | string | `"key_der"` |  |
| postgres.ssl.mountPath | string | `"/etc/x509/pg"` |  |
| s3.bucketName | string | `"lowcode-file-storage"` |  |
| s3.certificateAuthority.private | bool | `false` |  |
| s3.certificateAuthority.secret.key | string | `"cacert"` |  |
| s3.certificateAuthority.secret.mountPath | string | `"/etc/x509/s3"` |  |
| s3.certificateAuthority.secret.name | string | `""` |  |
| s3.url | string | `""` |  |
| schedulerName | string | `""` |  |
| service.port | int | `8080` |  |
| serviceAccount.create | bool | `true` |  |
| serviceMonitor.enabled | bool | `false` |  |
| serviceMonitor.interval | string | `"15s"` |  |
| serviceMonitor.scrapePath | string | `"/actuator/prometheus"` |  |
| terminationGracePeriodSeconds | int | `30` |  |
| trustedSystem.allowedClient | string | `"external-task-user"` |  |
