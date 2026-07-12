create table if not exists roles
(
    role_id BIGSERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE, -- 'ADMIN' 'USER' 'SERVICE'
    description VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO roles (name, description) VALUES ('USER', 'Standard user'), ('ADMIN', 'Application administrator e.g. Developer or business manager'), ('SERVICE', 'AI tooling / prediction model role')
    ON CONFLICT DO NOTHING;

