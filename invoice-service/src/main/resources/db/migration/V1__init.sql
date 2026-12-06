CREATE TABLE vendor (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(200) NOT NULL,
    email       VARCHAR(200),
    tax_id      VARCHAR(50),
    created_at  TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_vendor_tax_id UNIQUE (tax_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE invoice (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    invoice_number  VARCHAR(50)   NOT NULL,
    vendor_id       BIGINT        NOT NULL,
    status          VARCHAR(20)   NOT NULL,
    currency        CHAR(3)       NOT NULL,
    total_amount    DECIMAL(19,4) NOT NULL,
    issue_date      DATE          NOT NULL,
    due_date        DATE          NOT NULL,
    version         BIGINT        NOT NULL DEFAULT 0,
    created_at      TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_invoice_number UNIQUE (invoice_number),
    CONSTRAINT fk_invoice_vendor FOREIGN KEY (vendor_id) REFERENCES vendor (id),
    CONSTRAINT chk_invoice_status CHECK (status IN ('DRAFT','SUBMITTED','APPROVED','REJECTED','PAID')),
    CONSTRAINT chk_invoice_total CHECK (total_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE invoice_line_item (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    invoice_id   BIGINT        NOT NULL,
    description  VARCHAR(255)  NOT NULL,
    quantity     INT           NOT NULL,
    unit_price   DECIMAL(19,4) NOT NULL,
    line_total   DECIMAL(19,4) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_line_item_invoice FOREIGN KEY (invoice_id) REFERENCES invoice (id),
    CONSTRAINT chk_line_item_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
