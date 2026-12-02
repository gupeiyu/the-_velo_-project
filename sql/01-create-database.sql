-- Run ONCE as a MySQL administrator. Replace the example password first.
CREATE DATABASE IF NOT EXISTS ebike_rental CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'ebike'@'localhost' IDENTIFIED BY 'change_this_password';
GRANT SELECT, INSERT, UPDATE, CREATE, INDEX, REFERENCES ON ebike_rental.* TO 'ebike'@'localhost';
-- If the user already exists, set its password separately with ALTER USER.
