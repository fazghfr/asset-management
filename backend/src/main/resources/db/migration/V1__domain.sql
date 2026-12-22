CREATE TABLE roles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(5) NOT NULL CHECK (name IN ('ADMIN','USER')),
    CONSTRAINT uk_roles_name UNIQUE (name)
);

CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(100) NOT NULL,
    CONSTRAINT uk_users_username UNIQUE (username),
    password_hash VARCHAR(60) NOT NULL,
    role_id BIGINT NOT NULL,
    CONSTRAINT fk_users_role_id FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE RESTRICT
);

CREATE TABLE categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    CONSTRAINT uk_categories_name UNIQUE (name)
);

CREATE TABLE assets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(50) NOT NULL,
    CONSTRAINT uk_assets_code UNIQUE (code),
    name VARCHAR(200) NOT NULL,
    category_id BIGINT NOT NULL,
    availability_status ENUM('AVAILABLE','UNAVAILABLE') NOT NULL,
    deleted_at DATETIME(6),
    CONSTRAINT fk_assets_category_id FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT
);

CREATE TABLE asset_requisitions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    requested_at DATETIME(6) NOT NULL,
    borrow_date DATE NOT NULL,
    return_due_date DATE NOT NULL,
    returned_at DATETIME(6),
    necessity_remarks TEXT NOT NULL,
    asset_id BIGINT NOT NULL,
    requested_by BIGINT NOT NULL,
    CONSTRAINT fk_asset_requisitions_asset_id FOREIGN KEY (asset_id) REFERENCES assets(id) ON DELETE RESTRICT,
    CONSTRAINT fk_asset_requisitions_requested_by FOREIGN KEY (requested_by) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT ck_requisition_dates CHECK (return_due_date >= borrow_date)
);

CREATE TABLE asset_requisition_status_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    requisition_id BIGINT NOT NULL,
    status ENUM('PENDING','APPROVED','REJECTED','RETURNED') NOT NULL,
    changed_at DATETIME(6) NOT NULL,
    changed_by BIGINT NOT NULL,
    notes TEXT,
    CONSTRAINT fk_asset_requisition_status_history_requisition_id FOREIGN KEY (requisition_id) REFERENCES asset_requisitions(id) ON DELETE RESTRICT,
    CONSTRAINT fk_asset_requisition_status_history_changed_by FOREIGN KEY (changed_by) REFERENCES users(id) ON DELETE RESTRICT
);
CREATE INDEX ix_assets_category_id ON assets (category_id);
CREATE INDEX ix_users_role_id ON users (role_id);
CREATE INDEX ix_asset_requisitions_requested_by ON asset_requisitions (requested_by);
CREATE INDEX ix_asset_requisitions_asset_id ON asset_requisitions (asset_id, borrow_date, return_due_date);
CREATE INDEX ix_asset_requisition_status_history_requisition_id ON asset_requisition_status_history (requisition_id, changed_at, id);
CREATE INDEX ix_asset_requisition_status_history_changed_by ON asset_requisition_status_history (changed_by);
