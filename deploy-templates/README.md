# digital-document-service

![Version: 1.9.10](https://img.shields.io/badge/Version-1.9.10-informational?style=flat-square) ![Type: application](https://img.shields.io/badge/Type-application-informational?style=flat-square) ![AppVersion: 1.9.10](https://img.shields.io/badge/AppVersion-1.9.10-informational?style=flat-square)
digital-document-service
**Homepage:** <OSS-DDM>
## Maintainers

| Name | Email | Url |
| ---- | ------ | --- |
| oss-ddm |  |  |
## Source Code

* <https://github.com/epam/edp-ddm-digital-document-service>

## Values

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| clusterName | string | `""` |  |
| config.bpms.url | string | `"http://bpms:8080"` |  |
| config.digitalDocuments.maxFileSize | string | `"100MB"` |  |
| config.digitalDocuments.maxTotalFileSize | string | `"100MB"` |  |
| config.fsv.url | string | `"http://form-submission-validation:8080"` |  |
| config.tracing.samplingProbability | float | `0.1` |  |
| container.envVars | object | `{}` |  |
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
| extraTrafficExcludeOutboundPorts | string | `"9092,4317,9000,9093,8181"` |  |
| fileStorageBucket.name | string | `"lowcode-file-storage"` |  |
| global.deploymentMode | string | `nil` |  |
| global.imagePullSecrets | list | `[]` |  |
| global.imageRegistry | string | `nil` |  |
| hpa.enabled | bool | `false` |  |
| hpa.maxReplicas | int | `3` |  |
| hpa.minReplicas | int | `1` |  |
| image.pullPolicy | string | `"Always"` |  |
| image.pullSecrets[0] | string | `"regcred"` |  |
| image.repository | string | `"digital-document-service"` |  |
| image.tag | string | `"latest"` |  |
| ingress.enabled | bool | `true` |  |
| ingress.ingressClassName | string | `""` |  |
| istio.sidecar.enabled | bool | `true` |  |
| istio.sidecar.requestsLimitsEnabled | bool | `true` |  |
| istio.sidecar.resources.limits | object | `{}` |  |
| istio.sidecar.resources.replicas | int | `1` |  |
| istio.sidecar.resources.requests | object | `{}` |  |
| kafka.bootstrapServers | string | `""` |  |
| kafka.clusterName | string | `"kafka-cluster"` |  |
| kafka.errorHandler.initialInterval | int | `1500` |  |
| kafka.errorHandler.maxElapsedTime | int | `6000` |  |
| kafka.errorHandler.multiplier | int | `2` |  |
| kafka.numPartitions | int | `15` |  |
| kafka.replicationFactor | int | `1` |  |
| kafka.secretName | string | `""` |  |
| kafka.ssl.certType | string | `"PEM"` |  |
| kafka.ssl.enabled | bool | `true` |  |
| kafkachecker.enabled | bool | `true` |  |
| kafkachecker.image.pullPolicy | string | `"IfNotPresent"` |  |
| kafkachecker.image.repository | string | `"busybox"` |  |
| kafkachecker.image.tag | float | `1.32` |  |
| kafkachecker.securityContext.allowPrivilegeEscalation | bool | `false` |  |
| kafkachecker.securityContext.runAsGroup | int | `1000` |  |
| kafkachecker.securityContext.runAsNonRoot | bool | `true` |  |
| kafkachecker.securityContext.runAsUser | int | `1000` |  |
| keycloak.certificatesEndpoint | string | `"/protocol/openid-connect/certs"` |  |
| keycloak.realms.admin | string | `"admin"` |  |
| keycloak.realms.mygov-biz | string | `"mygov-biz-portal"` |  |
| keycloak.url | string | `""` |  |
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
| otelExporter.endpoint | string | `"http://jaeger-collector.opentelemetry-operator:4318/v1/traces"` |  |
| podAnnotations | object | `{}` |  |
| podSecurityContext | object | `{}` |  |
| s3.bucketName | string | `"lowcode-file-storage"` |  |
| s3.certSecretKey | string | `""` |  |
| s3.certSecretName | string | `""` |  |
| s3.host | string | `""` |  |
| s3.transportProtocol | string | `"http"` |  |
| schedulerName | string | `""` |  |
| service.port | int | `8080` |  |
| serviceAccount.create | bool | `true` |  |
| serviceMonitor.enabled | bool | `false` |  |
| serviceMonitor.interval | string | `"15s"` |  |
| serviceMonitor.scrapePath | string | `"/actuator/prometheus"` |  |
| terminationGracePeriodSeconds | int | `30` |  |
