-- ============================================================================
-- OFIYA v1.17.0 IDEMPOTENT MIGRATION
-- Modernized Spanish-market seed craftsmen (24 realistic profiles across Spain):
-- Barcelona (6), Madrid (6), Valencia (4), Sevilla (3), Bilbao (2), Málaga (1), Zaragoza (1), Palma (1).
-- RFC-4122 compliant hex UUIDs (a0eebc99-9c0b-4ef8-bb6d-6bb9bd380001 .. 0024).
-- Admin approval queue for professionals (all 24 as applicants pending approval).
-- Subscriptions queue with paid/active records (3€/month, payment_reference per craftsman).
-- Admin-configurable IBAN via app_config table.
-- Zero Algeria remaining; public_catalog view strictly filtered for is_approved = true.
-- ============================================================================

-- 1. Ensure app_config table exists for global settings (IBAN, landing_base_url, etc.)
CREATE TABLE IF NOT EXISTS public.app_config (
    key TEXT PRIMARY KEY,
    value TEXT NOT NULL,
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

ALTER TABLE public.app_config ENABLE ROW LEVEL SECURITY;

-- Allow public read of app_config
DROP POLICY IF EXISTS "Allow public read app_config" ON public.app_config;
CREATE POLICY "Allow public read app_config" ON public.app_config
    FOR SELECT USING (true);

-- Allow admin write/update on app_config
DROP POLICY IF EXISTS "Allow admin modify app_config" ON public.app_config;
CREATE POLICY "Allow admin modify app_config" ON public.app_config
    FOR ALL USING (
        EXISTS (
            SELECT 1 FROM public.profiles
            WHERE id = auth.uid() AND role = 'admin'
        )
    );

-- Seed default empty IBAN and landing base URL if not present
INSERT INTO public.app_config (key, value)
VALUES 
    ('iban', ''),
    ('landing_base_url', 'https://ofiya.es')
ON CONFLICT (key) DO NOTHING;


-- 2. Ensure professionals table has all required columns (ADD COLUMN IF NOT EXISTS)
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS full_name TEXT;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS trade TEXT;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS city TEXT;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS neighbourhood TEXT;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS bio_es TEXT;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS bio_ca TEXT;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS bio_en TEXT;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS bio_fr TEXT;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS years_experience INTEGER DEFAULT 1;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS rating NUMERIC(3,2) DEFAULT 5.0;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS reviews_count INTEGER DEFAULT 0;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS price_range TEXT DEFAULT '€€';
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS hourly_rate_eur NUMERIC DEFAULT 35.0;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS availability TEXT DEFAULT 'available';
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS service_radius_km NUMERIC DEFAULT 30.0;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS languages_spoken TEXT[] DEFAULT ARRAY['es'];
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS lat NUMERIC;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS lng NUMERIC;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS avatar_url TEXT;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS portfolio_urls TEXT[] DEFAULT ARRAY[]::TEXT[];
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS is_seed BOOLEAN DEFAULT false;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS is_approved BOOLEAN DEFAULT false;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS subscription_status TEXT DEFAULT 'paid';
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS payment_reference TEXT DEFAULT NULL;
ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS trial_ends_at TIMESTAMPTZ DEFAULT (NOW() + INTERVAL '14 days');

-- Safely ensure user_id in professionals can be nullable to avoid blocking foreign keys
DO $$ 
BEGIN
    ALTER TABLE public.professionals ALTER COLUMN user_id DROP NOT NULL;
EXCEPTION
    WHEN OTHERS THEN NULL;
END $$;


-- 3. Delete old Algerian seed records (safe idempotent cleanup of legacy test data)
DELETE FROM public.professionals 
WHERE is_seed = true 
  AND (city ILIKE '%alger%' OR city ILIKE '%oran%' OR city ILIKE '%constantine%' OR city ILIKE '%annaba%');

DELETE FROM public.profiles 
WHERE is_seed = true 
  AND (city ILIKE '%alger%' OR city ILIKE '%oran%' OR city ILIKE '%constantine%' OR city ILIKE '%annaba%');


-- 4. Ensure public.profiles columns exist and insert matching seed profile rows first
--    This guarantees FK safety (professionals.user_id -> profiles.id / professionals.id -> profiles.id)
ALTER TABLE public.profiles ADD COLUMN IF NOT EXISTS is_seed BOOLEAN DEFAULT false;
ALTER TABLE public.profiles ADD COLUMN IF NOT EXISTS is_approved BOOLEAN DEFAULT false;
ALTER TABLE public.profiles ADD COLUMN IF NOT EXISTS role TEXT DEFAULT 'client';
ALTER TABLE public.profiles ADD COLUMN IF NOT EXISTS city TEXT DEFAULT 'Madrid';

INSERT INTO public.profiles (
    id, full_name, role, city, is_seed, is_approved, is_active, updated_at
) VALUES
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380001', 'Marta Font i Rovira', 'craftsman', 'Barcelona', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380002', 'Jordi Valls i Puig', 'craftsman', 'Barcelona', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380003', 'Laia Serra Casals', 'craftsman', 'Barcelona', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380004', 'Marc Solé Domènech', 'craftsman', 'Barcelona', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380005', 'Pol Masferrer Riera', 'craftsman', 'Barcelona', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380006', 'Núria Vila Bosch', 'craftsman', 'Barcelona', true, false, true, NOW()),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380007', 'Alejandro Martínez Soler', 'craftsman', 'Madrid', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380008', 'Sofía Vega Carvajal', 'craftsman', 'Madrid', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380009', 'Carlos Gómez Herrero', 'craftsman', 'Madrid', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380010', 'Lucía Paredes Ortiz', 'craftsman', 'Madrid', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380011', 'Raúl Benítez Crespo', 'craftsman', 'Madrid', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380012', 'Elena Cano Medina', 'craftsman', 'Madrid', true, false, true, NOW()),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380013', 'Javier Blasco Navarro', 'craftsman', 'Valencia', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380014', 'Amparo Vicent Ferrandis', 'craftsman', 'Valencia', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380015', 'Vicente Albors Grau', 'craftsman', 'Valencia', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380016', 'Silvia Pons Mengual', 'craftsman', 'Valencia', true, false, true, NOW()),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380017', 'Carmen Ruiz Morales', 'craftsman', 'Sevilla', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380018', 'Manuel Delgado Prieto', 'craftsman', 'Sevilla', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380019', 'Rocío Macías Romero', 'craftsman', 'Sevilla', true, false, true, NOW()),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380020', 'David Pastor Gil', 'craftsman', 'Bilbao', true, false, true, NOW()),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380021', 'Ainhoa Etxebarria Lasa', 'craftsman', 'Bilbao', true, false, true, NOW()),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380022', 'Pablo Sánchez Barea', 'craftsman', 'Málaga', true, false, true, NOW()),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380023', 'Marcos Calvo Ibáñez', 'craftsman', 'Zaragoza', true, false, true, NOW()),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380024', 'Mateu Oliver Crespí', 'craftsman', 'Palma', true, false, true, NOW())
ON CONFLICT (id) DO UPDATE SET
    full_name = EXCLUDED.full_name,
    role = 'craftsman',
    city = EXCLUDED.city,
    is_seed = true,
    is_approved = false;


