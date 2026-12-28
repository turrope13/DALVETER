#!/usr/bin/env python3
"""One bounded read-only signed directory diagnostic; never probes or asks."""
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import signal
import ssl
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request

CONFIG = Path("app/src/main/java/ru/dikora/app/data/ai/PcServerPilotConfig.kt")
PUBLIC_KEY_SHA256 = "3ca3572ab038ee2bb331ebbdc2d32a98da1ced84d1a36935eef4daa2732a952b"
PHASE = "preflight"
CODE = "preflight"
CALLS = 0


def check(condition, code=None):
    global CODE
    if code is not None: CODE = code
    if not condition:
        raise ValueError("proof validation failed")


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def unique_pairs(items):
    result = {}
    for key, value in items:
        check(key not in result, "json_unique_keys")
        result[key] = value
    return result


def parse(raw, limit):
    check(0 < len(raw) <= limit, "json_body_bound")
    global CODE
    CODE = "json_utf8_parse"
    obj = json.loads(raw.decode("utf-8", "strict"), object_pairs_hook=unique_pairs)
    check(type(obj) is dict, "json_object")
    return obj


def b64(value, maxlen):
    check(type(value) is str and 0 < len(value) <= maxlen * 2, "signature_base64_shape")
    global CODE
    CODE = "signature_base64_decode"
    raw = base64.b64decode(value, validate=True)
    check(0 < len(raw) <= maxlen and base64.b64encode(raw).decode("ascii") == value, "signature_base64_canonical")
    return raw


def run_ssl(args, stdin=None):
    output = subprocess.run(["openssl", *args], input=stdin, stdout=subprocess.PIPE,
                            stderr=subprocess.DEVNULL, timeout=10, check=False)
    check(output.returncode == 0)
    return output.stdout


def verify(work, public, payload, proof):
    sig = work / "verify.sig"
    msg = work / "verify.msg"
    sig.write_bytes(b64(proof, 80))
    msg.write_bytes(payload)
    global CODE
    CODE = "signature_verify"
    run_ssl(["dgst", "-sha256", "-verify", str(public), "-signature", str(sig), str(msg)])


def https_only(value, authority):
    global CODE
    CODE = "uri_parse"
    parts = urllib.parse.urlsplit(value)
    check(parts.scheme == "https" and parts.hostname == authority and parts.netloc == authority, "uri_authority")
    check(parts.username is None and parts.password is None and parts.port is None and not parts.fragment, "uri_constraints")
    check(0 < len(value) <= 2048, "uri_bound")
    return value


def directory_get(opener, url):
    global CALLS, CODE
    check(CALLS == 0, "one_get")
    headers = {"Accept":"application/json, application/x-ndjson",
               "Accept-Encoding":"identity", "Connection":"close",
               "User-Agent":"DALVETER-External-Proof/2"}
    CALLS += 1
    CODE = "http_transport"
    request = urllib.request.Request(url, headers=headers, method="GET")
    try:
        response = opener.open(request, timeout=8)
    except urllib.error.HTTPError as error:
        try:
            status = error.code if error.code in {200,301,302,307,308,400,401,403,404,429,500,502,503,504} else "other"
            print("PC_DIRECTORY_HTTP status="+str(status))
            check(False, "http_status")
        finally:
            error.close()
    with response:
        status = response.status if response.status in {200,301,302,307,308,400,401,403,404,429,500,502,503,504} else "other"
        same_url = response.geturl() == url
        content_type = response.headers.get("Content-Type","").split(";",1)[0].strip().lower()
        type_class = {"application/json":"json", "application/x-ndjson":"ndjson"}.get(content_type, "other" if content_type else "absent")
        encoding = response.headers.get("Content-Encoding","identity").strip().lower()
        encoding_class = "identity" if encoding=="identity" else "other"
        length = response.headers.get("Content-Length")
        length_class = "absent" if length is None else ("invalid" if not length.isdigit() else ("within" if int(length)<=8192 else "over"))
        print("PC_DIRECTORY_HTTP status="+str(status)+" sameUrl="+str(int(same_url))+" type="+type_class+" encoding="+encoding_class+" length="+length_class)
        check(same_url and response.status==200, "http_url_status")
        check(content_type in {"application/json","application/x-ndjson"}, "http_content_type")
        check(encoding=="identity", "http_content_encoding")
        if length is not None:
            check(length.isdigit() and int(length)<=8192, "http_content_length")
        CODE = "http_read"
        raw=response.read(8193)
        check(len(raw)<=8192, "http_body_limit")
        print("PC_DIRECTORY_HTTP_BODY bounded1")
        return raw


