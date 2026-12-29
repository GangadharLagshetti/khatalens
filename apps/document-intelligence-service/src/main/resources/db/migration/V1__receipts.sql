CREATE TABLE receipts (
  id UUID PRIMARY KEY,
  workspace_id VARCHAR(255) NOT NULL,
  checksum VARCHAR(255) NOT NULL,
  file_name VARCHAR(255), gstin VARCHAR(255), invoice_number VARCHAR(255),
  invoice_date VARCHAR(255), status VARCHAR(255), issues VARCHAR(255),
  taxable NUMERIC(38,2), cgst NUMERIC(38,2), sgst NUMERIC(38,2),
  igst NUMERIC(38,2), cess NUMERIC(38,2), total NUMERIC(38,2),
  created_at TIMESTAMP(6) WITH TIME ZONE,
  UNIQUE (workspace_id, checksum)
);