-- 5. Modernized Spanish-market Seed Professionals (24 profiles weighted across Spain)
-- Barcelona 6, Madrid 6, Valencia 4, Sevilla 3, Bilbao 2, Málaga 1, Zaragoza 1, Palma 1
-- Valid deterministic hexadecimal RFC-4122 UUIDs: a0eebc99-9c0b-4ef8-bb6d-6bb9bd380001 .. 0024
-- is_seed = true (internal only, never shown as fake/demo to users)
-- is_approved = false (all 24 appear as applicants in admin pending approval queue)
-- subscription_status = 'paid' (active subscription with payment_reference)
-- availability = 'available'

INSERT INTO public.professionals (
    id, user_id, full_name, trade, city, neighbourhood, bio_es, bio_ca, bio_en, bio_fr,
    years_experience, rating, reviews_count, price_range, hourly_rate_eur, availability, service_radius_km, languages_spoken,
    lat, lng, avatar_url, portfolio_urls, is_seed, is_approved, subscription_status, payment_reference, trial_ends_at
) VALUES 
-- 1. Barcelona - Fontanero
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380001', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380001',
    'Marta Font i Rovira', 'fontanero', 'Barcelona', 'Eixample',
    'Especialista en fontanería, desatascos sin obra, calderas y reformas de baños en Barcelona.',
    'Especialista en fontaneria, desembussos sense obra, calderes i reformes de banys a Barcelona.',
    'Specialist in plumbing, unblocking, boilers and bathroom renovations in Barcelona.',
    'Spécialiste en plomberie, débouchage, chaudières et salles de bains à Barcelone.',
    9, 4.8, 62, '€€', 40.0, 'available', 25.0, ARRAY['es', 'ca', 'en'],
    41.3879, 2.1699, 'https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?w=400',
    ARRAY['https://images.unsplash.com/photo-1584622650111-993a426fbf0a?w=600'],
    true, false, 'paid', 'PAY-2026-BCN-01', NOW() + INTERVAL '14 days'
),
-- 2. Barcelona - Electricista
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380002', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380002',
    'Jordi Valls i Puig', 'electricista', 'Barcelona', 'Gràcia',
    'Instalaciones eléctricas certificadas, cuadros de protección y recarga de vehículos eléctricos.',
    'Instal·lacions elèctriques certificades, quadres de protecció i recàrrega de vehicles elèctrics.',
    'Certified electrical installations, breaker panels and electric vehicle charger points.',
    'Installations électriques certifiées, tableaux de protection et bornes de recharge.',
    14, 4.9, 88, '€€', 45.0, 'available', 30.0, ARRAY['es', 'ca', 'en', 'fr'],
    41.4036, 2.1565, 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=400',
    ARRAY['https://images.unsplash.com/photo-1621905251189-08b45d6a269e?w=600'],
    true, false, 'paid', 'PAY-2026-BCN-02', NOW() + INTERVAL '14 days'
),
-- 3. Barcelona - Pintor
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380003', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380003',
    'Laia Serra Casals', 'pintor', 'Barcelona', 'Poblenou',
    'Pintura decorativa e industrial, alisado de gotelé y microcemento.',
    'Pintura decorativa i industrial, allisat de gotelé i microciment.',
    'Decorative and industrial painting, texture removal and microcement.',
    'Peinture décorative et industrielle, lissage de murs et microciment.',
    8, 4.7, 54, '€', 32.0, 'available', 20.0, ARRAY['es', 'ca', 'en'],
    41.4010, 2.2025, 'https://images.unsplash.com/photo-1580489944761-15a19d654956?w=400',
    ARRAY['https://images.unsplash.com/photo-1562259949-e8e7689d7828?w=600'],
    true, false, 'paid', 'PAY-2026-BCN-03', NOW() + INTERVAL '14 days'
),
-- 4. Barcelona - Cerrajero
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380004', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380004',
    'Marc Solé Domènech', 'cerrajero', 'Barcelona', 'Sants',
    'Cerrajería técnica 24h, apertura limpia sin rotura y cambio de bombines antibumping.',
    'Serralleria tècnica 24h, obertura neta sense trencament i canvi de bombins antibumping.',
    '24h locksmith, non-destructive opening and high-security lock replacements.',
    'Serrurerie technique 24h/24, ouverture sans dommage et serrures haute sécurité.',
    11, 4.9, 79, '€€€', 50.0, 'available', 25.0, ARRAY['es', 'ca'],
    41.3762, 2.1385, 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=400',
    ARRAY['https://images.unsplash.com/photo-1588854337236-6889d631faa8?w=600'],
    true, false, 'paid', 'PAY-2026-BCN-04', NOW() + INTERVAL '14 days'
),
-- 5. Barcelona - Climatización
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380005', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380005',
    'Pol Masferrer Riera', 'climatizacion', 'Barcelona', 'Sarrià',
    'Instalación y mantenimiento de aire acondicionado, bombas de calor y aerotermia.',
    'Instal·lació i manteniment d''aire condicionat, bombes de calor i aerotèrmia.',
    'Installation and maintenance of air conditioning and heat pumps.',
    'Installation et entretien de climatisation et pompes à chaleur.',
    12, 4.8, 66, '€€', 48.0, 'available', 30.0, ARRAY['es', 'ca', 'en'],
    41.4005, 2.1220, 'https://images.unsplash.com/photo-1519085360753-af0119f7cbe7?w=400',
    ARRAY['https://images.unsplash.com/photo-1621905251189-08b45d6a269e?w=600'],
    true, false, 'paid', 'PAY-2026-BCN-05', NOW() + INTERVAL '14 days'
),
-- 6. Barcelona - Reformas
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380006', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380006',
    'Núria Vila Bosch', 'reformas', 'Barcelona', 'Sant Andreu',
    'Coordinación de reformas integrales de viviendas y locales. Acabados premium.',
    'Coordinació de reformes integrals d''habitatges i locals. Acabats premium.',
    'Coordination of complete residential and commercial renovations. Premium finish.',
    'Coordination de rénovations complètes résidentielles et commerciales.',
    16, 5.0, 104, '€€€', 55.0, 'available', 35.0, ARRAY['es', 'ca', 'fr'],
    41.4360, 2.1905, 'https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?w=400',
    ARRAY['https://images.unsplash.com/photo-1541888946425-d0fbb18f24e9?w=600'],
    true, false, 'paid', 'PAY-2026-BCN-06', NOW() + INTERVAL '14 days'
),

