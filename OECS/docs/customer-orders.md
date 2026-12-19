# Hoàn thiện checkout và đơn hàng khách hàng

Phạm vi nhánh `feature/hoanthien`: phần checkout/đơn hàng của khách. Chưa làm thanh toán online, API vận chuyển, phí ship hoặc freeship theo yêu cầu. Không sửa quản trị, thông báo, `DBContext`, `pom.xml` hay script tạo database chung. Header dùng chung chỉ thêm mục “Đơn mua” cho Customer trong menu tài khoản, đã được người dùng đồng ý.

## Chức năng hiện tại

- Khách xem danh sách và chi tiết đơn của mình tại `/my-orders`, tìm kiếm và theo dõi lịch sử theo trạng thái.
- Checkout hỗ trợ COD và VNPay. Hệ thống kiểm tra tồn khả dụng khi đặt, chưa trừ kho. Staff/Admin gán SKU vật lý và trừ kho khi xác nhận.
- Hủy đơn trước xác nhận không cộng kho. Với đơn đủ điều kiện hủy sau xác nhận, hệ thống hoàn phần kho đã trừ trong transaction và ngăn xử lý lặp.
- Đơn VNPay đã thanh toán chỉ gửi yêu cầu hủy khi còn ở trạng thái cho phép. Staff/Admin duyệt và tạo hồ sơ hoàn tiền theo chính sách trong `vnpay-cancellation.md`.
- Phí vận chuyển là 30.000 đồng dưới 5.000.000 đồng tiền hàng trước giảm giá, miễn phí từ ngưỡng này.

## Tổ chức code

- `OrderDAO` đọc đơn theo chủ sở hữu và ghi đơn, lịch sử trong transaction.
- `OrderService` xử lý đặt hàng, tính phí và các thao tác của khách. `OrderWorkflowDAO`, `OrderInventoryDAO` và `SkuAssignmentDAO` xử lý xác nhận và tồn kho.
- `CustomerOrderServlet` xử lý các yêu cầu đơn hàng của khách. Giao diện sử dụng JSP và CSS của trang đơn mua.

## Kết quả kiểm tra trước đây

Các kết quả dưới đây thuộc đợt kiểm thử trước. Cần chạy lại với phiên bản hiện tại để xác nhận toàn bộ luồng COD và VNPay.
 


- Maven build/package thành công.
- Tomcat Jasper biên dịch bốn JSP liên quan: không lỗi.
- 66 kiểm tra tích hợp trên SQL Server bằng database tạm, lấy định nghĩa các bảng liên quan từ schema của dự án. Database tạm được xóa sau kiểm tra; dữ liệu OECS không bị sửa.
- Bao gồm đặt cùng token đồng thời, replay sau khi giỏ trống, voucher chỉ dùng một lần, không đủ tồn kho, địa chỉ sai chủ, snapshot giá/địa chỉ, quyền đọc đơn/chi tiết/lịch sử, hai lần hủy đồng thời, rollback đặt/hủy khi ghi lịch sử lỗi, chặn hủy sau xác nhận và kiểm tra CSRF/phân quyền tại servlet.
- Bổ sung kiểm tra gom trạng thái cũ/mới, tìm kiếm Unicode/ký tự đặc biệt/SQL injection, phân trang không trùng/bỏ sót, đọc sản phẩm hàng loạt đúng chủ đơn và tiến trình không bịa mốc thời gian hay coi đơn hủy là giao thành công.
- Đã mở JSP thực trên Tomcat tạm bằng dữ liệu mẫu, kiểm tra menu tài khoản, danh sách, tab hoàn thành/đã hủy, tìm kiếm không có kết quả và chi tiết theo dõi ở desktop 1280px và điện thoại 390px. Preview không dùng dữ liệu đơn hàng OECS thật.

## Điểm tích hợp cần người phụ trách quản trị xử lý

`AdminOrderDAO.updateStatus` hiện UPDATE chỉ theo `order_id`; việc kiểm tra trạng thái ở `AdminOrderServlet` diễn ra trước transaction cập nhật. Nếu nhân viên đã đọc trạng thái chờ, khách hủy xong rồi nhân viên ghi lại, phía quản trị có thể ghi đè `CANCELLED` thành `CONFIRMED` trong khi kho đã hoàn. Luồng khách tự nó đã chống hoàn kho lặp, nhưng chưa thể bảo đảm toàn bộ cuộc đua với code quản trị hiện có.

Chưa sửa file này vì giới hạn không chạm phần người khác. Người phụ trách cần cập nhật trạng thái có điều kiện ngay trong SQL, ít nhất chặn cập nhật đơn `CANCELLED`/đã hoàn kho và kiểm tra đúng trạng thái nguồn khi xác nhận. Kết quả 66 kiểm tra ở trên không bao gồm bảo đảm cho luồng quản trị này. Việc nhân viên hủy đơn và thông báo cũng giữ nguyên hành vi hiện tại.

## Kiểm tra giao diện khi chạy ứng dụng

1. Đăng nhập Customer, bấm tên/avatar góc phải → Đơn mua. Chọn tab, tìm mã đơn hoặc sản phẩm; bấm “Theo dõi đơn hàng”/“Xem chi tiết”.
2. Kiểm tra địa chỉ, đơn giá đã đặt, tổng tiền và lịch sử; mở “Đơn hàng của tôi”.
3. Hủy một đơn đang chờ và tải lại: chỉ có một mốc hủy, tồn kho chỉ tăng một lần.
4. Thử đơn đã xác nhận: không có nút tự hủy.
5. Chọn địa chỉ khác ở checkout, đăng xuất/đăng nhập và quay lại checkout với giỏ có hàng: địa chỉ đã chọn được nhớ.

Khi chạy lại bằng NetBeans, redeploy bản build mới để menu và CSS mới có hiệu lực. Kiểm tra trình duyệt dùng dữ liệu mẫu riêng; nghiệp vụ SQL chạy trên database kiểm thử riêng.
