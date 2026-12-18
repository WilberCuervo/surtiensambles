#!/usr/bin/env bash
# Source this file; each function sends exactly one request when explicitly called.
MSAUTH_BASE_URL="${MSAUTH_BASE_URL:-http://localhost:8081}"

_msauth_request() {
  local method="$1" path="$2" body="${3:-}" token="${4:-}"
  local args=(--silent --show-error --include --request "$method" --header 'Accept: application/json')
  if [[ -n "$body" ]]; then args+=(--header 'Content-Type: application/json' --data-raw "$body"); fi
  if [[ -n "$token" ]]; then args+=(--header "Authorization: Bearer $token"); fi
  curl "${args[@]}" "${MSAUTH_BASE_URL}${path}"
}

register_lab_user() {
  : "${MSAUTH_TEST_USERNAME:?Set a disposable test username}"
  : "${MSAUTH_TEST_EMAIL:?Use a fictitious .test email}"
  : "${MSAUTH_TEST_PASSWORD:?Set a local-only test password}"
  local body
  body=$(jq -nc --arg username "$MSAUTH_TEST_USERNAME" --arg email "$MSAUTH_TEST_EMAIL" --arg password "$MSAUTH_TEST_PASSWORD" '{username:$username,email:$email,password:$password}')
  _msauth_request POST /api/auth/register "$body"
}

login_lab_user() {
  : "${MSAUTH_TEST_USERNAME:?Set a disposable test username}"
  : "${MSAUTH_TEST_PASSWORD:?Set a local-only test password}"
  local body
  body=$(jq -nc --arg username "$MSAUTH_TEST_USERNAME" --arg password "$MSAUTH_TEST_PASSWORD" '{username:$username,password:$password}')
  _msauth_request POST /api/auth/login "$body"
}

get_lab_profile() {
  : "${MSAUTH_ACCESS_TOKEN:?Set from a local login response; do not store in this file}"
  _msauth_request GET /api/auth/profile '' "$MSAUTH_ACCESS_TOKEN"
}

refresh_lab_session() {
  : "${MSAUTH_REFRESH_TOKEN:?Set from a local login response}"
  local body
  body=$(jq -nc --arg refreshToken "$MSAUTH_REFRESH_TOKEN" '{refreshToken:$refreshToken}')
  _msauth_request POST /api/auth/refresh "$body"
}

get_lab_roles() {
  : "${MSAUTH_ACCESS_TOKEN:?Set from a local login response}"
  _msauth_request GET /api/roles '' "$MSAUTH_ACCESS_TOKEN"
}

get_lab_health() {
  : "${MSAUTH_ACCESS_TOKEN:?Actuator requires a valid local JWT}"
  _msauth_request GET /actuator/health '' "$MSAUTH_ACCESS_TOKEN"
}

request_lab_recovery() {
  : "${MSAUTH_TEST_EMAIL:?Set the fictitious test email}"
  local body
  body=$(jq -nc --arg email "$MSAUTH_TEST_EMAIL" '{email:$email}')
  _msauth_request POST /api/auth/password/recovery "$body"
}