-- 7. Madrid - Electricista
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380007', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380007',
    'Alejandro Martínez Soler', 'electricista', 'Madrid', 'Chamberí',
    'Electricista autorizado con más de 12 años en instalaciones en Madrid.',
    'Electricista autoritzat amb més de 12 anys en instal·lacions a Madrid.',
    'Licensed electrician with 12+ years experience in Madrid.',
    'Électricien agréé avec plus de 12 ans d''expérience à Madrid.',
    12, 4.9, 84, '€€', 42.0, 'available', 25.0, ARRAY['es', 'en'],
    40.4350, -3.7038, 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=400',
    ARRAY['https://images.unsplash.com/photo-1621905251189-08b45d6a269e?w=600'],
    true, false, 'paid', 'PAY-2026-MAD-01', NOW() + INTERVAL '14 days'
),
-- 8. Madrid - Fontanero
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380008', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380008',
    'Sofía Vega Carvajal', 'fontanero', 'Madrid', 'Salamanca',
    'Fontanería rápida, calderas de gas natural y descalcificación en Madrid.',
    'Fontaneria ràpida, calderes de gas natural i descalcificació a Madrid.',
    'Fast plumbing, natural gas boilers and descaling in Madrid.',
    'Plomberie rapide, chaudières à gaz et détartrage à Madrid.',
    10, 4.8, 71, '€€', 38.0, 'available', 25.0, ARRAY['es', 'en', 'fr'],
    40.4290, -3.6820, 'https://images.unsplash.com/photo-1580489944761-15a19d654956?w=400',
    ARRAY['https://images.unsplash.com/photo-1584622650111-993a426fbf0a?w=600'],
    true, false, 'paid', 'PAY-2026-MAD-02', NOW() + INTERVAL '14 days'
),
-- 9. Madrid - Reformas
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380009', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380009',
    'Carlos Gómez Herrero', 'reformas', 'Madrid', 'Retiro',
    'Especialista en reformas integrales, pladur y aislamientos en Madrid.',
    'Especialista en reformes integrals, pladur i aïllaments a Madrid.',
    'Specialist in complete renovations, drywall and insulation in Madrid.',
    'Spécialiste des rénovations complètes, plaques de plâtre et isolation à Madrid.',
    15, 4.9, 115, '€€€', 52.0, 'available', 35.0, ARRAY['es', 'en'],
    40.4120, -3.6780, 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=400',
    ARRAY['https://images.unsplash.com/photo-1541888946425-d0fbb18f24e9?w=600'],
    true, false, 'paid', 'PAY-2026-MAD-03', NOW() + INTERVAL '14 days'
),
-- 10. Madrid - Pintor
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380010', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380010',
    'Lucía Paredes Ortiz', 'pintor', 'Madrid', 'Malasaña',
    'Pintura de pisos y locales, eliminación de humedades y empapelado en Madrid.',
    'Pintura de pisos i locals, eliminació d''humitats i empaperat a Madrid.',
    'Apartment and shop painting, moisture treatment and wallpapering in Madrid.',
    'Peinture d''appartements et locaux, traitement de l''humidité à Madrid.',
    7, 4.7, 49, '€', 30.0, 'available', 20.0, ARRAY['es', 'en'],
    40.4260, -3.7040, 'https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?w=400',
    ARRAY['https://images.unsplash.com/photo-1562259949-e8e7689d7828?w=600'],
    true, false, 'paid', 'PAY-2026-MAD-04', NOW() + INTERVAL '14 days'
),
-- 11. Madrid - Cerrajero
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380011', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380011',
    'Raúl Benítez Crespo', 'cerrajero', 'Madrid', 'Arganzuela',
    'Cerrajería urgente 24h y llaves de alta seguridad en Madrid capital.',
    'Serralleria urgent 24h i claus d''alta seguretat a Madrid capital.',
    '24h emergency locksmith and high-security key replacements in Madrid.',
    'Serrurerie d''urgence 24h/24 et clés haute sécurité à Madrid.',
    13, 4.9, 92, '€€', 48.0, 'available', 30.0, ARRAY['es'],
    40.3980, -3.6950, 'https://images.unsplash.com/photo-1519085360753-af0119f7cbe7?w=400',
    ARRAY['https://images.unsplash.com/photo-1588854337236-6889d631faa8?w=600'],
    true, false, 'paid', 'PAY-2026-MAD-05', NOW() + INTERVAL '14 days'
),
-- 12. Madrid - Electrodomésticos
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380012', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380012',
    'Elena Cano Medina', 'electrodomesticos', 'Madrid', 'Tetuán',
    'Reparación multimarca de lavadoras, frigoríficos, hornos y placas de inducción.',
    'Reparació multimarca de rentadores, frigorífics, forns i plaques d''inducció.',
    'Multi-brand repair of washing machines, fridges, ovens and induction cooktops.',
    'Réparation multimarque de machines à laver, réfrigérateurs et fours.',
    9, 4.8, 58, '€€', 36.0, 'available', 25.0, ARRAY['es', 'en'],
    40.4580, -3.7020, 'https://images.unsplash.com/photo-1580489944761-15a19d654956?w=400',
    ARRAY['https://images.unsplash.com/photo-1581578731548-c64695cc6952?w=600'],
    true, false, 'paid', 'PAY-2026-MAD-06', NOW() + INTERVAL '14 days'
),

