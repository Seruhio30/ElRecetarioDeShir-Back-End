UPDATE recipe
SET yield_unit = 'SERVING'
WHERE yield_unit IS NULL
  AND yield_quantity > 0
  AND yield_min IS NULL
  AND yield_max IS NULL
  AND REGEXP_LIKE(
      yield_display,
      '^Numero de Porciones:[[:space:]]*[0-9]+[[:space:]]*$',
      'i'
  )
  AND yield_quantity = CAST(
      REGEXP_SUBSTR(yield_display, '[0-9]+') AS DECIMAL(12,3)
  );
