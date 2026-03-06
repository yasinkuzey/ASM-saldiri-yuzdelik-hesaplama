-- V2 Senior Upgrade: Add classification and persisted score
ALTER TABLE domains ADD COLUMN classification VARCHAR(50) DEFAULT 'EXTERNAL' NOT NULL;
ALTER TABLE scans ADD COLUMN score INTEGER;
