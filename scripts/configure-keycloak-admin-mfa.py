#!/usr/bin/env python3
"""Configure an isolated password + OTP step-up flow on the local Keycloak realm.

Requires KC_ADMIN_USER and KC_ADMIN_PASSWORD in the environment. Existing
browser binding is changed only after every execution and ACR mapping exists.
"""
import os
from urllib.parse import quote

import requests

BASE = os.environ.get("KC_BASE_URL", "http://127.0.0.1:9090").rstrip("/")
REALM = os.environ.get("KC_REALM", "ard-al-khair")
FLOW = "ard-stepup-browser"
AUTH = "ard-stepup-auth"
LEVEL1 = "ard-stepup-level-1"
LEVEL2 = "ard-stepup-level-2"


def main():
    user = os.environ["KC_ADMIN_USER"]
    password = os.environ["KC_ADMIN_PASSWORD"]
    session = requests.Session()
    token = session.post(BASE + "/realms/master/protocol/openid-connect/token",
                         data={"client_id": "admin-cli", "grant_type": "password",
                               "username": user, "password": password}, timeout=15)
    token.raise_for_status()
    session.headers["Authorization"] = "Bearer " + token.json()["access_token"]
    root = BASE + "/admin/realms/" + quote(REALM, safe="")

    def request(method, path, **kwargs):
        result = session.request(method, root + path, timeout=15, **kwargs)
        result.raise_for_status()
        return result

    def executions(alias):
        return request("GET", "/authentication/flows/" + quote(alias, safe="") + "/executions").json()

    def execution(alias, name):
        return next(row for row in executions(alias) if row["displayName"] == name)

    def requirement(alias, name, value):
        row = execution(alias, name)
        if row["requirement"] != value:
            request("PUT", "/authentication/flows/" + quote(alias, safe="") + "/executions",
                    json={**row, "requirement": value})

    def add_flow(parent, alias, value):
        path = "/authentication/flows/" + quote(parent, safe="") + "/executions/flow"
        request("POST", path, json={"alias": alias, "type": "basic-flow",
                                    "description": "Ard Al Khair step-up", "provider": "registration-page-form"})
        requirement(parent, alias, value)

    def add_step(parent, provider, display, value, config=None):
        path = "/authentication/flows/" + quote(parent, safe="") + "/executions/execution"
        request("POST", path, json={"provider": provider})
        requirement(parent, display, value)
        if config:
            row = execution(parent, display)
            request("POST", "/authentication/executions/" + row["id"] + "/config",
                    json={"alias": display + " - " + parent, "config": config})

    flows = request("GET", "/authentication/flows").json()
    if not any(row["alias"] == FLOW for row in flows):
        request("POST", "/authentication/flows", json={
            "alias": FLOW, "description": "Password then OTP for admin step-up",
            "providerId": "basic-flow", "topLevel": True, "builtIn": False})
        add_step(FLOW, "auth-cookie", "Cookie", "ALTERNATIVE")
        add_flow(FLOW, AUTH, "ALTERNATIVE")
        add_flow(AUTH, LEVEL1, "CONDITIONAL")
        add_step(LEVEL1, "conditional-level-of-authentication", "Condition - Level of Authentication",
                 "REQUIRED", {"loa-condition-level": "1", "loa-max-age": "36000"})
        add_step(LEVEL1, "auth-username-password-form", "Username Password Form", "REQUIRED")
        add_flow(AUTH, LEVEL2, "CONDITIONAL")
        add_step(LEVEL2, "conditional-level-of-authentication", "Condition - Level of Authentication",
                 "REQUIRED", {"loa-condition-level": "2", "loa-max-age": "0"})
        add_step(LEVEL2, "auth-otp-form", "OTP Form", "REQUIRED")

    realm = request("GET", "").json()
    attributes = dict(realm.get("attributes") or {})
    import json
    acr_map = json.loads(attributes.get("acr.loa.map") or "{}")
    if acr_map.get("ard-admin-mfa") != 2 or realm.get("browserFlow") != FLOW:
        acr_map["ard-admin-mfa"] = 2
        attributes["acr.loa.map"] = json.dumps(acr_map, separators=(",", ":"))
        realm["attributes"] = attributes
        realm["browserFlow"] = FLOW
        request("PUT", "", json=realm)
    print("Keycloak browser flow:", request("GET", "").json().get("browserFlow"))
    print("ACR ard-admin-mfa mapped to LoA 2; OTP is required for level 2.")


if __name__ == "__main__":
    main()
