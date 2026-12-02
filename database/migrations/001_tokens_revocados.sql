CREATE TABLE IF NOT EXISTS tokens_revocados (
    token_id VARCHAR(36) NOT NULL,
    usuario_id INT NOT NULL,
    fecha_expiracion DATETIME NOT NULL,
    fecha_revocacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (token_id),
    INDEX idx_expiracion (fecha_expiracion)
);
