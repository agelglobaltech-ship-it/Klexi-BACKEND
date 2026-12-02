DELETE FROM tokens_revocados
WHERE fecha_expiracion < UTC_TIMESTAMP() - INTERVAL 1 DAY;
