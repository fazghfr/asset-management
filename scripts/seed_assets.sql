-- Local asset_lending inventory. Continue the existing model/unit codes.
-- Rerunnable: existing codes (including deleted assets) are left untouched.
USE asset_lending;
START TRANSACTION;

INSERT INTO assets (code, name, category_id, availability_status)
SELECT seed.code, seed.name, category.id, 'AVAILABLE'
FROM (
    SELECT 'PC01-AA003' AS code, 'Lenovo Thinkpad' AS name, 'Laptop & Komputer' AS category_name
    UNION ALL SELECT 'PC01-AA004', 'Lenovo Thinkpad', 'Laptop & Komputer'
    UNION ALL SELECT 'PC01-AA005', 'Lenovo Thinkpad', 'Laptop & Komputer'
    UNION ALL SELECT 'PC01-AA006', 'Lenovo Thinkpad', 'Laptop & Komputer'
    UNION ALL SELECT 'PC01-AA007', 'Lenovo Thinkpad', 'Laptop & Komputer'
    UNION ALL SELECT 'PC01-AA008', 'Lenovo Thinkpad', 'Laptop & Komputer'
    UNION ALL SELECT 'PC02-AA003', 'Apple Macbook', 'Laptop & Komputer'
    UNION ALL SELECT 'PC02-AA004', 'Apple Macbook', 'Laptop & Komputer'
    UNION ALL SELECT 'PC02-AA005', 'Apple Macbook', 'Laptop & Komputer'
    UNION ALL SELECT 'PC02-AA006', 'Apple Macbook', 'Laptop & Komputer'
    UNION ALL SELECT 'PC02-AA007', 'Apple Macbook', 'Laptop & Komputer'
    UNION ALL SELECT 'PC02-AA008', 'Apple Macbook', 'Laptop & Komputer'
    UNION ALL SELECT 'CH01-AA003', 'Herman Miller Deskchair', 'Pendukung Kantor'
    UNION ALL SELECT 'CH01-AA004', 'Herman Miller Deskchair', 'Pendukung Kantor'
    UNION ALL SELECT 'CH01-AA005', 'Herman Miller Deskchair', 'Pendukung Kantor'
    UNION ALL SELECT 'CH01-AA006', 'Herman Miller Deskchair', 'Pendukung Kantor'
    UNION ALL SELECT 'CH01-AA007', 'Herman Miller Deskchair', 'Pendukung Kantor'
    UNION ALL SELECT 'CH01-AA008', 'Herman Miller Deskchair', 'Pendukung Kantor'
    UNION ALL SELECT 'CH02-AA002', 'Headset Logitech', 'Pendukung Kantor'
    UNION ALL SELECT 'CH02-AA003', 'Headset Logitech', 'Pendukung Kantor'
    UNION ALL SELECT 'CH02-AA004', 'Headset Logitech', 'Pendukung Kantor'
    UNION ALL SELECT 'CH02-AA005', 'Headset Logitech', 'Pendukung Kantor'
    UNION ALL SELECT 'CH02-AA006', 'Headset Logitech', 'Pendukung Kantor'
    UNION ALL SELECT 'CH02-AA007', 'Headset Logitech', 'Pendukung Kantor'
) seed
JOIN categories category ON category.name = seed.category_name AND category.deleted_at IS NULL
WHERE NOT EXISTS (SELECT 1 FROM assets existing WHERE existing.code = seed.code);

SELECT ROW_COUNT() AS inserted_assets;
COMMIT;
