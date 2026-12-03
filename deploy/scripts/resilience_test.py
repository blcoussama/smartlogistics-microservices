#!/usr/bin/env python3
"""Tests de résilience sur la pile Docker réelle : arrêt d'un service, observation du repli, redémarrage.
Usage : python3 deploy/scripts/resilience_test.py <commande docker>   (ex. docker ou docker.exe)"""
import json, subprocess, sys, time, urllib.request, urllib.parse, urllib.error

DOCKER = sys.argv[1] if len(sys.argv) > 1 else "docker"
COMPOSE = [DOCKER, "compose", "-f", "deploy/docker-compose.yml"]
KC = "http://localhost:8180/realms/smartlogistics/protocol/openid-connect/token"

def token(u, p):
    d = urllib.parse.urlencode({"grant_type": "password", "client_id": "smartlogistics-postman", "username": u, "password": p}).encode()
    return json.load(urllib.request.urlopen(urllib.request.Request(KC, data=d)))["access_token"]

def call(method, path, tok, body=None):
    req = urllib.request.Request("http://localhost:8080" + path, method=method, data=None if body is None else json.dumps(body).encode(),
                                 headers={"Authorization": "Bearer " + tok, "Content-Type": "application/json"})
    t0 = time.time()
    try:
        r = urllib.request.urlopen(req, timeout=30); return r.status, json.load(r), round((time.time() - t0) * 1000)
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read() or b"{}"), round((time.time() - t0) * 1000)

def compose(*args):
    subprocess.run(COMPOSE + list(args), check=True, capture_output=True)

def wait_up(app, present=True):
    for _ in range(90):
        try:
            data = json.load(urllib.request.urlopen(urllib.request.Request(f"http://localhost:8761/eureka/apps/{app}", headers={"Accept": "application/json"})))
            inst = data["application"]["instance"]; inst = inst if isinstance(inst, list) else [inst]
            if present and any(i["status"] == "UP" for i in inst): return
        except urllib.error.HTTPError:
            if not present: return
        time.sleep(3)

client, disp = token("client1", "client123"), token("dispatcher", "dispatcher123")
QUOTE = {"originCity": "RABAT", "destinationCity": "MARRAKECH", "weightKg": 120, "serviceLevel": "STANDARD"}

print("== 1. Moteur de tarification gRPC indisponible (billing-service arrêté)")
st, q, ms = call("POST", "/api/shipments/quote", client, QUOTE); print(f"   avant  : HTTP {st}, source={q.get('source')}, TTC={q.get('totalTtc')} ({ms} ms)")
compose("stop", "billing-service"); time.sleep(3)
for i in range(1, 7):
    st, q, ms = call("POST", "/api/shipments/quote", client, QUOTE)
    print(f"   arrêt #{i}: HTTP {st}, source={q.get('source')}, TTC={q.get('totalTtc')}, version={q.get('tariffVersion')} ({ms} ms)")
st, s, ms = call("POST", "/api/shipments", client, QUOTE | {"description": "Créée pendant la panne de billing"})
print(f"   création pendant la panne : HTTP {st}, {s.get('trackingNumber')}, pricingSource={s.get('pricingSource')} ({ms} ms)")
compose("start", "billing-service"); wait_up("BILLING-SERVICE")
for i in range(40):
    st, q, ms = call("POST", "/api/shipments/quote", client, QUOTE)
    if q.get("source") == "GRPC": break
    time.sleep(3)
print(f"   après redémarrage : HTTP {st}, source={q.get('source')} (retour au tarif gRPC)")

print("== 2. client-service indisponible (Feign + Retry + CircuitBreaker)")
compose("stop", "client-service"); time.sleep(3)
st, s, ms = call("POST", "/api/shipments", disp, {"clientId": 3, "originCity": "AGADIR", "destinationCity": "CASABLANCA", "weightKg": 300, "serviceLevel": "STANDARD"})
print(f"   création : HTTP {st}, {s.get('trackingNumber')}, client='{s.get('clientName')}', clientVerified={s.get('clientVerified')} ({ms} ms)")
st, r, ms = call("GET", "/api/clients", disp)
print(f"   GET /api/clients via la Gateway : HTTP {st}, titre='{r.get('title')}', instance={r.get('instance')} ({ms} ms)")
compose("start", "client-service"); wait_up("CLIENT-SERVICE")
for i in range(40):
    st, r, ms = call("GET", "/api/clients?size=1", disp)
    if st == 200: break
    time.sleep(3)
print(f"   après redémarrage : GET /api/clients → HTTP {st}")

print("== 3. Affectation impossible si fleet-service est arrêté (repli 503 explicite)")
compose("stop", "fleet-service"); time.sleep(3)
st, s, ms = call("POST", "/api/shipments", disp, {"clientId": 4, "originCity": "CASABLANCA", "destinationCity": "EL_JADIDA", "weightKg": 50, "serviceLevel": "EXPRESS"})
sid = s.get("id")
st, r, ms = call("POST", f"/api/shipments/{sid}/assign", disp, {"vehicleId": 7, "driverId": 7})
print(f"   affectation : HTTP {st}, '{r.get('detail')}' ({ms} ms)")
compose("start", "fleet-service"); wait_up("FLEET-SERVICE")
for i in range(40):
    st, r, ms = call("POST", f"/api/shipments/{sid}/assign", disp, {"vehicleId": 7, "driverId": 7})
    if st == 200: break
    time.sleep(3)
print(f"   après redémarrage : affectation → HTTP {st}, statut={r.get('status')}")
