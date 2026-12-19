# Yêu cầu hủy đơn đã thanh toán VNPay

- Khách mở Chi tiết đơn hàng. Đơn VNPay đã PAID và đang PENDING_CONFIRMATION hoặc CONFIRMED có nút **Yêu cầu hủy đơn**. Khách phải nhập lý do 1–500 ký tự; không được tự hủy trực tiếp.
- Gửi yêu cầu chỉ ghi nhận PENDING, giữ nguyên trạng thái đơn, thanh toán và tồn kho. Mọi chuyển bước xử lý đơn bị chặn khi yêu cầu đang chờ duyệt.
- Staff/Admin duyệt trên màn Chi tiết đơn hàng. Chấp nhận chuyển đơn sang CANCELLED, hoàn kho nếu đơn đã được trừ kho và tạo hồ sơ REFUND loại ORDER_CANCELLED, trạng thái PENDING, liên kết giao dịch VNPay SUCCESS trong cùng transaction.
- REFUND được hiển thị qua màn **Quản lý hoàn tiền** hiện có (`/staff/refunds`). Không gọi API hoàn tiền hay tự đánh dấu SUCCESS. Staff đối soát và hoàn tiền ngoài website rồi cập nhật kết quả.
- Từ chối giữ nguyên trạng thái đơn/tiền/kho, ghi nhận lý do và cho tiếp tục xử lý. Khách có thể gửi lại khi còn đủ điều kiện.
- Đơn VNPay đã sang PACKING, SHIPPING, COMPLETED không được gửi yêu cầu hủy. Kiểm tra này áp dụng cả phía server, kể cả khi khách dùng trang cũ.
- CSRF, chủ đơn, quyền nhân viên, phiên bản yêu cầu, khóa đơn và chống xử lý lặp được giữ nguyên. Không có giao dịch VNPay SUCCESS hoặc tạo REFUND thất bại thì hủy đơn phải rollback.
- Luồng hủy đơn chưa thanh toán và COD giữ nguyên. Không hỗ trợ thêm cổng thanh toán khác.

## Triển khai

Chạy `scripts/migrate-vnpay-cancellation.sql` trên database đang sử dụng trước khi redeploy ứng dụng. Migration chỉ mở rộng constraint `CK_ORDER_CancelRequest`; không xóa đơn hay tạo lại database. Không chạy lại toàn bộ `OECS_DB.sql` trên dữ liệu đang dùng.