-- 13. Valencia - Reformas
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380013', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380013',
    'Javier Blasco Navarro', 'reformas', 'Valencia', 'El Carmen',
    'Reformas integrales de viviendas y locales en Valencia. Calidad y garantía.',
    'Reformes integrals d''habitatges i locals a València. Qualitat i garantia.',
    'Complete renovations for homes and premises in Valencia.',
    'Rénovations complètes d''habitations et locaux à Valence.',
    15, 4.9, 110, '€€€', 45.0, 'available', 30.0, ARRAY['es', 'ca', 'en'],
    39.4750, -0.3750, 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=400',
    ARRAY['https://images.unsplash.com/photo-1541888946425-d0fbb18f24e9?w=600'],
    true, false, 'paid', 'PAY-2026-VLC-01', NOW() + INTERVAL '14 days'
),
-- 14. Valencia - Electricista
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380014', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380014',
    'Amparo Vicent Ferrandis', 'electricista', 'Valencia', 'Ruzafa',
    'Instalaciones de baja tensión, iluminación LED y aumento de potencia en Valencia.',
    'Instal·lacions de baixa tensió, il·luminació LED i augment de potència a València.',
    'Low voltage electrical, LED lighting and power upgrades in Valencia.',
    'Installations basse tension, éclairage LED et augmentation de puissance à Valence.',
    11, 4.8, 75, '€€', 38.0, 'available', 25.0, ARRAY['es', 'ca'],
    39.4620, -0.3710, 'https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?w=400',
    ARRAY['https://images.unsplash.com/photo-1621905251189-08b45d6a269e?w=600'],
    true, false, 'paid', 'PAY-2026-VLC-02', NOW() + INTERVAL '14 days'
),
-- 15. Valencia - Fontanero
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380015', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380015',
    'Vicente Albors Grau', 'fontanero', 'Valencia', 'Benimaclet',
    'Reparación de fugas, bajantes, grupos de presión y grifería en Valencia.',
    'Reparació de fugues, baixants, grups de pressió i aixetes a València.',
    'Leak repairs, drainpipes and pressure pumps in Valencia.',
    'Réparation de fuites et groupes de pression à Valence.',
    10, 4.7, 63, '€€', 34.0, 'available', 20.0, ARRAY['es', 'ca', 'en'],
    39.4860, -0.3580, 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=400',
    ARRAY['https://images.unsplash.com/photo-1584622650111-993a426fbf0a?w=600'],
    true, false, 'paid', 'PAY-2026-VLC-03', NOW() + INTERVAL '14 days'
),
-- 16. Valencia - Jardinero
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380016', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380016',
    'Silvia Pons Mengual', 'jardinero', 'Valencia', 'Campanar',
    'Diseño de jardines mediterráneos, césped artificial, riego automático y poda.',
    'Disseny de jardins mediterranis, gespa artificial, reg automàtic i poda.',
    'Mediterranean garden design, artificial turf, automatic irrigation and pruning.',
    'Aménagement paysager méditerranéen, arrosage automatique et taille.',
    8, 4.9, 52, '€', 30.0, 'available', 25.0, ARRAY['es', 'ca'],
    39.4810, -0.3950, 'https://images.unsplash.com/photo-1580489944761-15a19d654956?w=400',
    ARRAY['https://images.unsplash.com/photo-1585320806297-9794b3e4eeae?w=600'],
    true, false, 'paid', 'PAY-2026-VLC-04', NOW() + INTERVAL '14 days'
),

