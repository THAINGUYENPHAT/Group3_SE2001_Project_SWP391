-- Keep existing staff references on historical attempts. New attempts omit this column.
USE OECS;
GO
IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.DELIVERY_ATTEMPT')
           AND name = 'employee_id' AND is_nullable = 0)
    ALTER TABLE dbo.DELIVERY_ATTEMPT ALTER COLUMN employee_id INT NULL;
GO
