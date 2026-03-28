# digital-document-service

## Overview

* Digital document service is designed for temporary / intermediate storage of digital document
  files;
* uploading and viewing digital documents by users through UI-forms of business process tasks;
* validation of digital documents when downloading for compliance with the restrictions configured
  for file fields of UI-forms.

## Usage

### Installing on Docker

#### Prerequisites:

1. Installed [Java OpenJDK 17](https://openjdk.org/install/), [Maven](https://maven.apache.org/)
   and [Docker](https://www.docker.com/).
2. Maven is configured to use Nexus repository with all needed dependencies.
3. business-process-management service is configured and running;
4. form-submission-validation service is configured and running;
5. Ceph-storage is configured and running

#### Configuration

* Configuration can be changed
  here [application-local.yml](digital-document-service/src/main/resources/application-local.yml).
* Any jvm attributes can be added to JAVA_OPTS environment variable in
  user-settings-service in [docker-compose.yml](docker-compose.yml).

Available properties are following:

* `bpms.url` - business process management service base url;
* `form-submission-validation.url` - form management service base url;
* `ceph.http-endpoint` - ceph base url;
* `ceph.access-key` - ceph access key;
* `ceph.secret-key` - ceph secret key;
* `ceph.bucket` - ceph bucket name.

#### Installing

1. Build the service
    ```shell
    mvn package
    ```
2. Run Docker-compose
    ```shell
    docker-compose up -d
    ```
3. Go to http://localhost:8080/openapi to open services Swagger, or connect to localhost:5005 with
   remote debug.
4. In case if you need to rebuild the service you also need to remove service docker image:
   ```shell
   docker rmi digital-document-service -f
   ```
5. Go to http://localhost:3030 to open Kafka UI

### Installing on Minikube

#### Prerequisites

1. Installed [Java OpenJDK 17](https://openjdk.org/install/), [Maven](https://maven.apache.org/)
   and [Minikube](https://minikube.sigs.k8s.io/docs/start/).
2. Maven is configured to use Nexus repository with all needed dependencies.
3. On cluster installed:
   1. BPMS
   2. [MinIO](#installing-minio)

#### Installing MinIO
1. Create certificates for MinIO SSL. This will generate private key and certificate for internal host _minio_ and put it to the kubernetes cluster:
   ```shell
   mkdir -p /tmp/.minio/certs
   openssl req -x509 -nodes -days 365 -newkey rsa:2048 -keyout /tmp/.minio/certs/private.key -out /tmp/.minio/certs/public.crt -subj "/CN=minio/O=MinIO"
   kubectl create secret generic minio-tls-secret \
   --from-file=public.crt=/tmp/.minio/certs/public.crt \
   --from-file=private.key=/tmp/.minio/certs/private.key
   ```
2. Install minio standalone:
   ```shell
   helm repo add minio https://charts.min.io/
   helm install minio minio/minio \
   --set mode=standalone \
   --set replicas=1 \
   --set persistence.enabled=true \
   --set persistence.size=1Gi \
   --set resources.requests.memory=256Mi \
   --set resources.limits.memory=512Mi \
   --set tls.enabled=true \
   --set tls.certSecret=minio-tls-secret \
   --set service.type=NodePort \
   --set consoleService.type=NodePort
   ```
3. To be able to go to minio-console use command:
   ```shell
   minikube service minio-console --url
   ```
   In the terminal you'll see the url in format _http://{NODE_IP}:{NODE_PORT}_. Access MinIO console at: https://{NODE_IP}:{NODE_PORT}
   (*IMPORTANT*: Use HTTPS, not HTTP). Your browser will not trust the self-signed certificate, so click Advanced/Proceed anyway
4. Log in to MinIO using credentials stored in *minio* secret:
   ```shell
   kubectl get secret minio -o jsonpath='{.data.rootUser}' | base64 -d
   kubectl get secret minio -o jsonpath='{.data.rootPassword}' | base64 -d
   ```
5. Create bucket with name - lowcode-file-storage (must match `ceph.bucket` in values.yaml)
6. Go to _*Access Keys*_, create new access key and provide access key and secret key in the [values.yaml](minikube-local/values.yaml).
   search for comment - ```# Provide here AWS_ACCESS_KEY_ID and AWS_SECRET_ACCESS_KEY generated in MinIO```

#### Building and deploying service

1. Build the service
    ```shell
    mvn package
    ```
2. Copy the application jar file to root project directory
   ```shell
   mkdir -p target && cp digital-document-service/target/digital-document-service-1.0.0-SNAPSHOT.jar target/
   ```
3. Build Docker image:
   ```shell
   minikube image build -t digital-document-service:latest .
   ```
   You can check if image is built and exists in Minikube by:
   ```shell
   minikube image ls --format=table
   ```
4. Install document-service using Helm:
   ```shell
   helm install digital-document-service-local deploy-templates -f ./minikube-local/values.yaml
   ```
   Or if digital-document-service-local already installed:
   ```shell
   helm upgrade digital-document-service-local deploy-templates -f ./minikube-local/values.yaml
   ```
   In order to uninstall digital-document-service-local use:
   ```shell
   helm uninstall digital-document-service-local
   ```
   If digital-document-service-local is installed and digital-document-service image is rebuilt just delete digital-document-service pod.
5. Deployment health and service logs can be found in Minikube Dashboard:
   ```shell
   minikube dashboard
   ```
   Deleting pods can also be performed here.
6. After service deploying run next:
   ```shell
   minikube service digital-document-service --url
   ```
   In the terminal you'll see the url in format _http://${NODE_IP}:{NODE_PORT}_. Use this url to
   access the application from browser e.g. _http://{NODE_IP}:{NODE_PORT}/openapi_.

### Test execution

* Tests could be run via maven command:
   * `mvn verify` OR using appropriate functions of your IDE. To
     avoid `The filename or extension is too long` error on Windows, please
     uncomment `<fork>false</fork>` in `spring-boot-maven-plugin` configuration

### License

The digital-document-service is Open Source software released under
the [Apache 2.0 license](https://www.apache.org/licenses/LICENSE-2.0).