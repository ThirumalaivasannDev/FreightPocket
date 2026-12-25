-- ShipShare Phase 4 sample container data (PostgreSQL syntax, matches application.properties).
-- NOT auto-loaded. Register a PROVIDER user with email 'provider@test.com' first,
-- then run this script manually in psql / pgAdmin / IntelliJ Database console.

INSERT INTO containers (
    provider_id, origin, destination, departure_date, container_type,
    total_capacity_cbm, available_capacity_cbm, price_per_cbm, active, created_at, version
) VALUES
((SELECT id FROM users WHERE email = 'provider@test.com'), 'Mumbai',    'Dubai',     CURRENT_DATE + 7,  '20FT', 33.00, 18.50,  72.00, true,  CURRENT_TIMESTAMP, 0),
((SELECT id FROM users WHERE email = 'provider@test.com'), 'Mumbai',    'Rotterdam', CURRENT_DATE + 12, '40FT', 67.00, 42.00,  95.00, true,  CURRENT_TIMESTAMP, 0),
((SELECT id FROM users WHERE email = 'provider@test.com'), 'Chennai',   'Singapore', CURRENT_DATE + 9,  '40HC', 76.00, 30.00,  64.50, true,  CURRENT_TIMESTAMP, 0),
((SELECT id FROM users WHERE email = 'provider@test.com'), 'Chennai',   'Colombo',   CURRENT_DATE + 5,  '20FT', 33.00, 12.00,  48.00, true,  CURRENT_TIMESTAMP, 0),
((SELECT id FROM users WHERE email = 'provider@test.com'), 'Tuticorin', 'Colombo',   CURRENT_DATE + 6,  '20FT', 33.00, 27.00,  44.00, true,  CURRENT_TIMESTAMP, 0),
((SELECT id FROM users WHERE email = 'provider@test.com'), 'Tuticorin', 'Singapore', CURRENT_DATE + 18, '40FT', 67.00, 50.00,  70.00, true,  CURRENT_TIMESTAMP, 0),
((SELECT id FROM users WHERE email = 'provider@test.com'), 'Kochi',     'Dubai',     CURRENT_DATE + 15, '40HC', 76.00, 15.00,  79.00, true,  CURRENT_TIMESTAMP, 0),
((SELECT id FROM users WHERE email = 'provider@test.com'), 'Mundra',    'Hamburg',   CURRENT_DATE + 21, '40FT', 67.00, 60.00, 110.00, true,  CURRENT_TIMESTAMP, 0),
((SELECT id FROM users WHERE email = 'provider@test.com'), 'Nhava Sheva','Jebel Ali',CURRENT_DATE + 10, '20FT', 33.00,  8.00,  68.00, true,  CURRENT_TIMESTAMP, 0),
((SELECT id FROM users WHERE email = 'provider@test.com'), 'Kolkata',   'Singapore', CURRENT_DATE + 25, '40HC', 76.00, 44.00,  82.00, true,  CURRENT_TIMESTAMP, 0),
-- Full container (available_capacity_cbm = 0): must NOT appear in exporter search
((SELECT id FROM users WHERE email = 'provider@test.com'), 'Mumbai',    'Singapore', CURRENT_DATE + 14, '20FT', 33.00,  0.00,  60.00, true,  CURRENT_TIMESTAMP, 0),
-- Inactive container: must NOT appear in search or details (404)
((SELECT id FROM users WHERE email = 'provider@test.com'), 'Chennai',   'Dubai',     CURRENT_DATE + 20, '40FT', 67.00, 40.00,  75.00, false, CURRENT_TIMESTAMP, 0),
-- Past-dated container: must NOT appear in search or details (404)
((SELECT id FROM users WHERE email = 'provider@test.com'), 'Mumbai',    'Dubai',     CURRENT_DATE - 3,  '20FT', 33.00, 20.00,  55.00, true,  CURRENT_TIMESTAMP, 0);
