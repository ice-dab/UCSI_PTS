-- Run as MySQL root on your own server: mysql -uroot -p < db/setup.sql
-- Replace <GANTI_PASSWORD> with a real password before running; never commit the result.

CREATE DATABASE IF NOT EXISTS pts_db DEFAULT CHARACTER SET utf8mb4;

CREATE USER IF NOT EXISTS 'pts_app'@'localhost' IDENTIFIED BY '<GANTI_PASSWORD>';

GRANT ALL PRIVILEGES ON pts_db.* TO 'pts_app'@'localhost';

FLUSH PRIVILEGES;