-- 17. Sevilla - Limpieza
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380017', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380017',
    'Carmen Ruiz Morales', 'limpieza', 'Sevilla', 'Nervión',
    'Limpieza profesional de viviendas, fin de obra y oficinas en Sevilla.',
    'Neteja professional d''habitatges, fi d''obra i oficines a Sevilla.',
    'Professional home, post-construction and office cleaning in Sevilla.',
    'Nettoyage professionnel de résidences et bureaux à Séville.',
    7, 4.7, 45, '€', 25.0, 'available', 20.0, ARRAY['es'],
    37.3826, -5.9731, 'https://images.unsplash.com/photo-1580489944761-15a19d654956?w=400',
    ARRAY['https://images.unsplash.com/photo-1581578731548-c64695cc6952?w=600'],
    true, false, 'paid', 'PAY-2026-SEV-01', NOW() + INTERVAL '14 days'
),
-- 18. Sevilla - Carpintero
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380018', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380018',
    'Manuel Delgado Prieto', 'carpintero', 'Sevilla', 'Triana',
    'Carpintería de madera a medida, armarios empotrados y suelos laminados.',
    'Fusteria de fusta a mida, armaris encastats i terres laminats.',
    'Custom woodwork, built-in wardrobes and laminate flooring in Sevilla.',
    'Menuiserie bois sur mesure, placards intégrés et parquets stratifiés.',
    14, 4.9, 83, '€€', 38.0, 'available', 25.0, ARRAY['es', 'en'],
    37.3840, -6.0020, 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=400',
    ARRAY['https://images.unsplash.com/photo-1502005229762-ee1b2b8ab32f?w=600'],
    true, false, 'paid', 'PAY-2026-SEV-02', NOW() + INTERVAL '14 days'
),
-- 19. Sevilla - Fontanero
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380019', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380019',
    'Rocío Macías Romero', 'fontanero', 'Sevilla', 'Los Remedios',
    'Reparación de termos eléctricos, griferías y desatascos en Sevilla.',
    'Reparació de termos elèctrics, aixetes i desembussos a Sevilla.',
    'Water heaters, faucets and domestic drain unblocking in Sevilla.',
    'Chauffe-eau électriques, robinetterie et débouchages à Séville.',
    9, 4.8, 59, '€€', 32.0, 'available', 25.0, ARRAY['es'],
    37.3750, -5.9960, 'https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?w=400',
    ARRAY['https://images.unsplash.com/photo-1584622650111-993a426fbf0a?w=600'],
    true, false, 'paid', 'PAY-2026-SEV-03', NOW() + INTERVAL '14 days'
),

