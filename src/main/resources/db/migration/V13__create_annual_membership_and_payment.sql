-- PMUMS Annual Membership / Jivandan
-- Keeps the new annual-membership payment ledger separate from the existing
-- Kalyan Kosh receipt / UTR flow.

CREATE TABLE IF NOT EXISTS annual_membership_payment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id VARCHAR(20) NOT NULL,
    reference_id VARCHAR(40) NOT NULL,
    amount_paise INT NOT NULL DEFAULT 25500,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    razorpay_payment_link_id VARCHAR(100) NULL,
    razorpay_payment_id VARCHAR(100) NULL,
    razorpay_status VARCHAR(40) NULL,
    razorpay_short_url VARCHAR(512) NULL,

    expires_at TIMESTAMP NULL,
    paid_at TIMESTAMP NULL,

    last_event_id VARCHAR(150) NULL,
    last_event_type VARCHAR(80) NULL,
    last_event_at TIMESTAMP NULL,

    failure_code VARCHAR(100) NULL,
    failure_message VARCHAR(500) NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    CONSTRAINT uk_annual_membership_payment_reference UNIQUE (reference_id),
    CONSTRAINT uk_annual_membership_payment_link UNIQUE (razorpay_payment_link_id),
    CONSTRAINT uk_annual_membership_payment_payment UNIQUE (razorpay_payment_id),
    CONSTRAINT fk_annual_membership_payment_user
        FOREIGN KEY (user_id) REFERENCES users(id),

    INDEX idx_annual_membership_payment_user_status (user_id, status),
    INDEX idx_annual_membership_payment_created (created_at)
);

CREATE TABLE IF NOT EXISTS annual_membership (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id VARCHAR(20) NOT NULL,
    payment_id BIGINT NOT NULL,

    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    grace_end_date DATE NOT NULL,
    continuity_number INT NOT NULL DEFAULT 1,
    previous_membership_id BIGINT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    CONSTRAINT uk_annual_membership_payment UNIQUE (payment_id),
    CONSTRAINT fk_annual_membership_user
        FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_annual_membership_payment
        FOREIGN KEY (payment_id) REFERENCES annual_membership_payment(id),
    CONSTRAINT fk_annual_membership_previous
        FOREIGN KEY (previous_membership_id) REFERENCES annual_membership(id),

    INDEX idx_annual_membership_user_dates (user_id, start_date, end_date),
    INDEX idx_annual_membership_grace (grace_end_date),
    INDEX idx_annual_membership_status (status)
);
