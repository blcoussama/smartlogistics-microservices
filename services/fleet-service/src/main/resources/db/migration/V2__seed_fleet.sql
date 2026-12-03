-- Données de démonstration fictives.
INSERT INTO vehicles (plate_number, type, model, capacity_kg, home_city) VALUES
 ('12345-A-1', 'VAN',          'Renault Master',      1500, 'Tanger'),
 ('23456-B-6', 'VAN',          'Peugeot Boxer',       1400, 'Casablanca'),
 ('34567-D-8', 'TRUCK',        'Mercedes Atego',      7500, 'Tanger'),
 ('45678-H-3', 'TRUCK',        'Isuzu NPR',           5000, 'Fès'),
 ('56789-A-6', 'SEMI_TRAILER', 'Volvo FH',           24000, 'Casablanca'),
 ('67890-B-1', 'TRUCK',        'Renault D Wide',      9000, 'Marrakech'),
 ('78901-D-6', 'VAN',          'Ford Transit',        1300, 'Rabat'),
 ('89012-W-8', 'SEMI_TRAILER', 'Scania R450',        25000, 'Agadir');
INSERT INTO drivers (first_name, last_name, license_number, phone, email) VALUES
 ('Rachid',   'Amrani',   'P-TG-100201', '+212 661 00 00 01', 'rachid.amrani@example.com'),
 ('Hicham',   'Bennani',  'P-CS-100202', '+212 661 00 00 02', 'hicham.bennani@example.com'),
 ('Mustapha', 'Chafik',   'P-TG-100203', '+212 661 00 00 03', 'mustapha.chafik@example.com'),
 ('Said',     'Daoudi',   'P-FS-100204', '+212 661 00 00 04', 'said.daoudi@example.com'),
 ('Abdellah', 'El Fassi', 'P-CS-100205', '+212 661 00 00 05', 'abdellah.elfassi@example.com'),
 ('Khalid',   'Ghazi',    'P-MK-100206', '+212 661 00 00 06', 'khalid.ghazi@example.com'),
 ('Younes',   'Haddad',   'P-RB-100207', '+212 661 00 00 07', 'younes.haddad@example.com'),
 ('Nabil',    'Idrissi',  'P-AG-100208', '+212 661 00 00 08', 'nabil.idrissi@example.com');
