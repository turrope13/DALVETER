#!/usr/bin/env python3
"""One external signed PC guest proof; no private server key, no raw request/reply output."""
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import signal
import ssl
import stat
import subprocess
import sys
import tempfile
import time
import unicodedata
import urllib.error
import urllib.parse
import urllib.request

CONFIG = Path("app/src/main/java/ru/dikora/app/data/ai/PcServerPilotConfig.kt")
PUBLIC_KEY_SHA256 = "3ca3572ab038ee2bb331ebbdc2d32a98da1ced84d1a36935eef4daa2732a952b"
PHASE = "preflight"
CALLS = 0


def check(condition):
    if not condition:
        raise ValueError("proof validation failed")


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def unique_pairs(items):
    result = {}
    for key, value in items:
        check(key not in result)
        result[key] = value
    return result


def canonical(obj):
    return json.dumps(obj, ensure_ascii=False, separators=(",", ":"), allow_nan=False).encode("utf-8")


def parse(raw, limit):
    check(0 < len(raw) <= limit)
    obj = json.loads(raw.decode("utf-8", "strict"), object_pairs_hook=unique_pairs)
    check(type(obj) is dict)
    return obj


def strict_obj(raw, names):
    obj = parse(raw, 16384)
    check(list(obj) == names and canonical(obj) == raw)
    return obj


def b64(value, maxlen):
    check(type(value) is str and 0 < len(value) <= maxlen * 2)
    raw = base64.b64decode(value, validate=True)
    check(0 < len(raw) <= maxlen and base64.b64encode(raw).decode("ascii") == value)
    return raw


