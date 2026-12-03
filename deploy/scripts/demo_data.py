#!/usr/bin/env python3
"""Jeu de démonstration (via la Gateway, avec de vrais jetons Keycloak) : expéditions dans tous les états, véhicules
en route (le simulateur GPS les fait avancer), une livraison facturée et encaissée. Usage : python3 deploy/scripts/demo_data.py"""
import json, urllib.request, urllib.parse, urllib.error

GW = "http://localhost:8080"
KC = "http://localhost:8180/realms/smartlogistics/protocol/openid-connect/token"

def token(user, pwd):
    data = urllib.parse.urlencode({"grant_type": "password", "client_id": "smartlogistics-postman", "username": user, "password": pwd}).encode()
    return json.load(urllib.request.urlopen(urllib.request.Request(KC, data=data)))["access_token"]

def call(method, path, tok, body=None):
    req = urllib.request.Request(GW + path, method=method, data=None if body is None else json.dumps(body).encode(),
                                 headers={"Authorization": "Bearer " + tok, "Content-Type": "application/json"})
    try:
        return json.load(urllib.request.urlopen(req, timeout=30))
    except urllib.error.HTTPError as e:
        raise SystemExit(f"{method} {path} → {e.code} {e.read()[:300]}")

admin, disp = token("admin", "admin123"), token("dispatcher", "dispatcher123")
drivers = {i: token(f"driver{i}", "driver123") for i in (1, 2)}

def create(client, origin, dest, kg, level="STANDARD", desc=None):
    s = call("POST", "/api/shipments", disp, {"clientId": client, "originCity": origin, "destinationCity": dest, "weightKg": kg,
                                              "serviceLevel": level, "description": desc})
    print(f"  {s['trackingNumber']} {s['origin']['label']} → {s['destination']['label']} ({s['clientName']}, {s['priceTtc']} MAD)")
    return s["id"]

def move(sid, *statuses):
    for st in statuses:
        call("POST", f"/api/shipments/{sid}/status", disp, {"status": st})

print("Expéditions de démonstration :")
a = create(3, "AGADIR", "MARRAKECH", 800, desc="Agrumes en caisses, 20 palettes")
call("POST", f"/api/shipments/{a}/assign", disp, {"vehicleId": 8, "driverId": 8}); move(a, "PICKED_UP", "IN_TRANSIT")
b = create(4, "CASABLANCA", "RABAT", 120, "EXPRESS", "Électroménager — 6 colis")
call("POST", f"/api/shipments/{b}/assign", disp, {"vehicleId": 2, "driverId": 5}); move(b, "PICKED_UP", "IN_TRANSIT")
c = create(6, "MARRAKECH", "CASABLANCA", 3000, desc="Matériaux de construction")
call("POST", f"/api/shipments/{c}/assign", disp, {"vehicleId": 6, "driverId": 6}); move(c, "PICKED_UP", "IN_TRANSIT", "DELIVERED")
d = create(1, "TANGER", "TETOUAN", 400, desc="Rouleaux de coton")
call("POST", f"/api/shipments/{d}/assign", disp, {"vehicleId": 1, "driverId": 3})
create(5, "RABAT", "TANGER", 60, "EXPRESS", "Produits pharmaceutiques (chaîne du froid)")
create(7, "OUJDA", "FES", 1500, desc="Huile d'olive, 4 palettes")
e = create(2, "FES", "MEKNES", 250, desc="Céramiques")
move(e, "CANCELLED")
invoices = call("GET", "/api/billing/invoices", admin)["content"]
if invoices:
    call("POST", f"/api/billing/invoices/{invoices[-1]['id']}/pay", admin)
    print(f"Facture {invoices[-1]['number']} encaissée.")
print("Terminé.")
