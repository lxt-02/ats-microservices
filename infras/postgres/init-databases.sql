-- One database per service (database-per-service). Runs once, when the PostgreSQL volume is created.
CREATE DATABASE ats_identity;
CREATE DATABASE ats_core;
CREATE DATABASE ats_notification;
