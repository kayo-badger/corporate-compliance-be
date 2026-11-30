CREATE SEQUENCE IF NOT EXISTS app_user_sequence START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS roles_sequence START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS permission_sequence START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS permission_category_sequence START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS remarks_sequence START WITH 1 INCREMENT BY 1;

CREATE TABLE IF NOT EXISTS permission_category (
    id BIGINT NOT NULL PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS permission (
    id BIGINT NOT NULL PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE,
    code VARCHAR(255) NOT NULL UNIQUE,
    permission_category BIGINT,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT fk_permission_category FOREIGN KEY (permission_category) REFERENCES permission_category (id)
);

CREATE TABLE IF NOT EXISTS roles (
    id BIGINT NOT NULL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    is_active BOOLEAN NOT NULL,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS remarks (
    id BIGINT NOT NULL PRIMARY KEY,
    remarks VARCHAR(255) NOT NULL,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS app_user (
    id BIGINT NOT NULL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    photo VARCHAR(255),
    phone_number VARCHAR(255) NOT NULL UNIQUE,
    first_name VARCHAR(255),
    middle_name VARCHAR(255),
    last_name VARCHAR(255),
    is_active BOOLEAN NOT NULL,
    is_superuser_user BOOLEAN DEFAULT FALSE,
    password VARCHAR(255) NOT NULL,
    is_first_login BOOLEAN DEFAULT FALSE,
    failed_login_count INTEGER NOT NULL DEFAULT 0,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS id_user_email ON app_user (email);

CREATE TABLE IF NOT EXISTS app_user_roles (
    app_user_id BIGINT NOT NULL,
    roles_id BIGINT NOT NULL,
    CONSTRAINT fk_app_user_roles_user FOREIGN KEY (app_user_id) REFERENCES app_user (id),
    CONSTRAINT fk_app_user_roles_role FOREIGN KEY (roles_id) REFERENCES roles (id)
);

CREATE TABLE IF NOT EXISTS user_role_permissions (
    roles_id BIGINT NOT NULL,
    permissions_id BIGINT NOT NULL,
    CONSTRAINT fk_user_role_permissions_role FOREIGN KEY (roles_id) REFERENCES roles (id),
    CONSTRAINT fk_user_role_permissions_perm FOREIGN KEY (permissions_id) REFERENCES permission (id)
);

CREATE TABLE IF NOT EXISTS role_remarks (
    roles_id BIGINT NOT NULL,
    remarks_id BIGINT NOT NULL,
    CONSTRAINT fk_role_remarks_role FOREIGN KEY (roles_id) REFERENCES roles (id),
    CONSTRAINT fk_role_remarks_remark FOREIGN KEY (remarks_id) REFERENCES remarks (id)
);