-- 20. Bilbao - Cerrajero
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380020', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380020',
    'David Pastor Gil', 'cerrajero', 'Bilbao', 'Abando',
    'Cerrajero urgente 24h. Apertura de puertas sin daños y cajas fuertes en Bilbao.',
    'Serraller urgent 24h. Obertura de portes sense danys i caixes fortes a Bilbao.',
    '24h emergency locksmith. Damage-free door openings in Bilbao.',
    'Serrurier d''urgence 24h/24. Ouverture de portes sans dégâts à Bilbao.',
    10, 4.9, 95, '€€', 46.0, 'available', 25.0, ARRAY['es', 'en'],
    43.2630, -2.9350, 'https://images.unsplash.com/photo-1519085360753-af0119f7cbe7?w=400',
    ARRAY['https://images.unsplash.com/photo-1588854337236-6889d631faa8?w=600'],
    true, false, 'paid', 'PAY-2026-BIO-01', NOW() + INTERVAL '14 days'
),
-- 21. Bilbao - Electricista
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380021', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380021',
    'Ainhoa Etxebarria Lasa', 'electricista', 'Bilbao', 'Indautxu',
    'Instalaciones eléctricas industriales y residenciales en Bizkaia.',
    'Instal·lacions elèctriques industrials i residencials a Bizkaia.',
    'Industrial and residential electrical installations in Bizkaia.',
    'Installations électriques industrielles et résidentielles à Bizkaia.',
    12, 4.8, 73, '€€', 44.0, 'available', 30.0, ARRAY['es', 'en', 'fr'],
    43.2605, -2.9420, 'https://images.unsplash.com/photo-1580489944761-15a19d654956?w=400',
    ARRAY['https://images.unsplash.com/photo-1621905251189-08b45d6a269e?w=600'],
    true, false, 'paid', 'PAY-2026-BIO-02', NOW() + INTERVAL '14 days'
),

-- 22. Málaga - Climatización
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380022', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380022',
    'Pablo Sánchez Barea', 'climatizacion', 'Málaga', 'Soho',
    'Especialista en aerotermia y aire acondicionado en la Costa del Sol.',
    'Especialista en aerotèrmia i aire condicionat a la Costa del Sol.',
    'Aerothermal energy and air conditioning specialist on Costa del Sol.',
    'Spécialiste aérothermie et climatisation sur la Costa del Sol.',
    11, 4.8, 68, '€€', 40.0, 'available', 30.0, ARRAY['es', 'en'],
    36.7160, -4.4230, 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=400',
    ARRAY['https://images.unsplash.com/photo-1621905251189-08b45d6a269e?w=600'],
    true, false, 'paid', 'PAY-2026-AGP-01', NOW() + INTERVAL '14 days'
),

-- 23. Zaragoza - Reformas
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380023', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380023',
    'Marcos Calvo Ibáñez', 'reformas', 'Zaragoza', 'Centro',
    'Reformas de cocinas y baños, solados y alicatados en Zaragoza.',
    'Reformes de cuines i banys, enrajolats i paviments a Saragossa.',
    'Kitchen and bathroom renovations, tiling and masonry in Zaragoza.',
    'Rénovations de cuisines et salles de bains à Saragosse.',
    13, 4.8, 81, '€€', 38.0, 'available', 30.0, ARRAY['es', 'en'],
    41.6520, -0.8810, 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=400',
    ARRAY['https://images.unsplash.com/photo-1541888946425-d0fbb18f24e9?w=600'],
    true, false, 'paid', 'PAY-2026-ZAZ-01', NOW() + INTERVAL '14 days'
),