def config_value(text, name):
    values = re.findall(r'^private const val '+re.escape(name)+r' = "([^"\\\r\n]+)"$', text, re.M)
    check(len(values)==1)
    return values[0]


def check_deadline():
    def expired(_signal, _frame):
        raise TimeoutError("bounded proof")
    signal.signal(signal.SIGALRM, expired)
    signal.alarm(90)


def main():
    global PHASE, CODE
    os.umask(0o077)
    check_deadline()
    text=CONFIG.read_text(encoding="utf-8")
    directory=config_value(text,"PC_DIRECTORY")
    directory_host=config_value(text,"PC_DIRECTORY_AUTHORITY")
    suffix=config_value(text,"PC_ROUTE_SUFFIX")
    server_spki=config_value(text,"PC_ROUTE_PUBLIC_KEY")
    check(suffix=="app.lhr.life", "config_suffix")
    https_only(directory,directory_host)
    check(hashlib.sha256(b64(server_spki,128)).hexdigest()==PUBLIC_KEY_SHA256, "config_key_hash")
    opener=urllib.request.build_opener(urllib.request.ProxyHandler({}),NoRedirect(),
        urllib.request.HTTPSHandler(context=ssl.create_default_context()))
    with tempfile.TemporaryDirectory(prefix="dalveter-directory-diagnostic-") as temp:
        work=Path(temp)
        server_der=work/"server-public.der"
        server_pem=work/"server-public.pem"
        server_der.write_bytes(b64(server_spki,128))
        server_pem.write_bytes(run_ssl(["pkey","-pubin","-inform","DER","-in",str(server_der),"-outform","PEM"]))
        PHASE="directory"
        raw=directory_get(opener,directory)
        record=parse(raw,8192)
        message=record.get("message")
        check(type(message) is str and len(message)<=1024, "message_type_bound")
        parts=message.split("|")
        check(len(parts)==3, "message_three_fields")
        origin,expires_text,proof=parts
        CODE="origin_parse"
        host=urllib.parse.urlsplit(origin).hostname
        check(type(host) is str, "origin_hostname")
        https_only(origin,host)
        check(origin=="https://"+host and re.fullmatch(r"[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\."+re.escape(suffix),host), "origin_suffix")
        check(expires_text.isascii() and expires_text.isdigit(), "expiry_digits")
        CODE="expiry_parse"
        expires=int(expires_text)
        before=int(time.time())
        ttl=expires-before
        print("PC_DIRECTORY_TTL class="+("expired" if ttl<0 else "under5" if ttl<5 else "within" if ttl<=1260 else "over1260"))
        check(str(expires)==expires_text and 5<=ttl<=1260, "expiry_window")
        verify(work,server_pem,(origin+"|"+expires_text).encode(),proof)
        check(CALLS==1, "one_get_end")
        print("PC_DIRECTORY_DIAGNOSTIC_PASS requests1 signature1 probe0 challenge0 model0")
    signal.alarm(0)


if __name__=="__main__":
    try:
        main()
    except BaseException as exc:
        print("PC_DIRECTORY_DIAGNOSTIC_FAIL phase="+PHASE+" check="+CODE+" type="+type(exc).__name__+" requests="+str(CALLS)+" probe0 challenge0 model0")
        sys.exit(1)
    finally:
        signal.alarm(0)
