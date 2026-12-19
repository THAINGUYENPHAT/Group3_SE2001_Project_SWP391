-- Run against the existing OECS database. Does not recreate or delete data.
-- Existing defective balances require physical reconciliation before enabling this migration.
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF COL_LENGTH('dbo.PRODUCT_SKU', 'is_defective') IS NULL
BEGIN
    IF EXISTS (SELECT 1 FROM dbo.PRODUCT_VARIANT WHERE defective_quantity > 0)
        THROW 51000, 'Existing defective stock must be reconciled to physical SKUs before migration.', 1;
    ALTER TABLE dbo.PRODUCT_SKU ADD is_defective BIT NOT NULL
        CONSTRAINT DF_PRODUCT_SKU_Defective DEFAULT (0) WITH VALUES;
END;
COMMIT TRANSACTION;
