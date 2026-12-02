-- MySQL 8.0.16+ / MariaDB 10.4+. InnoDB transactions are required.
CREATE TABLE IF NOT EXISTS customers (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 name VARCHAR(80) NOT NULL,
 phone VARCHAR(24) NOT NULL UNIQUE,
 email VARCHAR(120) UNIQUE,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS users (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 username VARCHAR(40) NOT NULL UNIQUE,
 password_hash VARCHAR(255) NOT NULL,
 role VARCHAR(16) NOT NULL,
 customer_id BIGINT UNIQUE,
 CONSTRAINT fk_user_customer FOREIGN KEY (customer_id) REFERENCES customers(id),
 CONSTRAINT ck_user_role CHECK ((role='ADMIN' AND customer_id IS NULL) OR (role='CUSTOMER' AND customer_id IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS bikes (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 code VARCHAR(30) NOT NULL UNIQUE,
 brand VARCHAR(60) NOT NULL,
 model VARCHAR(60) NOT NULL,
 hourly_rate DECIMAL(8,2) NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
 CONSTRAINT ck_bike_rate CHECK (hourly_rate>0 AND hourly_rate<=9999.99),
 CONSTRAINT ck_bike_status CHECK (status IN ('AVAILABLE','RENTED','MAINTENANCE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS rentals (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 customer_id BIGINT NOT NULL,
 bike_id BIGINT NOT NULL,
 started_at DATETIME NOT NULL,
 expected_return_at DATETIME NOT NULL,
 returned_at DATETIME,
 hourly_rate DECIMAL(8,2) NOT NULL,
 billed_hours BIGINT,
 amount DECIMAL(10,2),
 status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
 active_bike_id BIGINT GENERATED ALWAYS AS (CASE WHEN status='ACTIVE' THEN bike_id ELSE NULL END) STORED,
 CONSTRAINT uq_active_bike UNIQUE (active_bike_id),
 CONSTRAINT fk_rental_customer FOREIGN KEY (customer_id) REFERENCES customers(id),
 CONSTRAINT fk_rental_bike FOREIGN KEY (bike_id) REFERENCES bikes(id),
 CONSTRAINT ck_rental_expected CHECK (expected_return_at>started_at),
 CONSTRAINT ck_rental_rate CHECK (hourly_rate>0 AND hourly_rate<=9999.99),
 CONSTRAINT ck_rental_lifecycle CHECK (
  (status='ACTIVE' AND returned_at IS NULL AND billed_hours IS NULL AND amount IS NULL)
  OR (status='RETURNED' AND returned_at IS NOT NULL AND billed_hours IS NOT NULL
      AND amount IS NOT NULL AND returned_at>started_at AND billed_hours>0 AND amount>0)),
 INDEX ix_rental_customer (customer_id,started_at),
 INDEX ix_rental_bike_return (bike_id,returned_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS payments (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 rental_id BIGINT NOT NULL UNIQUE,
 amount DECIMAL(10,2) NOT NULL,
 status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
 method VARCHAR(16),
 paid_at DATETIME,
 CONSTRAINT fk_payment_rental FOREIGN KEY (rental_id) REFERENCES rentals(id),
 CONSTRAINT ck_payment_amount CHECK (amount>0),
 CONSTRAINT ck_payment_state CHECK (
  (status='PENDING' AND paid_at IS NULL AND method IS NULL)
  OR (status='PAID' AND paid_at IS NOT NULL AND method IS NOT NULL AND method IN ('CASH','CARD','TRANSFER')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
