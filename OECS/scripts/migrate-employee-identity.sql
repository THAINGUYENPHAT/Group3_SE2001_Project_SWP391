-- Run on the existing OECS database. Never reset employee records to apply this change.
SET XACT_ABORT ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET NUMERIC_ROUNDABORT OFF;
BEGIN TRANSACTION;

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'dbo.EMPLOYEE')
      AND name = N'UX_EMPLOYEE_IdentityNumber' AND is_unique = 1 AND is_disabled = 0
)
    CREATE UNIQUE INDEX UX_EMPLOYEE_IdentityNumber ON dbo.EMPLOYEE(identity_number)
        WHERE identity_number IS NOT NULL;

ALTER TABLE dbo.EMPLOYEE DROP CONSTRAINT IF EXISTS CK_EMPLOYEE_IdentityNumber;
ALTER TABLE dbo.EMPLOYEE WITH CHECK ADD CONSTRAINT CK_EMPLOYEE_IdentityNumber
    CHECK ((identity_number IS NULL AND role_id <> 2)
        OR (identity_number IS NOT NULL AND LEN(identity_number) = 12
            AND identity_number COLLATE Latin1_General_100_BIN2 NOT LIKE '%[^0-9]%'));

COMMIT TRANSACTION;
