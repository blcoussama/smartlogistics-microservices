#!/usr/bin/env python3
"""Scénario de démonstration de bout en bout, entièrement via la Gateway (http://localhost:8080) avec de vrais jetons
Keycloak : devis gRPC, création, affectation, statuts, GPS simulé (MQTT → Kafka Streams), alerte de retard, facture PDF,
notifications, GraphQL, rapport Spring Batch. Usage : python3 deploy/scripts/demo_e2e.py [dossier_de_sortie]"""
import json, sys, time, urllib.request, urllib.parse, urllib.error
from datetime import datetime, timedelta, timezone
GW="http://localhost:8080"; KC="http://localhost:8180/realms/smartlogistics/protocol/openid-connect/token"
OUT=sys.argv[1] if len(sys.argv) > 1 else "."
def token(u,p):
    data=urllib.parse.urlencode({"grant_type":"password","client_id":"smartlogistics-postman","username":u,"password":p}).encode()
    return json.load(urllib.request.urlopen(urllib.request.Request(KC,data=data)))["access_token"]
def call(method,path,tok,body=None,raw=False):
    req=urllib.request.Request(GW+path,method=method,data=None if body is None else json.dumps(body).encode(),
        headers={"Authorization":"Bearer "+tok,"Content-Type":"application/json"})
    try:
        r=urllib.request.urlopen(req,timeout=30); b=r.read()
        return r.status, (b if raw else (json.loads(b) if b else None))
    except urllib.error.HTTPError as e:
        b=e.read(); 
        try: return e.code, json.loads(b)
        except Exception: return e.code, b[:300]
def show(label,res,keys=None):
    st,b=res
    if keys and isinstance(b,dict): b={k:b.get(k) for k in keys}
    print(f"[{st}] {label}: {json.dumps(b,ensure_ascii=False,default=str)[:400]}")
    return res
T={u:token(u,p) for u,p in [("admin","admin123"),("dispatcher","dispatcher123"),("client1","client123"),("client2","client123"),("driver1","driver123"),("driver2","driver123")]}
print("jetons obtenus :", list(T))
show("clients (répartiteur)", call("GET","/api/clients?size=3",T["dispatcher"]), ["totalElements"])
show("client1 /me", call("GET","/api/clients/me",T["client1"]), ["id","companyName","email"])
show("devis gRPC (client1)", call("POST","/api/shipments/quote",T["client1"],{"originCity":"TANGER","destinationCity":"CASABLANCA","weightKg":250,"serviceLevel":"STANDARD"}))
st,s1=show("création (client1)", call("POST","/api/shipments",T["client1"],{"originCity":"TANGER","destinationCity":"CASABLANCA","weightKg":250,"serviceLevel":"STANDARD","description":"Rouleaux de tissu"}), ["id","trackingNumber","status","clientName","clientVerified","priceTtc","pricingSource","distanceKm"])
id1=s1["id"]
show("affectation (répartiteur)", call("POST",f"/api/shipments/{id1}/assign",T["dispatcher"],{"vehicleId":3,"driverId":1}), ["status","vehicleId","driverId"])
time.sleep(3)
show("véhicule 3 après l'événement Kafka", call("GET","/api/fleet/vehicles/3",T["dispatcher"]), ["plateNumber","status","currentShipmentId"])
show("chauffeur2 tente PICKED_UP sur la livraison du chauffeur1", call("POST",f"/api/shipments/{id1}/status",T["driver2"],{"status":"PICKED_UP"}), ["status","title","detail"])
show("chauffeur1 PICKED_UP", call("POST",f"/api/shipments/{id1}/status",T["driver1"],{"status":"PICKED_UP"}), ["status"])
show("chauffeur1 IN_TRANSIT", call("POST",f"/api/shipments/{id1}/status",T["driver1"],{"status":"IN_TRANSIT"}), ["status"])
show("client2 lit l'expédition de client1", call("GET",f"/api/shipments/{id1}",T["client2"]), ["status","title","detail"])
# Expédition urgente vouée au retard : livraison exigée dans 40 min pour Fès → Oujda (≈ 360 km)
due=(datetime.now(timezone.utc)+timedelta(minutes=40)).strftime("%Y-%m-%dT%H:%M:%SZ")
st,s2=show("création urgente (répartiteur pour client 2)", call("POST","/api/shipments",T["dispatcher"],{"clientId":2,"originCity":"FES","destinationCity":"OUJDA","weightKg":900,"serviceLevel":"EXPRESS","requestedDeliveryAt":due}), ["id","trackingNumber","plannedDeliveryAt","priceTtc","pricingSource"])
id2=s2["id"]
show("affectation 2", call("POST",f"/api/shipments/{id2}/assign",T["dispatcher"],{"vehicleId":4,"driverId":2}), ["status"])
call("POST",f"/api/shipments/{id2}/status",T["driver2"],{"status":"PICKED_UP"})
show("chauffeur2 IN_TRANSIT", call("POST",f"/api/shipments/{id2}/status",T["driver2"],{"status":"IN_TRANSIT"}), ["status"])
print("… attente des positions GPS simulées (MQTT → Kafka → Kafka Streams)")
for i in range(30):
    st,live=call("GET","/api/tracking/live",T["dispatcher"])
    if st==200 and len(live)>=2: break
    time.sleep(3)
