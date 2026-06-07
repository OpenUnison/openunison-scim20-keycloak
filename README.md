# SCIM 2.0 Gateway for Keycloak + Application Database

This repository has the source code for using the OpenUnison SCIM 2.0 Gateway.

![OpenUnison SCIM 2.0 Gateway](docs/images/scim_keycloak_openunison.png)

SCIM calls are made to OpenUnison, which uses the Keycloak RESTful API to communicate with Keycloak and JDBC to communicate with the application database.  The goal of this setup is to avoid issuers when relying on just-in-time provisioning to Keycloak but manually adding users to an application database.

## Development Requirements

1. MySQL Database*
2. Keycloak with administrator credentials
3. Java 21
4. Maven

This repository was developed against MySQL, however it can be updated to work with any database supported by OpenUnison natively (MySQL, MariaDB, SQL Server, PostgreSQL), or any database with a JDBC driver.  To get the development environment running, deploy the `src/main/sql/mysql-schema.sql` file to your database.  Next, you'll need a realm in keycloak along with credentials that are able to create accounts.  Next, setup the environment variables for connecting to both MySQL and Keycloak:

```sh
$ export MYSQL_URL="jdbc:mysql://mysql.qadbs.tremolo.dev/scimapp"
$ export MYSQL_USER="root"
$ export MYSQL_PASSWORD="start123"
$ export KC_USER_REALM=https://kcx.qalab.tremolo.dev/admin/realms/scimapp
$ export KC_USER=admin
$ export KC_CLIENT=admin-cli
$ export KC_GRANT=password
$ export KC_PASSWORD=admin
$ export KC_AUTH_REALM=https://kcx.qalab.tremolo.dev/realms/master
```
Next, run the maven tests

```sh
$ mvn clean test
[INFO] Scanning for projects...
[INFO] 
[INFO] ------------------< openunison-provisioning:keycloak >------------------
[INFO] Building keycloak 1.0.0-SNAPSHOT
[INFO]   from pom.xml
[INFO] --------------------------------[ jar ]---------------------------------
.
.
.
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 10.31 s -- in io.openunison.provisioning.customtarget.KeycloakTargetTest
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  14.749 s
[INFO] Finished at: 2026-06-07T14:03:23-04:00
[INFO] ------------------------------------------------------------------------
```

## Deployment

In addition to the database and Keycloak, a Kubernetes cluster with a supported Ingress controller is needed.  To deploy OpenUnison, follow the ["headless" deployment instructions](https://openunison.github.io/kube-sts/#headless-deployment) using `src/main/yaml/openunison-values.yaml` as a starting point.  In your `orchestra-secrets-source` `Secret`, add `mysqlPassword` and `kcpassword` for connecting to each resource.  Next, in your values.yaml, update the following sections:

```yaml
# update for your environment

# the database connection information
mysql:
  url: jdbc:mysql://mysql.qadbs.tremolo.dev/scimapp
  user: root

# keycloak connection information
keycloak:
  auth_realm: https://kcx.qalab.tremolo.dev/realms/master
  user_realm: https://kcx.qalab.tremolo.dev/admin/realms/scimapp
  user: admin
  client_id: admin-cli
  grant_type: password

# the issuer of your API server
kubernetes:
  issuer: "https://scim.192-168-2-132.nip.io/"
```

Finally, deploy with the additional helm chart in `src/main/helm/scim20-keycloak`:

```sh
$ ouctl install-auth-portal -r scim-keycloak=/path/to/openunison-scim20-keycloak/src/main/helm/scim20-keycloak /path/to/openunison-scim20-keycloak/src/main/yaml/openunison-values.yaml
2026/06/07 14:36:19 preparing upgrade for scim-keycloak
2026/06/07 14:36:19 performing update for scim-keycloak
2026/06/07 14:36:20 creating upgraded release for scim-keycloak
2026/06/07 14:36:20 checking 9 resources for changes
2026/06/07 14:36:20 Looks like there are no changes for ClusterRoleBinding "openunison-issuer-access-scim-keycloak"
2026/06/07 14:36:20 Patch Application "scim-keycloak-scim-keycloak" in namespace openunison
2026/06/07 14:36:20 Patch AuthenticationChain "gw-k8s-scim-keycloak" in namespace openunison
2026/06/07 14:36:20 Patch JavaScript "kcfunctions" in namespace openunison
2026/06/07 14:36:20 Patch Target "appdb" in namespace openunison
2026/06/07 14:36:20 Patch Target "keycloak" in namespace openunison
2026/06/07 14:36:20 Patch Workflow "delete-from-target-scim-keycloak" in namespace openunison
2026/06/07 14:36:20 Patch Workflow "sync-user-to-target-scim-keycloak" in namespace openunison
2026/06/07 14:36:20 Patch Workflow "target-group-membership-scim-keycloak" in namespace openunison
2026/06/07 14:36:20 updating status for upgraded release for scim-keycloak
Chart scim-keycloak, /path/to/openunison-scim20-keycloak/src/main/helm/scim20-keycloak deployed
```

### Updating the Helm Chart

After making changes to the manifests in `src/test/yaml`, the `src/main/bash/gen_targets.sh` script will copy them into the helm chart and make the appropriate updates so it will run in a chart.

## Connecting to the SCIM Gateway

To connect to the gateway, first generate a `ServiceAccount` and then generate a token:

```sh
$ kubectl create sa scim-gw -n gateway-users
serviceaccount/scim-gw created
$ kubectl create token scim-gw -n gateway-users --audience https://scim.192-168-2-132.nip.io/
eyJhbGciOiJSUzI1NiIsImtpZCI6ImtXX0NQaEJCSXFHV05KdHdtZjI2NWx4UndkLWd3OHhHeGJKQmdZM3Q0S28ifQ.eyJhdWQiOlsiaHR0cHM6Ly9zY2ltLjE5Mi0xNjg...
```

Now you can use that token to connect to the gateway:

```sh
$ export TOKEN="eyJhbGciOiJSUzI1NiIsImtpZCI6ImtXX0NQaEJCSXFHV05KdHdtZjI2NWx4UndkLWd3OHhHeGJKQmdZM3Q0S28ifQ.eyJhdWQiOlsiaHR0cHM6Ly9zY2ltLjE5Mi0xNjg..."
$ curl  --insecure  -H "Authorization: $TOKEN" https://scim.192-168-2-132.nip.io/api/scim/scim-keycloak/Schemas | jq -r
{
  "schemas": [
    "urn:ietf:params:scim:api:messages:2.0:ListResponse"
  ],
  "totalResults": 2,
  "startIndex": 1,
.
.
.
```