-- 24. Palma de Mallorca - Electricista
(
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380024', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380024',
    'Mateu Oliver Crespí', 'electricista', 'Palma', 'Santa Catalina',
    'Electricidad naval e instalaciones fotovoltaicas en Palma y Mallorca.',
    'Electricitat naval i instal·lacions fotovoltaiques a Palma i Mallorca.',
    'Marine electrical and solar photovoltaic installations in Palma.',
    'Électricité navale et installations photovoltaïques à Palma.',
    10, 4.9, 77, '€€', 45.0, 'available', 25.0, ARRAY['es', 'ca', 'en', 'fr'],
    39.5710, 2.6390, 'https://images.unsplash.com/photo-1519085360753-af0119f7cbe7?w=400',
    ARRAY['https://images.unsplash.com/photo-1621905251189-08b45d6a269e?w=600'],
    true, false, 'paid', 'PAY-2026-PMI-01', NOW() + INTERVAL '14 days'
)
ON CONFLICT (id) DO UPDATE SET
    full_name = EXCLUDED.full_name,
    trade = EXCLUDED.trade,
    city = EXCLUDED.city,
    neighbourhood = EXCLUDED.neighbourhood,
    bio_es = EXCLUDED.bio_es,
    bio_ca = EXCLUDED.bio_ca,
    bio_en = EXCLUDED.bio_en,
    bio_fr = EXCLUDED.bio_fr,
    years_experience = EXCLUDED.years_experience,
    rating = EXCLUDED.rating,
    reviews_count = EXCLUDED.reviews_count,
    price_range = EXCLUDED.price_range,
    hourly_rate_eur = EXCLUDED.hourly_rate_eur,
    availability = EXCLUDED.availability,
    service_radius_km = EXCLUDED.service_radius_km,
    languages_spoken = EXCLUDED.languages_spoken,
    lat = EXCLUDED.lat,
    lng = EXCLUDED.lng,
    avatar_url = EXCLUDED.avatar_url,
    portfolio_urls = EXCLUDED.portfolio_urls,
    is_seed = EXCLUDED.is_seed,
    is_approved = EXCLUDED.is_approved,
    subscription_status = EXCLUDED.subscription_status,
    payment_reference = EXCLUDED.payment_reference;


-- 6. Ensure subscriptions table exists with active/paid tracking (3€/month, payment_reference)
CREATE TABLE IF NOT EXISTS public.subscriptions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    professional_id UUID,
    user_id UUID,
    status TEXT DEFAULT 'paid', -- paid, active, trial, expired, cancelled
    plan_name TEXT DEFAULT 'Plan Profesional Mensual (3€/mes)',
    amount_eur NUMERIC DEFAULT 3.00,
    payment_reference TEXT,
    started_at TIMESTAMPTZ DEFAULT NOW(),
    expires_at TIMESTAMPTZ DEFAULT (NOW() + INTERVAL '30 days'),
    created_at TIMESTAMPTZ DEFAULT NOW()
);

ALTER TABLE public.subscriptions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users view own subscriptions" ON public.subscriptions;
CREATE POLICY "Users view own subscriptions" ON public.subscriptions
    FOR SELECT USING (auth.uid() = user_id OR EXISTS (SELECT 1 FROM public.profiles WHERE id = auth.uid() AND role = 'admin'));

DROP POLICY IF EXISTS "Admin manage subscriptions" ON public.subscriptions;
CREATE POLICY "Admin manage subscriptions" ON public.subscriptions
    FOR ALL USING (EXISTS (SELECT 1 FROM public.profiles WHERE id = auth.uid() AND role = 'admin'));

-- Ensure unique constraint on payment_reference for idempotent upsert
CREATE UNIQUE INDEX IF NOT EXISTS idx_subscriptions_payment_ref ON public.subscriptions (payment_reference);

