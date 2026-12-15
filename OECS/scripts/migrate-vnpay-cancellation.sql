-- Preserve existing orders. Extend only the cancellation-request constraint.
-- Run this migration before deploying the VNPay cancellation workflow.
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID(N'dbo.[ORDER]', N'U') IS NULL
    THROW 50001, N'ORDER table is missing.', 1;

IF EXISTS (SELECT 1 FROM sys.check_constraints
           WHERE parent_object_id = OBJECT_ID(N'dbo.[ORDER]')
             AND name = N'CK_ORDER_CancelRequest')
    ALTER TABLE dbo.[ORDER] DROP CONSTRAINT CK_ORDER_CancelRequest;

ALTER TABLE dbo.[ORDER] WITH CHECK ADD CONSTRAINT CK_ORDER_CancelRequest CHECK (
    (cancel_request_status IS NULL
     AND cancel_request_reason IS NULL AND cancel_requested_at IS NULL
     AND cancel_reviewed_by_employee_id IS NULL AND cancel_reviewed_at IS NULL
     AND cancel_review_note IS NULL)
    OR (
        cancel_request_status IN ('PENDING','APPROVED','REJECTED')
        AND (cancel_request_status <> 'PENDING'
             OR order_status IN ('CONFIRMED','PACKING')
             OR (order_status = 'PENDING_CONFIRMATION'
                 AND payment_method = 'VNPAY' AND payment_status = 'PAID'
                 AND total_amount > 0))
        AND NULLIF(LTRIM(RTRIM(cancel_request_reason)), N'') IS NOT NULL
        AND cancel_requested_at IS NOT NULL
        AND (
            (cancel_request_status = 'PENDING'
             AND cancel_reviewed_by_employee_id IS NULL AND cancel_reviewed_at IS NULL
             AND cancel_review_note IS NULL)
            OR (cancel_request_status IN ('APPROVED','REJECTED')
                AND cancel_reviewed_by_employee_id IS NOT NULL AND cancel_reviewed_at IS NOT NULL)
        )
        AND (cancel_request_status <> 'REJECTED'
             OR NULLIF(LTRIM(RTRIM(cancel_review_note)), N'') IS NOT NULL)
    )
);

COMMIT TRANSACTION;