show("suivi live (répartiteur)", (st,[{k:x[k] for k in ("trackingNumber","speedKmh","remainingKm","estimatedArrival","delayMinutes","delayRisk")} for x in live] if st==200 else live))
for i in range(20):
    st,d=call("GET",f"/api/shipments/{id2}",T["dispatcher"])
    if d.get("delayed"): break
    time.sleep(3)
show("expédition urgente après l'alerte Kafka Streams", (st,d), ["trackingNumber","delayed","history"])
show("simulateur : trajets", call("GET","/api/simulator/trips",T["admin"]))
show("positions MongoDB (client1, sa propre expédition)", (lambda r:(r[0],len(r[1]) if r[0]==200 else r[1]))(call("GET",f"/api/tracking/shipments/{id1}/positions",T["client1"])))
show("chauffeur1 DELIVERED", call("POST",f"/api/shipments/{id1}/status",T["driver1"],{"status":"DELIVERED"}), ["status","deliveredAt","delayed"])
for i in range(15):
    st,inv=call("GET","/api/billing/invoices",T["client1"])
    if st==200 and inv["content"]: break
    time.sleep(2)
show("factures (client1)", (st,inv["content"]))
iid=inv["content"][0]["id"]
st,pdf=call("GET",f"/api/billing/invoices/{iid}/pdf",T["client1"],raw=True)
open(OUT+"/facture.pdf","wb").write(pdf if isinstance(pdf,bytes) else b""); print(f"[{st}] PDF facture : {len(pdf)} octets → {OUT}/facture.pdf")
time.sleep(3)
show("véhicule 3 libéré", call("GET","/api/fleet/vehicles/3",T["dispatcher"]), ["status","currentShipmentId"])
show("notifications (client1)", (lambda r:(r[0],[(n["category"],n["subject"],n["status"]) for n in r[1]["content"]]))(call("GET","/api/notifications",T["client1"])))
show("notifications (stats)", call("GET","/api/notifications/stats",T["dispatcher"]))
gq={"query":"{ shipments(filter:{status: IN_TRANSIT}) { totalElements content { trackingNumber clientName delayed destination { label } } } }"}
show("GraphQL via la Gateway", call("POST","/graphql",T["dispatcher"],gq))
show("rapport Spring Batch (admin)", call("POST","/api/reports/daily/run",T["admin"]), ["status","steps"])
show("rapport du jour", call("GET","/api/reports/daily",T["dispatcher"]))
show("stats expéditions", call("GET","/api/shipments/stats",T["dispatcher"]))
show("stats facturation", call("GET","/api/billing/stats",T["admin"]))
json.dump({"id1":id1,"id2":id2},open(OUT+"/ids.json","w"))
