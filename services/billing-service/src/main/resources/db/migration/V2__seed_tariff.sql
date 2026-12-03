-- Grille de départ (valeurs fictives d'un transporteur routier) : 60 MAD de prise en charge, 2,80 MAD/km jusqu'à
-- 200 km puis 2,20 MAD/km, 0,60 MAD/kg, express +45 %, TVA 20 %.
INSERT INTO tariffs (version, base_fee, per_km, per_km_long, per_kg, express_surcharge_pct, tva_rate, active, created_by)
VALUES ('T-2026-01', 60.00, 2.800, 2.200, 0.600, 45.00, 0.2000, TRUE, 'initialisation');
