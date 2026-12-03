-- Données de démonstration fictives (entreprises et personnes inventées).
INSERT INTO clients (code, company_name, contact_name, email, phone, address, city) VALUES
 ('CL-0001', 'Atlas Textiles',          'Samira El Idrissi', 'contact@atlas-textiles.example.com', '+212 539 00 00 01', 'Zone franche, lot 12',       'Tanger'),
 ('CL-0002', 'Fès Céramiques',          'Youssef Benali',    'commandes@fes-ceramiques.example.com', '+212 535 00 00 02', 'Quartier industriel Sidi Brahim', 'Fès'),
 ('CL-0003', 'Agadir Agrumes',          'Nadia Ouhammou',    'logistique@agadir-agrumes.example.com', '+212 528 00 00 03', 'Route de Biougra km 5',  'Agadir'),
 ('CL-0004', 'Casa Électro Distribution','Karim Tazi',       'achats@casa-electro.example.com',      '+212 522 00 00 04', 'Bd Ghandi 210',             'Casablanca'),
 ('CL-0005', 'Rabat Pharma Logistique', 'Imane Alaoui',      'expeditions@rabat-pharma.example.com', '+212 537 00 00 05', 'Technopolis, bât. B',       'Rabat'),
 ('CL-0006', 'Oujda Matériaux',         'Hamid Berrada',     'contact@oujda-materiaux.example.com',  '+212 536 00 00 06', 'Zone industrielle',         'Oujda'),
 ('CL-0007', 'Tétouan Mode',            'Salma Chraibi',     'service@tetouan-mode.example.com',     '+212 539 00 00 07', 'Av. Mohammed V 45',         'Tétouan'),
 ('CL-0008', 'Marrakech Artisanat',     'Omar Lahlou',       'export@marrakech-artisanat.example.com','+212 524 00 00 08', 'Sidi Ghanem, lot 88',       'Marrakech');
SELECT setval('clients_id_seq', (SELECT max(id) FROM clients));
