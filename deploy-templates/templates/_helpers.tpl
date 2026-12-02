{{- define "digital-document-service.certificate.kafkaSecretName" -}}
{{- printf "%s-client-tls-kafka" (include "digital-document-service.name" .) | trunc 63 | trimSuffix "-" -}}
{{- end }}
{{- define "digital-document-service.certificate.postgresSecretName" -}}
{{- printf "%s-client-tls-postgres" (include "digital-document-service.name" .) | trunc 63 | trimSuffix "-" -}}
{{- end }}
{{- define "digital-document-service.name" }}
{{- default .Chart.Name .Values.nameOverride | trunc 63 | trimSuffix "-" }}
{{- end }}

{{- define "digital-document-service.chart" }}
{{- printf "%s-%s" .Chart.Name .Chart.Version | replace "+" "_" | trunc 63 | trimSuffix "-" }}
{{- end }}

{{- define "digital-document-service.labels" }}
helm.sh/chart: {{ include "digital-document-service.chart" . }}
{{ include "digital-document-service.selectorLabels" . }}
{{- if .Chart.AppVersion }}
app.kubernetes.io/version: {{ .Chart.AppVersion | quote }}
{{- end }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
{{- end }}

{{- define "digital-document-service.selectorLabels" }}
app.kubernetes.io/name: {{ include "digital-document-service.name" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
{{- end }}

{{- define "digital-document-service.serviceAccountName" }}
{{- if .Values.serviceAccount.create }}
{{- default (include "digital-document-service.name" .) .Values.serviceAccount.name }}
{{- else }}
{{- default "default" .Values.serviceAccount.name }}
{{- end }}
{{- end }}

{{- define "keycloak.urlPrefix" }}
{{- printf "%s%s%s" .Values.keycloak.url "/realms/" .Release.Namespace }}
{{- end }}

{{- define "issuer.mygov-biz" }}
{{- printf "%s-%s" (include "keycloak.urlPrefix" .) (index .Values "keycloak" "realms" "mygov-biz") }}
{{- end }}

{{- define "issuer.admin" }}
{{- printf "%s-%s" (include "keycloak.urlPrefix" .) .Values.keycloak.realms.admin }}
{{- end }}

{{- define "issuer.officer-portal" -}}
{{- printf "%s-%s" (include "keycloak.urlPrefix" .) .Values.keycloak.realms.officerPortal -}}
{{- end }}

{{- define "jwksUri.mygov-biz" }}
{{- printf "%s-%s%s" (include "keycloak.urlPrefix" .) (index .Values "keycloak" "realms" "mygov-biz") .Values.keycloak.certificatesEndpoint }}
{{- end }}

{{- define "jwksUri.admin" }}
{{- printf "%s-%s%s" (include "keycloak.urlPrefix" .) .Values.keycloak.realms.admin .Values.keycloak.certificatesEndpoint }}
{{- end }}

{{- define "jwksUri.officer-portal" -}}
{{- printf "%s-%s%s" (include "keycloak.urlPrefix" .) .Values.keycloak.realms.officerPortal .Values.keycloak.certificatesEndpoint -}}
{{- end }}

{{- define "traffic.excludeOutboundPorts" }}
{{- $ports := list }}
{{- if .Values.extraTrafficExcludeOutboundPorts }}
{{- $ports = append $ports .Values.extraTrafficExcludeOutboundPorts }}
{{- end }}
{{- if $ports }}
{{- join "," $ports }}
{{- end }}
{{- end }}

{{- define "digital-document-service.istioResources" }}
{{- if .Values.istio.sidecar.resources.limits.cpu }}
sidecar.istio.io/proxyCPULimit: {{ .Values.istio.sidecar.resources.limits.cpu | quote }}
{{- end }}
{{- if .Values.istio.sidecar.resources.limits.memory }}
sidecar.istio.io/proxyMemoryLimit: {{ .Values.istio.sidecar.resources.limits.memory | quote }}
{{- end }}
{{- if .Values.istio.sidecar.resources.requests.cpu }}
sidecar.istio.io/proxyCPU: {{ .Values.istio.sidecar.resources.requests.cpu | quote }}
{{- end }}
{{- if .Values.istio.sidecar.resources.requests.memory }}
sidecar.istio.io/proxyMemory: {{ .Values.istio.sidecar.resources.requests.memory | quote }}
{{- end }}
{{- end }}

{{- define "opa.logLevel" }}
{{- $level := .Values.logLevel | default "info" | lower }}
{{- if eq $level "trace" }}
debug
{{- else if or (eq $level "warn") (eq $level "warning") }}
error
{{- else if has $level (list "debug" "info" "error") }}
{{ $level }}
{{- else }}
{{ fail (printf "invalid logLevel for OPA: %q. Allowed values are: debug, info, error (trace→debug, warn→error)" $level) }}
{{- end }}
{{- end }}

{{- define "s3.bucketName" }}
{{- if .Values.s3.bucketNameOverride }}
{{- .Values.s3.bucketNameOverride }}
{{- else }}
{{- printf "%s-%s-%s" .Values.clusterName .Release.Namespace .Values.s3.bucketName }}
{{- end }}
{{- end }}

{{- define "database.name" -}}
{{- if .Values.postgres.databaseOverwrite -}}
{{- .Values.postgres.databaseOverwrite -}}
{{- else -}}
{{- $clusterName := .Values.clusterName | replace "-" "_" -}}
{{- $releaseNameSpace := .Release.Namespace | replace "-" "_" -}}
{{- printf "%s_%s_%s" $clusterName $releaseNameSpace .Values.postgres.database -}}
{{- end -}}
{{- end -}}