def clean_text(value, units, bytes_limit):
    check(type(value) is str and value.strip())
    check(not any(unicodedata.category(c) in {"Cc", "Cf", "Cs"} for c in value))
    check(len(value.encode("utf-16-le")) // 2 <= units and len(value.encode("utf-8")) <= bytes_limit)
    return value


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
    run_ssl(["dgst", "-sha256", "-verify", str(public), "-signature", str(sig), str(msg)])


def sign(work, private, payload):
    msg = work / "request.msg"
    msg.write_bytes(payload)
    raw = run_ssl(["dgst", "-sha256", "-sign", str(private), str(msg)])
    check(0 < len(raw) <= 80)
    return base64.b64encode(raw).decode("ascii")


def https_only(value, authority):
    parts = urllib.parse.urlsplit(value)
    check(parts.scheme == "https" and parts.hostname == authority and parts.netloc == authority)
    check(parts.username is None and parts.password is None and parts.port is None and not parts.fragment)
    check(0 < len(value) <= 2048)
    return value


def http(opener, url, method, body=None, auth=None, timeout=8, limit=8192):
    global CALLS
    check(method in ("GET", "POST"))
    check((method == "GET" and body is None and auth is None) or
          (method == "POST" and type(body) is bytes and 0 < len(body) <= 4096))
    headers = {"Accept": "application/json, application/x-ndjson",
               "Accept-Encoding": "identity", "Connection": "close",
               "User-Agent": "DALVETER-External-Proof/2"}
    if body is not None:
        headers["Content-Type"] = "application/json; charset=utf-8"
    if auth is not None:
        check(auth.startswith("Dalveter ") and "\r" not in auth and "\n" not in auth and len(auth) <= 1024)
        headers["Authorization"] = auth
    CALLS += 1
    request = urllib.request.Request(url, data=body, headers=headers, method=method)
    try:
        response = opener.open(request, timeout=timeout)
    except urllib.error.HTTPError as error:
        # No retry or redirect, and no response error text is emitted.
        try:
            return error.code, b""
        finally:
            error.close()
    with response:
        check(response.geturl() == url and response.status == 200)
        content_type = response.headers.get("Content-Type","").split(";",1)[0].strip().lower()
        check(content_type in {"application/json","application/x-ndjson"})
        check(response.headers.get("Content-Encoding","identity").strip().lower() == "identity")
        length = response.headers.get("Content-Length")
        if length is not None:
            check(length.isdigit() and int(length) <= limit)
        raw=response.read(limit+1)
        check(len(raw)<=limit)
        return response.status,raw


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
    global PHASE
    os.umask(0o077)
    check_deadline()
    text = CONFIG.read_text(encoding="utf-8")
    directory=config_value(text,"PC_DIRECTORY")
    directory_host=config_value(text,"PC_DIRECTORY_AUTHORITY")
    suffix=config_value(text,"PC_ROUTE_SUFFIX")
    server_spki=config_value(text,"PC_ROUTE_PUBLIC_KEY")
    check(suffix=="app.lhr.life")
    https_only(directory,directory_host)
    check(hashlib.sha256(b64(server_spki,128)).hexdigest()==PUBLIC_KEY_SHA256)
    opener=urllib.request.build_opener(urllib.request.ProxyHandler({}),NoRedirect(),
        urllib.request.HTTPSHandler(context=ssl.create_default_context()))
    with tempfile.TemporaryDirectory(prefix="dalveter-external-proof-") as temp:
        work=Path(temp)
        server_der=work/"server-public.der"
        server_pem=work/"server-public.pem"
        server_der.write_bytes(b64(server_spki,128))
        server_pem.write_bytes(run_ssl(["pkey","-pubin","-inform","DER","-in",str(server_der),"-outform","PEM"]))
        PHASE="directory"
        status,raw=http(opener,directory,"GET")
        check(status==200)
        record=parse(raw,8192)
        message=record.get("message")
        check(type(message) is str and len(message)<=1024)
        parts=message.split("|")
        check(len(parts)==3)
        origin,expires_text,proof=parts
        host=urllib.parse.urlsplit(origin).hostname
        check(type(host) is str)
        https_only(origin,host)
        check(origin=="https://"+host and re.fullmatch(r"[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\."+re.escape(suffix),host))
        check(expires_text.isascii() and expires_text.isdigit())
        expires=int(expires_text)
        before=int(time.time())
        check(str(expires)==expires_text and 5<=expires-before<=1260)
        verify(work,server_pem,(origin+"|"+expires_text).encode(),proof)
        print("PC_EXTERNAL_DIRECTORY_OK signed1 bounded1")
        PHASE="probe"
        probe_path="/v1/probe/"+secrets.token_hex(16)
        status,raw=http(opener,origin+probe_path,"GET")
        check(status==200)
        probe=strict_obj(raw,["proof"])
        verify(work,server_pem,(origin+"|"+probe_path).encode(),probe["proof"])
        after=int(time.time())
        check(before<=after<expires)
        print("PC_EXTERNAL_PROBE_OK signed1 freshNonce1")
        PHASE="ephemeral_identity"
        device_key=work/"device-private.pem"
        run_ssl(["genpkey","-algorithm","EC","-pkeyopt","ec_paramgen_curve:prime256v1","-out",str(device_key)])
        check(stat.S_IMODE(device_key.stat().st_mode)&0o077==0)
        public_der=run_ssl(["pkey","-in",str(device_key),"-pubout","-outform","DER"])
        device=base64.b64encode(public_der).decode("ascii")
        check(len(device)==124)
        PHASE="challenge"
        status,raw=http(opener,origin+"/v2/challenge","POST",canonical({"device":device}))
        check(status==200)
        challenge_obj=strict_obj(raw,["challenge","expiresAt","proof"])
        challenge=challenge_obj["challenge"]
        end=challenge_obj["expiresAt"]
        issued=int(time.time())
        check(type(challenge) is str and re.fullmatch(r"[a-f0-9]{32}",challenge))
        check(type(end) is int and 0<end-issued<=45)
        verify(work,server_pem,("DALVETER/v2/challenge\n"+device+"\n"+challenge+"\n"+str(end)).encode(),challenge_obj["proof"])
        print("PC_EXTERNAL_CHALLENGE_OK signed1 ephemeralP256=1")
        PHASE="ask"
        # Fixed benign synthetic question. Never printed or logged.
        question=clean_text("Ответь только числом: сколько будет 7 плюс 8?",500,2048)
        nonce=secrets.token_hex(16)
        stamp=int(time.time())
        check(issued<=stamp<end)
        body=canonical({"question":question,"consent":True,"challenge":challenge})
        auth="Dalveter "+device+"."+str(stamp)+"."+nonce+"."+sign(work,device_key,
            ("DALVETER/v2/ask\n"+str(stamp)+"\n"+nonce+"\n").encode()+body)
        status,raw=http(opener,origin+"/v2/ask","POST",body,auth,timeout=35,limit=16384)
        check(status==200)
        result=strict_obj(raw,["version","kind","answer","proof"])
        check(type(result["version"]) is int and result["version"]==2 and result["kind"]=="remote_unverified")
        answer=clean_text(result["answer"],1500,6000)
        digest=hashlib.sha256(answer.encode("utf-8")).hexdigest()
        verify(work,server_pem,("DALVETER/v2/reply\n"+challenge+"\n"+nonce+"\nremote_unverified\n"+digest).encode(),result["proof"])
        print("PC_EXTERNAL_SIGNED_REPLY_OK status200=1 remoteUnverified=1")
        PHASE="replay"
        status,_=http(opener,origin+"/v2/ask","POST",body,auth,timeout=8,limit=16384)
        check(status==401)
        print("PC_EXTERNAL_REPLAY_DENIED status401=1")
        PHASE="quality"
        check(answer.strip().removesuffix(".")=="15")
        check(CALLS==5)
        print("PC_EXTERNAL_SIGNED_V2_PASS requests5 signedDirectory1 signedProbe1 signedChallenge1 signedReply1 replay401 arithmetic1of1 outsidePcNetwork1 physicalCellular0")
    signal.alarm(0)


if __name__=="__main__":
    try:
        main()
    except BaseException as exc:
        # Never emit exception details, route, keys, question, response or traceback.
        print("PC_EXTERNAL_SIGNED_V2_FAIL phase="+PHASE+" type="+type(exc).__name__)
        sys.exit(1)
    finally:
        signal.alarm(0)
