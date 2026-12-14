package dao;

import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.List;
import java.util.Map;

public class ReviewReportDAO {

    public List<Map<String, Object>> getAllReports()
            throws SQLException {

        throw new SQLFeatureNotSupportedException(
                "Database hiện tại không hỗ trợ báo cáo đánh giá."
        );
    }

    public String createReport(
            int reviewId,
            int productId,
            int reportedBy,
            String reason)
            throws SQLException {

        throw new SQLFeatureNotSupportedException(
                "Chức năng báo cáo đánh giá chưa được hỗ trợ."
        );
    }

    public boolean resolveReport(
            int reportId,
            int staffId,
            String decision)
            throws SQLException {

        throw new SQLFeatureNotSupportedException(
                "Chức năng xử lý báo cáo chưa được hỗ trợ."
        );
    }
}