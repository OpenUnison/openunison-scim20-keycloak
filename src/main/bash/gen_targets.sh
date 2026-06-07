#!/bin/bash

cat ../../test/yaml/appdb.yaml | sed 's/namespace[:] openunison/namespace: {{ .Release.Namespace }}/g' | sed 's|#\[mysqlUrl\]|{{ .Values.mysql.url }}|g' | sed 's|#\[mysqlUser\]|{{ .Values.mysql.user }}|g'  > ../helm/scim20-keycloak/templates/targets/appdb.yaml
cat ../../test/yaml/kcfunctions.yaml | sed 's/namespace[:] openunison/namespace: {{ .Release.Namespace }}/g' > ../helm/scim20-keycloak/templates/javascripts/kcfunctions.yaml
cat ../../test/yaml/keycloak-target.yaml |  sed 's/namespace[:] openunison/namespace: {{ .Release.Namespace }}/g' | sed 's|#\[authRealm\]|{{ .Values.keycloak.auth_realm }}|g'  | sed 's|#\[userRealm\]|{{ .Values.keycloak.user_realm }}|g' | sed 's|#\[user\]|{{ .Values.keycloak.user }}|g'  | sed 's|#\[clientid]|{{ .Values.keycloak.client_id }}|g' |  sed 's|#\[grantType\]|{{ .Values.keycloak.grant_type }}|g'  > ../../main/helm/scim20-keycloak/templates/targets/keycloak.yaml

