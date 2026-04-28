-- Executed once by PostgreSQL on first container startup.
-- Creates one database per microservice (database-per-service pattern).
-- Each service has complete schema ownership and cannot touch another's data.

CREATE DATABASE transaction_db;
CREATE DATABASE fraud_db;
CREATE DATABASE notification_db;
