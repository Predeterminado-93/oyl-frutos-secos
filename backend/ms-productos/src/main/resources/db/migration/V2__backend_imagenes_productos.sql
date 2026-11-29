-- Migra URLs de imágenes externas o vacías para que se sirvan desde el propio backend ms-productos
UPDATE productos
SET imagen_url = CASE
    WHEN LOWER(nombre) LIKE '%almendra%' THEN '/api/productos/imagenes/almendras.png'
    WHEN LOWER(nombre) LIKE '%nuez%' OR LOWER(nombre) LIKE '%nueces%' THEN '/api/productos/imagenes/nueces.png'
    WHEN LOWER(nombre) LIKE '%chia%' OR LOWER(nombre) LIKE '%chía%' THEN '/api/productos/imagenes/chia.png'
    WHEN LOWER(nombre) LIKE '%mango%' THEN '/api/productos/imagenes/mango.png'
    WHEN LOWER(nombre) LIKE '%pistacho%' THEN '/api/productos/imagenes/pistachos.png'
    WHEN LOWER(nombre) LIKE '%mix%' OR LOWER(nombre) LIKE '%semilla%' THEN '/api/productos/imagenes/mix_semillas.png'
    ELSE '/api/productos/imagenes/default.png'
END
WHERE imagen_url IS NULL
   OR TRIM(imagen_url) = ''
   OR imagen_url LIKE 'https://images.unsplash.com%'
   OR imagen_url LIKE 'content://%'
   OR imagen_url LIKE 'file://%';
