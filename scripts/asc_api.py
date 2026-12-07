"""The App Store Connect API for the release scripts: a signed token and a small JSON:API client.

Reads ASC_KEY_ID, ASC_ISSUER_ID and ASC_KEY_PATH (the .p8) from the environment; needs only Python and `openssl`.
"""
import base64
import json
import os
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

API = "https://api.appstoreconnect.apple.com/v1"


def log(*parts):
    print(*parts, file=sys.stderr)


def der_to_raw(sig):
    """ECDSA signature from openssl's DER SEQUENCE{r, s} to the JWS r||s form."""
    def integer(at):
        assert sig[at] == 2
        size = sig[at + 1]
        return sig[at + 2:at + 2 + size].lstrip(b"\0").rjust(32, b"\0"), at + 2 + size
    r, at = integer(2 if sig[1] < 0x80 else 3)
    s, _ = integer(at)
    return r + s


def token():
    b64 = lambda raw: base64.urlsafe_b64encode(raw).rstrip(b"=")
    now = int(time.time())
    header = {"alg": "ES256", "kid": os.environ["ASC_KEY_ID"], "typ": "JWT"}
    claims = {"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 1200, "aud": "appstoreconnect-v1"}
    signing_input = b64(json.dumps(header).encode()) + b"." + b64(json.dumps(claims).encode())
    der = subprocess.run(["openssl", "dgst", "-sha256", "-sign", os.environ["ASC_KEY_PATH"]],
                         input=signing_input, capture_output=True, check=True).stdout
    return (signing_input + b"." + b64(der_to_raw(der))).decode()


class Api:
    def __init__(self):
        self.auth = {"Authorization": "Bearer " + token(), "Content-Type": "application/json"}

    def call(self, method, url, body=None, tolerate=()):
        """The JSON answer; None for an empty one or an HTTP status in [tolerate]."""
        url = url if url.startswith("https:") else API + url
        request = urllib.request.Request(url, method=method, headers=self.auth,
                                         data=json.dumps(body).encode() if body else None)
        try:
            with urllib.request.urlopen(request) as response:
                raw = response.read()
        except urllib.error.HTTPError as error:
            if error.code in tolerate:
                return None
            sys.exit(f"{method} {url.split('?')[0]}: HTTP {error.code} {error.read().decode()[:600]}")
        return json.loads(raw) if raw else None

    def all(self, path, **query):
        """Every page of a list, data and included."""
        url, data, included = path + "?" + urllib.parse.urlencode(query), [], []
        while url:
            page = self.call("GET", url)
            data += page["data"]
            included += page.get("included", [])
            url = page.get("links", {}).get("next")
        return data, included


def review_draft(api, app_id):
    """The id of the app's iOS review submission still open for items, opened where none is."""
    drafts, _ = api.all("/reviewSubmissions", **{"filter[app]": app_id, "filter[platform]": "IOS",
                                                 "filter[state]": "READY_FOR_REVIEW", "limit": 5})
    if drafts:
        return drafts[0]["id"]
    return api.call("POST", "/reviewSubmissions", {"data": {
        "type": "reviewSubmissions", "attributes": {"platform": "IOS"},
        "relationships": {"app": {"data": {"type": "apps", "id": app_id}}}}})["data"]["id"]


def add_for_review(api, submission, kind, item_id):
    """Puts one item ([kind] a relationship name such as appStoreVersion) into [submission];
    an item already there is left as it is."""
    api.call("POST", "/reviewSubmissionItems", {"data": {"type": "reviewSubmissionItems", "relationships": {
        "reviewSubmission": {"data": {"type": "reviewSubmissions", "id": submission}},
        kind: {"data": {"type": kind + "s", "id": item_id}}}}}, tolerate=(409,))