-- Insert 24 corresponding active paid subscription rows for seed craftsmen
INSERT INTO public.subscriptions (
    professional_id, user_id, status, plan_name, amount_eur, payment_reference, started_at, expires_at
) VALUES
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380001', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380001', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-BCN-01', NOW() - INTERVAL '5 days', NOW() + INTERVAL '25 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380002', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380002', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-BCN-02', NOW() - INTERVAL '5 days', NOW() + INTERVAL '25 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380003', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380003', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-BCN-03', NOW() - INTERVAL '4 days', NOW() + INTERVAL '26 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380004', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380004', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-BCN-04', NOW() - INTERVAL '3 days', NOW() + INTERVAL '27 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380005', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380005', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-BCN-05', NOW() - INTERVAL '3 days', NOW() + INTERVAL '27 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380006', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380006', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-BCN-06', NOW() - INTERVAL '2 days', NOW() + INTERVAL '28 days'),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380007', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380007', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-MAD-01', NOW() - INTERVAL '6 days', NOW() + INTERVAL '24 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380008', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380008', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-MAD-02', NOW() - INTERVAL '5 days', NOW() + INTERVAL '25 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380009', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380009', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-MAD-03', NOW() - INTERVAL '4 days', NOW() + INTERVAL '26 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380010', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380010', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-MAD-04', NOW() - INTERVAL '3 days', NOW() + INTERVAL '27 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380011', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380011', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-MAD-05', NOW() - INTERVAL '2 days', NOW() + INTERVAL '28 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380012', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380012', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-MAD-06', NOW() - INTERVAL '1 days', NOW() + INTERVAL '29 days'),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380013', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380013', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-VLC-01', NOW() - INTERVAL '7 days', NOW() + INTERVAL '23 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380014', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380014', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-VLC-02', NOW() - INTERVAL '5 days', NOW() + INTERVAL '25 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380015', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380015', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-VLC-03', NOW() - INTERVAL '4 days', NOW() + INTERVAL '26 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380016', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380016', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-VLC-04', NOW() - INTERVAL '2 days', NOW() + INTERVAL '28 days'),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380017', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380017', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-SEV-01', NOW() - INTERVAL '6 days', NOW() + INTERVAL '24 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380018', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380018', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-SEV-02', NOW() - INTERVAL '4 days', NOW() + INTERVAL '26 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380019', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380019', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-SEV-03', NOW() - INTERVAL '3 days', NOW() + INTERVAL '27 days'),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380020', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380020', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-BIO-01', NOW() - INTERVAL '5 days', NOW() + INTERVAL '25 days'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380021', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380021', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-BIO-02', NOW() - INTERVAL '3 days', NOW() + INTERVAL '27 days'),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380022', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380022', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-AGP-01', NOW() - INTERVAL '6 days', NOW() + INTERVAL '24 days'),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380023', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380023', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-ZAZ-01', NOW() - INTERVAL '4 days', NOW() + INTERVAL '26 days'),

('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380024', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380024', 'paid', 'Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-PMI-01', NOW() - INTERVAL '5 days', NOW() + INTERVAL '25 days')
ON CONFLICT (payment_reference) DO UPDATE SET
    professional_id = EXCLUDED.professional_id,
    user_id = EXCLUDED.user_id,
    status = EXCLUDED.status,
    plan_name = EXCLUDED.plan_name,
    amount_eur = EXCLUDED.amount_eur,
    expires_at = EXCLUDED.expires_at;


-- 7. Public safe catalog views: public_catalog & craftsmen_public_catalog
-- Returns all fields for approved craftsmen; excludes unapproved/pending applicant records from public listing
CREATE OR REPLACE VIEW public.public_catalog AS
SELECT 
    p.id,
    p.user_id,
    p.full_name,
    p.trade,
    p.city,
    p.neighbourhood,
    p.bio_es,
    p.bio_ca,
    p.bio_en,
    p.bio_fr,
    p.years_experience,
    p.rating,
    p.reviews_count,
    p.price_range,
    p.hourly_rate_eur,
    p.availability,
    p.service_radius_km,
    p.languages_spoken,
    p.lat,
    p.lng,
    p.avatar_url,
    p.portfolio_urls,
    p.is_seed,
    p.is_approved,
    p.subscription_status,
    p.payment_reference,
    p.trial_ends_at
FROM public.professionals p
WHERE COALESCE(p.is_approved, false) = true;

GRANT SELECT ON public.public_catalog TO anon, authenticated;

CREATE OR REPLACE VIEW public.craftsmen_public_catalog AS
SELECT 
    p.id,
    p.user_id,
    p.full_name,
    p.trade,
    p.city,
    p.neighbourhood,
    p.bio_es,
    p.bio_ca,
    p.bio_en,
    p.bio_fr,
    p.years_experience,
    p.rating,
    p.reviews_count,
    p.price_range,
    p.hourly_rate_eur,
    p.availability,
    p.service_radius_km,
    p.languages_spoken,
    p.lat,
    p.lng,
    p.avatar_url,
    p.portfolio_urls,
    p.is_seed,
    p.is_approved,
    p.subscription_status,
    p.payment_reference,
    p.trial_ends_at
FROM public.professionals p
WHERE COALESCE(p.is_approved, false) = true;

GRANT SELECT ON public.craftsmen_public_catalog TO anon, authenticated;
